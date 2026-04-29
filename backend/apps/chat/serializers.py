from drf_spectacular.utils import extend_schema_field
from rest_framework import serializers

from .models import ChatMessage, ChatSession, PendingAction


class ChatMessageSerializer(serializers.ModelSerializer):
    class Meta:
        model = ChatMessage
        fields = ("id", "role", "content", "created_at")
        read_only_fields = fields


class PendingActionSerializer(serializers.ModelSerializer):
    class Meta:
        model = PendingAction
        fields = ("id", "action_type", "payload", "status", "result", "created_at", "resolved_at")
        read_only_fields = fields


class ChatSessionSerializer(serializers.ModelSerializer):
    latest_message = serializers.SerializerMethodField()

    class Meta:
        model = ChatSession
        fields = ("id", "title", "latest_message", "created_at", "updated_at")
        read_only_fields = fields

    @extend_schema_field(ChatMessageSerializer(allow_null=True))
    def get_latest_message(self, obj):
        message = obj.messages.order_by("-created_at").first()
        return ChatMessageSerializer(message).data if message else None


class ChatSessionDetailSerializer(serializers.ModelSerializer):
    messages = ChatMessageSerializer(many=True, read_only=True)
    pending_actions = PendingActionSerializer(many=True, read_only=True)

    class Meta:
        model = ChatSession
        fields = ("id", "title", "messages", "pending_actions", "created_at", "updated_at")
        read_only_fields = fields


class SendMessageSerializer(serializers.Serializer):
    session_id = serializers.IntegerField(required=False, allow_null=True)
    message = serializers.CharField()


class SendMessageResponseSerializer(serializers.Serializer):
    session = ChatSessionSerializer()
    user_message = ChatMessageSerializer()
    assistant_message = ChatMessageSerializer()
    pending_action = PendingActionSerializer(allow_null=True)


class ConfirmActionSerializer(serializers.Serializer):
    confirmed = serializers.BooleanField(help_text="true means Yes, execute the pending action. false means No, reject it.")
