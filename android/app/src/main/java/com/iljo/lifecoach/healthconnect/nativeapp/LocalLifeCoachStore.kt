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

    init {
        resetDemoData()
    }

    private val _schedules = MutableStateFlow(loadSchedules())
    val schedules: StateFlow<List<ScheduleItem>> = _schedules.asStateFlow()

    private val _messages = MutableStateFlow(loadMessages())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _userInsight = MutableStateFlow(loadUserInsight())
    val userInsight: StateFlow<UserInsight> = _userInsight.asStateFlow()

    private val _adInterestProfile = MutableStateFlow(loadAdInterestProfile())
    val adInterestProfile: StateFlow<AdInterestProfile> = _adInterestProfile.asStateFlow()

    private val _pendingAdInterestCandidates = MutableStateFlow(loadPendingAdInterestCandidates())
    val pendingAdInterestCandidates: StateFlow<List<PendingAdInterestCandidate>> = _pendingAdInterestCandidates.asStateFlow()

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

    fun addMessage(role: String, content: String, mapAction: MapActionCard? = null) {
        val next = _messages.value + ChatMessage(
            id = (DemoPersonaData.nowMillis * 1000) + _messages.value.size,
            role = role,
            content = content,
            mapAction = mapAction
        )
        saveMessages(next)
    }

    fun updateUserInsight(insight: UserInsight) {
        _userInsight.value = insight
        prefs.edit().putString(KEY_USER_INSIGHT, insight.toJson().toString()).apply()
    }

    fun setAdPersonalizationEnabled(enabled: Boolean) {
        val current = _adInterestProfile.value
        val next = current.copy(
            enabled = enabled,
            allowChatDerivedInterests = if (enabled) current.allowChatDerivedInterests else false,
            updatedAt = DemoPersonaData.nowMillis
        )
        saveAdInterestProfile(next)
        if (!enabled) savePendingAdInterestCandidates(emptyList())
    }

    fun setAllowChatDerivedInterests(allowed: Boolean) {
        val current = _adInterestProfile.value
        val next = current.copy(
            allowChatDerivedInterests = current.enabled && allowed,
            updatedAt = DemoPersonaData.nowMillis
        )
        saveAdInterestProfile(next)
        if (!next.allowChatDerivedInterests) savePendingAdInterestCandidates(emptyList())
    }

    fun saveAdInterestCandidates(candidates: List<PendingAdInterestCandidate>) {
        val profile = _adInterestProfile.value
        val existingIds = profile.interests.map { it.id }.toSet()
        val rejectedIds = profile.rejectedCandidates.toSet()
        savePendingAdInterestCandidates(
            candidates
                .filter { candidate -> candidate.id !in existingIds && candidate.id !in rejectedIds }
                .distinctBy { it.id }
                .take(6)
        )
    }

    fun approveAdInterestCandidate(id: String) {
        val candidate = _pendingAdInterestCandidates.value.firstOrNull { it.id == id } ?: return
        val profile = _adInterestProfile.value
        if (!profile.enabled || profile.interests.any { it.id == id }) return
        saveAdInterestProfile(
            profile.copy(
                interests = profile.interests + AdInterest(
                    id = candidate.id,
                    label = candidate.label,
                    source = "chat_confirmed",
                    createdAt = DemoPersonaData.nowMillis
                ),
                updatedAt = DemoPersonaData.nowMillis
            )
        )
        savePendingAdInterestCandidates(_pendingAdInterestCandidates.value.filterNot { it.id == id })
    }

    fun rejectAdInterestCandidate(id: String) {
        val profile = _adInterestProfile.value
        saveAdInterestProfile(
            profile.copy(
                rejectedCandidates = (profile.rejectedCandidates + id).distinct(),
                updatedAt = DemoPersonaData.nowMillis
            )
        )
        savePendingAdInterestCandidates(_pendingAdInterestCandidates.value.filterNot { it.id == id })
    }

    fun removeAdInterest(id: String) {
        val profile = _adInterestProfile.value
        saveAdInterestProfile(
            profile.copy(
                interests = profile.interests.filterNot { it.id == id },
                updatedAt = DemoPersonaData.nowMillis
            )
        )
    }

    fun clearAdInterests() {
        val profile = _adInterestProfile.value
        saveAdInterestProfile(
            profile.copy(
                interests = emptyList(),
                rejectedCandidates = emptyList(),
                updatedAt = DemoPersonaData.nowMillis
            )
        )
        savePendingAdInterestCandidates(emptyList())
    }

    private fun nextId(): Long = (DemoPersonaData.nowMillis * 1000) + _schedules.value.size

    private fun resetDemoData() {
        prefs.edit()
            .putString(KEY_SCHEDULES, JSONArray(seedSchedules().map { it.toJson() }).toString())
            .putString(KEY_MESSAGES, JSONArray(seedMessages().map { it.toJson() }).toString())
            .putString(KEY_USER_INSIGHT, DemoPersonaData.userInsight.toJson().toString())
            .putString(KEY_AD_INTEREST_PROFILE, DemoPersonaData.adInterestProfile.toJson().toString())
            .putString(KEY_PENDING_AD_INTERESTS, JSONArray().toString())
            .apply()
    }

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
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return seedMessages()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                ChatMessage(
                    id = item.getLong("id"),
                    role = item.getString("role"),
                    content = item.getString("content"),
                    mapAction = item.optJSONObject("mapAction")?.toMapActionCard()
                )
            }
        }.getOrElse { seedMessages() }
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

    private fun loadAdInterestProfile(): AdInterestProfile {
        val raw = prefs.getString(KEY_AD_INTEREST_PROFILE, null) ?: return AdInterestProfile()
        return runCatching {
            val item = JSONObject(raw)
            AdInterestProfile(
                enabled = item.optBoolean("enabled"),
                allowChatDerivedInterests = item.optBoolean("allowChatDerivedInterests"),
                interests = item.optJSONArray("interests").toAdInterestList(),
                rejectedCandidates = item.optJSONArray("rejectedCandidates").toStringList(),
                updatedAt = item.optLong("updatedAt")
            )
        }.getOrDefault(AdInterestProfile())
    }

    private fun loadPendingAdInterestCandidates(): List<PendingAdInterestCandidate> {
        val raw = prefs.getString(KEY_PENDING_AD_INTERESTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                PendingAdInterestCandidate(
                    id = item.getString("id"),
                    label = item.getString("label"),
                    reason = item.optString("reason"),
                    confidence = item.optDouble("confidence"),
                    sourceMessageIds = item.optJSONArray("sourceMessageIds").toLongList(),
                    createdAt = item.optLong("createdAt")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun seedSchedules(): List<ScheduleItem> = DemoPersonaData.schedules

    private fun seedMessages(): List<ChatMessage> = DemoPersonaData.messages

    private fun saveSchedules(items: List<ScheduleItem>) {
        _schedules.value = items
        prefs.edit().putString(KEY_SCHEDULES, JSONArray(items.map { it.toJson() }).toString()).apply()
    }

    private fun saveMessages(items: List<ChatMessage>) {
        _messages.value = items
        prefs.edit().putString(KEY_MESSAGES, JSONArray(items.map { it.toJson() }).toString()).apply()
    }

    private fun saveAdInterestProfile(profile: AdInterestProfile) {
        _adInterestProfile.value = profile
        prefs.edit().putString(KEY_AD_INTEREST_PROFILE, profile.toJson().toString()).apply()
    }

    private fun savePendingAdInterestCandidates(candidates: List<PendingAdInterestCandidate>) {
        _pendingAdInterestCandidates.value = candidates
        prefs.edit().putString(KEY_PENDING_AD_INTERESTS, JSONArray(candidates.map { it.toJson() }).toString()).apply()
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
        .put("mapAction", mapAction?.toJson())

    private fun UserInsight.toJson(): JSONObject = JSONObject()
        .put("summary", summary)
        .put("interests", JSONArray(interests))
        .put("preferences", JSONArray(preferences))
        .put("avoidances", JSONArray(avoidances))
        .put("updatedAt", updatedAt)

    private fun AdInterestProfile.toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("allowChatDerivedInterests", allowChatDerivedInterests)
        .put("interests", JSONArray(interests.map { it.toJson() }))
        .put("rejectedCandidates", JSONArray(rejectedCandidates))
        .put("updatedAt", updatedAt)

    private fun AdInterest.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("label", label)
        .put("source", source)
        .put("createdAt", createdAt)

    private fun PendingAdInterestCandidate.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("label", label)
        .put("reason", reason)
        .put("confidence", confidence)
        .put("sourceMessageIds", JSONArray(sourceMessageIds))
        .put("createdAt", createdAt)

    private fun MapActionCard.toJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("subtitle", subtitle)
        .put("query", query)
        .put("webUrl", webUrl)
        .put("actionLabel", actionLabel)
        .put("departureTimeLabel", departureTimeLabel)
        .put("origin", origin)
        .put("destination", destination)
        .put("targetTimeMillis", targetTimeMillis)
        .put("targetTimeLabel", targetTimeLabel)
        .put("durationLabel", durationLabel)
        .put("recommendedDepartureLabel", recommendedDepartureLabel)
        .put("estimateSource", estimateSource)

    private fun JSONObject.toMapActionCard(): MapActionCard = MapActionCard(
        title = optString("title"),
        subtitle = optString("subtitle"),
        query = optString("query"),
        webUrl = optString("webUrl"),
        actionLabel = optString("actionLabel"),
        departureTimeLabel = optString("departureTimeLabel").takeIf { it.isNotBlank() },
        origin = optString("origin").takeIf { it.isNotBlank() },
        destination = optString("destination").takeIf { it.isNotBlank() },
        targetTimeMillis = optLong("targetTimeMillis").takeIf { it > 0L },
        targetTimeLabel = optString("targetTimeLabel").takeIf { it.isNotBlank() },
        durationLabel = optString("durationLabel").takeIf { it.isNotBlank() },
        recommendedDepartureLabel = optString("recommendedDepartureLabel").takeIf { it.isNotBlank() },
        estimateSource = optString("estimateSource").takeIf { it.isNotBlank() }
    )

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { index -> optString(index) }.filter { it.isNotBlank() }
    }

    private fun JSONArray?.toLongList(): List<Long> {
        if (this == null) return emptyList()
        return List(length()) { index -> optLong(index) }.filter { it > 0L }
    }

    private fun JSONArray?.toAdInterestList(): List<AdInterest> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            val item = getJSONObject(index)
            AdInterest(
                id = item.getString("id"),
                label = item.getString("label"),
                source = item.optString("source", "manual"),
                createdAt = item.optLong("createdAt")
            )
        }
    }

    companion object {
        private const val KEY_SCHEDULES = "schedules"
        private const val KEY_MESSAGES = "messages"
        private const val KEY_USER_INSIGHT = "user_insight"
        private const val KEY_AD_INTEREST_PROFILE = "ad_interest_profile"
        private const val KEY_PENDING_AD_INTERESTS = "pending_ad_interests"
    }
}
