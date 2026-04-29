from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import HealthInsightView, HealthMetricViewSet

router = DefaultRouter()
router.register("metrics", HealthMetricViewSet, basename="health-metric")

urlpatterns = [
    path("", include(router.urls)),
    path("insights/", HealthInsightView.as_view(), name="health-insights"),
]
