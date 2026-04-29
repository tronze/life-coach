from django.contrib import admin

from .models import UserProfileInsight


@admin.register(UserProfileInsight)
class UserProfileInsightAdmin(admin.ModelAdmin):
    list_display = ("user", "user_type", "fatigue_level", "completed_at")
    search_fields = ("user__email", "summary")
