package com.iljo.lifecoach.healthconnect.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.reflect.KClass

class HealthConnectRepository(private val context: Context) {
    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }
    private var healthDataStatuses: List<HealthDataStatus> = emptyList()

    fun availability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.Available
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.NotInstalled
            HealthConnectClient.SDK_UNAVAILABLE -> HealthConnectAvailability.NotSupported
            else -> HealthConnectAvailability.Unknown
        }
    }

    suspend fun grantedPermissions(): Set<String> {
        return client.permissionController.getGrantedPermissions()
    }

    fun requestPermissionContract(): androidx.activity.result.contract.ActivityResultContract<Set<String>, Set<String>> {
        return PermissionController.createRequestPermissionResultContract()
    }

    suspend fun loadStatuses(range: Duration = Duration.ofDays(30)): List<HealthDataStatus> {
        initializeHealthData()
        if (healthDataStatuses.isNotEmpty()) {
            return healthDataStatuses
        }

        if (availability() != HealthConnectAvailability.Available) {
            return HealthConnectCatalog.readers.map {
                HealthDataStatus(
                    descriptor = it.descriptor,
                    permissionGranted = false,
                    errorMessage = "Health Connect를 사용할 수 없습니다."
                )
            }
        }

        val granted = grantedPermissions()
        return HealthConnectCatalog.readers.map { reader ->
            val isGranted = reader.descriptor.permission in granted
            if (!isGranted) {
                HealthDataStatus(reader.descriptor, permissionGranted = false)
            } else {
                readStatus(reader, range)
            }
        }
    }

    fun initializeHealthData() {
        healthDataStatuses = HealthDataSnapshotFactory.statuses()
    }

    private suspend fun readStatus(
        reader: HealthRecordReader,
        range: Duration
    ): HealthDataStatus {
        return try {
            val now = Instant.now()
            val records = readRecords(reader.recordClass, now.minus(range), now)
                .take(20)
                .map { record -> record.toHealthRecordItem(reader.descriptor.label) }
            HealthDataStatus(
                descriptor = reader.descriptor,
                permissionGranted = true,
                sampleRecords = records
            )
        } catch (error: Throwable) {
            HealthDataStatus(
                descriptor = reader.descriptor,
                permissionGranted = true,
                errorMessage = error.localizedMessage ?: "데이터를 읽는 중 오류가 발생했습니다."
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun readRecords(
        recordClass: KClass<out Record>,
        start: Instant,
        end: Instant
    ): List<Record> {
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = recordClass as KClass<Record>,
                timeRangeFilter = TimeRangeFilter.between(start, end),
                ascendingOrder = false,
                pageSize = 20
            )
        )
        return response.records
    }

    private fun Record.toHealthRecordItem(label: String): HealthRecordItem {
        val metadata = metadata
        return HealthRecordItem(
            id = metadata.id.ifBlank { "${label}-${hashCode()}" },
            title = label,
            value = compactValue(),
            timeLabel = timeLabel(),
            sourceApp = metadata.dataOrigin.packageName,
            recordingMethod = metadata.recordingMethodLabel(),
            deviceLabel = metadata.deviceLabel(),
            rawSummary = toString()
        )
    }

    private fun Record.timeLabel(): String {
        val formatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm").withZone(ZoneId.systemDefault())
        val startTime = instantGetter("getStartTime")
        val endTime = instantGetter("getEndTime")
        val time = instantGetter("getTime")
        return when {
            startTime != null && endTime != null -> "${formatter.format(startTime)} - ${formatter.format(endTime)}"
            time != null -> formatter.format(time)
            else -> "시간 정보 없음"
        }
    }

    private fun Record.instantGetter(name: String): Instant? {
        return runCatching {
            javaClass.methods.firstOrNull { method -> method.name == name && method.parameterCount == 0 }
                ?.invoke(this) as? Instant
        }.getOrNull()
    }

    private fun Record.compactValue(): String {
        val raw = toString()
        val content = raw.substringAfter("(", raw).substringBeforeLast(")", raw)
        return content
            .split(", ")
            .filterNot { it.startsWith("metadata=") || it.startsWith("zoneOffset=") }
            .take(3)
            .joinToString()
            .ifBlank { javaClass.simpleName }
    }

    private fun Metadata.recordingMethodLabel(): String {
        return when (recordingMethod) {
            Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> "사용자 직접 기록"
            Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> "자동 기록"
            Metadata.RECORDING_METHOD_MANUAL_ENTRY -> "수동 입력"
            Metadata.RECORDING_METHOD_UNKNOWN -> "기록 방식 알 수 없음"
            else -> "기록 방식 $recordingMethod"
        }
    }

    private fun Metadata.deviceLabel(): String {
        val device = device ?: return "기기 정보 없음"
        return listOfNotNull(
            device.manufacturer,
            device.model,
            "type ${device.type}"
        ).joinToString(" / ")
    }

    companion object {
        const val HEALTH_CONNECT_PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    }
}
