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

        fun fromNaturalText(text: String, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): MemoryQuery {
            val words = tokens(text)
            val year = words.singleOrNull { it.matches(Regex("(?:19|20)\\d{2}")) }?.toInt()
            val pain = words.any { it in setOf("douleur", "douleurs", "blessure", "blessures", "restriction") }
            val ignored = setOf("je", "j", "ma", "mon", "mes", "le", "la", "les", "l", "de", "du", "des", "a", "au", "aux", "en", "et", "un", "une", "d", "est", "sont", "depuis", "pour", "sur", "dans", "avec", "moi", "mes", "retrouve", "montre", "historique", "derniers", "dernieres", "derniere", "derniere", "blessure", "blessures", "douleur", "douleurs", "restriction")
            val query = words.filterNot { it in ignored || it == year?.toString() }.map {
                when(it) { "course", "courses", "courir" -> "run"; "velo", "cyclisme" -> "bike"; "natation", "nager" -> "swim"; else -> it }
            }.joinToString(" ")
            return MemoryQuery(query,
                kinds = if (pain) setOf("pain") else MemoryQuery().kinds,
                from = year?.let { java.time.LocalDate.of(it,1,1).atStartOfDay(zone).toInstant().toEpochMilli() } ?: -62135596800000L,
                until = year?.let { java.time.LocalDate.of(it+1,1,1).atStartOfDay(zone).toInstant().toEpochMilli()-1 } ?: 253402300799999L)
        }
    }
}

@Serializable
data class AssistantTurn(val id: String, val conversation: String, val at: Long,
    val userText: String, val answer: String, val model: String,
    val evidenceIds: List<String> = emptyList(), val confirmed: Boolean = false)
