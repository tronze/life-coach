from django.contrib import admin

from .models import ChatMessage, ChatSession, PendingAction


class ChatMessageInline(admin.TabularInline):
    model = ChatMessage
    extra = 0


@admin.register(ChatSession)
class ChatSessionAdmin(admin.ModelAdmin):
    list_display = ("user", "title", "updated_at")
    inlines = (ChatMessageInline,)


@admin.register(PendingAction)
class PendingActionAdmin(admin.ModelAdmin):
    list_display = ("session", "action_type", "status", "created_at", "resolved_at")
    list_filter = ("action_type", "status")
