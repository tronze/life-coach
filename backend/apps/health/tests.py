from django.contrib.auth import get_user_model
from django.urls import reverse
from rest_framework import status
from rest_framework.test import APITestCase

from .models import HealthMetric
from .services import build_health_insight


class HealthTests(APITestCase):
    def setUp(self):
        self.user = get_user_model().objects.create_user(
            email="health@example.com",
            password="StrongPass123!",
            name="Health",
        )
        self.client.force_authenticate(self.user)

    def test_metric_create_and_insight(self):
        response = self.client.post(
            reverse("health-metric-list"),
            {
                "measured_date": "2026-04-29",
                "stress_score": 82,
                "stress_peak_window": "14:00-17:00",
                "sleep_start": "23:20:00",
                "wake_time": "07:10:00",
                "resting_heart_rate": 62,
                "mood_state": "steady",
            },
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_201_CREATED)

    def test_build_insight_handles_no_data(self):
        insight = build_health_insight(self.user)

        self.assertIn("stress", insight)
        self.assertEqual(insight["stress"]["average_score"], 0)
