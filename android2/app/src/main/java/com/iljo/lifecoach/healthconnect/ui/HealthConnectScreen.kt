package com.iljo.lifecoach.healthconnect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iljo.lifecoach.healthconnect.data.HealthCategory
import com.iljo.lifecoach.healthconnect.data.HealthConnectAvailability
import com.iljo.lifecoach.healthconnect.data.HealthDataStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthConnectScreen(
    uiState: HealthConnectUiState,
    onRefresh: () -> Unit,
    onRequestPermissions: (Set<String>) -> Unit,
    onRequestCategoryPermissions: (HealthCategory) -> Unit,
    onRequestHistoryPermission: () -> Unit,
    onRequestDataPermission: (String) -> Unit,
    onSelectData: (String?) -> Unit,
    onInstallProvider: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit
) {
    val selected = uiState.statuses.firstOrNull { it.descriptor.id == uiState.selectedDataId }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Health Connect Viewer")
                        Text(
                            text = availabilityLabel(uiState.availability),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (selected != null) {
                        IconButton(onClick = { onSelectData(null) }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "새로고침")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            color = MaterialTheme.colorScheme.background
        ) {
            when {
                uiState.loading -> LoadingState()
                selected != null -> HealthDataDetail(
                    status = selected,
                    onRequestDataPermission = onRequestDataPermission
                )
                else -> HealthDataOverview(
                    uiState = uiState,
                    onRequestPermissions = onRequestPermissions,
                    onRequestCategoryPermissions = onRequestCategoryPermissions,
                    onRequestHistoryPermission = onRequestHistoryPermission,
                    onRequestDataPermission = onRequestDataPermission,
                    onInstallProvider = onInstallProvider,
                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                    onSelectData = onSelectData
                )
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text("건강 데이터를 확인하고 있어요.")
    }
}

@Composable
private fun HealthDataOverview(
    uiState: HealthConnectUiState,
    onRequestPermissions: (Set<String>) -> Unit,
    onRequestCategoryPermissions: (HealthCategory) -> Unit,
    onRequestHistoryPermission: () -> Unit,
    onRequestDataPermission: (String) -> Unit,
    onInstallProvider: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onSelectData: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<HealthCategory?>(null) }
    val filteredStatuses = uiState.statuses.filter { status ->
        selectedCategory == null || status.descriptor.category == selectedCategory
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PermissionPanel(
                uiState = uiState,
                selectedCategory = selectedCategory,
                onRequestAllPermissions = { onRequestPermissions(uiState.statuses.map { it.descriptor.permission }.toSet()) },
                onRequestCategoryPermissions = onRequestCategoryPermissions,
                onRequestHistoryPermission = onRequestHistoryPermission,
                onInstallProvider = onInstallProvider,
                onOpenHealthConnectSettings = onOpenHealthConnectSettings
            )
        }

        item {
            CategoryFilters(
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it }
            )
        }

        items(filteredStatuses, key = { it.descriptor.id }) { status ->
            HealthDataCard(
                status = status,
                onClick = { onSelectData(status.descriptor.id) },
                onRequestPermission = { onRequestDataPermission(status.descriptor.permission) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionPanel(
    uiState: HealthConnectUiState,
    selectedCategory: HealthCategory?,
    onRequestAllPermissions: () -> Unit,
    onRequestCategoryPermissions: (HealthCategory) -> Unit,
    onRequestHistoryPermission: () -> Unit,
    onInstallProvider: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(statusIcon(uiState.availability), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text("Health Connect 연결", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (uiState.permissionRequestInFlight) {
                            "${uiState.lastRequestedPermissionCount}개 권한 요청 중"
                        } else {
                            "${uiState.statuses.size}개 데이터 타입 중 ${uiState.grantedPermissionCount}개 권한 승인됨"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.message != null) {
                Text(uiState.message, color = MaterialTheme.colorScheme.secondary)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (selectedCategory == null) {
                            onRequestAllPermissions()
                        } else {
                            onRequestCategoryPermissions(selectedCategory)
                        }
                    },
                    enabled = uiState.availability == HealthConnectAvailability.Available
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null)
                    Text(
                        if (selectedCategory == null) "전체 권한 요청" else "${selectedCategory.label} 권한 요청",
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                OutlinedButton(
                    onClick = onRequestHistoryPermission,
                    enabled = uiState.availability == HealthConnectAvailability.Available
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null)
                    Text("과거 데이터 권한", modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(onClick = onOpenHealthConnectSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = null)
                    Text("설정 열기", modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(onClick = onInstallProvider) {
                    Icon(Icons.Outlined.HealthAndSafety, contentDescription = null)
                    Text("설치/업데이트", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryFilters(
    selectedCategory: HealthCategory?,
    onSelectCategory: (HealthCategory?) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selectedCategory == null,
            onClick = { onSelectCategory(null) },
            label = { Text("전체") }
        )
        HealthCategory.entries.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text(category.label) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthDataCard(
    status: HealthDataStatus,
    onClick: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(status.descriptor.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        status.descriptor.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChip(status)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(status.descriptor.category.label) })
                AssistChip(onClick = {}, label = { Text(status.descriptor.unit) })
                AssistChip(onClick = {}, label = { Text(status.descriptor.wearableDependency.label) })
            }

            if (!status.permissionGranted) {
                OutlinedButton(onClick = onRequestPermission) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null)
                    Text("${status.descriptor.label} 권한 요청", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: HealthDataStatus) {
    val label = when {
        !status.permissionGranted -> "권한 필요"
        status.errorMessage != null -> "오류"
        status.sampleRecords.isEmpty() -> "데이터 없음"
        else -> "${status.sampleRecords.size}건"
    }
    AssistChip(
        onClick = {},
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = if (status.readable) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null
            )
        }
    )
}

@Composable
private fun HealthDataDetail(
    status: HealthDataStatus,
    onRequestDataPermission: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(status.descriptor.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(status.descriptor.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(status.descriptor.wearableDependency.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (!status.permissionGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("이 데이터 타입 권한이 필요해요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { onRequestDataPermission(status.descriptor.permission) }) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = null)
                            Text("${status.descriptor.label} 권한 요청", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        } else if (status.errorMessage != null) {
            item { EmptyBlock(status.errorMessage) }
        } else if (status.sampleRecords.isEmpty()) {
            item { EmptyBlock("최근 30일 데이터가 없어요.") }
        } else {
            items(status.sampleRecords, key = { it.id }) { record ->
                RecordCard(record)
            }
        }
    }
}

@Composable
private fun RecordCard(record: com.iljo.lifecoach.healthconnect.data.HealthRecordItem) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(record.timeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text(record.value, style = MaterialTheme.typography.bodyMedium)
            Text("출처 ${record.sourceApp}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(record.recordingMethod, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(record.deviceLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                record.rawSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyBlock(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(text, modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun availabilityLabel(availability: HealthConnectAvailability): String {
    return when (availability) {
        HealthConnectAvailability.Available -> "사용 가능"
        HealthConnectAvailability.NotInstalled -> "설치 또는 업데이트 필요"
        HealthConnectAvailability.NotSupported -> "기기 미지원"
        HealthConnectAvailability.Unknown -> "상태 확인 중"
    }
}

private fun statusIcon(availability: HealthConnectAvailability): ImageVector {
    return when (availability) {
        HealthConnectAvailability.Available -> Icons.Outlined.CheckCircle
        HealthConnectAvailability.NotInstalled -> Icons.Outlined.HealthAndSafety
        HealthConnectAvailability.NotSupported -> Icons.Outlined.CloudOff
        HealthConnectAvailability.Unknown -> Icons.Outlined.FitnessCenter
    }
}
