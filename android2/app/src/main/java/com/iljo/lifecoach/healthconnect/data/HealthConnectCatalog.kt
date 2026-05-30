package com.iljo.lifecoach.healthconnect.data

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CervicalMucusRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.IntermenstrualBleedingRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OvulationTestRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PlannedExerciseSessionRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SexualActivityRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import kotlin.reflect.KClass

data class HealthRecordReader(
    val descriptor: HealthDataDescriptor,
    val recordClass: KClass<out androidx.health.connect.client.records.Record>
)

@OptIn(ExperimentalMindfulnessSessionApi::class)
object HealthConnectCatalog {
    val readers: List<HealthRecordReader> = listOf(
        reader("steps", "걸음 수", HealthCategory.Activity, StepsRecord::class, "count", "기기 또는 앱이 기록한 걸음 수", WearableDependency.Helpful),
        reader("distance", "이동 거리", HealthCategory.Activity, DistanceRecord::class, "m", "걷기, 달리기, 자전거 등에서 기록된 거리", WearableDependency.Helpful),
        reader("active_calories", "활동 칼로리", HealthCategory.Activity, ActiveCaloriesBurnedRecord::class, "kcal", "활동으로 소모한 추정 칼로리", WearableDependency.Helpful),
        reader("total_calories", "총 칼로리 소모", HealthCategory.Activity, TotalCaloriesBurnedRecord::class, "kcal", "휴식 대사와 활동을 포함한 총 소모 칼로리", WearableDependency.Helpful),
        reader("exercise", "운동 세션", HealthCategory.Activity, ExerciseSessionRecord::class, "session", "달리기, 걷기, 근력 운동 등 운동 기록", WearableDependency.Helpful),
        reader("planned_exercise", "계획된 운동", HealthCategory.Activity, PlannedExerciseSessionRecord::class, "plan", "운동 계획과 완료된 운동 연결 정보", WearableDependency.None),
        reader("floors", "오른 층 수", HealthCategory.Activity, FloorsClimbedRecord::class, "floors", "계단 또는 고도 변화 기반의 오른 층 수", WearableDependency.Helpful),
        reader("elevation", "고도 상승", HealthCategory.Activity, ElevationGainedRecord::class, "m", "활동 중 누적 고도 상승", WearableDependency.Helpful),
        reader("speed", "속도", HealthCategory.Activity, SpeedRecord::class, "m/s", "운동 중 시계열 속도", WearableDependency.Helpful),
        reader("power", "파워", HealthCategory.Activity, PowerRecord::class, "W", "운동 중 시계열 파워", WearableDependency.UsuallyRequired),
        reader("steps_cadence", "걸음 케이던스", HealthCategory.Activity, StepsCadenceRecord::class, "steps/min", "분당 걸음 수 시계열", WearableDependency.Helpful),
        reader("cycling_cadence", "자전거 페달링 케이던스", HealthCategory.Activity, CyclingPedalingCadenceRecord::class, "rpm", "자전거 운동 중 분당 페달 회전 수", WearableDependency.UsuallyRequired),
        reader("wheelchair_pushes", "휠체어 푸시", HealthCategory.Activity, WheelchairPushesRecord::class, "count", "휠체어 이동 푸시 수", WearableDependency.Helpful),
        reader("weight", "체중", HealthCategory.Body, WeightRecord::class, "kg", "체중 측정값", WearableDependency.None),
        reader("height", "키", HealthCategory.Body, HeightRecord::class, "m", "키 측정값", WearableDependency.None),
        reader("body_fat", "체지방률", HealthCategory.Body, BodyFatRecord::class, "%", "체지방률 측정값", WearableDependency.UsuallyRequired),
        reader("body_water_mass", "체수분량", HealthCategory.Body, BodyWaterMassRecord::class, "kg", "체내 수분량 측정값", WearableDependency.UsuallyRequired),
        reader("lean_body_mass", "제지방량", HealthCategory.Body, LeanBodyMassRecord::class, "kg", "지방을 제외한 체중 구성", WearableDependency.UsuallyRequired),
        reader("bone_mass", "골량", HealthCategory.Body, BoneMassRecord::class, "kg", "스마트 체중계 등에서 기록한 골량", WearableDependency.UsuallyRequired),
        reader("basal_metabolic_rate", "기초대사량", HealthCategory.Body, BasalMetabolicRateRecord::class, "kcal/day", "기초대사량 추정치", WearableDependency.None),
        reader("sleep", "수면", HealthCategory.Sleep, SleepSessionRecord::class, "session", "수면 세션 및 단계 기록", WearableDependency.UsuallyRequired),
        reader("heart_rate", "심박수", HealthCategory.Vitals, HeartRateRecord::class, "bpm", "시계열 심박수", WearableDependency.UsuallyRequired),
        reader("resting_heart_rate", "안정시 심박수", HealthCategory.Vitals, RestingHeartRateRecord::class, "bpm", "안정 상태의 심박수", WearableDependency.UsuallyRequired),
        reader("hrv", "심박 변이도", HealthCategory.Vitals, HeartRateVariabilityRmssdRecord::class, "ms", "RMSSD 기반 심박 변이도", WearableDependency.UsuallyRequired),
        reader("oxygen_saturation", "혈중 산소포화도", HealthCategory.Vitals, OxygenSaturationRecord::class, "%", "SpO2 측정값", WearableDependency.UsuallyRequired),
        reader("respiratory_rate", "호흡수", HealthCategory.Vitals, RespiratoryRateRecord::class, "breaths/min", "분당 호흡수", WearableDependency.UsuallyRequired),
        reader("vo2_max", "최대 산소 섭취량", HealthCategory.Vitals, Vo2MaxRecord::class, "mL/kg/min", "심폐 체력 지표인 VO2 max", WearableDependency.UsuallyRequired),
        reader("blood_pressure", "혈압", HealthCategory.Vitals, BloodPressureRecord::class, "mmHg", "수축기/이완기 혈압", WearableDependency.UsuallyRequired),
        reader("blood_glucose", "혈당", HealthCategory.Vitals, BloodGlucoseRecord::class, "mg/dL", "혈당 측정값", WearableDependency.UsuallyRequired),
        reader("body_temperature", "체온", HealthCategory.Vitals, BodyTemperatureRecord::class, "°C", "체온 측정값", WearableDependency.UsuallyRequired),
        reader("basal_body_temperature", "기초 체온", HealthCategory.Vitals, BasalBodyTemperatureRecord::class, "°C", "기초 체온 측정값", WearableDependency.UsuallyRequired),
        reader("skin_temperature", "피부 온도", HealthCategory.Vitals, SkinTemperatureRecord::class, "°C delta", "피부 온도 변화와 기준 온도", WearableDependency.UsuallyRequired),
        reader("hydration", "수분 섭취", HealthCategory.Nutrition, HydrationRecord::class, "L", "물 또는 음료 섭취량", WearableDependency.None),
        reader("nutrition", "영양", HealthCategory.Nutrition, NutritionRecord::class, "nutrition", "음식, 칼로리, 영양소 기록", WearableDependency.None),
        reader("menstruation_period", "생리 기간", HealthCategory.Cycle, MenstruationPeriodRecord::class, "period", "생리 시작과 종료 기간", WearableDependency.None),
        reader("menstruation_flow", "생리량", HealthCategory.Cycle, MenstruationFlowRecord::class, "flow", "생리량 기록", WearableDependency.None),
        reader("intermenstrual_bleeding", "부정출혈", HealthCategory.Cycle, IntermenstrualBleedingRecord::class, "event", "부정출혈 이벤트", WearableDependency.None),
        reader("cervical_mucus", "자궁경부 점액", HealthCategory.Cycle, CervicalMucusRecord::class, "event", "자궁경부 점액 상태", WearableDependency.None),
        reader("ovulation_test", "배란 테스트", HealthCategory.Cycle, OvulationTestRecord::class, "result", "배란 테스트 결과", WearableDependency.None),
        reader("sexual_activity", "성 활동", HealthCategory.Wellness, SexualActivityRecord::class, "event", "성 활동 기록", WearableDependency.None),
        reader("mindfulness", "마음챙김 세션", HealthCategory.Wellness, MindfulnessSessionRecord::class, "session", "명상, 호흡, 마음챙김 활동 세션", WearableDependency.None)
    )

    val dataPermissions: Set<String> = readers.map { it.descriptor.permission }.toSet()
    val historyPermission: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
    val permissions: Set<String> = dataPermissions + historyPermission

    fun permissionsFor(category: HealthCategory): Set<String> {
        return readers
            .filter { reader -> reader.descriptor.category == category }
            .map { reader -> reader.descriptor.permission }
            .toSet()
    }

    private fun reader(
        id: String,
        label: String,
        category: HealthCategory,
        recordClass: KClass<out androidx.health.connect.client.records.Record>,
        unit: String,
        description: String,
        wearableDependency: WearableDependency
    ): HealthRecordReader = HealthRecordReader(
        descriptor = HealthDataDescriptor(
            id = id,
            label = label,
            category = category,
            permission = HealthPermission.getReadPermission(recordClass),
            unit = unit,
            description = description,
            wearableDependency = wearableDependency
        ),
        recordClass = recordClass
    )
}
