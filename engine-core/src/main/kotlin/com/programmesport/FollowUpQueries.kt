package com.programmesport

/**
 * Answers a narrow but real class of conversational follow-up without the local model.
 *
 * Reported after 0.34 (retour de recette Galaxy) : "si actuellement je suis à 6 min/km, combien
 * de temps me faudrait-il à ton avis pour atteindre cet objectif ?" was not understood, because
 * `AssistantIntake.parse` is stateless — it reads one sentence, never what was said before
 * (`docs/DIAGNOSTIC-RECETTE-0.33.md`, and the 0.34 recette confirms the model path this would
 * otherwise need does not reliably run on device). "Cet objectif" is resolved from domain state
 * — the most recently touched running goal — rather than by re-reading conversation text: state
 * is exact, text mining is not, and this keeps the answer correct even when a conversation is
 * reopened days later.
 *
 * Deliberately generic, per the règle normative d'extensibilité (DECISIONS.md, 2026-09-18) : any
 * plausible running pace, any phrasing that asks a duration about "the" goal, resolves the same
 * way. The reported sentence is one test case, never the boundary of what this recognises.
 *
 * The answer is arithmetic, not a forecast: how long the goal's distance takes *at the pace
 * stated*, compared with the goal's target. It never predicts how long training would take to
 * close the gap — that would invent a probability the product's own invariants forbid
 * (HANDOFF.md, "sans inventer une probabilité de réussite").
 */
object FollowUpQueries {
    private val asksDuration = Regex(
        "combien\\s+de\\s+temps|quel\\s+(?:serait\\s+le\\s+)?d[ée]lai|quel\\s+temps",
        RegexOption.IGNORE_CASE,
    )

    /** "cet objectif", "l'objectif", "y arriver", "l'atteindre", etc. — not a named goal, which
     *  `AssistantIntake`'s existing `GoalUpdate` matching already handles by name. */
    private val referencesGoal = Regex(
        "cet\\s+objectif|l['’]objectif|\\by\\s+arriver\\b|\\by\\s+parvenir\\b|le\\s+rejoindre|" +
            "l['’]atteindre|atteindre\\s+(?:ça|ca|cela|ce\\s+but)",
        RegexOption.IGNORE_CASE,
    )

    /** "6 min/km", "6:00/km", "6 minutes par kilomètre". Bounded to a plausible human running
     *  pace (2:00–30:00/km) so an unrelated "X/km" mention elsewhere is not misread as a pace. */
    private val currentPace = Regex(
        "(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:min(?:ute)?s?)?\\s*(?:/|par)\\s*k(?:ilo)?m",
        RegexOption.IGNORE_CASE,
    )
    private const val MIN_PACE_SECONDS = 120
    private const val MAX_PACE_SECONDS = 1800

    data class Answer(val goalId: String?, val sentence: String)

    fun resolve(text: String, pack: Pack, goals: List<Goal>): Answer? {
        if (!asksDuration.containsMatchIn(text) || !referencesGoal.containsMatchIn(text)) return null
        val match = currentPace.find(text) ?: return null
        val minutes = match.groupValues[1].toIntOrNull() ?: return null
        val seconds = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        if (seconds !in 0..59) return null
        val currentSecondsPerKm = minutes * 60 + seconds
        if (currentSecondsPerKm !in MIN_PACE_SECONDS..MAX_PACE_SECONDS) return null

        val goal = mostRecentRunningGoal(pack, goals)
            ?: return Answer(null, "Je ne vois pas d'objectif de course actif auquel rattacher cette allure : " +
                "précisez lequel, ou créez-en un.")
        val distanceM = distanceOf(pack, goal)
            ?: return Answer(null, "Je ne retrouve pas la distance de « ${goal.name} » : ouvrez sa fiche pour vérifier.")

        val km = formatKm(distanceM)
        val currentSeconds = distanceM / 1000.0 * currentSecondsPerKm
        val sentence = buildString {
            append("À votre allure actuelle de ${RunningGoals.paceLabel(currentSecondsPerKm.toDouble())}, ")
            append("$km prendrait environ ${RunningGoals.durationLabel(currentSeconds)}")
            val target = goal.target?.takeIf { goal.unit == "s" }
            if (target != null) {
                val targetPace = target / (distanceM / 1000.0)
                append(", contre ${RunningGoals.durationLabel(target)} visé pour « ${goal.name} » " +
                    "(allure cible ${RunningGoals.paceLabel(targetPace)}).")
                val gap = currentSecondsPerKm - targetPace
                append(
                    if (gap > 1.0) " Il reste environ ${gapLabel(gap)} par kilomètre à gagner par rapport à cette allure cible."
                    else " Vous êtes déjà à l'allure cible ou plus rapide sur cette base."
                )
            } else {
                append(". Cet objectif n'a pas encore de chrono cible pour comparer une allure.")
            }
            append(" Consultez la feuille de route de cet objectif pour la progression détaillée.")
        }
        return Answer(goal.id, sentence)
    }

    private fun mostRecentRunningGoal(pack: Pack, goals: List<Goal>): Goal? =
        goals.filter { it.status == GoalStatus.ACTIVE && distanceOf(pack, it) != null }
            .maxByOrNull { it.modified }

    private fun distanceOf(pack: Pack, goal: Goal): Double? =
        RunningGoals.customDistance(goal) ?: RunningGoals.protocol(pack, goal)?.guided?.distanceM

    private fun formatKm(distanceM: Double): String {
        val km = java.math.BigDecimal.valueOf(distanceM / 1000).stripTrailingZeros().toPlainString().replace('.', ',')
        return "$km km"
    }

    private fun gapLabel(gapSecondsPerKm: Double): String {
        val rounded = Math.round(gapSecondsPerKm).toInt()
        return if (rounded < 60) "$rounded s" else "${rounded / 60} min ${rounded % 60} s".replace(" 0 s", "")
    }
}
