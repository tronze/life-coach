import json
import re
import urllib.error
import urllib.request
from datetime import timedelta

from django.conf import settings
from django.utils import timezone

from apps.onboarding.models import UserProfileInsight
from apps.schedules.models import Schedule

from .models import ChatMessage, PendingAction


def generate_assistant_reply(user, session, user_message):
    profile = UserProfileInsight.objects.filter(user=user).first()
    pending_payload = extract_schedule_action(user_message)
    if pending_payload:
        action = PendingAction.objects.create(
            session=session,
            action_type=PendingAction.ACTION_CREATE_SCHEDULE,
            payload=pending_payload,
        )
        content = (
            f"'{pending_payload['title']}' 일정을 추가할 수 있어요. "
            "저장하기 전에 예/아니요로 확인해 주세요."
        )
        return ChatMessage.objects.create(session=session, role=ChatMessage.ROLE_ASSISTANT, content=content), action

    content = call_openai_or_fallback(user_message, profile)
    return ChatMessage.objects.create(session=session, role=ChatMessage.ROLE_ASSISTANT, content=content), None


def extract_schedule_action(message):
    lowered = message.lower()
    schedule_words = ["schedule", "calendar", "todo", "add", "register", "일정", "추가", "등록", "운동"]
    if not any(word in lowered for word in schedule_words):
        return None

    today = timezone.localdate()
    target_date = today
    if "tomorrow" in lowered or "내일" in lowered:
        target_date = today + timedelta(days=1)

    time_match = re.search(r"(\d{1,2}):(\d{2})", message)
    start_time = None
    end_time = None
    is_all_day = True
    if time_match:
        hour = int(time_match.group(1))
        minute = int(time_match.group(2))
        start_time = f"{hour:02d}:{minute:02d}:00"
        end_hour = min(hour + 1, 23)
        end_time = f"{end_hour:02d}:{minute:02d}:00"
        is_all_day = False

    title = message.strip()
    for prefix in ["add", "schedule", "register", "일정", "추가", "등록"]:
        title = re.sub(prefix, "", title, flags=re.IGNORECASE).strip()
    title = title[:80] or "LifeCoach 할 일"

    is_todo = "todo" in lowered or "해야" in message or "운동" in message
    return {
        "title": title,
        "memo": "AI 채팅에서 사용자 확인 후 생성된 일정입니다.",
        "start_date": target_date.isoformat(),
        "end_date": target_date.isoformat(),
        "start_time": start_time,
        "end_time": end_time,
        "is_all_day": is_all_day,
        "is_todo": is_todo,
        "todo_status": Schedule.TODO_STATUS_PENDING,
        "source": "ai_chat",
    }


def call_openai_or_fallback(user_message, profile):
    if not settings.OPENAI_API_KEY:
        return fallback_reply(user_message, profile)

    system_context = "당신은 LifeCoach입니다. 일정, 운동, 스트레스, 수면을 간결하고 실용적인 한국어로 코칭하세요."
    if profile and profile.summary:
        system_context += f" 사용자 프로필: {profile.summary}"

    payload = {
        "model": settings.OPENAI_MODEL,
        "messages": [
            {"role": "system", "content": system_context},
            {"role": "user", "content": user_message},
        ],
        "temperature": 0.4,
    }
    request = urllib.request.Request(
        "https://api.openai.com/v1/chat/completions",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Authorization": f"Bearer {settings.OPENAI_API_KEY}",
            "Content-Type": "application/json",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            data = json.loads(response.read().decode("utf-8"))
            return data["choices"][0]["message"]["content"]
    except (urllib.error.URLError, KeyError, IndexError, json.JSONDecodeError):
        return fallback_reply(user_message, profile)


def fallback_reply(user_message, profile):
    profile_hint = ""
    if profile and profile.user_type:
        profile_hint = f"{profile.user_type} 유형을 기준으로 보면,"
    return (
        f"{profile_hint} 실천하기 쉽게 정리해 볼게요. 원하는 날짜, 시간, 할 일 여부를 알려주면 "
        "저장 전 확인할 수 있도록 준비해 드릴게요."
    ).strip()


def resolve_pending_action(user, action, confirmed):
    if action.session.user_id != user.id:
        raise PermissionError("Action does not belong to this user.")
    if action.status != PendingAction.STATUS_PENDING:
        return action

    action.resolved_at = timezone.now()
    if not confirmed:
        action.status = PendingAction.STATUS_REJECTED
        action.result = {"message": "요청을 저장하지 않았어요."}
        action.save(update_fields=["status", "result", "resolved_at"])
        return action

    payload = action.payload
    schedule = Schedule.objects.create(
        user=user,
        title=payload["title"],
        memo=payload.get("memo", ""),
        start_date=payload["start_date"],
        end_date=payload["end_date"],
        start_time=payload.get("start_time"),
        end_time=payload.get("end_time"),
        is_all_day=payload.get("is_all_day", False),
        is_todo=payload.get("is_todo", False),
        todo_status=payload.get("todo_status", Schedule.TODO_STATUS_PENDING),
        source="ai_chat",
    )
    action.status = PendingAction.STATUS_CONFIRMED
    action.result = {"schedule_id": schedule.id, "message": "일정을 만들었어요."}
    action.save(update_fields=["status", "result", "resolved_at"])
    ChatMessage.objects.create(
        session=action.session,
        role=ChatMessage.ROLE_ASSISTANT,
        content=f"'{schedule.title}' 일정을 저장했어요.",
    )
    return action
