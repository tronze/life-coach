from drf_spectacular.utils import OpenApiExample, OpenApiResponse, extend_schema
from rest_framework import generics, status
from rest_framework.response import Response
from rest_framework.views import APIView

from .models import ChatMessage, ChatSession, PendingAction
from .serializers import (
    ChatSessionDetailSerializer,
    ChatSessionSerializer,
    ConfirmActionSerializer,
    PendingActionSerializer,
    SendMessageResponseSerializer,
    SendMessageSerializer,
)
from .services import generate_assistant_reply, resolve_pending_action


class ChatSessionListView(generics.ListAPIView):
    serializer_class = ChatSessionSerializer
    queryset = ChatSession.objects.none()

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return ChatSession.objects.none()
        return ChatSession.objects.filter(user=self.request.user)

    @extend_schema(
        tags=["Chat"],
        summary="List AI chat sessions",
        description="Returns the authenticated user's AI chat sessions ordered by most recent activity.",
        responses={200: OpenApiResponse(ChatSessionSerializer(many=True), description="Chat session summaries with latest message preview.")},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class ChatSessionDetailView(generics.RetrieveAPIView):
    serializer_class = ChatSessionDetailSerializer
    queryset = ChatSession.objects.none()

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return ChatSession.objects.none()
        return ChatSession.objects.filter(user=self.request.user)

    @extend_schema(
        tags=["Chat"],
        summary="Get AI chat session detail",
        description="Returns all messages and pending actions for one chat session.",
        responses={200: OpenApiResponse(ChatSessionDetailSerializer, description="Full chat session with messages and pending confirmation actions.")},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class SendMessageView(APIView):
    @extend_schema(
        tags=["Chat"],
        summary="Send a message to LifeCoach AI",
        description=(
            "Creates a user message and an assistant response. If the assistant detects a mutating request such as adding a schedule, "
            "the API returns a pending_action. The frontend must show Yes/No buttons and call the confirmation endpoint before the change is executed."
        ),
        request=SendMessageSerializer,
        examples=[
            OpenApiExample(
                "Ask to add a workout TODO",
                value={"message": "Add a 30 minute walk todo tomorrow at 19:00"},
                request_only=True,
            )
        ],
        responses={200: OpenApiResponse(SendMessageResponseSerializer, description="User message, assistant message, and optional pending action for confirmation.")},
    )
    def post(self, request):
        serializer = SendMessageSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        session_id = serializer.validated_data.get("session_id")
        if session_id:
            session = ChatSession.objects.get(id=session_id, user=request.user)
        else:
            session = ChatSession.objects.create(user=request.user)

        user_message = ChatMessage.objects.create(
            session=session,
            role=ChatMessage.ROLE_USER,
            content=serializer.validated_data["message"],
        )
        assistant_message, pending_action = generate_assistant_reply(request.user, session, user_message.content)
        session.save(update_fields=["updated_at"])
        return Response(
            {
                "session": ChatSessionSerializer(session).data,
                "user_message": {
                    "id": user_message.id,
                    "role": user_message.role,
                    "content": user_message.content,
                    "created_at": user_message.created_at,
                },
                "assistant_message": {
                    "id": assistant_message.id,
                    "role": assistant_message.role,
                    "content": assistant_message.content,
                    "created_at": assistant_message.created_at,
                },
                "pending_action": PendingActionSerializer(pending_action).data if pending_action else None,
            }
        )


class ConfirmActionView(APIView):
    @extend_schema(
        tags=["Chat"],
        summary="Confirm or reject a pending AI action",
        description="Executes an AI-proposed action only when confirmed=true. This endpoint powers the Yes/No safety step in chat.",
        request=ConfirmActionSerializer,
        responses={
            200: OpenApiResponse(PendingActionSerializer, description="Resolved pending action. If confirmed, result contains created schedule id."),
            404: OpenApiResponse(description="Pending action not found for the authenticated user."),
        },
    )
    def post(self, request, pk):
        serializer = ConfirmActionSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        try:
            action = PendingAction.objects.select_related("session").get(id=pk, session__user=request.user)
        except PendingAction.DoesNotExist:
            return Response({"detail": "Pending action not found."}, status=status.HTTP_404_NOT_FOUND)

        resolved = resolve_pending_action(request.user, action, serializer.validated_data["confirmed"])
        return Response(PendingActionSerializer(resolved).data)
