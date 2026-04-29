from django.urls import path

from .views import OnboardingQuestionView, UserProfileInsightView

urlpatterns = [
    path("questions/", OnboardingQuestionView.as_view(), name="onboarding-questions"),
    path("profile/", UserProfileInsightView.as_view(), name="onboarding-profile"),
]
