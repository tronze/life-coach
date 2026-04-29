from django.conf import settings
from django.db import models


class HealthMetric(models.Model):
    MOOD_CHOICES = [
        ("low", "Low"),
        ("steady", "Steady"),
        ("good", "Good"),
        ("energized", "Energized"),
    ]

    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="health_metrics")
    measured_date = models.DateField()
    stress_score = models.PositiveSmallIntegerField(default=50)
    stress_peak_window = models.CharField(max_length=80, blank=True)
    sleep_start = models.TimeField(null=True, blank=True)
    wake_time = models.TimeField(null=True, blank=True)
    resting_heart_rate = models.PositiveSmallIntegerField(null=True, blank=True)
    mood_state = models.CharField(max_length=16, choices=MOOD_CHOICES, default="steady")
    notes = models.TextField(blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta:
        unique_together = ("user", "measured_date")
        ordering = ("-measured_date",)

    def __str__(self):
        return f"{self.user.email} {self.measured_date}"
