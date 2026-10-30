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

enum class DivergenceKind { REMOVED, ADDED, MODIFIED, GOAL, CALENDAR, CONDITIONAL, REFUSED, BUDGET, DEADLINE }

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
            fun key(e: TimelineEvent):Triple<Long,String,Nature> {
                val source=when(val ref=e.ref) {is TimelineRef.PlannedRef->ref.engagementId;is TimelineRef.ProposalRef->ref.planId ?: e.id;else->e.id}
                return Triple(e.at,"${e.day}:$source",e.nature)
            }
            val baseKeys = base.dated.associateBy(::key); val altKeys = alt.dated.associateBy(::key)
            (baseKeys.keys - altKeys.keys).sortedBy { it.first }.forEach { k ->
                out += Divergence(DivergenceKind.REMOVED, "Retiré : ${baseKeys.getValue(k).titleFr} (${k.third.labelFr.lowercase()}), ${SHORT.format(baseKeys.getValue(k).day)}", baseKeys.getValue(k).day)
            }
            (altKeys.keys - baseKeys.keys).sortedBy { it.first }.forEach { k ->
                out += Divergence(DivergenceKind.ADDED, "Ajouté : ${altKeys.getValue(k).titleFr} (${k.third.labelFr.lowercase()}), ${SHORT.format(altKeys.getValue(k).day)}", altKeys.getValue(k).day)
            }
            (baseKeys.keys intersect altKeys.keys).forEach { k ->
                val before=baseKeys.getValue(k);val after=altKeys.getValue(k)
                if(before.seconds!=after.seconds) out+=Divergence(DivergenceKind.MODIFIED,
                    "Dose prévue · ${after.titleFr} : ${before.seconds?.let(LifeTimeline::durationFr) ?: "inconnue"} → ${after.seconds?.let(LifeTimeline::durationFr) ?: "inconnue"}",after.day)
            }
            if(base.calendarGapFr!=alt.calendarGapFr) alt.calendarGapFr?.let {out+=Divergence(DivergenceKind.CALENDAR,it)}
            if(base.declaredWeeklyMinutes!=alt.declaredWeeklyMinutes)out+=Divergence(DivergenceKind.BUDGET,
                "Minutes hebdomadaires déclarées : ${base.declaredWeeklyMinutes?.toString() ?: "non renseignées"} → ${alt.declaredWeeklyMinutes?.toString() ?: "non renseignées"}. Source : WeeklyBudgets ; pas un volume réalisé.")
            if(base.declaredMinutesByDay!=alt.declaredMinutesByDay) {
                fun days(value:Map<Int,Int>?):String=value?.toSortedMap()?.entries?.joinToString { (day,minutes)->
                    "${DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.FULL,Locale.FRENCH)} $minutes min"
                } ?: "non renseignée"
                out+=Divergence(DivergenceKind.BUDGET,
                    "Répartition hebdomadaire déclarée : ${days(base.declaredMinutesByDay)} → ${days(alt.declaredMinutesByDay)}. Les jours absents restent inconnus. Source : WeeklyBudgets.")
            }
            val beforeDeadlines=base.deadlines.associateBy {it.id}
            alt.deadlines.forEach {d->
                val old=beforeDeadlines[d.id]
                if(old!=null && old.day!=d.day)out+=Divergence(DivergenceKind.DEADLINE,
                    "${d.name} : échéance déclarée ${old.day} → ${d.day}. Aucune réussite garantie. Source : TrajectoryLongHorizon.")
            }
            val goalsBase = base.goalsFr.toMap()
            alt.goalsFr.forEach { (goal, status) ->
                val before = goalsBase[goal]
                if (before != null && before != status) out += Divergence(DivergenceKind.GOAL, "$goal : $before → $status")
            }
            if (base.calendarFr != alt.calendarFr) out += Divergence(DivergenceKind.CALENDAR, "Calendrier lu autrement : ${alt.calendarFr}")
            if (b.conditionalCount != a.conditionalCount) out += Divergence(DivergenceKind.CONDITIONAL,
                "Propositions sans date : ${b.conditionalCount} → ${a.conditionalCount}")
            else if(base.conditional.groupingBy {it}.eachCount()!=alt.conditional.groupingBy {it}.eachCount()) out+=Divergence(DivergenceKind.CONDITIONAL,
                "Propositions sans date modifiées : ${base.conditional.joinToString { "${it.first} (${it.second} min)" }} → ${alt.conditional.joinToString { "${it.first} (${it.second} min)" }}")
        }
        val occupied=(b.weeks.map {it.start}+a.weeks.map {it.start}).distinct().sorted()
        val weeks=if(occupied.isEmpty())emptyList() else generateSequence(occupied.first()) {it.plusWeeks(1)}
            .takeWhile {it<=occupied.last()}.toList()
        return FutureComparisonScene(b, a, weeks, out)
    }
}
