package com.programmesport.chemin.c4

import com.programmesport.*
import java.time.LocalDate
import java.time.ZoneId

/** Admission only for D49's reference-free marathon base. Never resizes or creates a plan. */
internal object D49MarathonAdmission {
    private const val WINDOW=28L*86_400_000L
    fun applies(offer:MethodOffer,facts:PathFacts):Boolean {
        if (offer.method?.selection?.conditions?.get("protocol")!="run_marathon_42195") return false
        val protocol=facts.pack.tests.singleOrNull {it.id=="run_marathon_42195"} ?: return false
        return facts.journal.tests.none {it.at in (facts.at-WINDOW+1)..facts.at && RunningGoals.eligible(protocol,it,facts.at)} &&
            offer.plans.all {it.id.startsWith("custom-running-easy-") || it.id.startsWith("custom-running-support-")}
    }
    private fun seconds(plan:Plan):Long? {
        val run=plan.steps.filter {it.exercise=="run"}
        if (run.isEmpty()) return 0
        if (run.any {it.sets<=0 || it.seconds?.let {s->s>0}!=true}) return null
        return run.sumOf {it.seconds!!.toLong()*it.sets}.takeIf {it in 1..86_400}
    }
    fun blockers(plan:Plan,facts:PathFacts,day:LocalDate,
        otherProposals:List<Pair<LocalDate,Plan>> = emptyList()):List<String> {
        val dose=seconds(plan) ?: return listOf("Volume de course proposé inconnu : aucune marge hebdomadaire supposée.")
        if (dose==0L) return emptyList() // Existing support/mobility does not invent running volume.
        val input=facts.journal.input
        val zone=runCatching {ZoneId.of(input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)}.getOrNull()
            ?: return listOf("Fuseau déclaré invalide : aucun volume hebdomadaire supposé.")
        val at=CivilInstant.startOfDay(day,zone)
        val week=UltraRunning.week(at,zone)
        val actual=UltraRunning.actualRuns(input,facts.at)
        val current=actual.filter {UltraRunning.week(it.first.at,zone)==week}
        val ids=current.map {it.first.id}.toSet()
        if (input.activities.any {it.sport=="run" && ActivityFacts.isObserved(it) && it.at<=facts.at &&
                UltraRunning.week(it.at,zone)==week && it.id !in ids})
            return listOf("Volume réellement couru cette semaine inconnu ou non vérifié : aucune marge supposée.")
        val planned=input.activities.filter {it.sport=="run" && it.state==ActivityState.PLANNED && UltraRunning.week(it.at,zone)==week}
            .map {it to if (it.reviewState==ReviewState.VERIFIED && it.conflicts.isEmpty()) UltraRunning.plannedRunningSeconds(it) else null}
        if (planned.any {it.second==null} || planned.groupBy {it.first.id}.values.any {it.distinct().size>1})
            return listOf("Volume d’une course prévue inconnu : aucune marge hebdomadaire supposée.")
        val distinctPlanned=planned.distinctBy {it.first.id}
        val known=current.sumOf {it.second}+distinctPlanned.sumOf {it.second!!}
        val completed=actual.filter {UltraRunning.week(it.first.at,zone)<UltraRunning.week(facts.at,zone)}
        val prior=completed.filter {UltraRunning.week(it.first.at,zone) in week.minusWeeks(3)..week.minusWeeks(1)}
        // Only weeks already completed at facts.at can establish the baseline, including
        // when evaluating a future envelope. An incomplete current week is never promoted.
        val reference=UltraRunning.bestPreviousWeeklySeconds(input.copy(activities=completed.map {it.first}),at,zone)
        val suggestions=otherProposals.filter {UltraRunning.week(CivilInstant.startOfDay(it.first,zone),zone)==week}
            .map {seconds(it.second)}
        if (suggestions.any {it==null}) return listOf("Volume proposé inconnu dans le ledger commun.")
        if (reference!=null && known+suggestions.sumOf {it!!}+dose>reference*110/100)
            return listOf("Le volume total de course dépasserait +10 % de la meilleure des trois semaines réellement faites.")
        // D43 explicitly keeps the existing aerobic base when no previous week establishes a reference.
        // No numeric ceiling is invented in that case. Long-run guards still apply.
        if (dose>=UltraRunning.LONG_MIN_SECONDS) {
            val longUsed=current.filter {UltraRunning.longRunVolume(it.first,it.second)}.sumOf {it.second}+
                distinctPlanned.filter {UltraRunning.longRunVolume(it.first,it.second!!)}.sumOf {it.second!!}+
                suggestions.filterNotNull().filter {it>=UltraRunning.LONG_MIN_SECONDS}.sum()
            val previousLong=prior.filter {UltraRunning.week(it.first.at,zone)==week.minusWeeks(1) &&
                UltraRunning.longRunVolume(it.first,it.second)}.sumOf {it.second}
            if (dose>UltraRunning.MAX_SECONDS || longUsed+dose>previousLong+UltraRunning.WEEKLY_INCREMENT_SECONDS)
                return listOf("La sortie longue dépasserait la progression de 15 min ou le plafond de 4 h.")
            // Other suggestions cannot provide hypothetical support for this ratio.
            if ((longUsed+dose)*100>(known+dose)*40)
                return listOf("La sortie longue dépasserait 40 % du volume de course réellement connu et prévu.")
        }
        return emptyList()
    }
}
