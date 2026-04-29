from django.contrib.auth import get_user_model
from django.urls import reverse
from rest_framework import status
from rest_framework.test import APITestCase

from apps.schedules.models import Schedule

from .models import PendingAction


class ChatTests(APITestCase):
    def setUp(self):
        self.user = get_user_model().objects.create_user(
            email="chat@example.com",
            password="StrongPass123!",
            name="Chat",
        )
        self.client.force_authenticate(self.user)

    def test_schedule_request_creates_pending_action_then_confirms(self):
        response = self.client.post(
            reverse("chat-send-message"),
            {"message": "Add a walk todo tomorrow at 19:00"},
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_200_OK)
        self.assertIsNotNone(response.data["pending_action"])
        action_id = response.data["pending_action"]["id"]
        self.assertEqual(PendingAction.objects.get(id=action_id).status, PendingAction.STATUS_PENDING)

        confirm_response = self.client.post(
            reverse("chat-confirm-action", args=[action_id]),
            {"confirmed": True},
            format="json",
        )

        self.assertEqual(confirm_response.status_code, status.HTTP_200_OK)
        self.assertEqual(confirm_response.data["status"], PendingAction.STATUS_CONFIRMED)
        self.assertEqual(Schedule.objects.filter(user=self.user, source="ai_chat").count(), 1)

    def test_reject_pending_action_does_not_create_schedule(self):
        response = self.client.post(
            reverse("chat-send-message"),
            {"message": "Add a stretch todo tomorrow at 08:00"},
            format="json",
        )
        action_id = response.data["pending_action"]["id"]

        confirm_response = self.client.post(
            reverse("chat-confirm-action", args=[action_id]),
            {"confirmed": False},
            format="json",
        )

        self.assertEqual(confirm_response.data["status"], PendingAction.STATUS_REJECTED)
        self.assertEqual(Schedule.objects.filter(user=self.user).count(), 0)

    def test_null_session_id_starts_new_session(self):
        response = self.client.post(
            reverse("chat-send-message"),
            {"session_id": None, "message": "Test"},
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_200_OK)
        self.assertIsNotNone(response.data["session"]["id"])
