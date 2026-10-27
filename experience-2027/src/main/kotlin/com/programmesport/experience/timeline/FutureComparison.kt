package com.programmesport.experience.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * P6 — comparer plusieurs avenirs sans les confondre avec les faits. Une lecture ([FutureArm], remplie par Codex depuis
 * le simulateur d'Oki1) est rangée en semaines ; deux lectures se comparent semaine par semaine, et **chaque écart
 * dit sa cause** à partir des données mêmes : séance retirée ou ajoutée, statut d'objectif qui change, calendrier lu
 * autrement, hypothèse refusée. Rien n'est extrapolé : une lecture refusée ou non calendaire n'a aucune barre.
 */
enum class FutureState(val labelFr: String) {
    DONE("Accompli"), PLANNED("Prévu"), PROPOSED("Proposé"), HYPOTHESIS("Sous hypothèse"), NOT_COMPUTABLE("Non calculable"),
}

data class ArmWeek(val start: LocalDate, val plannedSeconds: Long, val proposedSeconds: Long, val planned: Int, val proposed: Int) {
    val totalSeconds get() = plannedSeconds + proposedSeconds
}

data class ArmReading(
    val arm: FutureArm,
    val weeks: List<ArmWeek>,
    /** Faux quand l'hypothèse est refusée ou qu'aucune séance datée n'est lisible : on ne dessine rien. */
    val computable: Boolean,
    val conditionalCount: Int,
    val conditionalMinutes: Int,
)

enum class DivergenceKind { REMOVED, ADDED, GOAL, CALENDAR, CONDITIONAL, REFUSED }

data class Divergence(val kind: DivergenceKind, val textFr: String, val day: LocalDate? = null)

data class FutureComparisonScene(val base: ArmReading, val alt: ArmReading, val weeks: List<LocalDate>, val divergences: List<Divergence>) {
    val identical: Boolean get() = divergences.isEmpty()
}

object FutureComparison {
    private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
    private fun week(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun read(arm: FutureArm): ArmReading {
        val weeks = arm.dated.groupBy { week(it.day) }.toSortedMap().map { (start, evs) ->
            val p = evs.filter { it.nature == Nature.PLANNED }; val q = evs.filter { it.nature == Nature.PROPOSED }
            ArmWeek(start, p.sumOf { it.seconds ?: 0 }, q.sumOf { it.seconds ?: 0 }, p.size, q.size)
        }
        return ArmReading(arm, weeks, arm.refusedFr == null && arm.dated.isNotEmpty(), arm.conditional.size, arm.conditional.sumOf { it.second })
    }

    fun compare(base: FutureArm, alt: FutureArm): FutureComparisonScene {
        val b = read(base); val a = read(alt)
        val out = mutableListOf<Divergence>()
        alt.refusedFr?.let { out += Divergence(DivergenceKind.REFUSED, "Hypothèse refusée : $it") }
        if (alt.refusedFr == null) {
            fun key(e: TimelineEvent) = Triple(e.day, e.titleFr, e.nature)
            val baseKeys = base.dated.associateBy(::key); val altKeys = alt.dated.associateBy(::key)
            (baseKeys.keys - altKeys.keys).sortedBy { it.first }.forEach { k ->
                out += Divergence(DivergenceKind.REMOVED, "Retiré : ${k.second} (${k.third.labelFr.lowercase()}), ${SHORT.format(k.first)}", k.first)
            }
            (altKeys.keys - baseKeys.keys).sortedBy { it.first }.forEach { k ->
                out += Divergence(DivergenceKind.ADDED, "Ajouté : ${k.second} (${k.third.labelFr.lowercase()}), ${SHORT.format(k.first)}", k.first)
            }
            val goalsBase = base.goalsFr.toMap()
            alt.goalsFr.forEach { (goal, status) ->
                val before = goalsBase[goal]
                if (before != null && before != status) out += Divergence(DivergenceKind.GOAL, "$goal : $before → $status")
            }
            if (base.calendarFr != alt.calendarFr) out += Divergence(DivergenceKind.CALENDAR, "Calendrier lu autrement : ${alt.calendarFr}")
            if (b.conditionalCount != a.conditionalCount) out += Divergence(DivergenceKind.CONDITIONAL,
                "Propositions sans date : ${b.conditionalCount} → ${a.conditionalCount}")
        }
        val weeks = (b.weeks.map { it.start } + a.weeks.map { it.start }).distinct().sorted()
        return FutureComparisonScene(b, a, weeks, out)
    }
}
