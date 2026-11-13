package com.programmesport.experience.training

import com.programmesport.HumanDuration
import com.programmesport.LoadKind
import java.math.BigDecimal

/** Bounded keyboard/recognized text → a complete preview only. Never a journal command. */
object SetResultPhrase {
    private const val NUMBER = """\d{1,6}(?:[,.]\d{1,3})?"""
    private fun syntax(value: String) = Regex(value, RegexOption.IGNORE_CASE)
    // «8 à 60 kg», «8 x 60», «8×60kg» : la charge suit toujours le nombre de répétitions.
    private val pair = syntax("""^(\d{1,3})\s*(?:répétitions?|reps?)?(?:\s+à\s+|\s*[x×]\s*)($NUMBER)\s*(?:kg)?$""")
    // «10 au poids du corps», «10 reps PDC» : seulement pour une charge déjà au poids du corps.
    private val bodyweight = syntax("""^(\d{1,3})\s*(?:répétitions?|reps?)?\s+(?:au\s+poids\s+du\s+corps|pdc)$""")
    // «… @8» : notation courante du RPE en fin de phrase, relue comme la clause «RPE 8».
    private val atRpe = Regex("""\s*@\s*($NUMBER)\s*$""")
    private val repetitions = syntax("""^(\d{1,3})\s*(?:répétitions?|reps?)$""")
    private val duration = syntax("""^(?:durée\s*)?($NUMBER)\s*(s|sec|secondes?|min|minutes?)$""")
    private val distance = syntax("""^(?:distance\s*)?($NUMBER)\s*(m|mètres?|km|kilomètres?)$""")
    private val rpe = syntax("""^RPE\s*($NUMBER)$""")
    private val rir = syntax("""^RIR\s*(\d{1,2})$""")
    private val rest = syntax("""^repos\s*($NUMBER)\s*(s|sec|secondes?|min|minutes?)$""")
    // A decimal comma is never a separator. Every following clause has a named/unit-bearing field.
    private val separator = Regex("""\s*[;,]\s*(?=[A-Za-zÀ-ÿ])""")
    private fun decimal(text: String) = text.replace(',', '.').toBigDecimalOrNull()
    private fun seconds(value: String, unit: String, minimum: Int): Int? = runCatching {
        val amount = decimal(value) ?: return null
        val scaled = if (unit.startsWith("min", true)) amount.multiply(BigDecimal(60)) else amount
        scaled.intValueExact().takeIf { it in minimum..86_400 }
    }.getOrNull()

    /** Existing fields supply dimensions and physical conventions; words never choose equipment. */
    fun preview(draft: SetDraft, text: String): SetDraft? {
        if (text.length !in 1..300 || draft.load.kind == LoadKind.EQUIPMENT_UNKNOWN) return null
        val normalized = text.trim().let { t -> atRpe.find(t)?.let { t.substring(0, it.range.first) + ", RPE " + it.groupValues[1] } ?: t }
        val clauses = separator.split(normalized)
        if (clauses.size !in 1..5 || clauses.any { it.isBlank() }) return null
        var next = draft
        val seen = mutableSetOf<String>()
        fun claim(key: String) = seen.add(key)
        fun hasReps() = draft.reps != null
        fun hasSeconds() = draft.seconds != null || draft.targetSeconds != null
        fun hasDistance() = draft.distanceM != null || draft.targetDistanceM != null
        for ((index, raw) in clauses.withIndex()) {
            val clause = raw.trim()
            val pairMatch = pair.matchEntire(clause)
            val repsMatch = repetitions.matchEntire(clause)
            val durationMatch = duration.matchEntire(clause)
            val distanceMatch = distance.matchEntire(clause)
            when {
                index == 0 && pairMatch != null -> {
                    if (!hasReps() || !draft.loadAdjustable || !claim("reps") || !claim("load")) return null
                    val reps = pairMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 } ?: return null
                    val kg = decimal(pairMatch.groupValues[2])?.toDouble()?.takeIf { it.isFinite() && it >= 0 } ?: return null
                    next = next.copy(reps = reps, load = next.load.copy(kg = kg), loadFromPrevious = false)
                }
                index == 0 && bodyweight.matches(clause) -> {
                    if (!hasReps() || draft.load.kind != LoadKind.BODYWEIGHT || !claim("reps")) return null
                    val reps = requireNotNull(bodyweight.matchEntire(clause)).groupValues[1].toIntOrNull()?.takeIf { it in 1..999 } ?: return null
                    next = next.copy(reps = reps)
                }
                index == 0 && repsMatch != null -> {
                    if (!hasReps() || !claim("reps")) return null
                    val reps = repsMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 } ?: return null
                    next = next.copy(reps = reps)
                }
                durationMatch != null -> {
                    if (!hasSeconds() || !claim("duration")) return null
                    // Secondary dose clauses must name their dimension, not introduce loose numbers.
                    if (index > 0 && !clause.startsWith("durée", true)) return null
                    val value = seconds(durationMatch.groupValues[1], durationMatch.groupValues[2], 1) ?: return null
                    next = next.copy(seconds = value)
                }
                distanceMatch != null -> {
                    if (!hasDistance() || !claim("distance")) return null
                    if (index > 0 && !clause.startsWith("distance", true)) return null
                    val unit = distanceMatch.groupValues[2]
                    val value = decimal(distanceMatch.groupValues[1])?.let {
                        if (unit.startsWith("k", true)) it.multiply(BigDecimal(1000)) else it
                    }?.toDouble()?.takeIf { it.isFinite() && it > 0 && it <= 1_000_000.0 } ?: return null
                    next = next.copy(distanceM = value)
                }
                index > 0 && rpe.matches(clause) -> {
                    if (!draft.effortApplies || !claim("effort")) return null
                    val value = decimal(requireNotNull(rpe.matchEntire(clause)).groupValues[1])?.toDouble()
                        ?.takeIf { it.isFinite() && it in 0.0..10.0 } ?: return null
                    next = next.copy(rpe = value, rir = null)
                }
                index > 0 && rir.matches(clause) -> {
                    if (!draft.effortApplies || next.reps == null || !claim("effort")) return null
                    val value = requireNotNull(rir.matchEntire(clause)).groupValues[1].toIntOrNull()?.takeIf { it in 0..10 } ?: return null
                    next = next.copy(rir = value, rpe = null)
                }
                index > 0 && rest.matches(clause) -> {
                    if (!claim("rest")) return null
                    val match = requireNotNull(rest.matchEntire(clause))
                    val value = seconds(match.groupValues[1], match.groupValues[2], 0) ?: return null
                    next = next.copy(realRest = value)
                }
                else -> return null
            }
        }
        if (next.rpe != null && next.rir != null) return null
        return next.takeIf { it.blockerFr == null && it.load.valid() && it.build("phrase-preview", 0L) != null }
    }

    /** Every persisted value is visible, including retained values and explicit unknowns. */
    fun reviewFr(draft: SetDraft): List<String> = listOf(
        "Série ${draft.ordinal} · ${if (draft.perSide) "quantités par côté" else "quantités pour la série"}.",
        "Répétitions : ${draft.reps?.toString() ?: "inconnues"}.",
        "Durée effectuée : ${draft.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) } ?: "inconnue"}.",
        "Distance effectuée : ${draft.distanceM?.let { "${recordedNumberFr(it)} m" } ?: "inconnue"}.",
        "Charge : ${recordedLoadFr(draft.load)}.",
        "RPE : ${draft.rpe?.let(::recordedNumberFr) ?: "inconnu"} · RIR : ${draft.rir?.toString() ?: "inconnu"}.",
        "Repos réellement effectué avant cette série : ${draft.realRest?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) } ?: "inconnu"}.",
        "Technique : ${when (draft.technique) { true -> "correcte déclarée"; false -> "dégradée déclarée"; null -> "inconnue" }} · contexte : ${draft.context}.",
    )
}
