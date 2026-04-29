from datetime import timedelta

from django.utils import timezone

from .models import HealthMetric


def build_health_insight(user):
    today = timezone.localdate()
    start = today - timedelta(days=6)
    metrics = list(HealthMetric.objects.filter(user=user, measured_date__gte=start, measured_date__lte=today))

    if not metrics:
        return {
            "period_start": start,
            "period_end": today,
            "stress": {"average_score": 0, "peak_window": "", "message": "No health data has been recorded yet."},
            "sleep": {"suggested_bedtime": None, "suggested_wake_time": None, "message": "Add sleep data to receive sleep rhythm suggestions."},
            "mood": {"state": "steady", "message": "Mood stability will appear after heart-rate and mood data are added."},
            "exercise": {"recommendations": ["20-minute light walk", "5-minute breathing break"], "message": "Start with low-friction movement."},
            "weekly_exercise_tracking": [],
        }

    average_stress = round(sum(metric.stress_score for metric in metrics) / len(metrics), 1)
    peak_windows = [metric.stress_peak_window for metric in metrics if metric.stress_peak_window]
    peak_window = max(set(peak_windows), key=peak_windows.count) if peak_windows else ""
    latest = metrics[0]
    high_stress = average_stress >= 70

    exercise = ["30-minute zone 2 walk", "10-minute mobility routine"]
    if high_stress:
        exercise = ["15-minute recovery walk", "guided breathing", "gentle stretching"]
    elif latest.mood_state in ("good", "energized"):
        exercise = ["interval walk", "bodyweight circuit", "light jog"]

    return {
        "period_start": start,
        "period_end": today,
        "stress": {
            "average_score": average_stress,
            "peak_window": peak_window,
            "message": "Stress is elevated; protect recovery windows." if high_stress else "Stress looks manageable this week.",
        },
        "sleep": {
            "suggested_bedtime": latest.sleep_start,
            "suggested_wake_time": latest.wake_time,
            "message": "Keep sleep and wake time within a 30-minute range for rhythm stability.",
        },
        "mood": {
            "state": latest.mood_state,
            "message": "Heart-rate mood signal is stable." if latest.mood_state == "steady" else f"Recent mood signal is {latest.mood_state}.",
        },
        "exercise": {
            "recommendations": exercise,
            "message": "Choose exercise intensity based on stress and mood state.",
        },
        "weekly_exercise_tracking": [],
    }
