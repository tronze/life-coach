package com.iljo.lifecoach.healthconnect.nativeapp

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class TodoStatus(val label: String) {
    Pending("대기"),
    InProgress("진행"),
    Done("완료"),
    Canceled("취소됨")
}

data class ScheduleItem(
    val id: Long,
    val title: String,
    val memo: String = "",
    val startDate: LocalDate,
    val endDate: LocalDate = startDate,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val isTodo: Boolean = true,
    val todoStatus: TodoStatus = TodoStatus.Pending,
    val source: String = "local"
) {
    fun isOnDate(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)
}

data class ChatMessage(
    val id: Long,
    val role: String,
    val content: String,
    val mapAction: MapActionCard? = null
)

data class MapActionCard(
    val title: String,
    val subtitle: String,
    val query: String,
    val webUrl: String,
    val actionLabel: String,
    val departureTimeLabel: String? = null,
    val origin: String? = null,
    val destination: String? = null,
    val targetTimeMillis: Long? = null,
    val targetTimeLabel: String? = null,
    val durationLabel: String? = null,
    val recommendedDepartureLabel: String? = null,
    val estimateSource: String? = null
)

data class UserInsight(
    val summary: String = "",
    val interests: List<String> = emptyList(),
    val preferences: List<String> = emptyList(),
    val avoidances: List<String> = emptyList(),
    val updatedAt: Long = 0L
)

data class AiSuggestion(
    val title: String,
    val prompt: String
)

data class AdInterest(
    val id: String,
    val label: String,
    val source: String,
    val createdAt: Long
)

data class PendingAdInterestCandidate(
    val id: String,
    val label: String,
    val reason: String,
    val confidence: Double,
    val sourceMessageIds: List<Long>,
    val createdAt: Long
)

data class AdInterestProfile(
    val enabled: Boolean = false,
    val allowChatDerivedInterests: Boolean = false,
    val interests: List<AdInterest> = emptyList(),
    val rejectedCandidates: List<String> = emptyList(),
    val updatedAt: Long = 0L
)

enum class AdDeliveryDecision(val label: String) {
    Sent("전송"),
    Held("보류")
}

data class AdDeliveryAttemptLog(
    val id: Long,
    val attemptedAt: LocalDateTime,
    val placement: String,
    val campaign: String,
    val decision: AdDeliveryDecision,
    val stressScore: Int,
    val recoveryRiskLabel: String,
    val modelSource: String,
    val reason: String
)

data class DailyHealthPoint(
    val date: LocalDate,
    val stressScore: Int,
    val stressLabel: String,
    val heartRateAverage: Double? = null,
    val restingHeartRate: Double? = null,
    val hrv: Double? = null,
    val sleepHours: Double? = null
)

enum class RecoveryRiskLevel(val label: String) {
    Low("낮음"),
    Medium("주의"),
    High("높음")
}

enum class CoachingPriority(val label: String) {
    Sleep("수면 회복"),
    Schedule("일정 조정"),
    Breathing("호흡·이완"),
    Activity("활동 강도")
}

data class RecoveryPrediction(
    val level: RecoveryRiskLevel = RecoveryRiskLevel.Low,
    val score: Int = 0,
    val nonEssentialNotificationHold: Boolean = false,
    val priority: CoachingPriority = CoachingPriority.Sleep,
    val message: String = "충분한 데이터가 쌓이면 내일 회복 위험도를 예측합니다.",
    val drivers: List<String> = emptyList(),
    val modelSource: String = "baseline",
    val featureDays: Int = 0
)

data class StressSignals(
    val heartRateAverage: Double? = null,
    val heartRateCount: Int = 0,
    val restingHeartRateLatest: Double? = null,
    val restingHeartRateCount: Int = 0,
    val hrvLatest: Double? = null,
    val hrvCount: Int = 0,
    val sleepHoursLatest: Double? = null,
    val sleepHoursAverage: Double? = null,
    val sleepSessionCount: Int = 0,
    val missingPermissions: List<String> = emptyList()
)

data class StressAnalysis(
    val score: Int,
    val label: String,
    val message: String,
    val recommendations: List<String>
)

fun analyzeStress(signals: StressSignals): StressAnalysis {
    val hasData = listOf(
        signals.heartRateAverage,
        signals.restingHeartRateLatest,
        signals.hrvLatest,
        signals.sleepHoursLatest,
        signals.sleepHoursAverage
    )
        .any { value -> value != null }
    if (!hasData) {
        return StressAnalysis(
            score = 0,
            label = "데이터 대기",
            message = "심박수, 안정시 심박수, 심박 변이도, 수면을 연결하면 스트레스와 회복 신호를 분석할 수 있어요.",
            recommendations = listOf(
                "Health Connect에서 심박과 수면 권한을 허용해 주세요.",
                "웨어러블을 착용한 뒤 안정 상태와 수면 데이터를 조금 쌓아 주세요.",
                "데이터가 들어오면 회복 우선순위를 제안합니다."
            )
        )
    }

    var score = 35
    val heartRate = signals.heartRateAverage
    val resting = signals.restingHeartRateLatest
    val hrv = signals.hrvLatest
    val sleep = signals.sleepHoursLatest ?: signals.sleepHoursAverage
    if (heartRate != null && resting != null && heartRate - resting > 35) score += 18
    if (resting != null && resting >= 78) score += 18
    if (resting != null && resting <= 58) score -= 6
    if (hrv != null && hrv < 28) score += 22
    if (hrv != null && hrv >= 55) score -= 14
    if (sleep != null && sleep < 5.5) score += 20
    if (sleep != null && sleep in 7.0..8.5) score -= 10
    score = score.coerceIn(5, 95)

    return when {
        score >= 70 -> StressAnalysis(
            score = score,
            label = "긴장 높음",
            message = if (sleep != null && sleep < 5.5) {
                "심박 신호와 짧은 수면이 함께 보여요. 오늘은 각성도를 낮추고 회복 시간을 먼저 확보해야 합니다."
            } else {
                "심박 신호가 회복보다 각성 쪽에 가까워 보여요. 지금은 강한 운동보다 진정 루틴이 먼저입니다."
            },
            recommendations = listOf(
                "4초 들이마시고 6초 내쉬는 호흡을 5분 진행하세요.",
                "카페인, 알림, 밝은 화면을 30분 줄여 주세요.",
                if (sleep != null && sleep < 5.5) "오늘은 취침 시간을 30분 앞당기고 낮잠은 20분 이하로 제한하세요." else "가능하면 10분 천천히 걷고 오늘 운동 강도는 낮춰 주세요."
            )
        )
        score >= 45 -> StressAnalysis(
            score = score,
            label = "주의 필요",
            message = "스트레스와 수면 회복 신호를 함께 보면 약간의 관리가 필요해요. 짧은 회복 행동을 끼워 넣으면 하루 리듬이 무너지지 않습니다.",
            recommendations = listOf(
                "업무 사이에 3분 호흡 휴식이나 목/어깨 이완을 넣어 주세요.",
                "다음 집중 블록은 25분 이하로 짧게 잡으세요.",
                if (sleep != null && sleep < 6.5) "오늘 밤에는 취침 전 45분 동안 화면과 강한 조명을 줄여 주세요." else "수분 섭취와 가벼운 산책으로 심박을 천천히 낮춰 보세요."
            )
        )
        else -> StressAnalysis(
            score = score,
            label = "안정적",
            message = "현재 심박과 수면 회복 신호는 비교적 안정적입니다. 회복 리듬을 유지하는 쪽에 집중하면 좋아요.",
            recommendations = listOf(
                "현재 페이스를 유지하되 저녁에는 화면 시간을 줄여 주세요.",
                "가벼운 스트레칭이나 명상으로 안정 상태를 더 길게 유지하세요.",
                "내일 비교를 위해 같은 시간대에 다시 확인해 보세요."
            )
        )
    }
}
