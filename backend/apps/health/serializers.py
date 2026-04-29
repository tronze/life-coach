from rest_framework import serializers

from .models import HealthMetric


class HealthMetricSerializer(serializers.ModelSerializer):
    class Meta:
        model = HealthMetric
        fields = (
            "id",
            "measured_date",
            "stress_score",
            "stress_peak_window",
            "sleep_start",
            "wake_time",
            "resting_heart_rate",
            "mood_state",
            "notes",
            "created_at",
            "updated_at",
        )
        read_only_fields = ("id", "created_at", "updated_at")

    def validate_stress_score(self, value):
        if value > 100:
            raise serializers.ValidationError("stress_score must be between 0 and 100.")
        return value

    def create(self, validated_data):
        return HealthMetric.objects.update_or_create(
            user=self.context["request"].user,
            measured_date=validated_data["measured_date"],
            defaults=validated_data,
        )[0]


class StressInsightSerializer(serializers.Serializer):
    average_score = serializers.FloatField()
    peak_window = serializers.CharField(allow_blank=True)
    message = serializers.CharField()


class SleepInsightSerializer(serializers.Serializer):
    suggested_bedtime = serializers.TimeField(allow_null=True)
    suggested_wake_time = serializers.TimeField(allow_null=True)
    message = serializers.CharField()


class MoodInsightSerializer(serializers.Serializer):
    state = serializers.CharField()
    message = serializers.CharField()


class ExerciseInsightSerializer(serializers.Serializer):
    recommendations = serializers.ListField(child=serializers.CharField())
    message = serializers.CharField()


class HealthInsightSerializer(serializers.Serializer):
    period_start = serializers.DateField()
    period_end = serializers.DateField()
    stress = StressInsightSerializer()
    sleep = SleepInsightSerializer()
    mood = MoodInsightSerializer()
    exercise = ExerciseInsightSerializer()
    weekly_exercise_tracking = serializers.ListField(child=serializers.DictField())
