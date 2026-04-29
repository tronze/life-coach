from django.contrib import admin

from .models import HealthMetric


@admin.register(HealthMetric)
class HealthMetricAdmin(admin.ModelAdmin):
    list_display = ("user", "measured_date", "stress_score", "stress_peak_window", "mood_state")
    list_filter = ("mood_state",)
    search_fields = ("user__email", "notes")
