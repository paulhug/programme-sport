package com.programmesport.adaptive

import com.programmesport.experience.training.SessionReport

/** Une lecture du bilan rendu : aucun chiffre ni ajustement n'est confié au modèle. */
internal data class SessionReviewReading(val leadFr: String, val factsFr: List<String>, val highlightsFr: List<String>)

internal fun sessionReviewFacts(report: SessionReport): SessionReviewReading {
    val lead = "Séries validées : ${report.totals.setsDone} sur ${report.totals.setsPlanned} prévues dans la séance actuelle."
    val deviations = report.lines.flatMap { line ->
        line.sets.mapNotNull { set -> set.deltaFr?.let {
            "${line.nameFr}, série ${set.ordinal} : ${set.actualFr}. $it."
        } }
    }
    val highlights = if (deviations.isNotEmpty()) deviations.take(3) else report.lines.mapNotNull { line ->
        line.sets.lastOrNull()?.let { set -> "${line.nameFr}, dernière série validée : ${set.actualFr}." }
    }.take(3)
    val facts = listOf(report.outcomeFr, lead, report.durationFr) +
        report.lines.filter { it.sets.isNotEmpty() }.take(3).map { line ->
            "${line.nameFr} — prévu : ${line.plannedFr}. Validé : " +
                line.sets.joinToString(" ; ") { "série ${it.ordinal} : ${it.actualFr}" }
        } + highlights + report.changesFr + report.interruptionsFr
    return SessionReviewReading(lead, facts, highlights)
}

/** Source-backed ambition facts are projected separately from local presentation and body context. */
internal fun sessionReviewFacts(report: SessionReport,
    contributions: com.programmesport.programme.SessionAmbitionContributions.Reading?,
    healthAllowed: Boolean): SessionReviewReading {
    val base = sessionReviewFacts(report)
    return base.copy(factsFr = base.factsFr + contributions?.modelFacts(healthAllowed).orEmpty())
}
