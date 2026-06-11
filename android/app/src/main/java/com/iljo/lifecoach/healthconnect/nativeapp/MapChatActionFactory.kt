package com.iljo.lifecoach.healthconnect.nativeapp

import android.net.Uri
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object MapChatActionFactory {
    private val mapTerms = listOf(
        "동선",
        "경로",
        "길찾기",
        "길 찾아",
        "가는 길",
        "어떻게 가",
        "지도",
        "구글맵",
        "구글 맵",
        "장소",
        "근처",
        "카페",
        "식당",
        "도서관",
        "상세"
    )

    fun fromUserMessage(message: String, schedules: List<ScheduleItem>): MapActionCard? {
        val normalized = message.trim()
        if (normalized.isBlank() || mapTerms.none { term -> normalized.contains(term, ignoreCase = true) }) return null

        val route = routeQuery(normalized, schedules)
        return if (route != null) {
            val (origin, destination) = route
            val targetTime = targetTime(normalized, schedules)
            MapActionCard(
                title = "Google Maps에서 동선 이어보기",
                subtitle = listOfNotNull("$origin -> $destination", targetTime?.label?.let { "기준 $it" }).joinToString(" · "),
                query = "$origin to $destination",
                webUrl = directionsUrl(origin, destination),
                actionLabel = "경로 열기",
                departureTimeLabel = targetTime?.label,
                origin = origin,
                destination = destination,
                targetTimeMillis = targetTime?.millis,
                targetTimeLabel = targetTime?.label
            )
        } else {
            val query = placeQuery(normalized, schedules)
            MapActionCard(
                title = "Google Maps에서 장소 확인하기",
                subtitle = query,
                query = query,
                webUrl = searchUrl(query),
                actionLabel = "지도 열기"
            )
        }
    }

    private fun routeQuery(message: String, schedules: List<ScheduleItem>): Pair<String, String>? {
        val compact = message.replace("\n", " ")
        val fromTo = Regex("(.+?)(?:에서|부터)\\s+(.+?)(?:까지|로|으로)(?:\\s|$|[?.!,])").find(compact)
        if (fromTo != null) {
            val origin = cleanPlace(fromTo.groupValues[1])
            val destination = cleanPlace(fromTo.groupValues[2])
            if (origin.isNotBlank() && destination.isNotBlank()) return origin to destination
        }

        val toOnly = Regex("(.+?)(?:까지|로|으로)\\s*(?:가는|이동|동선|경로|길찾기)").find(compact)
        if (toOnly != null) {
            val destination = cleanPlace(toOnly.groupValues[1])
            if (destination.isNotBlank()) return "현재 위치" to destination
        }
        if (listOf("동선", "경로", "길찾기", "가는 길").any { compact.contains(it) }) {
            relatedSchedule(compact, schedules)?.let { item ->
                return "현재 위치" to item.mapDestination()
            }
        }
        return null
    }

    private fun targetTime(message: String, schedules: List<ScheduleItem>): TimePoint? {
        explicitTimePoint(message)?.let { return it }
        val relatedSchedule = relatedSchedule(message, schedules)?.takeIf { it.startTime != null }
        return relatedSchedule?.let { item ->
            val startTime = item.startTime ?: return@let null
            val date = if (item.startDate == DemoPersonaData.today) "오늘" else item.startDate.toString()
            TimePoint(
                label = "$date $startTime",
                millis = item.startDate.atTime(startTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            )
        }
    }

    private fun explicitTimePoint(message: String): TimePoint? {
        val dayMention = Regex("오늘|내일|모레|\\d{1,2}월\\s*\\d{1,2}일").find(message)?.value.orEmpty().trim()
        val meridiem = Regex("(오늘|내일|모레|\\d{1,2}월\\s*\\d{1,2}일)?\\s*(오전|오후)\\s*(\\d{1,2})시(?:\\s*(\\d{1,2})분)?").find(message)
        if (meridiem != null) {
            val day = meridiem.groupValues[1].ifBlank { dayMention }.trim()
            val period = meridiem.groupValues[2]
            val displayHour = meridiem.groupValues[3]
            val hour = to24Hour(displayHour.toInt(), period)
            val minute = meridiem.groupValues[4].ifBlank { "00" }.padStart(2, '0')
            return timePoint(day, hour, minute.toInt(), listOf(day.ifBlank { null }, "$period ${displayHour}시 ${minute}분").filterNotNull().joinToString(" "))
        }

        val clock = Regex("(오늘|내일|모레|\\d{1,2}월\\s*\\d{1,2}일)?\\s*(\\d{1,2}):(\\d{2})").find(message)
        if (clock != null) {
            val day = clock.groupValues[1].ifBlank { dayMention }.trim()
            val label = listOf(day.ifBlank { null }, "${clock.groupValues[2]}:${clock.groupValues[3]}").filterNotNull().joinToString(" ")
            return timePoint(day, clock.groupValues[2].toInt(), clock.groupValues[3].toInt(), label)
        }

        val hourOnly = Regex("(오늘|내일|모레|\\d{1,2}월\\s*\\d{1,2}일)?\\s*(\\d{1,2})시(?:\\s*(\\d{1,2})분)?").find(message)
        if (hourOnly != null) {
            val day = hourOnly.groupValues[1].ifBlank { dayMention }.trim()
            val hour = hourOnly.groupValues[2]
            val minute = hourOnly.groupValues[3].ifBlank { "00" }.padStart(2, '0')
            val label = listOf(day.ifBlank { null }, "${hour}시 ${minute}분").filterNotNull().joinToString(" ")
            return timePoint(day, hour.toInt(), minute.toInt(), label)
        }
        return null
    }

    private fun to24Hour(hour: Int, period: String): Int = when {
        period == "오전" && hour == 12 -> 0
        period == "오후" && hour < 12 -> hour + 12
        else -> hour
    }

    private fun timePoint(dayText: String, hour: Int, minute: Int, label: String): TimePoint {
        val date = parseDate(dayText)
        val millis = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        return TimePoint(label = label.ifBlank { "${hour}시 ${minute.toString().padStart(2, '0')}분" }, millis = millis)
    }

    private fun parseDate(dayText: String): LocalDate {
        return when {
            dayText == "내일" -> DemoPersonaData.today.plusDays(1)
            dayText == "모레" -> DemoPersonaData.today.plusDays(2)
            Regex("\\d{1,2}월\\s*\\d{1,2}일").matches(dayText) -> {
                val month = dayText.substringBefore("월").trim().toInt()
                val day = dayText.substringAfter("월").substringBefore("일").trim().toInt()
                LocalDate.of(DemoPersonaData.today.year, month, day)
            }
            else -> DemoPersonaData.today
        }
    }

    private fun placeQuery(message: String, schedules: List<ScheduleItem>): String {
        val scheduleHit = relatedSchedule(message, schedules)
        if (scheduleHit != null) return scheduleHit.title

        return cleanPlace(
            message
                .replace("구글맵", "")
                .replace("구글 맵", "")
                .replace("지도", "")
                .replace("장소", "")
                .replace("상세", "")
                .replace("추천", "")
                .replace("보여줘", "")
                .replace("알려줘", "")
        ).ifBlank { "근처 장소" }
    }

    private fun relatedSchedule(message: String, schedules: List<ScheduleItem>): ScheduleItem? {
        val compactMessage = message.replace(" ", "")
        return schedules
            .filter { item -> item.title.any { char -> char.isLetterOrDigit() } }
            .firstOrNull { item ->
                val title = item.title.replace(" ", "")
                val memo = item.memo.replace(" ", "")
                compactMessage.contains(title) ||
                    memo.isNotBlank() && compactMessage.contains(memo) ||
                    title.split("에서", "와", "과", "의").filter { it.length >= 2 }.any { compactMessage.contains(it) } ||
                    memo.split(" ", ".", ",").filter { it.length >= 2 }.any { compactMessage.contains(it) }
            }
    }

    private fun ScheduleItem.mapDestination(): String {
        return when {
            "홍대" in title || "홍대" in memo -> "홍대입구역"
            memo.isNotBlank() -> memo
            else -> title
        }
    }

    private fun cleanPlace(value: String): String {
        return value
            .replace(Regex("(동선|경로|길찾기|가는 길|어떻게 가|지도|장소|상세|추천|확인|열어줘|보여줘|알려줘)"), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '.', '?', '!', ',', '"', '\'')
            .take(80)
    }

    private fun directionsUrl(origin: String, destination: String): String {
        val originParam = if (origin == "현재 위치") "" else "&origin=${Uri.encode(origin)}"
        return "https://www.google.com/maps/dir/?api=1" +
            originParam +
            "&destination=${Uri.encode(destination)}" +
            "&travelmode=transit"
    }

    private fun searchUrl(query: String): String {
        return "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"
    }

    private data class TimePoint(val label: String, val millis: Long)
}
