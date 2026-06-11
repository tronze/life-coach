package com.iljo.lifecoach.healthconnect.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iljo.lifecoach.healthconnect.data.HealthCategory
import com.iljo.lifecoach.healthconnect.data.HealthConnectAvailability
import com.iljo.lifecoach.healthconnect.data.HealthConnectCatalog
import com.iljo.lifecoach.healthconnect.data.HealthConnectRepository
import com.iljo.lifecoach.healthconnect.data.HealthDataStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HealthConnectUiState(
    val loading: Boolean = true,
    val availability: HealthConnectAvailability = HealthConnectAvailability.Unknown,
    val statuses: List<HealthDataStatus> = emptyList(),
    val grantedPermissionCount: Int = 0,
    val selectedDataId: String? = null,
    val lastRequestedPermissionCount: Int = 0,
    val permissionRequestInFlight: Boolean = false,
    val message: String? = null
)

class HealthConnectViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HealthConnectRepository(application)
    private val _uiState = MutableStateFlow(HealthConnectUiState())
    val uiState: StateFlow<HealthConnectUiState> = _uiState.asStateFlow()

    val permissionContract: ActivityResultContract<Set<String>, Set<String>> =
        repository.requestPermissionContract()

    val requestedPermissions: Set<String> = HealthConnectCatalog.dataPermissions
    val historyPermission: Set<String> = setOf(HealthConnectCatalog.historyPermission)

    init {
        repository.initializeHealthData()
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val availability = repository.availability()
            val statuses = repository.loadStatuses()
            val displayAvailability = if (statuses.any { status -> status.sampleRecords.isNotEmpty() }) {
                HealthConnectAvailability.Available
            } else {
                availability
            }
            _uiState.update {
                it.copy(
                    loading = false,
                    availability = displayAvailability,
                    statuses = statuses,
                    grantedPermissionCount = statuses.count { status -> status.permissionGranted }
                )
            }
        }
    }

    fun permissionsFor(category: HealthCategory): Set<String> {
        return HealthConnectCatalog.permissionsFor(category)
    }

    fun onPermissionRequestStarted(permissions: Set<String>) {
        _uiState.update {
            it.copy(
                permissionRequestInFlight = true,
                lastRequestedPermissionCount = permissions.size,
                message = "${permissions.size}개 Health Connect 권한 요청을 열고 있어요. 화면이 열리지 않으면 설정에서 직접 허용해 주세요."
            )
        }
    }

    fun onPermissionsResult(grantedPermissions: Set<String>) {
        val requestedCount = _uiState.value.lastRequestedPermissionCount
        val grantedCount = grantedPermissions.count { permission -> permission in HealthConnectCatalog.permissions }
        val resultMessage = when {
            requestedCount == 0 -> "권한 요청 결과를 받았지만 요청 권한이 비어 있었어요."
            grantedCount == 0 -> "승인된 권한이 없어요. 권한 창이 열리지 않았거나 취소/거부된 상태일 수 있어요. Health Connect 설정에서 직접 허용할 수 있습니다."
            grantedCount < requestedCount -> "${requestedCount}개 중 ${grantedCount}개 권한이 승인됐어요. 필요한 데이터가 보이지 않으면 추가 권한을 허용해 주세요."
            else -> "${grantedCount}개 권한이 승인됐어요."
        }
        _uiState.update {
            it.copy(
                permissionRequestInFlight = false,
                grantedPermissionCount = grantedCount,
                message = resultMessage
            )
        }
        refresh()
    }

    fun selectData(id: String?) {
        _uiState.update { it.copy(selectedDataId = id) }
    }

    fun providerInstallIntent(): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://play.google.com/store/apps/details?id=${HealthConnectRepository.HEALTH_CONNECT_PROVIDER_PACKAGE}")
        }
    }

    fun healthConnectSettingsIntent(): Intent {
        return Intent(ACTION_HEALTH_CONNECT_SETTINGS)
    }

    companion object {
        private const val ACTION_HEALTH_CONNECT_SETTINGS = "androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"
    }
}
