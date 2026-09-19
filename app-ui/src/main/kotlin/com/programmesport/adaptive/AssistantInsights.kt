package com.programmesport.adaptive

import com.programmesport.*

internal data class AssistantInsight(val specialist: AssistantSpecialist, val title: String,
    val lines: List<String>, val evidence: List<String> = emptyList())

/** Specialists read the same canonical snapshot and reuse engine rules; no model prescriptions. */
internal fun assistantInsights(state:Snapshot,pack:Pack,interpretation:AssistantInterpretation,
    analysis:CoachTrajectory?,now:Long):List<AssistantInsight> = buildList {
    val requested=interpretation.specialists
    val input=state.input(pack)
    if(AssistantSpecialist.HEALTH in requested) {
        val active=state.pain.filter {it.at<=now && it.status!="resolved" && (it.until==null || it.until!!>now)}
        add(AssistantInsight(AssistantSpecialist.HEALTH,"Santé · faits déclarés",
            if(active.isEmpty()) listOf("Aucune douleur active enregistrée. Cela ne prouve pas l’absence de douleur ou de risque.")
            else active.take(12).map {"${BodyLocation.zones[it.zone] ?: it.zone} · ${it.side} · ${it.intensity?.let {n->"$n/10"} ?: "intensité inconnue"}"}+
                if(active.any {it.redFlag}) listOf("Signal d’alerte enregistré : effort suspendu. Consultez l’orientation affichée dans le suivi des douleurs.") else listOf("Aucun diagnostic déduit. Les restrictions enregistrées restent appliquées."),
            active.take(12).map {it.id}))
    }
    if(AssistantSpecialist.PROGRAMS in requested) {
        val ids=interpretation.proposal.intents.filterIsInstance<AssistantIntent.GoalIdUpdate>().map {it.id}.toSet()
        val programIds=interpretation.proposal.intents.filterIsInstance<AssistantIntent.ProgramIdUpdate>().map {it.id}.toSet()
        val programs=state.goalPrograms.filter {it.id in programIds}
        val goals=state.goals.filter {(ids.isEmpty() || it.id in ids) && (programIds.isEmpty() || it.programId in programIds)}.take(12)
        add(AssistantInsight(AssistantSpecialist.PROGRAMS,"Programmes · état enregistré",programs.map {"${it.title} · ${when(it.status) {GoalProgramStatus.PAUSED -> "en pause";GoalProgramStatus.ACTIVE -> "actif";GoalProgramStatus.COMPLETE -> "terminé";GoalProgramStatus.ARCHIVED -> "archivé"}}"}+goals.map {goal ->
            val parent=state.goalPrograms.find {it.id==goal.programId}
            val resolved=parent?.let {GoalPrograms.resolve(it,goal)}
            "${goal.name} · ${goalLabel(goal.status)} · priorité ${ProgrammingPriority.from(resolved?.priority ?: goal.priority).label}"+
                (parent?.let {" · programme ${it.title}"} ?: " · indépendant")
        }.ifEmpty {listOf("Aucun objectif correspondant enregistré.")},goals.map {it.id}))
    }
    if(analysis!=null && AssistantSpecialist.RECOVERY in requested) {
        add(AssistantInsight(AssistantSpecialist.RECOVERY,"Récupération · modèle local",
            analysis.recovery.take(12).map {"${it.goal.name} · ${it.stage}. ${it.explanation}"}.ifEmpty {listOf("Aucun objectif actif pour construire une reprise spécifique.")},
            input.activities.filter {it.at<=now}.sortedByDescending {it.at}.take(8).map {it.id}))
    }
    if(analysis!=null && AssistantSpecialist.PROGRESS in requested) {
        val goals=Coach.focusedGoals(input).take(12)
        val reviews=goals.map {GoalProgress.analyze(pack,it,input,state.tests,state.observations,now)}
        add(AssistantInsight(AssistantSpecialist.PROGRESS,"Progression · résultats comparables",reviews.map {
            "${it.goal.name} · ${it.trend}. ${it.confidence}. ${it.explanation}"+
                (it.latest?.let {p->" Dernier résultat : ${number(p.value)} ${it.goal.unit}, ${date(p.at)}."} ?: " Aucun résultat comparable disponible.")
        }.ifEmpty {listOf("Aucun objectif actif à analyser.")},reviews.flatMap {it.facts.takeLast(3).map {fact->fact.evidence}}))
    }
    if(analysis!=null && AssistantSpecialist.MOBILITY in requested) {
        val mobility=analysis.sessions.flatMap {session -> session.plan.steps.filter {it.block==Block.MOBILITY}.map {session.plan.name to it}}
        add(AssistantInsight(AssistantSpecialist.MOBILITY,"Mobilité · blocs compatibles",
            mobility.distinctBy {it.second.exercise}.take(8).map { (plan,step) ->
                "${pack.exercises.find {it.id==step.exercise}?.fr ?: step.exercise} · dans « $plan ». Ouvrez la séance pour les consignes, quantités et restrictions."
            }.ifEmpty {listOf("Aucun bloc de mobilité compatible dans les séances retenues. Aucune dose supplémentaire inventée.")}))
    }
    if(AssistantSpecialist.PROVENANCE in requested) {
        val conflicts=state.activities.filter {it.reviewState==ReviewState.TO_REVIEW}
        add(AssistantInsight(AssistantSpecialist.PROVENANCE,"Provenance · journal canonique",listOf(
            "${conflicts.size} activité(s) avec des valeurs à arbitrer. Les valeurs incompatibles ne sont pas moyennées.",
            "Une observation importée et une activité canonique ne constituent pas deux séances. Les activités prévues n’alimentent pas les calculs."),conflicts.take(12).map {it.id}))
    }
}
