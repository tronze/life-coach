from drf_spectacular.utils import OpenApiResponse, extend_schema
from rest_framework import generics, permissions
from rest_framework.response import Response
from rest_framework.views import APIView

from apps.core.swagger import UNAUTHORIZED_EXAMPLE

from .serializers import RegisterSerializer, UserSerializer


class RegisterView(generics.CreateAPIView):
    permission_classes = (permissions.AllowAny,)
    serializer_class = RegisterSerializer

    @extend_schema(
        tags=["Auth"],
        summary="Create a LifeCoach account",
        description="Registers a user using email as the login identifier. The `name` field is the unified display name used instead of Django's first_name and last_name.",
        responses={
            201: OpenApiResponse(UserSerializer, description="The newly created user without password fields."),
            400: OpenApiResponse(description="Validation errors such as duplicate email or weak password."),
        },
    )
    def post(self, request, *args, **kwargs):
        return super().post(request, *args, **kwargs)

    def get_serializer_class(self):
        if self.request.method == "POST":
            return RegisterSerializer
        return UserSerializer

    def create(self, request, *args, **kwargs):
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        user = serializer.save()
        return Response(UserSerializer(user).data, status=201)


class MeView(APIView):
    @extend_schema(
        tags=["Auth"],
        summary="Get current authenticated user",
        description="Returns profile fields for the user represented by the bearer JWT access token.",
        responses={
            200: OpenApiResponse(UserSerializer, description="Authenticated user profile."),
            401: OpenApiResponse(description="Missing or invalid JWT token.", examples=[UNAUTHORIZED_EXAMPLE]),
        },
    )
    def get(self, request):
        return Response(UserSerializer(request.user).data)
