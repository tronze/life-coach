from django.urls import reverse
from rest_framework import status
from rest_framework.test import APITestCase


class AuthTests(APITestCase):
    def test_register_uses_email_and_name(self):
        response = self.client.post(
            reverse("auth-register"),
            {"email": "jane@example.com", "password": "StrongPass123!", "name": "Jane"},
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_201_CREATED)
        self.assertEqual(response.data["email"], "jane@example.com")
        self.assertEqual(response.data["name"], "Jane")
        self.assertNotIn("password", response.data)

    def test_token_login_with_email(self):
        self.client.post(
            reverse("auth-register"),
            {"email": "jane@example.com", "password": "StrongPass123!", "name": "Jane"},
            format="json",
        )

        response = self.client.post(
            reverse("token_obtain_pair"),
            {"email": "jane@example.com", "password": "StrongPass123!"},
            format="json",
        )

        self.assertEqual(response.status_code, status.HTTP_200_OK)
        self.assertIn("access", response.data)
        self.assertIn("refresh", response.data)
