from django.contrib import admin

from .models import Schedule


@admin.register(Schedule)
class ScheduleAdmin(admin.ModelAdmin):
    list_display = ("title", "user", "start_date", "end_date", "is_todo", "todo_status", "source")
    list_filter = ("is_todo", "todo_status", "source")
    search_fields = ("title", "memo", "user__email")
