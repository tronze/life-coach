from django.urls import path

from .views import ChatSessionDetailView, ChatSessionListView, ConfirmActionView, SendMessageView

urlpatterns = [
    path("sessions/", ChatSessionListView.as_view(), name="chat-session-list"),
    path("sessions/<int:pk>/", ChatSessionDetailView.as_view(), name="chat-session-detail"),
    path("messages/", SendMessageView.as_view(), name="chat-send-message"),
    path("actions/<int:pk>/confirm/", ConfirmActionView.as_view(), name="chat-confirm-action"),
]
