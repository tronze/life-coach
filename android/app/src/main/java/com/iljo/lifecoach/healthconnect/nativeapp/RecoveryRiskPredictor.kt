package com.iljo.lifecoach.healthconnect.nativeapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.exp

class RecoveryRiskPredictor(context: Context? = null) {
    private val lstmModel: RecoveryLstmModel? = context?.let { RecoveryLstmModel.load(it) }

    fun predict(
        healthWindow: List<DailyHealthPoint>,
        schedules: List<ScheduleItem>,
        today: LocalDate = DemoPersonaData.today
    ): RecoveryPrediction {
        val orderedHealth = healthWindow.sortedBy { it.date }.takeLast(WINDOW_DAYS)
        if (orderedHealth.isEmpty()) return RecoveryPrediction()
        val featureSequence = rawFeatureSequence(orderedHealth, schedules, today)
        val baseline = baselinePrediction(orderedHealth, schedules, today)
        val modelPrediction = lstmModel?.predict(featureSequence)?.toPrediction(
            baseline = baseline,
            featureDays = orderedHealth.size
        )
        if (modelPrediction != null) return modelPrediction
        return baseline

    }

    private fun baselinePrediction(
        orderedHealth: List<DailyHealthPoint>,
        schedules: List<ScheduleItem>,
        today: LocalDate
    ): RecoveryPrediction {
        val recent = orderedHealth.takeLast(3)
        val baseline = orderedHealth.dropLast(3).ifEmpty { orderedHealth }
        val scheduleDensity = scheduleDensity(schedules, today, today.plusDays(1))
        val todoLoad = schedules.count { item ->
            item.isTodo && item.todoStatus != TodoStatus.Done && item.isOnDate(today)
        }

        var score = 22
        val drivers = mutableListOf<String>()
        val recentSleep = recent.mapNotNull { it.sleepHours }.averageOrNull()
        val baselineSleep = baseline.mapNotNull { it.sleepHours }.averageOrNull()
        val recentStress = recent.map { it.stressScore }.averageIntOrNull()
        val recentHrv = recent.mapNotNull { it.hrv }.averageOrNull()
        val baselineHrv = baseline.mapNotNull { it.hrv }.averageOrNull()
        val recentResting = recent.mapNotNull { it.restingHeartRate }.averageOrNull()
        val baselineResting = baseline.mapNotNull { it.restingHeartRate }.averageOrNull()

        if (recentSleep != null && recentSleep < 6.0) {
            score += 22
            drivers += "최근 수면이 6시간 미만"
        }
        if (recentSleep != null && baselineSleep != null && recentSleep < baselineSleep - 1.0) {
            score += 16
            drivers += "개인 기준보다 수면 감소"
        }
        if (recentStress != null && recentStress >= 65) {
            score += 18
            drivers += "최근 스트레스 점수 상승"
        }
        if (recentHrv != null && baselineHrv != null && recentHrv < baselineHrv * 0.82) {
            score += 18
            drivers += "HRV가 개인 기준보다 낮음"
        }
        if (recentResting != null && baselineResting != null && recentResting > baselineResting + 6.0) {
            score += 14
            drivers += "안정시 심박 상승"
        }
        if (scheduleDensity >= 4) {
            score += 14
            drivers += "오늘·내일 일정 밀도 높음"
        }
        if (todoLoad >= 4) {
            score += 8
            drivers += "미완료 할 일 부담"
        }
        if (recentSleep != null && recentSleep in 7.0..8.6) score -= 10
        if (recentHrv != null && baselineHrv != null && recentHrv > baselineHrv * 1.08) score -= 8

        score = score.coerceIn(0, 100)
        val level = when {
            score >= 70 -> RecoveryRiskLevel.High
            score >= 45 -> RecoveryRiskLevel.Medium
            else -> RecoveryRiskLevel.Low
        }
        val priority = when {
            recentSleep != null && (recentSleep < 6.3 || (baselineSleep != null && recentSleep < baselineSleep - 1.0)) -> CoachingPriority.Sleep
            scheduleDensity >= 4 || todoLoad >= 4 -> CoachingPriority.Schedule
            recentStress != null && recentStress >= 65 -> CoachingPriority.Breathing
            else -> CoachingPriority.Activity
        }

        return RecoveryPrediction(
            level = level,
            score = score,
            nonEssentialNotificationHold = level == RecoveryRiskLevel.High,
            priority = priority,
            message = recoveryMessage(level, priority),
            drivers = drivers.take(4),
            modelSource = "baseline",
            featureDays = orderedHealth.size
        )
    }

    fun featureSequence(
        healthWindow: List<DailyHealthPoint>,
        schedules: List<ScheduleItem>,
        today: LocalDate = DemoPersonaData.today
    ): Array<FloatArray> {
        val orderedHealth = healthWindow.sortedBy { it.date }.takeLast(WINDOW_DAYS)
        return rawFeatureSequence(orderedHealth, schedules, today)
    }

    private fun rawFeatureSequence(
        orderedHealth: List<DailyHealthPoint>,
        schedules: List<ScheduleItem>,
        today: LocalDate
    ): Array<FloatArray> {
        val baselineSleep = orderedHealth.mapNotNull { it.sleepHours }.averageOrNull() ?: 7.0
        val baselineHrv = orderedHealth.mapNotNull { it.hrv }.averageOrNull() ?: 45.0
        val baselineResting = orderedHealth.mapNotNull { it.restingHeartRate }.averageOrNull() ?: 65.0
        return (0 until WINDOW_DAYS).map { offset ->
            val date = today.minusDays((WINDOW_DAYS - 1 - offset).toLong())
            val point = orderedHealth.firstOrNull { it.date == date }
            floatArrayOf(
                (point?.sleepHours ?: baselineSleep).toFloat(),
                (point?.stressScore?.toDouble() ?: 35.0).toFloat(),
                (point?.hrv ?: baselineHrv).toFloat(),
                (point?.restingHeartRate ?: baselineResting).toFloat(),
                (point?.heartRateAverage ?: 75.0).toFloat(),
                scheduleDensity(schedules, date, date).toFloat(),
                incompleteTodos(schedules, date).toFloat()
            )
        }.toTypedArray()
    }

    private fun recoveryMessage(level: RecoveryRiskLevel, priority: CoachingPriority): String {
        return when (level) {
            RecoveryRiskLevel.High -> "회복 저하 가능성이 높습니다. 비필수 알림은 보류하고 ${priority.label}을 우선하세요."
            RecoveryRiskLevel.Medium -> "회복 리듬에 주의가 필요합니다. ${priority.label} 중심으로 일정을 가볍게 조정하세요."
            RecoveryRiskLevel.Low -> "현재 회복 위험은 낮습니다. 기존 루틴을 유지하되 ${priority.label} 신호를 계속 확인하세요."
        }
    }

    private fun scheduleDensity(schedules: List<ScheduleItem>, start: LocalDate, end: LocalDate): Int {
        return schedules.count { item -> !item.endDate.isBefore(start) && !item.startDate.isAfter(end) }
    }

    private fun incompleteTodos(schedules: List<ScheduleItem>, date: LocalDate): Int {
        return schedules.count { item -> item.isTodo && item.todoStatus != TodoStatus.Done && item.isOnDate(date) }
    }

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()

    private fun List<Int>.averageIntOrNull(): Double? = if (isEmpty()) null else sum().toDouble() / size

    private data class ModelOutput(
        val level: RecoveryRiskLevel,
        val confidence: Float,
        val probabilities: FloatArray
    ) {
        fun toPrediction(baseline: RecoveryPrediction, featureDays: Int): RecoveryPrediction {
            val score = when (level) {
                RecoveryRiskLevel.Low -> (confidence * 30f).toInt().coerceIn(0, 44)
                RecoveryRiskLevel.Medium -> (45f + confidence * 24f).toInt().coerceIn(45, 69)
                RecoveryRiskLevel.High -> (70f + confidence * 30f).toInt().coerceIn(70, 100)
            }
            return baseline.copy(
                level = level,
                score = score,
                nonEssentialNotificationHold = level == RecoveryRiskLevel.High,
                message = recoveryMessageForModel(level, baseline.priority),
                modelSource = "lstm-asset",
                featureDays = featureDays,
                drivers = baseline.drivers + "모델 신뢰도 ${(confidence * 100f).toInt()}%"
            )
        }

        private fun recoveryMessageForModel(level: RecoveryRiskLevel, priority: CoachingPriority): String {
            return when (level) {
                RecoveryRiskLevel.High -> "LSTM 모델이 회복 위험을 높게 예측했습니다. 비필수 알림은 보류하고 ${priority.label}을 우선하세요."
                RecoveryRiskLevel.Medium -> "LSTM 모델이 회복 리듬 주의를 예측했습니다. ${priority.label} 중심으로 부담을 낮추세요."
                RecoveryRiskLevel.Low -> "LSTM 모델 기준 회복 위험은 낮습니다. ${priority.label} 신호를 계속 확인하세요."
            }
        }
    }

    private class RecoveryLstmModel(
        private val mean: FloatArray,
        private val std: FloatArray,
        private val weights: Map<String, FloatMatrix>,
        private val biases: Map<String, FloatArray>,
        private val hiddenSize: Int
    ) {
        fun predict(rawFeatures: Array<FloatArray>): ModelOutput {
            var h = FloatArray(hiddenSize)
            var c = FloatArray(hiddenSize)
            rawFeatures.forEach { raw ->
                val x = raw.indices.map { index -> (raw[index] - mean[index]) / std[index] }.toFloatArray()
                val z = x + h
                val f = sigmoid(weights.getValue("Wf").dot(z, biases.getValue("bf")))
                val i = sigmoid(weights.getValue("Wi").dot(z, biases.getValue("bi")))
                val o = sigmoid(weights.getValue("Wo").dot(z, biases.getValue("bo")))
                val g = tanh(weights.getValue("Wg").dot(z, biases.getValue("bg")))
                val nextC = FloatArray(hiddenSize)
                val nextH = FloatArray(hiddenSize)
                for (idx in 0 until hiddenSize) {
                    nextC[idx] = f[idx] * c[idx] + i[idx] * g[idx]
                    nextH[idx] = o[idx] * kotlin.math.tanh(nextC[idx])
                }
                c = nextC
                h = nextH
            }
            val logits = weights.getValue("Wy").dot(h, biases.getValue("by"))
            val probabilities = softmax(logits)
            val classIndex = probabilities.indices.maxByOrNull { probabilities[it] } ?: 0
            return ModelOutput(
                level = when (classIndex) {
                    2 -> RecoveryRiskLevel.High
                    1 -> RecoveryRiskLevel.Medium
                    else -> RecoveryRiskLevel.Low
                },
                confidence = probabilities[classIndex],
                probabilities = probabilities
            )
        }

        private fun sigmoid(values: FloatArray): FloatArray = values.map { value ->
            (1.0 / (1.0 + exp(-value.coerceIn(-40f, 40f).toDouble()))).toFloat()
        }.toFloatArray()

        private fun tanh(values: FloatArray): FloatArray = values.map { kotlin.math.tanh(it.toDouble()).toFloat() }.toFloatArray()

        private fun softmax(values: FloatArray): FloatArray {
            val max = values.maxOrNull() ?: 0f
            val expValues = values.map { exp((it - max).toDouble()).toFloat() }
            val sum = expValues.sum().coerceAtLeast(1e-8f)
            return expValues.map { it / sum }.toFloatArray()
        }

        companion object {
            fun load(context: Context): RecoveryLstmModel? {
                return runCatching {
                    val json = context.assets.open(MODEL_ASSET).bufferedReader().use { it.readText() }
                    val root = JSONObject(json)
                    val normalization = root.getJSONObject("normalization")
                    val weightsJson = root.getJSONObject("weights")
                    val hiddenSize = root.getInt("hidden_size")
                    RecoveryLstmModel(
                        mean = normalization.getJSONArray("mean").toFloatArray(),
                        std = normalization.getJSONArray("std").toFloatArray(),
                        weights = mapOf(
                            "Wf" to weightsJson.getJSONArray("Wf").toFloatMatrix(),
                            "Wi" to weightsJson.getJSONArray("Wi").toFloatMatrix(),
                            "Wo" to weightsJson.getJSONArray("Wo").toFloatMatrix(),
                            "Wg" to weightsJson.getJSONArray("Wg").toFloatMatrix(),
                            "Wy" to weightsJson.getJSONArray("Wy").toFloatMatrix()
                        ),
                        biases = mapOf(
                            "bf" to weightsJson.getJSONArray("bf").toFloatArray(),
                            "bi" to weightsJson.getJSONArray("bi").toFloatArray(),
                            "bo" to weightsJson.getJSONArray("bo").toFloatArray(),
                            "bg" to weightsJson.getJSONArray("bg").toFloatArray(),
                            "by" to weightsJson.getJSONArray("by").toFloatArray()
                        ),
                        hiddenSize = hiddenSize
                    )
                }.getOrNull()
            }

            private fun JSONArray.toFloatArray(): FloatArray {
                return FloatArray(length()) { index -> optDouble(index).toFloat() }
            }

            private fun JSONArray.toFloatMatrix(): FloatMatrix {
                return FloatMatrix(Array(length()) { rowIndex -> getJSONArray(rowIndex).toFloatArray() })
            }
        }
    }

    private class FloatMatrix(private val rows: Array<FloatArray>) {
        fun dot(vector: FloatArray, bias: FloatArray): FloatArray {
            val output = FloatArray(bias.size) { index -> bias[index] }
            rows.forEachIndexed { rowIndex, row ->
                val vectorValue = vector[rowIndex]
                for (column in output.indices) {
                    output[column] += vectorValue * row[column]
                }
            }
            return output
        }
    }

    private operator fun FloatArray.plus(other: FloatArray): FloatArray {
        return FloatArray(size + other.size).also { result ->
            copyInto(result, 0)
            other.copyInto(result, size)
        }
    }

    companion object {
        const val WINDOW_DAYS = 14
        private const val MODEL_ASSET = "recovery_lstm.json"
    }
}
