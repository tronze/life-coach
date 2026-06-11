package com.iljo.lifecoach.healthconnect.nativeapp

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object DemoPersonaData {
    val today: LocalDate = LocalDate.of(2026, 5, 20)
    val nowInstant = today.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
    val nowMillis: Long = nowInstant.toEpochMilli()
    val healthStart: LocalDate = LocalDate.of(2026, 4, 1)
    val healthEnd: LocalDate = LocalDate.of(2026, 5, 20)

    val schedules: List<ScheduleItem> by lazy { buildSchedules() }
    val healthWindow: List<DailyHealthPoint> by lazy { buildHealthWindow() }
    val adDeliveryLogs: List<AdDeliveryAttemptLog> by lazy { buildAdDeliveryLogs() }

    val messages: List<ChatMessage> = listOf(
        ChatMessage(1, "assistant", "안녕하세요. 중간고사 이후에도 팀플과 과제가 이어지는 바쁜 학생 루틴을 기준으로 컨디션을 같이 정리해 볼게요."),
        ChatMessage(2, "user", "요즘 수업, 팀플, 알바가 겹쳐서 밤에 늦게 자는 날이 많아요. 그래도 운동은 완전히 놓치고 싶지 않아요."),
        ChatMessage(3, "assistant", "좋아요. 이번 주는 일정 밀도가 높아서 운동 강도보다 수면 회복과 짧은 호흡 휴식을 먼저 챙기는 쪽이 좋아 보여요.")
    )

    val userInsight: UserInsight = UserInsight(
        summary = "대학생. 수업, 팀 프로젝트, 과제, 아르바이트를 병행하며 마감 전 주에 수면과 HRV가 흔들리는 편.",
        interests = listOf("러닝", "카페 공부", "팀 프로젝트", "시간 관리"),
        preferences = listOf("짧고 실행 가능한 체크리스트", "저녁 일정 전 회복 블록", "마감 전날 알림"),
        avoidances = listOf("밤 늦은 카페인", "연속 야근형 공부", "무리한 고강도 운동"),
        updatedAt = 1776198000000L
    )

    val adInterestProfile: AdInterestProfile = AdInterestProfile(
        enabled = true,
        allowChatDerivedInterests = false,
        interests = listOf(
            AdInterest("productivity", "생산성", "demo", nowMillis),
            AdInterest("stationery", "문구", "demo", nowMillis),
            AdInterest("music", "음악", "demo", nowMillis)
        ),
        updatedAt = nowMillis
    )

    fun recentHealth(days: Long): List<DailyHealthPoint> {
        val count = days.toInt().coerceAtLeast(1)
        return healthWindow.takeLast(count)
    }

    fun stressSignals(days: Long = 7): StressSignals {
        val window = recentHealth(days)
        val heartRates = window.mapNotNull { it.heartRateAverage }
        val resting = window.mapNotNull { it.restingHeartRate }
        val hrv = window.mapNotNull { it.hrv }
        val sleep = window.mapNotNull { it.sleepHours }
        return StressSignals(
            heartRateAverage = heartRates.averageOrNull(),
            heartRateCount = heartRates.size,
            restingHeartRateLatest = resting.lastOrNull(),
            restingHeartRateCount = resting.size,
            hrvLatest = hrv.lastOrNull(),
            hrvCount = hrv.size,
            sleepHoursLatest = sleep.lastOrNull(),
            sleepHoursAverage = sleep.averageOrNull(),
            sleepSessionCount = sleep.size
        )
    }

    private fun buildSchedules(): List<ScheduleItem> {
        val items = mutableListOf<ScheduleItem>()
        var id = 1L

        fun add(
            title: String,
            date: LocalDate,
            start: String? = null,
            end: String? = null,
            isTodo: Boolean = false,
            memo: String = "",
            status: TodoStatus = TodoStatus.Pending
        ) {
            items += ScheduleItem(
                id = id++,
                title = title,
                memo = memo,
                startDate = date,
                endDate = date,
                startTime = start?.let(LocalTime::parse),
                endTime = end?.let(LocalTime::parse),
                isTodo = isTodo,
                todoStatus = status,
                source = "demo"
            )
        }

        add("자료구조 수업", LocalDate.of(2026, 4, 1), "10:00", "11:30", memo = "새 학기 루틴 유지")
        add("러닝 30분", LocalDate.of(2026, 4, 2), "18:30", "19:00", memo = "가벼운 페이스")
        add("경제학 퀴즈 준비", LocalDate.of(2026, 4, 6), isTodo = true, memo = "강의 노트 3장 복습", status = TodoStatus.Done)
        add("동아리 회의", LocalDate.of(2026, 4, 8), "19:00", "20:30")
        add("중간고사 계획 세우기", LocalDate.of(2026, 4, 12), isTodo = true, memo = "과목별 2시간 블록 잡기", status = TodoStatus.Done)
        add("자료구조 중간고사", LocalDate.of(2026, 4, 20), "09:00", "10:30", memo = "전날 23시 전 취침")
        add("통계학 중간고사", LocalDate.of(2026, 4, 23), "13:00", "14:30")
        add("친구 생일 저녁", LocalDate.of(2026, 4, 25), "18:30", "21:00", memo = "기분 전환")
        add("팀플 주제 확정", LocalDate.of(2026, 4, 29), isTodo = true, memo = "자료 출처 3개 정리", status = TodoStatus.Done)
        add("아르바이트", LocalDate.of(2026, 5, 3), "17:00", "22:00")
        add("교수님 면담", LocalDate.of(2026, 5, 6), "15:30", "16:00", memo = "프로젝트 방향 질문")

        add("자료구조 과제 마감", LocalDate.of(2026, 5, 11), isTodo = true, memo = "테스트 케이스 정리", status = TodoStatus.Done)
        add("팀플 리허설", LocalDate.of(2026, 5, 11), "19:00", "21:30", memo = "발표 시간 8분 맞추기")
        add("아침 퀴즈", LocalDate.of(2026, 5, 12), "09:00", "09:20")
        add("통계학 과제 제출", LocalDate.of(2026, 5, 12), isTodo = true, memo = "그래프 캡션 확인", status = TodoStatus.Done)
        add("아르바이트", LocalDate.of(2026, 5, 12), "18:00", "22:30", memo = "퇴근 후 바로 귀가")
        add("캡스톤 팀 미팅", LocalDate.of(2026, 5, 13), "11:00", "12:30")
        add("발표자료 수정", LocalDate.of(2026, 5, 13), isTodo = true, memo = "슬라이드 6-8장 다듬기", status = TodoStatus.InProgress)
        add("영어 발표", LocalDate.of(2026, 5, 14), "10:30", "11:15", memo = "발표 전 호흡 3분")
        add("동아리 운영 회의", LocalDate.of(2026, 5, 14), "20:00", "21:30")
        add("분석 리포트 초안", LocalDate.of(2026, 5, 15), isTodo = true, memo = "서론과 결론 먼저 작성", status = TodoStatus.Pending)
        add("친구와 저녁 약속", LocalDate.of(2026, 5, 15), "19:00", "21:00", memo = "늦게 귀가하지 않기")
        add("아르바이트", LocalDate.of(2026, 5, 16), "14:00", "20:00")
        add("팀플 최종 점검", LocalDate.of(2026, 5, 16), "21:00", "22:30")
        add("회복 산책", LocalDate.of(2026, 5, 17), "17:00", "17:40", memo = "강도 낮게")

        add("캡스톤 발표", LocalDate.of(2026, 5, 18), "13:00", "14:00", memo = "발표 후 30분 쉬기")
        add("운동 대신 스트레칭", LocalDate.of(2026, 5, 18), isTodo = true, memo = "허리와 어깨 10분", status = TodoStatus.Done)
        add("자료구조 보강", LocalDate.of(2026, 5, 19), "16:00", "17:30")
        add("리포트 최종 제출", LocalDate.of(2026, 5, 20), isTodo = true, memo = "오후 6시 전 제출")
        add("홍대에서 친구와 저녁", LocalDate.of(2026, 5, 20), "19:30", "21:00", memo = "리포트 제출 후 이동. 홍대입구역 근처")
        add("수면 회복 블록", LocalDate.of(2026, 5, 20), "22:30", "23:30", memo = "알림 끄고 화면 줄이기")

        return items
    }

    private fun buildHealthWindow(): List<DailyHealthPoint> {
        return generateSequence(healthStart) { date -> date.plusDays(1).takeIf { !it.isAfter(healthEnd) } }
            .map { date ->
                val dayIndex = date.toEpochDay() - healthStart.toEpochDay()
                val busyWeek = !date.isBefore(LocalDate.of(2026, 5, 11)) && !date.isAfter(LocalDate.of(2026, 5, 17))
                val examWindow = !date.isBefore(LocalDate.of(2026, 4, 18)) && !date.isAfter(LocalDate.of(2026, 4, 24))
                val weekend = date.dayOfWeek.value >= 6
                val sleep = when {
                    busyWeek -> listOf(5.2, 5.6, 4.9, 5.4, 5.1, 6.0, 6.4)[date.dayOfWeek.value - 1]
                    examWindow -> 6.0 + ((dayIndex % 3) * 0.2)
                    weekend -> 7.7
                    else -> 6.8 + ((dayIndex % 4) * 0.15)
                }
                val hrv = when {
                    busyWeek -> 28.0 + (date.dayOfWeek.value % 3) * 2.5
                    examWindow -> 35.0 + (date.dayOfWeek.value % 2) * 3.0
                    weekend -> 52.0
                    else -> 43.0 + (dayIndex % 5) * 1.8
                }
                val resting = when {
                    busyWeek -> 75.0 + (date.dayOfWeek.value % 4)
                    examWindow -> 70.0 + (date.dayOfWeek.value % 3)
                    else -> 63.0 + (dayIndex % 4)
                }
                val heart = resting + when {
                    busyWeek -> 31.0 + (date.dayOfWeek.value % 3) * 2
                    examWindow -> 27.0
                    else -> 20.0 + (dayIndex % 4)
                }
                val analysis = analyzeStress(
                    StressSignals(
                        heartRateAverage = heart,
                        heartRateCount = 1,
                        restingHeartRateLatest = resting,
                        restingHeartRateCount = 1,
                        hrvLatest = hrv,
                        hrvCount = 1,
                        sleepHoursLatest = sleep,
                        sleepHoursAverage = sleep,
                        sleepSessionCount = 1
                    )
                )
                DailyHealthPoint(
                    date = date,
                    stressScore = analysis.score,
                    stressLabel = analysis.label,
                    heartRateAverage = heart,
                    restingHeartRate = resting,
                    hrv = hrv,
                    sleepHours = sleep
                )
            }
            .toList()
    }

    private fun buildAdDeliveryLogs(): List<AdDeliveryAttemptLog> = listOf(
        AdDeliveryAttemptLog(
            id = 1,
            attemptedAt = LocalDateTime.of(2026, 5, 11, 12, 20),
            placement = "홈 회복 카드 하단",
            campaign = "문구 할인 쿠폰",
            decision = AdDeliveryDecision.Sent,
            stressScore = 48,
            recoveryRiskLabel = "주의",
            modelSource = "lstm-asset",
            reason = "수면은 짧아졌지만 일정 전환 시간대라 낮은 자극 광고만 전송"
        ),
        AdDeliveryAttemptLog(
            id = 2,
            attemptedAt = LocalDateTime.of(2026, 5, 13, 22, 10),
            placement = "채팅 답변 후 추천 슬롯",
            campaign = "스터디 카페 야간권",
            decision = AdDeliveryDecision.Held,
            stressScore = 75,
            recoveryRiskLabel = "높음",
            modelSource = "lstm-asset",
            reason = "발표자료 수정과 수면 저하가 겹쳐 LSTM이 비필수 알림/광고 보류 권장"
        ),
        AdDeliveryAttemptLog(
            id = 3,
            attemptedAt = LocalDateTime.of(2026, 5, 15, 18, 40),
            placement = "일정 상세 추천 슬롯",
            campaign = "카페 음료 프로모션",
            decision = AdDeliveryDecision.Held,
            stressScore = 82,
            recoveryRiskLabel = "높음",
            modelSource = "lstm-asset",
            reason = "분석 리포트 초안과 저녁 약속 전 긴장도가 높아 광고 전송을 피함"
        ),
        AdDeliveryAttemptLog(
            id = 4,
            attemptedAt = LocalDateTime.of(2026, 5, 17, 17, 50),
            placement = "스트레스 화면 하단",
            campaign = "가벼운 러닝용품",
            decision = AdDeliveryDecision.Sent,
            stressScore = 54,
            recoveryRiskLabel = "주의",
            modelSource = "lstm-asset",
            reason = "회복 산책 직후 낮은 강도 관심사 광고로 제한 전송"
        ),
        AdDeliveryAttemptLog(
            id = 5,
            attemptedAt = LocalDateTime.of(2026, 5, 20, 9, 30),
            placement = "홈 오늘 목록 사이",
            campaign = "생산성 앱 학생 할인",
            decision = AdDeliveryDecision.Held,
            stressScore = 71,
            recoveryRiskLabel = "높음",
            modelSource = "lstm-asset",
            reason = "리포트 최종 제출과 홍대 저녁 이동이 있는 날이라 오전 광고를 보류"
        ),
        AdDeliveryAttemptLog(
            id = 6,
            attemptedAt = LocalDateTime.of(2026, 5, 20, 18, 35),
            placement = "동선 카드 하단",
            campaign = "홍대 주변 식당 프로모션",
            decision = AdDeliveryDecision.Held,
            stressScore = 71,
            recoveryRiskLabel = "높음",
            modelSource = "lstm-asset",
            reason = "이동 직전 컨텍스트는 유용하지만 회복 위험이 높아 광고 대신 경로 정보만 제공"
        )
    )

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
}
