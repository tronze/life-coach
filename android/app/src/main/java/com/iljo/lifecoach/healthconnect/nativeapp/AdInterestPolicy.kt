package com.iljo.lifecoach.healthconnect.nativeapp

object AdInterestPolicy {
    private val allowedLabels = setOf(
        "여행",
        "독서",
        "요리",
        "생산성",
        "언어학습",
        "사진",
        "가전",
        "패션",
        "게임",
        "음악",
        "영화",
        "운동용품",
        "문구",
        "인테리어"
    )

    private val sensitiveTerms = listOf(
        "건강",
        "수면",
        "스트레스",
        "피로",
        "우울",
        "불안",
        "체중",
        "다이어트",
        "약",
        "병원",
        "질병",
        "통증",
        "재정",
        "대출",
        "실직",
        "이직",
        "이별",
        "갈등",
        "종교",
        "정치",
        "성적"
    )

    fun isAllowed(label: String): Boolean {
        val normalized = normalizeLabel(label)
        return normalized in allowedLabels && sensitiveTerms.none { term -> normalized.contains(term) }
    }

    fun normalizeLabel(label: String): String = label.trim().replace(Regex("\\s+"), "")

    fun stableId(label: String): String = normalizeLabel(label)
        .lowercase()
        .replace(Regex("[^a-z0-9가-힣_\\-]"), "")

    fun fallbackCandidates(
        messages: List<ChatMessage>,
        profile: AdInterestProfile
    ): List<PendingAdInterestCandidate> {
        val existingIds = profile.interests.map { it.id }.toSet()
        val rejected = profile.rejectedCandidates.toSet()
        val recentUserMessages = messages.takeLast(12).filter { it.role == "user" }
        return allowedLabels.mapNotNull { label ->
            val id = stableId(label)
            if (id in existingIds || id in rejected) return@mapNotNull null
            val matchedMessages = recentUserMessages.filter { message -> message.content.contains(label) }
            if (matchedMessages.isEmpty()) return@mapNotNull null
            PendingAdInterestCandidate(
                id = id,
                label = label,
                reason = "최근 대화에서 '$label' 맥락이 확인되었습니다.",
                confidence = 0.64,
                sourceMessageIds = matchedMessages.map { it.id },
                createdAt = DemoPersonaData.nowMillis
            )
        }.take(3)
    }
}
