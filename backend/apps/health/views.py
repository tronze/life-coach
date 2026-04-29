from drf_spectacular.utils import OpenApiResponse, extend_schema
from rest_framework import mixins, viewsets
from rest_framework.response import Response
from rest_framework.views import APIView

from .models import HealthMetric
from .serializers import HealthInsightSerializer, HealthMetricSerializer
from .services import build_health_insight


class HealthMetricViewSet(mixins.CreateModelMixin, mixins.ListModelMixin, viewsets.GenericViewSet):
    serializer_class = HealthMetricSerializer
    queryset = HealthMetric.objects.none()

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return HealthMetric.objects.none()
        return HealthMetric.objects.filter(user=self.request.user)

    @extend_schema(
        tags=["Health"],
        summary="List health metrics",
        description="Lists daily health metrics used to build stress, sleep, mood, and exercise insights.",
        responses={200: OpenApiResponse(HealthMetricSerializer(many=True), description="Daily metric records ordered by newest first.")},
    )
    def list(self, request, *args, **kwargs):
        return super().list(request, *args, **kwargs)

    @extend_schema(
        tags=["Health"],
        summary="Create or replace a daily health metric",
        description="Stores one metric record per user and measured_date. Posting the same measured_date replaces that day's metric.",
        request=HealthMetricSerializer,
        responses={201: OpenApiResponse(HealthMetricSerializer, description="Stored daily metric record.")},
    )
    def create(self, request, *args, **kwargs):
        return super().create(request, *args, **kwargs)


class HealthInsightView(APIView):
    @extend_schema(
        tags=["Health"],
        summary="Get health insights",
        description="Returns system-generated insights for stress score and peak time, sleep rhythm suggestions, mood stability from heart-rate signals, and exercise recommendations.",
        responses={200: OpenApiResponse(HealthInsightSerializer, description="Aggregated health insights for the last 7 days.")},
    )
    def get(self, request):
        return Response(build_health_insight(request.user))
