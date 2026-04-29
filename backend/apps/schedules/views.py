import calendar
from datetime import date

from django.db.models import Q
from drf_spectacular.utils import OpenApiParameter, OpenApiResponse, extend_schema
from rest_framework import decorators, status, viewsets
from rest_framework.response import Response

from .models import Schedule
from .serializers import MonthScheduleSerializer, ScheduleSerializer, TodayScheduleSerializer, TodoStatusSerializer


class ScheduleViewSet(viewsets.ModelViewSet):
    serializer_class = ScheduleSerializer
    queryset = Schedule.objects.none()

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):
            return Schedule.objects.none()
        return Schedule.objects.filter(user=self.request.user)

    @extend_schema(
        tags=["Schedules"],
        summary="List schedules",
        description="Lists schedules for the authenticated user. Optional `start` and `end` query parameters filter schedules overlapping the requested date range.",
        parameters=[
            OpenApiParameter("start", str, description="Inclusive start date in YYYY-MM-DD format."),
            OpenApiParameter("end", str, description="Inclusive end date in YYYY-MM-DD format."),
        ],
        responses={200: OpenApiResponse(ScheduleSerializer(many=True), description="Schedules ordered by date and time.")},
    )
    def list(self, request, *args, **kwargs):
        return super().list(request, *args, **kwargs)

    def filter_queryset(self, queryset):
        queryset = super().filter_queryset(queryset)
        start = self.request.query_params.get("start")
        end = self.request.query_params.get("end")
        if start and end:
            queryset = queryset.filter(start_date__lte=end, end_date__gte=start)
        return queryset

    @extend_schema(
        tags=["Schedules"],
        summary="Create a schedule or TODO",
        description="Creates either a normal schedule or a TODO. TODOs are schedules with `is_todo=true` and a `todo_status` lifecycle of pending, done, or canceled.",
        request=ScheduleSerializer,
        responses={201: OpenApiResponse(ScheduleSerializer, description="Created schedule including server-assigned id and timestamps.")},
    )
    def create(self, request, *args, **kwargs):
        return super().create(request, *args, **kwargs)

    @extend_schema(
        tags=["Schedules"],
        summary="Get today's schedules split into TODOs and events",
        description="Returns schedules overlapping the requested date. If `date` is omitted, the server's local current date is used.",
        parameters=[OpenApiParameter("date", str, description="Optional date in YYYY-MM-DD format.")],
        responses={200: OpenApiResponse(TodayScheduleSerializer, description="A date plus separate TODO and normal event arrays.")},
    )
    @decorators.action(detail=False, methods=["get"], url_path="today")
    def today(self, request):
        target = request.query_params.get("date") or date.today().isoformat()
        schedules = self.get_queryset().filter(start_date__lte=target, end_date__gte=target)
        return Response(
            {
                "date": target,
                "todos": ScheduleSerializer(schedules.filter(is_todo=True), many=True).data,
                "events": ScheduleSerializer(schedules.filter(is_todo=False), many=True).data,
            }
        )

    @extend_schema(
        tags=["Schedules"],
        summary="Get schedules for a calendar month",
        description="Returns schedules that overlap the requested calendar month for month-view rendering.",
        parameters=[
            OpenApiParameter("year", int, required=True, description="Four digit year such as 2026."),
            OpenApiParameter("month", int, required=True, description="Month number from 1 to 12."),
        ],
        responses={200: OpenApiResponse(MonthScheduleSerializer, description="The requested year/month and overlapping schedules.")},
    )
    @decorators.action(detail=False, methods=["get"], url_path="month")
    def month(self, request):
        year = int(request.query_params["year"])
        month = int(request.query_params["month"])
        last_day = calendar.monthrange(year, month)[1]
        start = date(year, month, 1)
        end = date(year, month, last_day)
        schedules = self.get_queryset().filter(Q(start_date__lte=end) & Q(end_date__gte=start))
        return Response({"year": year, "month": month, "schedules": ScheduleSerializer(schedules, many=True).data})

    @extend_schema(
        tags=["Schedules"],
        summary="Update TODO status",
        description="Changes a TODO schedule to pending, done, or canceled. Used by swipe gestures in the mobile schedule page.",
        request=TodoStatusSerializer,
        responses={
            200: OpenApiResponse(ScheduleSerializer, description="Updated TODO schedule."),
            400: OpenApiResponse(description="The schedule is not a TODO or the requested status is invalid."),
            404: OpenApiResponse(description="No schedule exists for this id and user."),
        },
    )
    @decorators.action(detail=True, methods=["patch"], url_path="todo-status")
    def todo_status(self, request, pk=None):
        schedule = self.get_object()
        if not schedule.is_todo:
            return Response({"detail": "Only TODO schedules can change todo_status."}, status=status.HTTP_400_BAD_REQUEST)
        serializer = TodoStatusSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        schedule.todo_status = serializer.validated_data["todo_status"]
        schedule.save(update_fields=["todo_status", "updated_at"])
        return Response(ScheduleSerializer(schedule).data)
