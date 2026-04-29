from django.conf import settings
from django.db import models


class Schedule(models.Model):
    TODO_STATUS_PENDING = "pending"
    TODO_STATUS_DONE = "done"
    TODO_STATUS_CANCELED = "canceled"
    TODO_STATUS_CHOICES = [
        (TODO_STATUS_PENDING, "Pending"),
        (TODO_STATUS_DONE, "Done"),
        (TODO_STATUS_CANCELED, "Canceled"),
    ]

    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="schedules")
    title = models.CharField(max_length=160)
    memo = models.TextField(blank=True)
    start_date = models.DateField()
    end_date = models.DateField()
    start_time = models.TimeField(null=True, blank=True)
    end_time = models.TimeField(null=True, blank=True)
    is_all_day = models.BooleanField(default=False)
    is_todo = models.BooleanField(default=False)
    todo_status = models.CharField(max_length=16, choices=TODO_STATUS_CHOICES, default=TODO_STATUS_PENDING)
    source = models.CharField(max_length=32, default="manual")
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        ordering = ("start_date", "start_time", "created_at")
        indexes = [
            models.Index(fields=["user", "start_date", "end_date"]),
            models.Index(fields=["user", "is_todo", "todo_status"]),
        ]

    def __str__(self):
        return self.title
