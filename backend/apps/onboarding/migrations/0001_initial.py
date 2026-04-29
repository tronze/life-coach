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
            name="UserProfileInsight",
            fields=[
                ("id", models.BigAutoField(auto_created=True, primary_key=True, serialize=False, verbose_name="ID")),
                ("age", models.PositiveSmallIntegerField(blank=True, null=True)),
                ("gender", models.CharField(blank=True, choices=[("female", "Female"), ("male", "Male"), ("non_binary", "Non-binary"), ("prefer_not_to_say", "Prefer not to say")], max_length=32)),
                ("occupation_type", models.CharField(blank=True, max_length=120)),
                ("bedtime", models.TimeField(blank=True, null=True)),
                ("wake_time", models.TimeField(blank=True, null=True)),
                ("free_time_windows", models.JSONField(blank=True, default=list)),
                ("fatigue_level", models.PositiveSmallIntegerField(default=5)),
                ("stress_sources", models.JSONField(blank=True, default=list)),
                ("improvement_goals", models.JSONField(blank=True, default=list)),
                ("interests", models.JSONField(blank=True, default=list)),
                ("user_type", models.CharField(blank=True, max_length=120)),
                ("summary", models.TextField(blank=True)),
                ("completed_at", models.DateTimeField(blank=True, null=True)),
                ("created_at", models.DateTimeField(auto_now_add=True)),
                ("updated_at", models.DateTimeField(auto_now=True)),
                ("user", models.OneToOneField(on_delete=django.db.models.deletion.CASCADE, related_name="profile_insight", to=settings.AUTH_USER_MODEL)),
            ],
        ),
    ]
