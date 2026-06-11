package com.iljo.lifecoach.healthconnect.nativeapp

import android.net.Uri
import com.iljo.lifecoach.healthconnect.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

class GoogleDirectionsClient {
    suspend fun enrich(action: MapActionCard): MapActionCard {
        if (action.origin.isNullOrBlank() || action.destination.isNullOrBlank()) return action
        val estimate = if (BuildConfig.GOOGLE_MAPS_API_KEY.isNotBlank() && action.origin != "현재 위치") {
            readEstimate(action).getOrElse { fallbackEstimate(action) }
        } else {
            fallbackEstimate(action)
        }
        return action.copy(
            durationLabel = estimate.durationLabel,
            recommendedDepartureLabel = estimate.recommendedDepartureLabel,
            estimateSource = estimate.source
        )
    }

    private suspend fun readEstimate(action: MapActionCard): Result<RouteEstimate> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = action.origin.orEmpty()
            val destination = action.destination.orEmpty()
            val timeParam = action.targetTimeMillis?.let { targetMillis ->
                "&arrival_time=${max(targetMillis / 1000L, DemoPersonaData.nowMillis / 1000L)}"
            } ?: "&departure_time=${DemoPersonaData.nowMillis / 1000L}"
            val url = "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=${Uri.encode(origin)}" +
                "&destination=${Uri.encode(destination)}" +
                "&mode=transit" +
                timeParam +
                "&language=ko" +
                "&key=${Uri.encode(BuildConfig.GOOGLE_MAPS_API_KEY)}"
            val body = (URL(url).openConnection() as HttpURLConnection).run {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                inputStream.bufferedReader().use { it.readText() }
            }
            val root = JSONObject(body)
            val route = root.getJSONArray("routes").getJSONObject(0)
            val leg = route.getJSONArray("legs").getJSONObject(0)
            val durationSeconds = leg.optJSONObject("duration")?.optLong("value") ?: 0L
            estimateFromDuration(action, durationSeconds, "Google Directions")
        }
    }

    private fun fallbackEstimate(action: MapActionCard): RouteEstimate {
        val destination = action.destination.orEmpty()
        val durationMinutes = when {
            "홍대" in destination || "홍대입구" in destination -> 42L
            "강남" in destination -> 48L
            "학교" in destination || "캠퍼스" in destination -> 28L
            else -> 35L
        }
        return estimateFromDuration(action, durationMinutes * 60L, "데모 예상")
    }

    private fun estimateFromDuration(action: MapActionCard, durationSeconds: Long, source: String): RouteEstimate {
        val minutes = (durationSeconds / 60L).coerceAtLeast(1L)
        val targetMillis = action.targetTimeMillis
        val recommendedDeparture = targetMillis?.let {
            it - (durationSeconds * 1000L) - RECOMMENDED_BUFFER_MILLIS
        }
        return RouteEstimate(
            durationLabel = "예상 이동 ${minutes}분",
            recommendedDepartureLabel = recommendedDeparture?.let { formatTime(it) },
            source = source
        )
    }

    private fun formatTime(millis: Long): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val dateLabel = if (dateTime.toLocalDate() == DemoPersonaData.today) "오늘" else dateTime.toLocalDate().toString()
        return "$dateLabel ${dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    }

    private data class RouteEstimate(
        val durationLabel: String,
        val recommendedDepartureLabel: String?,
        val source: String
    )

    companion object {
        private const val RECOMMENDED_BUFFER_MILLIS = 10L * 60L * 1000L
    }
}
