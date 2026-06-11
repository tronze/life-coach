package com.iljo.lifecoach.healthconnect.nativeapp

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class StressHealthRepository(private val context: Context) {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    fun isAvailable(): Boolean {
        return HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    suspend fun readSignals(days: Long = 7): StressSignals {
        if (USE_DEMO_HEALTH_DATA) return DemoPersonaData.stressSignals(days)
        if (!isAvailable()) {
            return StressSignals(missingPermissions = permissions.toList())
        }
        val granted = client.permissionController.getGrantedPermissions()
        val missing = permissions.filterNot { it in granted }
        val now = DemoPersonaData.nowInstant
        val start = now.minus(Duration.ofDays(days))

        val heartRates = if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now),
                    ascendingOrder = false,
                    pageSize = 200
                )
            ).records.flatMap { record -> record.samples.map { it.beatsPerMinute.toDouble() } }
        } else {
            emptyList()
        }

        val resting = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now),
                    ascendingOrder = false,
                    pageSize = 30
                )
            ).records.map { it.beatsPerMinute.toDouble() }
        } else {
            emptyList()
        }

        val hrv = if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateVariabilityRmssdRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now),
                    ascendingOrder = false,
                    pageSize = 30
                )
            ).records.map { it.heartRateVariabilityMillis }
        } else {
            emptyList()
        }

        val sleepHours = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now),
                    ascendingOrder = false,
                    pageSize = 30
                )
            ).records.map { record ->
                Duration.between(record.startTime, record.endTime).toMinutes().toDouble() / 60.0
            }
        } else {
            emptyList()
        }

        return StressSignals(
            heartRateAverage = heartRates.averageOrNull(),
            heartRateCount = heartRates.size,
            restingHeartRateLatest = resting.firstOrNull() ?: resting.averageOrNull(),
            restingHeartRateCount = resting.size,
            hrvLatest = hrv.firstOrNull() ?: hrv.averageOrNull(),
            hrvCount = hrv.size,
            sleepHoursLatest = sleepHours.firstOrNull(),
            sleepHoursAverage = sleepHours.averageOrNull(),
            sleepSessionCount = sleepHours.size,
            missingPermissions = missing.toList()
        )
    }

    suspend fun readDailyHealthWindow(days: Long = 14): List<DailyHealthPoint> {
        if (USE_DEMO_HEALTH_DATA) return DemoPersonaData.recentHealth(days)
        if (!isAvailable()) return emptyList()
        val granted = client.permissionController.getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val endDate = DemoPersonaData.today
        val startDate = endDate.minusDays(days - 1)
        val start = startDate.atStartOfDay(zone).toInstant()
        val end = endDate.plusDays(1).atStartOfDay(zone).toInstant()

        val heartRatesByDate = if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    ascendingOrder = true,
                    pageSize = 1000
                )
            ).records
                .flatMap { record -> record.samples.map { sample -> sample.time.atZone(zone).toLocalDate() to sample.beatsPerMinute.toDouble() } }
                .groupBy({ it.first }, { it.second })
        } else {
            emptyMap()
        }

        val restingByDate = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    ascendingOrder = true,
                    pageSize = 200
                )
            ).records
                .map { record -> record.time.atZone(zone).toLocalDate() to record.beatsPerMinute.toDouble() }
                .groupBy({ it.first }, { it.second })
        } else {
            emptyMap()
        }

        val hrvByDate = if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateVariabilityRmssdRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    ascendingOrder = true,
                    pageSize = 200
                )
            ).records
                .map { record -> record.time.atZone(zone).toLocalDate() to record.heartRateVariabilityMillis }
                .groupBy({ it.first }, { it.second })
        } else {
            emptyMap()
        }

        val sleepByDate = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    ascendingOrder = true,
                    pageSize = 200
                )
            ).records
                .map { record ->
                    record.endTime.atZone(zone).toLocalDate() to Duration.between(record.startTime, record.endTime).toMinutes().toDouble() / 60.0
                }
                .groupBy({ it.first }, { it.second })
        } else {
            emptyMap()
        }

        return generateSequence(startDate) { date -> date.plusDays(1).takeIf { !it.isAfter(endDate) } }
            .map { date ->
                val heartRates = heartRatesByDate[date].orEmpty()
                val resting = restingByDate[date].orEmpty()
                val hrv = hrvByDate[date].orEmpty()
                val sleep = sleepByDate[date].orEmpty()
                val signals = StressSignals(
                    heartRateAverage = heartRates.averageOrNull(),
                    heartRateCount = heartRates.size,
                    restingHeartRateLatest = resting.lastOrNull() ?: resting.averageOrNull(),
                    restingHeartRateCount = resting.size,
                    hrvLatest = hrv.lastOrNull() ?: hrv.averageOrNull(),
                    hrvCount = hrv.size,
                    sleepHoursLatest = sleep.lastOrNull(),
                    sleepHoursAverage = sleep.averageOrNull(),
                    sleepSessionCount = sleep.size
                )
                val analysis = analyzeStress(signals)
                DailyHealthPoint(
                    date = date,
                    stressScore = analysis.score,
                    stressLabel = analysis.label,
                    heartRateAverage = signals.heartRateAverage,
                    restingHeartRate = signals.restingHeartRateLatest,
                    hrv = signals.hrvLatest,
                    sleepHours = signals.sleepHoursLatest ?: signals.sleepHoursAverage
                )
            }
            .toList()
    }

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()

    companion object {
        private const val USE_DEMO_HEALTH_DATA = true
    }
}
