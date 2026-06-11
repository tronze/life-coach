package com.iljo.lifecoach.healthconnect.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object HealthDataSnapshotFactory {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm")
    private val startDate = LocalDate.of(2026, 4, 1)
    private val endDate = LocalDate.of(2026, 5, 20)

    fun statuses(): List<HealthDataStatus> {
        return HealthConnectCatalog.readers.map { reader ->
            val descriptor = reader.descriptor
            HealthDataStatus(
                descriptor = descriptor,
                permissionGranted = true,
                sampleRecords = recordsFor(descriptor)
            )
        }
    }

    private fun recordsFor(descriptor: HealthDataDescriptor): List<HealthRecordItem> {
        val days = generateSequence(endDate) { date ->
            date.minusDays(1).takeIf { !it.isBefore(startDate) }
        }.filter { date -> shouldRecord(descriptor.id, date) }.toList()

        return days.mapIndexed { index, date ->
            val sequence = days.size - index
            val startDateTime = LocalDateTime.of(date, preferredTime(descriptor.id))
            val endDateTime = startDateTime.plusMinutes(durationMinutes(descriptor.id, sequence, date))
            val value = valueFor(descriptor.id, sequence, date)
            val isInterval = intervalIds.contains(descriptor.id)
            val timeLabel = if (isInterval) {
                "${dateTimeFormatter.format(startDateTime)} - ${dateTimeFormatter.format(endDateTime)}"
            } else {
                dateTimeFormatter.format(startDateTime)
            }

            HealthRecordItem(
                id = "health-${descriptor.id}-${date}",
                title = descriptor.label,
                value = value,
                timeLabel = timeLabel,
                sourceApp = "Health Connect",
                recordingMethod = if (descriptor.wearableDependency == WearableDependency.None) "수동 입력" else "자동 기록",
                deviceLabel = if (descriptor.wearableDependency == WearableDependency.None) {
                    "LifeCoach 앱"
                } else {
                    "Galaxy Watch / Health Connect"
                },
                rawSummary = "${descriptor.label} 기록 ${dateFormatter.format(date)}: $value"
            )
        }
    }

    private fun preferredTime(id: String): LocalTime {
        return when (id) {
            "sleep" -> LocalTime.of(23, 20)
            "nutrition" -> LocalTime.of(12, 30)
            "hydration" -> LocalTime.of(10, 15)
            "exercise", "planned_exercise" -> LocalTime.of(10, 10)
            "menstruation_period", "menstruation_flow", "intermenstrual_bleeding",
            "cervical_mucus", "ovulation_test", "sexual_activity" -> LocalTime.of(21, 0)
            "weight", "height", "body_fat", "body_water_mass", "lean_body_mass", "bone_mass",
            "basal_metabolic_rate" -> LocalTime.of(7, 40)
            else -> LocalTime.of(8 + (id.length % 10), (id.length * 7) % 60)
        }
    }

    private fun durationMinutes(id: String, sequence: Int, date: LocalDate): Long {
        val weekend = isWeekend(date)
        return when (id) {
            "sleep" -> 420L + (sequence % 5) * 12L
            "exercise", "planned_exercise" -> if (weekend) 48L + (sequence % 4) * 8L else 24L
            "nutrition" -> 20L
            "hydration" -> 5L
            "mindfulness" -> if (weekend) 18L + (sequence % 3) * 4L else 10L + (sequence % 3) * 2L
            else -> 60L
        }
    }

    private fun valueFor(id: String, sequence: Int, date: LocalDate): String {
        val wave = ((sequence * 17 + date.dayOfMonth) % 9) - 4
        val weekend = isWeekend(date)
        return when (id) {
            "steps" -> "count=${if (weekend) 9800 + sequence * 61 + wave * 180 else 5200 + sequence * 24 + wave * 90}"
            "distance" -> "distance=${decimal(if (weekend) 7.8 + sequence * 0.05 + wave * 0.18 else 3.7 + sequence * 0.02 + wave * 0.08)} km"
            "active_calories" -> "energy=${if (weekend) 430 + sequence * 4 + wave * 18 else 210 + sequence * 2 + wave * 9} kcal"
            "total_calories" -> "energy=${if (weekend) 2220 + sequence * 5 + wave * 20 else 1940 + sequence * 3 + wave * 14} kcal"
            "exercise" -> if (weekend) {
                "exerciseType=walking, title=공원 걷기, duration=${durationMinutes(id, sequence, date)} min"
            } else {
                "exerciseType=walking, title=가벼운 이동, duration=${durationMinutes(id, sequence, date)} min"
            }
            "planned_exercise" -> if (weekend) {
                "exerciseType=walking, title=주말 산책, completed=true"
            } else {
                "exerciseType=walking, title=짧은 걷기, completed=true"
            }
            "floors" -> "floors=${decimal(if (weekend) 7.0 + (sequence % 5) + wave.coerceAtLeast(0) * 0.5 else 3.0 + (sequence % 3) + wave.coerceAtLeast(0) * 0.3)}"
            "elevation" -> "elevation=${decimal(if (weekend) 34.0 + sequence * 0.7 + wave * 1.4 else 12.0 + sequence * 0.2 + wave * 0.5)} m"
            "speed" -> "samples=6, avg=${decimal(if (weekend) 1.55 + wave * 0.04 else 1.12 + wave * 0.02)} m/s"
            "power" -> "samples=6, avg=${if (weekend) 145 + sequence + wave * 5 else 92 + sequence / 2 + wave * 3} W"
            "steps_cadence" -> "samples=6, avg=${if (weekend) 112 + wave * 2 else 94 + wave} steps/min"
            "cycling_cadence" -> "samples=6, avg=${if (weekend) 72 + wave else 58 + wave} rpm"
            "wheelchair_pushes" -> "count=${if (weekend) 720 + sequence * 8 + wave * 14 else 430 + sequence * 5 + wave * 9}"
            "weight" -> "weight=${decimal(68.4 - sequence * 0.015 + wave * 0.05)} kg"
            "height" -> "height=1.72 m"
            "body_fat" -> "percentage=${decimal(22.8 - sequence * 0.02 + wave * 0.08)}%"
            "body_water_mass" -> "mass=${decimal(36.2 + wave * 0.08)} kg"
            "lean_body_mass" -> "mass=${decimal(51.7 + wave * 0.06)} kg"
            "bone_mass" -> "mass=${decimal(2.8 + wave * 0.01)} kg"
            "basal_metabolic_rate" -> "basalMetabolicRate=${1450 + sequence + wave * 5} kcal/day"
            "sleep" -> "title=야간 수면, duration=${durationMinutes(id, sequence, date)} min, stages=light/deep/rem"
            "heart_rate" -> "samples=8, avg=${if (weekend) 76 + wave else 66 + wave} bpm, max=${if (weekend) 128 + wave * 2 else 98 + wave * 2} bpm"
            "resting_heart_rate" -> "beatsPerMinute=${if (weekend) 60 + (sequence % 4) + wave.coerceAtMost(2) else 58 + (sequence % 3) + wave.coerceAtMost(1)}"
            "hrv" -> "heartRateVariabilityMillis=${decimal(if (weekend) 39.0 + sequence * 0.15 + wave * 1.2 else 44.0 + sequence * 0.2 + wave * 1.1)} ms"
            "oxygen_saturation" -> "percentage=${decimal(97.2 + wave * 0.15)}%"
            "respiratory_rate" -> "rate=${decimal(15.2 + wave * 0.12)} breaths/min"
            "vo2_max" -> "vo2MillilitersPerMinuteKilogram=${decimal(42.5 + sequence * 0.04 + wave * 0.15)}"
            "blood_pressure" -> "systolic=${118 + wave * 2} mmHg, diastolic=${76 + wave} mmHg"
            "blood_glucose" -> "level=${90 + sequence % 7 + wave * 2} mg/dL, relationToMeal=fasting"
            "body_temperature" -> "temperature=${decimal(36.5 + wave * 0.03)} C"
            "basal_body_temperature" -> "temperature=${decimal(36.35 + wave * 0.02)} C"
            "skin_temperature" -> "baseline=33.2 C, delta=${decimal(wave * 0.08)} C"
            "hydration" -> "volume=${decimal(0.35 + (sequence % 3) * 0.1)} L"
            "nutrition" -> if (weekend) {
                "name=점심 식사, energy=${720 + wave * 18} kcal, protein=${34 + wave} g"
            } else {
                "name=점심 식사, energy=${590 + wave * 12} kcal, protein=${26 + wave} g"
            }
            "menstruation_period" -> "start=${dateFormatter.format(date)}, duration=5 days"
            "menstruation_flow" -> "flow=medium"
            "intermenstrual_bleeding" -> "event=none"
            "cervical_mucus" -> "appearance=egg_white, sensation=wet"
            "ovulation_test" -> "result=${if (sequence % 6 == 0) "positive" else "negative"}"
            "sexual_activity" -> "protectionUsed=${sequence % 2 == 0}"
            "mindfulness" -> "title=호흡 명상, duration=${durationMinutes(id, sequence, date)} min"
            else -> "value=$sequence ${id}"
        }
    }

    private fun shouldRecord(id: String, date: LocalDate): Boolean {
        val weekend = isWeekend(date)
        val day = date.dayOfMonth
        return when (id) {
            "exercise", "planned_exercise", "power", "cycling_cadence" -> weekend && day % 2 == 0
            "speed", "steps_cadence", "heart_rate" -> weekend || date.dayOfWeek == DayOfWeek.WEDNESDAY
            "steps", "distance", "active_calories", "total_calories", "floors", "elevation" ->
                weekend || date.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
            "sleep", "resting_heart_rate", "hrv", "oxygen_saturation", "respiratory_rate", "skin_temperature" ->
                weekend || day % 3 == 0
            "hydration", "nutrition", "blood_glucose" -> day % 2 == 0
            "weight", "body_fat", "body_water_mass", "lean_body_mass", "bone_mass", "basal_metabolic_rate",
            "blood_pressure", "body_temperature", "basal_body_temperature", "vo2_max" -> day % 5 == 0 || weekend && day % 3 == 0
            "height" -> date == LocalDate.of(2026, 4, 5) || date == LocalDate.of(2026, 5, 5)
            "menstruation_period", "menstruation_flow" -> date in listOf(
                LocalDate.of(2026, 4, 8),
                LocalDate.of(2026, 4, 9),
                LocalDate.of(2026, 4, 10),
                LocalDate.of(2026, 5, 7),
                LocalDate.of(2026, 5, 8),
                LocalDate.of(2026, 5, 9)
            )
            "intermenstrual_bleeding" -> date == LocalDate.of(2026, 4, 24)
            "cervical_mucus", "ovulation_test" -> date in listOf(
                LocalDate.of(2026, 4, 20),
                LocalDate.of(2026, 4, 21),
                LocalDate.of(2026, 5, 18),
                LocalDate.of(2026, 5, 19)
            )
            "sexual_activity" -> date in listOf(LocalDate.of(2026, 4, 18), LocalDate.of(2026, 5, 16))
            "mindfulness" -> weekend || date.dayOfWeek == DayOfWeek.THURSDAY
            "wheelchair_pushes" -> weekend || date.dayOfWeek == DayOfWeek.TUESDAY
            else -> weekend || day % 4 == 0
        }
    }

    private fun isWeekend(date: LocalDate): Boolean {
        return date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    }

    private fun decimal(value: Double): String {
        return (value * 10.0).roundToInt().div(10.0).toString()
    }

    private val intervalIds = setOf(
        "steps",
        "distance",
        "active_calories",
        "total_calories",
        "exercise",
        "planned_exercise",
        "floors",
        "elevation",
        "speed",
        "power",
        "steps_cadence",
        "cycling_cadence",
        "wheelchair_pushes",
        "sleep",
        "hydration",
        "nutrition",
        "menstruation_period",
        "mindfulness"
    )
}
