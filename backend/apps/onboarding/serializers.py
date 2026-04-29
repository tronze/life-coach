from django.utils import timezone
from rest_framework import serializers

from .models import UserProfileInsight


class OnboardingQuestionSerializer(serializers.Serializer):
    id = serializers.IntegerField()
    field = serializers.CharField()
    question = serializers.CharField()
    answer_type = serializers.ChoiceField(choices=["number", "single_choice", "time", "multi_text", "scale", "text"])
    choices = serializers.ListField(child=serializers.CharField(), required=False)


class OnboardingQuestionListSerializer(serializers.Serializer):
    max_questions = serializers.IntegerField()
    questions = OnboardingQuestionSerializer(many=True)


class UserProfileInsightSerializer(serializers.ModelSerializer):
    class Meta:
        model = UserProfileInsight
        fields = (
            "id",
            "age",
            "gender",
            "occupation_type",
            "bedtime",
            "wake_time",
            "free_time_windows",
            "fatigue_level",
            "stress_sources",
            "improvement_goals",
            "interests",
            "user_type",
            "summary",
            "completed_at",
        )
        read_only_fields = ("id", "user_type", "summary", "completed_at")

    def validate_fatigue_level(self, value):
        if value < 1 or value > 10:
            raise serializers.ValidationError("fatigue_level must be between 1 and 10.")
        return value

    def create(self, validated_data):
        validated_data["completed_at"] = timezone.now()
        validated_data["user_type"] = self._classify_user(validated_data)
        validated_data["summary"] = self._summarize(validated_data)
        return UserProfileInsight.objects.update_or_create(
            user=self.context["request"].user,
            defaults=validated_data,
        )[0]

    def update(self, instance, validated_data):
        for key, value in validated_data.items():
            setattr(instance, key, value)
        instance.completed_at = timezone.now()
        instance.user_type = self._classify_user(validated_data)
        instance.summary = self._summarize(validated_data)
        instance.save()
        return instance

    def _classify_user(self, data):
        fatigue = data.get("fatigue_level", 5)
        goals = " ".join(data.get("improvement_goals", [])).lower()
        stress_sources = data.get("stress_sources", [])
        if fatigue >= 8 or len(stress_sources) >= 3:
            return "recovery_first"
        if "exercise" in goals or "workout" in goals or "운동" in goals:
            return "fitness_builder"
        if "sleep" in goals or "수면" in goals:
            return "sleep_optimizer"
        return "balanced_builder"

    def _summarize(self, data):
        goals = ", ".join(data.get("improvement_goals", [])) or "balanced lifestyle"
        interests = ", ".join(data.get("interests", [])) or "general wellness"
        return f"Focus on {goals}. Preferred coaching themes: {interests}."
