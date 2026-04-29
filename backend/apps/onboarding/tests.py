from django.contrib.auth import get_user_model
from django.urls import reverse
from rest_framework import status
from rest_framework.test import APITestCase


class OnboardingTests(APITestCase):
    def setUp(self):
        self.user = get_user_model().objects.create_user(
            email="coach@example.com",
            password="StrongPass123!",
            name="Coach",
        )
        self.client.force_authenticate(self.user)

    def test_questions_are_limited_to_nine(self):
        response = self.client.get(reverse("onboarding-questions"))

        self.assertEqual(response.status_code, status.HTTP_200_OK)
        self.assertEqual(response.data["max_questions"], 9)
        self.assertLessEqual(len(response.data["questions"]), 9)

    def test_save_profile_derives_user_type(self):
        response = self.client.put(
            reverse("onboarding-profile"),
            {
                "age": 30,
                "gender": "female",
                "occupation_type": "office worker",
                "bedtime": "23:30:00",
                "wake_time": "07:00:00",
                "free_time_windows": ["evening"],
                "fatigue_level": 8,
                "stress_sources": ["deadline", "sleep debt", "meetings"],
                "improvement_goals": ["sleep"],
                "interests": ["walking"],
            },
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_201_CREATED)
        self.assertEqual(response.data["user_type"], "recovery_first")
