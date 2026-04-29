from django.contrib.auth import get_user_model
from django.urls import reverse
from rest_framework import status
from rest_framework.test import APITestCase

from .models import Schedule


class ScheduleTests(APITestCase):
    def setUp(self):
        self.user = get_user_model().objects.create_user(
            email="user@example.com",
            password="StrongPass123!",
            name="User",
        )
        self.client.force_authenticate(self.user)

    def test_create_todo_and_change_status(self):
        response = self.client.post(
            reverse("schedule-list"),
            {
                "title": "Walk 30 minutes",
                "memo": "easy pace",
                "start_date": "2026-04-29",
                "end_date": "2026-04-29",
                "is_all_day": True,
                "is_todo": True,
                "todo_status": "pending",
            },
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_201_CREATED)
        schedule_id = response.data["id"]

        status_response = self.client.patch(
            reverse("schedule-todo-status", args=[schedule_id]),
            {"todo_status": "done"},
            format="json",
        )

        self.assertEqual(status_response.status_code, status.HTTP_200_OK)
        self.assertEqual(status_response.data["todo_status"], Schedule.TODO_STATUS_DONE)

    def test_today_splits_todos_and_events(self):
        Schedule.objects.create(
            user=self.user,
            title="Todo",
            start_date="2026-04-29",
            end_date="2026-04-29",
            is_all_day=True,
            is_todo=True,
        )
        Schedule.objects.create(
            user=self.user,
            title="Meeting",
            start_date="2026-04-29",
            end_date="2026-04-29",
            start_time="10:00",
            end_time="11:00",
        )

        response = self.client.get(reverse("schedule-today"), {"date": "2026-04-29"})

        self.assertEqual(response.status_code, status.HTTP_200_OK)
        self.assertEqual(len(response.data["todos"]), 1)
        self.assertEqual(len(response.data["events"]), 1)
