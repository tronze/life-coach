package com.iljo.lifecoach.healthconnect.nativeapp

import com.iljo.lifecoach.healthconnect.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCoachClient {
    suspend fun send(
        message: String,
        schedules: List<ScheduleItem>,
        stress: StressAnalysis?,
        insight: UserInsight
    ): String {
        if (BuildConfig.OPENAI_API_KEY.isBlank()) {
            return fallback(message)
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                postChat(
                    system = systemPrompt(schedules, stress, insight),
                    user = message,
                    temperature = 0.4
                )
            }.getOrElse {
                fallback(message)
            }
        }
    }

    suspend fun managementSuggestions(
        schedules: List<ScheduleItem>,
        health: List<DailyHealthPoint>,
        stress: StressAnalysis,
        insight: UserInsight
    ): List<AiSuggestion> {
        if (BuildConfig.OPENAI_API_KEY.isBlank()) return fallbackManagementSuggestions()

        return withContext(Dispatchers.IO) {
            runCatching {
                val response = postChat(
                    system = suggestionSystemPrompt(insight),
                    user = buildManagementPrompt(schedules, health, stress, insight),
                    temperature = 0.35
                )
                parseSuggestions(response).ifEmpty { fallbackManagementSuggestions() }
            }.getOrElse {
                fallbackManagementSuggestions()
            }
        }
    }

    suspend fun scheduleActionSuggestions(
        item: ScheduleItem,
        nearbySchedules: List<ScheduleItem>,
        stress: StressAnalysis?,
        insight: UserInsight
    ): List<AiSuggestion> {
        if (BuildConfig.OPENAI_API_KEY.isBlank()) return fallbackScheduleSuggestions(item)

        return withContext(Dispatchers.IO) {
            runCatching {
                val response = postChat(
                    system = suggestionSystemPrompt(insight),
                    user = buildSchedulePrompt(item, nearbySchedules, stress, insight),
                    temperature = 0.35
                )
                parseSuggestions(response).ifEmpty { fallbackScheduleSuggestions(item) }
            }.getOrElse {
                fallbackScheduleSuggestions(item)
            }
        }
    }

    suspend fun updateUserInsight(messages: List<ChatMessage>, current: UserInsight): UserInsight {
        if (BuildConfig.OPENAI_API_KEY.isBlank() || messages.count { it.role == "user" } < 2) {
            return current
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val recentMessages = JSONArray(
                    messages.takeLast(16).map { message ->
                        JSONObject()
                            .put("role", message.role)
                            .put("content", message.content.take(800))
                    }
                )
                val content = postChat(
                    system = """
                        당신은 LifeCoach 앱의 사용자 이해 메모를 관리하는 분석가입니다.
                        대화에서 사용자의 관심사, 좋아하는 것, 선호하는 도움 방식, 피하고 싶은 것만 추출하세요.
                        의학적 진단이나 민감한 추정은 만들지 말고, 사용자가 직접 드러낸 선호와 반복 패턴만 반영하세요.
                        반드시 JSON 객체만 반환하세요.
                        형식: {"summary":"짧은 한국어 요약","interests":["..."],"preferences":["..."],"avoidances":["..."]}
                    """.trimIndent(),
                    user = """
                        기존 사용자 인사이트: ${current.toJson()}
                        최근 대화: $recentMessages
                        기존 내용과 최근 대화를 합쳐 앞으로의 코칭에 유용한 사용자 인사이트로 갱신해 주세요.
                    """.trimIndent(),
                    temperature = 0.2
                )
                parseUserInsight(content, current)
            }.getOrDefault(current)
        }
    }

    suspend fun adInterestCandidates(
        messages: List<ChatMessage>,
        profile: AdInterestProfile
    ): List<PendingAdInterestCandidate> {
        if (!profile.enabled || !profile.allowChatDerivedInterests) return emptyList()
        if (BuildConfig.OPENAI_API_KEY.isBlank() || messages.count { it.role == "user" } < 1) {
            return AdInterestPolicy.fallbackCandidates(messages, profile)
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val recentMessages = messages
                    .takeLast(12)
                    .filter { it.role == "user" }
                val payload = JSONArray(
                    recentMessages.map { message ->
                        JSONObject()
                            .put("id", message.id)
                            .put("content", message.content.take(500))
                    }
                )
                val response = postChat(
                    system = """
                        당신은 광고 관심사 후보를 제안하는 필터입니다.
                        사용자가 명시적으로 광고 개인화와 AI 대화 기반 비민감 관심사 후보 제안을 허용한 상태에서만 호출됩니다.
                        건강, 수면, 스트레스, 피로, 감정 상태, 관계 문제, 재정, 직장 문제, 정치, 종교, 성적 관심, 질병, 약, 병원, 체중, 다이어트는 제외하세요.
                        허용 가능한 일반 관심사 후보만 JSON 배열로 반환하세요.
                        허용 후보 예: 여행, 독서, 요리, 생산성, 언어학습, 사진, 가전, 패션, 게임, 음악, 영화, 운동용품, 문구, 인테리어.
                        형식: [{"label":"여행","reason":"최근 대화에서 여행 준비 맥락이 확인되었습니다.","confidence":0.7,"sourceMessageIds":[123]}]
                        모호하면 반환하지 마세요. 원문 대화나 민감 추론은 반환하지 마세요.
                    """.trimIndent(),
                    user = """
                        이미 저장된 광고 관심사: ${JSONArray(profile.interests.map { it.label })}
                        거절된 후보 ID: ${JSONArray(profile.rejectedCandidates)}
                        최근 사용자 대화: $payload
                    """.trimIndent(),
                    temperature = 0.1
                )
                parseAdInterestCandidates(response, messages, profile)
                    .ifEmpty { AdInterestPolicy.fallbackCandidates(messages, profile) }
            }.getOrDefault(AdInterestPolicy.fallbackCandidates(messages, profile))
        }
    }

    private fun postChat(system: String, user: String, temperature: Double): String {
        val payload = JSONObject()
            .put("model", BuildConfig.OPENAI_MODEL)
            .put("temperature", temperature)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user))
            )

        val connection = (URL("https://api.openai.com/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer ${BuildConfig.OPENAI_API_KEY}")
            setRequestProperty("Content-Type", "application/json")
        }
        connection.outputStream.use { stream -> stream.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val body = if (connection.responseCode in 200..299) {
            connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }
        return JSONObject(body)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    private fun systemPrompt(schedules: List<ScheduleItem>, stress: StressAnalysis?, insight: UserInsight): String {
        val todayTodos = schedules.filter { it.isOnDate(DemoPersonaData.today) }.joinToString { it.title }
        return buildString {
            append("당신은 LifeCoach의 코치이자 비서입니다. 일정, 스트레스, 회복을 한국어로 짧고 실용적으로 코칭하세요. ")
            append("앱의 일정 저장은 로컬 기능이므로 저장했다고 단정하지 말고 사용자가 직접 추가하도록 안내하세요. ")
            append("동선, 경로, 장소 상세, 근처 장소 요청에는 핵심 판단을 짧게 답하고 지도 카드에서 이어 확인할 수 있다고 안내하세요. ")
            append("사용자 인사이트: ${insight.toPromptText()} ")
            if (todayTodos.isNotBlank()) append("오늘 할 일: $todayTodos. ")
            if (stress != null) append("현재 스트레스 분석: ${stress.label}, ${stress.score}/100. ")
        }
    }

    private fun suggestionSystemPrompt(insight: UserInsight): String {
        return """
            당신은 LifeCoach의 코치이자 비서입니다.
            사용자의 일정, 스트레스, 수면 데이터를 보고 과장 없이 실용적인 관리 제안을 한국어로 작성하세요.
            사용자 인사이트도 반영하세요: ${insight.toPromptText()}
            사용자가 누르면 AI 챗봇으로 이어질 카드 목록을 만드는 목적입니다.
            반드시 JSON 배열만 반환하세요. 각 항목은 {"title":"짧은 카드 문구","prompt":"챗봇에게 넘길 상세 컨텍스트와 요청"} 형식입니다.
            title은 사용자가 바로 누르고 싶을 정도로 자연스럽게 쓰고, prompt에는 원본 일정/헬스 맥락과 코치/비서에게 요청하는 톤을 포함하세요.
        """.trimIndent()
    }

    private fun buildManagementPrompt(
        schedules: List<ScheduleItem>,
        health: List<DailyHealthPoint>,
        stress: StressAnalysis,
        insight: UserInsight
    ): String {
        val scheduleJson = JSONArray(schedules.map { it.toJson() })
        val healthJson = JSONArray(health.map { it.toJson() })
        return """
            오늘 기준 앞뒤 2주 일정과 최근 최소 2주 헬스 데이터 기반으로, 일정을 잡는 방식에 대한 스트레스 관리 제안 3개를 만들어 주세요.
            회의, 약속 밀도, 휴식 간격, 수면 부족과 다음 날 스트레스 관계처럼 패턴 중심으로 판단해 주세요.
            사용자가 카드 하나를 누르면 이어서 코치/비서와 대화할 수 있도록 prompt를 구체적으로 작성하세요.

            사용자 인사이트: ${insight.toJson()}
            현재 종합 스트레스: ${stress.label}, ${stress.score}/100, ${stress.message}
            일정 데이터: $scheduleJson
            헬스 데이터: $healthJson
        """.trimIndent()
    }

    private fun buildSchedulePrompt(
        item: ScheduleItem,
        nearbySchedules: List<ScheduleItem>,
        stress: StressAnalysis?,
        insight: UserInsight
    ): String {
        val nearbyJson = JSONArray(nearbySchedules.map { it.toJson() })
        return """
            아래 스케줄의 성격을 파악해서 사용자가 누를 수 있는 액션 추천 카드 2~4개를 만들어 주세요.
            선물, 복장, 에티켓, 이동 동선, 준비물, 후속 액션, 회복 시간처럼 일정 성격에 맞는 제안을 우선하세요.
            사용자가 누르면 코치/비서에게 이어 물어보는 느낌이어야 합니다.

            사용자 인사이트: ${insight.toJson()}
            대상 스케줄: ${item.toJson()}
            주변 일정: $nearbyJson
            현재 스트레스: ${stress?.let { "${it.label}, ${it.score}/100, ${it.message}" } ?: "정보 없음"}
        """.trimIndent()
    }

    private fun parseSuggestions(content: String): List<AiSuggestion> {
        val trimmed = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val root = runCatching { JSONArray(trimmed) }.getOrElse {
            runCatching { JSONObject(trimmed).optJSONArray("suggestions") ?: JSONArray() }.getOrDefault(JSONArray())
        }
        return (0 until root.length()).mapNotNull { index ->
            val item = root.optJSONObject(index) ?: return@mapNotNull null
            val title = item.optString("title").trim()
            val prompt = item.optString("prompt").trim()
            if (title.isBlank() || prompt.isBlank()) null else AiSuggestion(title, prompt)
        }.take(4)
    }

    private fun parseUserInsight(content: String, current: UserInsight): UserInsight {
        val trimmed = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return current
        return UserInsight(
            summary = json.optString("summary", current.summary).take(500),
            interests = json.optJSONArray("interests").toStringList().take(12),
            preferences = json.optJSONArray("preferences").toStringList().take(12),
            avoidances = json.optJSONArray("avoidances").toStringList().take(12),
            updatedAt = DemoPersonaData.nowMillis
        )
    }

    private fun parseAdInterestCandidates(
        content: String,
        messages: List<ChatMessage>,
        profile: AdInterestProfile
    ): List<PendingAdInterestCandidate> {
        val trimmed = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val root = runCatching { JSONArray(trimmed) }.getOrElse {
            runCatching { JSONObject(trimmed).optJSONArray("candidates") ?: JSONArray() }.getOrDefault(JSONArray())
        }
        val userMessageIds = messages.filter { it.role == "user" }.map { it.id }.toSet()
        val existingIds = profile.interests.map { it.id }.toSet()
        val rejectedIds = profile.rejectedCandidates.toSet()
        return (0 until root.length()).mapNotNull { index ->
            val item = root.optJSONObject(index) ?: return@mapNotNull null
            val label = AdInterestPolicy.normalizeLabel(item.optString("label"))
            if (!AdInterestPolicy.isAllowed(label)) return@mapNotNull null
            val id = AdInterestPolicy.stableId(label)
            if (id.isBlank() || id in existingIds || id in rejectedIds) return@mapNotNull null
            val sourceMessageIds = item.optJSONArray("sourceMessageIds").toLongList()
                .filter { it in userMessageIds }
            if (sourceMessageIds.isEmpty()) return@mapNotNull null
            PendingAdInterestCandidate(
                id = id,
                label = label,
                reason = item.optString("reason", "최근 대화에서 '$label' 맥락이 확인되었습니다.").take(120),
                confidence = item.optDouble("confidence", 0.5).coerceIn(0.0, 1.0),
                sourceMessageIds = sourceMessageIds,
                createdAt = DemoPersonaData.nowMillis
            )
        }
            .distinctBy { it.id }
            .take(3)
    }

    private fun ScheduleItem.toJson(): JSONObject {
        return JSONObject()
            .put("title", title)
            .put("memo", memo)
            .put("startDate", startDate.toString())
            .put("endDate", endDate.toString())
            .put("startTime", startTime?.toString())
            .put("endTime", endTime?.toString())
            .put("isTodo", isTodo)
            .put("status", todoStatus.label)
    }

    private fun DailyHealthPoint.toJson(): JSONObject {
        return JSONObject()
            .put("date", date.toString())
            .put("stressScore", stressScore)
            .put("stressLabel", stressLabel)
            .put("heartRateAverage", heartRateAverage)
            .put("restingHeartRate", restingHeartRate)
            .put("hrv", hrv)
            .put("sleepHours", sleepHours)
    }

    private fun UserInsight.toJson(): JSONObject {
        return JSONObject()
            .put("summary", summary)
            .put("interests", JSONArray(interests))
            .put("preferences", JSONArray(preferences))
            .put("avoidances", JSONArray(avoidances))
            .put("updatedAt", updatedAt)
    }

    private fun UserInsight.toPromptText(): String {
        if (summary.isBlank() && interests.isEmpty() && preferences.isEmpty() && avoidances.isEmpty()) {
            return "아직 충분한 정보 없음."
        }
        return listOf(
            "요약=$summary",
            "관심사=${interests.joinToString()}",
            "선호=${preferences.joinToString()}",
            "피하고 싶은 것=${avoidances.joinToString()}"
        ).joinToString("; ")
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { index -> optString(index) }
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun JSONArray?.toLongList(): List<Long> {
        if (this == null) return emptyList()
        return List(length()) { index -> optLong(index) }.filter { it > 0L }
    }

    private fun fallbackManagementSuggestions(): List<AiSuggestion> {
        return listOf(
            AiSuggestion(
                "회의 후 30분 회복 블록 만들기",
                "최근 2주 일정과 스트레스/수면 흐름을 기준으로, 회의 후 바로 업무에 복귀하지 않고 30분 회복 시간을 넣는 방식으로 일정을 재구성해 주세요."
            ),
            AiSuggestion(
                "약속 밀도 낮추기",
                "약속이 몰린 주의 스트레스와 수면 회복 상태를 함께 보고, 앞으로 2주간 약속을 어느 정도 간격으로 잡으면 좋을지 코치처럼 제안해 주세요."
            ),
            AiSuggestion(
                "주말 회복 계획 만들기",
                "주말 일정이 다음 주 스트레스에 어떤 영향을 줄 수 있는지 보고, 관심 있을 만한 회복형 활동이나 장소를 비서처럼 추천해 주세요."
            )
        )
    }

    private fun fallbackScheduleSuggestions(item: ScheduleItem): List<AiSuggestion> {
        val baseContext = "'${item.title}' 일정과 메모 '${item.memo}'를 기준으로"
        val title = item.title + " " + item.memo
        return when {
            "결혼" in title -> listOf(
                AiSuggestion("참석 복장 추천받기", "$baseContext 결혼식 참석 복장을 상황별로 추천해 주세요."),
                AiSuggestion("참석 에티켓 정리하기", "$baseContext 결혼식 참석 에티켓과 미리 준비할 것을 정리해 주세요."),
                AiSuggestion("전체 여정 계획하기", "$baseContext 이동, 도착 시간, 준비물을 포함한 전체 여정을 계획해 주세요.")
            )
            "미팅" in title || "회의" in title || "거래처" in title -> listOf(
                AiSuggestion("선물 아이디어 추천받기", "$baseContext 상대에게 부담스럽지 않은 선물 아이디어를 추천해 주세요."),
                AiSuggestion("미팅 준비 체크리스트 만들기", "$baseContext 대화 주제, 준비 자료, 후속 액션 체크리스트를 만들어 주세요."),
                AiSuggestion("이동과 회복 시간 계획하기", "$baseContext 이동 동선과 미팅 후 회복 시간을 포함해 일정을 계획해 주세요.")
            )
            else -> listOf(
                AiSuggestion("준비물 체크리스트 만들기", "$baseContext 필요한 준비물과 사전 액션을 정리해 주세요."),
                AiSuggestion("전체 여정 계획하기", "$baseContext 이동, 여유 시간, 마무리 액션까지 비서처럼 계획해 주세요.")
            )
        }
    }

    private fun fallback(message: String): String {
        return "좋아요. '${message.take(40)}'에 대해 바로 실천할 수 있게 정리해 볼게요. 오늘은 한 가지 행동만 고르고, 끝낸 뒤 짧게 회복 시간을 넣어 주세요."
    }
}
