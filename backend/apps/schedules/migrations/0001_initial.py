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
            name="Schedule",
            fields=[
                ("id", models.BigAutoField(auto_created=True, primary_key=True, serialize=False, verbose_name="ID")),
                ("title", models.CharField(max_length=160)),
                ("memo", models.TextField(blank=True)),
                ("start_date", models.DateField()),
                ("end_date", models.DateField()),
                ("start_time", models.TimeField(blank=True, null=True)),
                ("end_time", models.TimeField(blank=True, null=True)),
                ("is_all_day", models.BooleanField(default=False)),
                ("is_todo", models.BooleanField(default=False)),
                ("todo_status", models.CharField(choices=[("pending", "Pending"), ("done", "Done"), ("canceled", "Canceled")], default="pending", max_length=16)),
                ("source", models.CharField(default="manual", max_length=32)),
                ("created_at", models.DateTimeField(auto_now_add=True)),
                ("updated_at", models.DateTimeField(auto_now=True)),
                ("user", models.ForeignKey(on_delete=django.db.models.deletion.CASCADE, related_name="schedules", to=settings.AUTH_USER_MODEL)),
            ],
            options={
                "ordering": ("start_date", "start_time", "created_at"),
            },
        ),
        migrations.AddIndex(
            model_name="schedule",
            index=models.Index(fields=["user", "start_date", "end_date"], name="schedules_s_user_id_d6ea0f_idx"),
        ),
        migrations.AddIndex(
            model_name="schedule",
            index=models.Index(fields=["user", "is_todo", "todo_status"], name="schedules_s_user_id_78964d_idx"),
        ),
    ]
