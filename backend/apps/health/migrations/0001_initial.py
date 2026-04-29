from django.conf import settings
from django.db import migrations, models
import django.db.models.deletion


class Migration(migrations.Migration):
    initial = True

    dependencies = [
        migrations.swappable_dependency(settings.AUTH_USER_MODEL),
    ]

    operations = [
        migrations.CreateModel(
            name="HealthMetric",
            fields=[
                ("id", models.BigAutoField(auto_created=True, primary_key=True, serialize=False, verbose_name="ID")),
                ("measured_date", models.DateField()),
                ("stress_score", models.PositiveSmallIntegerField(default=50)),
                ("stress_peak_window", models.CharField(blank=True, max_length=80)),
                ("sleep_start", models.TimeField(blank=True, null=True)),
                ("wake_time", models.TimeField(blank=True, null=True)),
                ("resting_heart_rate", models.PositiveSmallIntegerField(blank=True, null=True)),
                ("mood_state", models.CharField(choices=[("low", "Low"), ("steady", "Steady"), ("good", "Good"), ("energized", "Energized")], default="steady", max_length=16)),
                ("notes", models.TextField(blank=True)),
                ("created_at", models.DateTimeField(auto_now_add=True)),
                ("updated_at", models.DateTimeField(auto_now=True)),
                ("user", models.ForeignKey(on_delete=django.db.models.deletion.CASCADE, related_name="health_metrics", to=settings.AUTH_USER_MODEL)),
            ],
            options={
                "ordering": ("-measured_date",),
                "unique_together": {("user", "measured_date")},
            },
        ),
    ]
