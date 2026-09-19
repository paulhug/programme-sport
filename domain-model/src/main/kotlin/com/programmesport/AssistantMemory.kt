package com.programmesport

import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.Serializable

data class MemoryQuery(
    val text: String = "",
    val kinds: Set<String> = setOf("goal", "goal_program", "pain", "activity", "observation", "test", "benchmark"),
    val from: Long = -62135596800000L,
    val until: Long = 253402300799999L,
    val limit: Int = 30,
    val offset: Int = 0,
) {
    init {
        require(text.length <= 1000 && kinds.isNotEmpty() && kinds.all { it in allowedKinds })
        require(from <= until && limit in 1..100 && offset >= 0)
    }
    companion object {
        val allowedKinds = setOf("goal", "goal_program", "pain", "activity", "observation", "test", "benchmark", "assistant_turn", "raw_activity", "decision")
        fun tokens(text: String): List<String> = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }.distinct().take(20)
        fun match(text: String): String = tokens(text).joinToString(" AND ") { "\"$it\"" }
    }
}

@Serializable
data class AssistantTurn(val id: String, val conversation: String, val at: Long,
    val userText: String, val answer: String, val model: String,
    val evidenceIds: List<String> = emptyList())
