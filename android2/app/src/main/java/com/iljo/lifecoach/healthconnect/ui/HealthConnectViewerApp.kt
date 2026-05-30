package com.iljo.lifecoach.healthconnect.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun HealthConnectViewerApp(viewModel: HealthConnectViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(viewModel.permissionContract) { granted ->
        viewModel.onPermissionsResult(granted)
    }

    HealthConnectScreen(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onRequestPermissions = { permissions ->
            viewModel.onPermissionRequestStarted(permissions)
            permissionLauncher.launch(permissions)
        },
        onRequestCategoryPermissions = { category ->
            val permissions = viewModel.permissionsFor(category)
            viewModel.onPermissionRequestStarted(permissions)
            permissionLauncher.launch(permissions)
        },
        onRequestHistoryPermission = {
            viewModel.onPermissionRequestStarted(viewModel.historyPermission)
            permissionLauncher.launch(viewModel.historyPermission)
        },
        onRequestDataPermission = { permission ->
            val permissions = setOf(permission)
            viewModel.onPermissionRequestStarted(permissions)
            permissionLauncher.launch(permissions)
        },
        onSelectData = viewModel::selectData,
        onInstallProvider = {
            context.safeStartActivity(
                viewModel.providerInstallIntent(),
                "Health Connect 설치 화면을 열 수 없어요."
            )
        },
        onOpenHealthConnectSettings = {
            context.safeStartActivity(
                viewModel.healthConnectSettingsIntent(),
                "Health Connect 설정 화면을 열 수 없어요."
            )
        }
    )
}

private fun Context.safeStartActivity(intent: android.content.Intent, failureMessage: String) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, failureMessage, Toast.LENGTH_SHORT).show()
    }
}
