from drf_spectacular.utils import OpenApiExample, OpenApiResponse, extend_schema
from rest_framework import generics, status
from rest_framework.response import Response
from rest_framework.views import APIView

from .models import UserProfileInsight
from .serializers import OnboardingQuestionListSerializer, UserProfileInsightSerializer

ONBOARDING_QUESTIONS = [
    {"id": 1, "field": "age", "question": "How old are you?", "answer_type": "number"},
    {"id": 2, "field": "gender", "question": "Which gender option best fits you?", "answer_type": "single_choice", "choices": ["female", "male", "non_binary", "prefer_not_to_say"]},
    {"id": 3, "field": "occupation_type", "question": "What kind of work or daily role describes you?", "answer_type": "text"},
    {"id": 4, "field": "bedtime", "question": "What time do you usually go to sleep?", "answer_type": "time"},
    {"id": 5, "field": "wake_time", "question": "What time do you usually wake up?", "answer_type": "time"},
    {"id": 6, "field": "free_time_windows", "question": "When do you usually have free time?", "answer_type": "multi_text"},
    {"id": 7, "field": "fatigue_level", "question": "How tired do you feel lately from 1 to 10?", "answer_type": "scale"},
    {"id": 8, "field": "stress_sources", "question": "What are your main stress sources?", "answer_type": "multi_text"},
    {"id": 9, "field": "improvement_goals", "question": "What do you most want to improve?", "answer_type": "multi_text"},
]


class OnboardingQuestionView(APIView):
    @extend_schema(
        tags=["Onboarding"],
        summary="Get onboarding questions",
        description="Returns the fixed chat-style onboarding question set. The service keeps onboarding short by limiting the flow to at most 9 questions.",
        responses={200: OpenApiResponse(OnboardingQuestionListSerializer, description="Question list with answer type metadata for rendering chat input controls.")},
    )
    def get(self, request):
        return Response({"max_questions": 9, "questions": ONBOARDING_QUESTIONS})


class UserProfileInsightView(generics.RetrieveUpdateAPIView):
    serializer_class = UserProfileInsightSerializer

    def get_object(self):
        obj, _ = UserProfileInsight.objects.get_or_create(user=self.request.user)
        return obj

    @extend_schema(
        tags=["Onboarding"],
        summary="Get saved onboarding profile insight",
        description="Returns structured user profile data generated from onboarding. AI chat and recommendations should use this data as user context.",
        responses={200: OpenApiResponse(UserProfileInsightSerializer, description="The user's saved onboarding profile and derived coaching summary.")},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)

    @extend_schema(
        tags=["Onboarding"],
        summary="Save onboarding profile insight",
        description="Creates or replaces the authenticated user's onboarding profile. This endpoint is called after the chat-style onboarding flow completes.",
        request=UserProfileInsightSerializer,
        examples=[
            OpenApiExample(
                "Complete onboarding",
                value={
                    "age": 32,
                    "gender": "female",
                    "occupation_type": "office worker",
                    "bedtime": "23:30:00",
                    "wake_time": "07:00:00",
                    "free_time_windows": ["weekday evenings", "Sunday morning"],
                    "fatigue_level": 7,
                    "stress_sources": ["deadlines", "poor sleep"],
                    "improvement_goals": ["sleep", "regular exercise"],
                    "interests": ["walking", "meditation"],
                },
            )
        ],
        responses={
            200: OpenApiResponse(UserProfileInsightSerializer, description="Saved profile with derived user_type and summary."),
            201: OpenApiResponse(UserProfileInsightSerializer, description="Created profile with derived user_type and summary."),
            400: OpenApiResponse(description="Validation errors such as fatigue_level outside 1-10."),
        },
    )
    def put(self, request, *args, **kwargs):
        created = not UserProfileInsight.objects.filter(user=request.user).exists()
        serializer = self.get_serializer(self.get_object(), data=request.data)
        serializer.is_valid(raise_exception=True)
        self.perform_update(serializer)
        return Response(serializer.data, status=status.HTTP_201_CREATED if created else status.HTTP_200_OK)
