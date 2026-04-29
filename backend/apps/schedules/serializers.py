from rest_framework import serializers

from .models import Schedule


class ScheduleSerializer(serializers.ModelSerializer):
    class Meta:
        model = Schedule
        fields = (
            "id",
            "title",
            "memo",
            "start_date",
            "end_date",
            "start_time",
            "end_time",
            "is_all_day",
            "is_todo",
            "todo_status",
            "source",
            "created_at",
            "updated_at",
        )
        read_only_fields = ("id", "source", "created_at", "updated_at")

    def validate(self, attrs):
        start_date = attrs.get("start_date", getattr(self.instance, "start_date", None))
        end_date = attrs.get("end_date", getattr(self.instance, "end_date", None))
        start_time = attrs.get("start_time", getattr(self.instance, "start_time", None))
        end_time = attrs.get("end_time", getattr(self.instance, "end_time", None))
        is_all_day = attrs.get("is_all_day", getattr(self.instance, "is_all_day", False))
        is_todo = attrs.get("is_todo", getattr(self.instance, "is_todo", False))
        todo_status = attrs.get("todo_status", getattr(self.instance, "todo_status", Schedule.TODO_STATUS_PENDING))

        if start_date and end_date and end_date < start_date:
            raise serializers.ValidationError({"end_date": "end_date must be on or after start_date."})
        if not is_all_day and start_date == end_date and start_time and end_time and end_time <= start_time:
            raise serializers.ValidationError({"end_time": "end_time must be after start_time on a single-day schedule."})
        if not is_todo and todo_status != Schedule.TODO_STATUS_PENDING:
            raise serializers.ValidationError({"todo_status": "Only TODO schedules can be done or canceled."})
        if is_all_day:
            attrs["start_time"] = None
            attrs["end_time"] = None
        return attrs

    def create(self, validated_data):
        return Schedule.objects.create(user=self.context["request"].user, **validated_data)


class TodayScheduleSerializer(serializers.Serializer):
    date = serializers.DateField()
    todos = ScheduleSerializer(many=True)
    events = ScheduleSerializer(many=True)


class MonthScheduleSerializer(serializers.Serializer):
    year = serializers.IntegerField()
    month = serializers.IntegerField()
    schedules = ScheduleSerializer(many=True)


class TodoStatusSerializer(serializers.Serializer):
    todo_status = serializers.ChoiceField(choices=[Schedule.TODO_STATUS_PENDING, Schedule.TODO_STATUS_DONE, Schedule.TODO_STATUS_CANCELED])
