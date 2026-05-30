package com.iljo.lifecoach.healthconnect.data

enum class HealthCategory(val label: String) {
    Activity("활동"),
    Body("신체 측정"),
    Cycle("생리/주기"),
    Nutrition("영양/수분"),
    Sleep("수면"),
    Vitals("바이탈"),
    Wellness("웰니스")
}

enum class WearableDependency(val label: String, val description: String) {
    None("필수 아님", "휴대폰 또는 수동 입력만으로도 기록될 수 있어요."),
    Helpful("웨어러블 권장", "휴대폰으로 일부 기록 가능하지만 웨어러블이 있으면 자동성과 정확도가 좋아져요."),
    UsuallyRequired("웨어러블/외부 기기 필요 가능", "대부분 워치, 밴드, 체중계, 혈압계 같은 외부 기기나 연결 앱이 필요해요.")
}

enum class HealthConnectAvailability {
    Available,
    NotInstalled,
    NotSupported,
    Unknown
}

data class HealthDataDescriptor(
    val id: String,
    val label: String,
    val category: HealthCategory,
    val permission: String,
    val unit: String,
    val description: String,
    val wearableDependency: WearableDependency
)

data class HealthRecordItem(
    val id: String,
    val title: String,
    val value: String,
    val timeLabel: String,
    val sourceApp: String,
    val recordingMethod: String,
    val deviceLabel: String,
    val rawSummary: String
)

data class HealthDataStatus(
    val descriptor: HealthDataDescriptor,
    val permissionGranted: Boolean,
    val sampleRecords: List<HealthRecordItem> = emptyList(),
    val errorMessage: String? = null
) {
    val readable: Boolean
        get() = permissionGranted && errorMessage == null
}
