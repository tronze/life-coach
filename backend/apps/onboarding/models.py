from django.conf import settings
from django.db import models


class UserProfileInsight(models.Model):
    GENDER_CHOICES = [
        ("female", "Female"),
        ("male", "Male"),
        ("non_binary", "Non-binary"),
        ("prefer_not_to_say", "Prefer not to say"),
    ]

    user = models.OneToOneField(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="profile_insight")
    age = models.PositiveSmallIntegerField(null=True, blank=True)
    gender = models.CharField(max_length=32, choices=GENDER_CHOICES, blank=True)
    occupation_type = models.CharField(max_length=120, blank=True)
    bedtime = models.TimeField(null=True, blank=True)
    wake_time = models.TimeField(null=True, blank=True)
    free_time_windows = models.JSONField(default=list, blank=True)
    fatigue_level = models.PositiveSmallIntegerField(default=5)
    stress_sources = models.JSONField(default=list, blank=True)
    improvement_goals = models.JSONField(default=list, blank=True)
    interests = models.JSONField(default=list, blank=True)
    user_type = models.CharField(max_length=120, blank=True)
    summary = models.TextField(blank=True)
    completed_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    def __str__(self):
        return f"{self.user.email} profile insight"
