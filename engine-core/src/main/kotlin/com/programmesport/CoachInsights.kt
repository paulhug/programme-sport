package com.programmesport

data class CoachQualityNeed(val quality: Quality, val state: QualityState, val goalNames: List<String>, val status: String)
data class GoalRevision(val event: String, val recorded: Long, val goal: Goal, val changes: List<String>, val deleted: Boolean)

object CoachInsights {
    fun needs(pack:Pack,input:Input,trajectory:CoachTrajectory,now:Long):List<CoachQualityNeed> = pack.qualities.map { q ->
        val state=trajectory.qualities.getValue(q.id)
        val goals=Coach.focusedGoals(input).filter { it.quality==q.id || it.exerciseTarget?.let {s->q.id in pack.exercises.find {it.id==s.exercise}?.transfers.orEmpty()}==true }
        val blocked=state.hardAt?.let { now-it < q.hardHours*3600000 }==true || state.fatigue >= pack.policy.maxFatigue
        CoachQualityNeed(q,state,goals.map {it.name},when {
            blocked -> "Récupération prioritaire selon le modèle"
            state.last==null -> "Référence significative à construire"
            state.opportunities>=pack.policy.antiStarvation -> "Qualité à ne pas laisser de côté"
            state.urgency>=pack.policy.urgent -> "Besoin à traiter"
            else -> "Entretien à suivre"
        })
    }.sortedWith(compareByDescending<CoachQualityNeed> {it.goalNames.isNotEmpty()}.thenByDescending {it.state.urgency}.thenBy {it.quality.id})

    fun changes(input:Input,tests:List<TestResult>,now:Long,revisions:List<Entry> = emptyList(),sportNames:Map<String,String> = emptyMap()):List<String> {
        val last=input.decisions.filter {it.applied && it.at<=now}.maxWithOrNull(compareBy<Decision>{it.at}.thenBy {it.id})
            ?: return listOf("Aucune séance commencée ne fournit encore de point de comparaison pour le recalcul.")
        return buildList {
            val activity=input.activities.filter {it.at<=now && it.id !in last.evidence}.distinctBy {it.id}
            if(activity.isNotEmpty()) add("${activity.size} activité(s) présente(s) depuis les données de la dernière décision, dont ${activity.map {sportNames[it.sport] ?: it.sport}.distinct().joinToString()}. Les contributions ont été réévaluées.")
            val corrected=revisions.filter {it.kind=="activity" && it.entity in last.evidence && it.recorded>last.at && it.recorded<=now}.map {it.entity}.distinct().size
            if(corrected>0) add("$corrected activité(s) déjà connue(s) a/ont une révision enregistrée depuis la dernière décision. Le réalisé corrigé est pris en compte.")
            val missing=last.evidence.toSet()-input.activities.map {it.id}.toSet()
            if(missing.isNotEmpty()) add("${missing.size} activité(s) utilisée(s) dans la décision précédente n’est/ne sont plus présente(s) dans le journal visible.")
            val changedGoals=revisions.filter {it.kind=="goal" && it.recorded>last.at && it.recorded<=now}.map {it.entity}.toSet()
            val goals=input.goals.count {(it.modified>last.at && it.modified<=now) || it.id in changedGoals}
            if(goals>0) add("$goals objectif(s) créé(s) ou modifié(s) depuis cette décision.")
            if(input.pain.any {it.at>last.at && it.at<=now}) add("Un signalement corporel plus récent est pris en compte dans les restrictions.")
            if(tests.any {it.at>last.at && it.at<=now}) add("Un résultat de test plus récent est disponible ; sa comparabilité est vérifiée avant usage.")
            if(input.decisions.any {it.deferredPlan!=null && it.at>last.at && it.at<=now}) add("Une proposition a été refusée depuis cette décision ; aucun rattrapage n’a été ajouté.")
            if(isEmpty()) add("Aucun nouvel événement de ces catégories depuis la dernière décision. L’ancienneté des références et la récupération continuent d’être vérifiées.")
            add("Ce relevé décrit les données actuelles comparées à la décision précédente ; il ne prouve pas qu’un événement isolé explique à lui seul chaque changement.")
        }
    }

    fun goalHistory(entries:List<Entry>):List<GoalRevision> {
        require(entries.filter {it.kind=="goal"}.map {it.entity}.distinct().size<=1) {"Un seul objectif par historique."}
        val ordered=entries.filter {it.kind=="goal"}.sortedWith(compareBy<Entry>{it.recorded}.thenBy{it.id})
        return ordered.mapIndexedNotNull { index,e ->
            val before=ordered.getOrNull(index-1)?.let {runCatching{Codec.json.decodeFromString<Goal>(it.payload)}.getOrNull()}
            val goal=if(e.deleted) before else runCatching {Codec.json.decodeFromString<Goal>(e.payload)}.getOrNull()
            if(goal==null) return@mapIndexedNotNull null
            val changes=buildList {
                if(before==null) add("Première révision affichée")
                else {
                    if(goal.name!=before.name) add("Nom modifié")
                    if(goal.target!=before.target || goal.unit!=before.unit || goal.exerciseTarget!=before.exerciseTarget || goal.metric!=before.metric) add("Cible ou définition modifiée")
                    if(goal.deadline!=before.deadline) add("Échéance modifiée")
                    if(goal.priority!=before.priority) add("Priorité modifiée")
                    if(goal.status!=before.status) add("Statut modifié")
                    if(goal.baseline!=before.baseline || goal.baselineAt!=before.baselineAt) add("Référence déclarée modifiée")
                    if(goal.notes!=before.notes) add("Notes modifiées")
                }
                if(e.deleted) add("Objectif supprimé de l’affichage")
                if(isEmpty()) add("Révision conservée, sans changement de ces champs")
            }
            GoalRevision(e.id,e.recorded,goal,changes,e.deleted)
        }.reversed()
    }
}
