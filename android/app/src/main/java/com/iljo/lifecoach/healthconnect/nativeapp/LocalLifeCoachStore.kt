package com.iljo.lifecoach.healthconnect.nativeapp

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

class LocalLifeCoachStore(context: Context) {
    private val prefs = context.getSharedPreferences("lifecoach_local", Context.MODE_PRIVATE)
    private val _schedules = MutableStateFlow(loadSchedules())
    val schedules: StateFlow<List<ScheduleItem>> = _schedules.asStateFlow()

    private val _messages = MutableStateFlow(loadMessages())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _userInsight = MutableStateFlow(loadUserInsight())
    val userInsight: StateFlow<UserInsight> = _userInsight.asStateFlow()

    fun addSchedule(
        title: String,
        startDate: LocalDate,
        endDate: LocalDate = startDate,
        startTime: LocalTime? = null,
        endTime: LocalTime? = null,
        isTodo: Boolean = true,
        memo: String = ""
    ) {
        val next = _schedules.value + ScheduleItem(
            id = nextId(),
            title = title.ifBlank { "새 할 일" },
            memo = memo,
            startDate = startDate,
            endDate = if (endDate.isBefore(startDate)) startDate else endDate,
            startTime = startTime,
            endTime = endTime,
            isTodo = isTodo
        )
        saveSchedules(next)
    }

    fun updateSchedule(item: ScheduleItem) {
        saveSchedules(_schedules.value.map { current -> if (current.id == item.id) item else current })
    }

    fun updateTodoStatus(id: Long, status: TodoStatus) {
        saveSchedules(_schedules.value.map { item -> if (item.id == id) item.copy(todoStatus = status) else item })
    }

    fun addMessage(role: String, content: String) {
        val next = _messages.value + ChatMessage(
            id = (System.currentTimeMillis() * 1000) + _messages.value.size,
            role = role,
            content = content
        )
        saveMessages(next)
    }

    fun updateUserInsight(insight: UserInsight) {
        _userInsight.value = insight
        prefs.edit().putString(KEY_USER_INSIGHT, insight.toJson().toString()).apply()
    }

    private fun nextId(): Long = (System.currentTimeMillis() * 1000) + _schedules.value.size

    private fun loadSchedules(): List<ScheduleItem> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return seedSchedules()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                ScheduleItem(
                    id = item.getLong("id"),
                    title = item.getString("title"),
                    memo = item.optString("memo"),
                    startDate = LocalDate.parse(item.optString("startDate", item.optString("date"))),
                    endDate = LocalDate.parse(item.optString("endDate", item.optString("date"))),
                    startTime = item.optString("startTime").takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                    endTime = item.optString("endTime").takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                    isTodo = item.optBoolean("isTodo", true),
                    todoStatus = TodoStatus.valueOf(item.optString("todoStatus", TodoStatus.Pending.name)),
                    source = item.optString("source", "local")
                )
            }
        }.getOrElse { seedSchedules() }
    }

    private fun loadMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return listOf(
            ChatMessage(1, "assistant", "안녕하세요. LifeCoach입니다. 오늘 일정, 스트레스, 회복 루틴을 같이 정리해 볼게요.")
        )
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                ChatMessage(item.getLong("id"), item.getString("role"), item.getString("content"))
            }
        }.getOrElse { emptyList() }
    }

    private fun loadUserInsight(): UserInsight {
        val raw = prefs.getString(KEY_USER_INSIGHT, null) ?: return UserInsight()
        return runCatching {
            val item = JSONObject(raw)
            UserInsight(
                summary = item.optString("summary"),
                interests = item.optJSONArray("interests").toStringList(),
                preferences = item.optJSONArray("preferences").toStringList(),
                avoidances = item.optJSONArray("avoidances").toStringList(),
                updatedAt = item.optLong("updatedAt")
            )
        }.getOrDefault(UserInsight())
    }

    private fun seedSchedules(): List<ScheduleItem> = listOf(
        ScheduleItem(1, "물 마시기", startDate = LocalDate.now(), memo = "집중 블록 사이에 수분 보충"),
        ScheduleItem(2, "5분 호흡 휴식", startDate = LocalDate.now(), memo = "긴장도가 올라오면 먼저 실행")
    )

    private fun saveSchedules(items: List<ScheduleItem>) {
        _schedules.value = items
        prefs.edit().putString(KEY_SCHEDULES, JSONArray(items.map { it.toJson() }).toString()).apply()
    }

    private fun saveMessages(items: List<ChatMessage>) {
        _messages.value = items
        prefs.edit().putString(KEY_MESSAGES, JSONArray(items.map { it.toJson() }).toString()).apply()
    }

    private fun ScheduleItem.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("memo", memo)
        .put("startDate", startDate.toString())
        .put("endDate", endDate.toString())
        .put("startTime", startTime?.toString() ?: "")
        .put("endTime", endTime?.toString() ?: "")
        .put("isTodo", isTodo)
        .put("todoStatus", todoStatus.name)
        .put("source", source)

    private fun ChatMessage.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("role", role)
        .put("content", content)

    private fun UserInsight.toJson(): JSONObject = JSONObject()
        .put("summary", summary)
        .put("interests", JSONArray(interests))
        .put("preferences", JSONArray(preferences))
        .put("avoidances", JSONArray(avoidances))
        .put("updatedAt", updatedAt)

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { index -> optString(index) }.filter { it.isNotBlank() }
    }

    companion object {
        private const val KEY_SCHEDULES = "schedules"
        private const val KEY_MESSAGES = "messages"
        private const val KEY_USER_INSIGHT = "user_insight"
    }
}
