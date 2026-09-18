package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*
import kotlinx.coroutines.*

/** Each key owns its result: a cancelled computation cannot publish into a newer view. */
data class Computed<T>(val value:T?=null,val error:String?=null)
@Composable
fun <T> computed(vararg keys:Any?, calculate:()->T):Computed<T> {
    var result by remember(*keys) {mutableStateOf(Computed<T>())}
    LaunchedEffect(*keys) {
        // Own the UI continuation explicitly, including when hosted by a test dispatcher.
        withContext(Dispatchers.Main.immediate) {
            try { result=Computed(withContext(Dispatchers.Default) {calculate()}) }
            catch(e:CancellationException) {throw e}
            catch(e:Exception) {result=Computed(error="Calcul indisponible. Vos données sont conservées ; revenez dans cette vue pour réessayer.")}
        }
    }
    return result
}

@Composable
fun GoalDraftDialog(vm:AppModel,dismiss:()->Unit) {
    var text by rememberSaveable {mutableStateOf("")}
    var reviewed by rememberSaveable {mutableStateOf<String?>(null)}
    var stamp by rememberSaveable {mutableLongStateOf(0L)}
    val drafts=remember(reviewed,stamp) {reviewed?.let {GoalDrafts.parse(vm.pack,it,stamp)}.orEmpty()}
    FormDialog("Décrire mes objectifs",dismiss) {
        Empty("Assistant local à formulations limitées. Relisez les propositions avant de les enregistrer. Aucune donnée n’est envoyée et aucune capacité actuelle n’est déduite de vos cibles.")
        Empty("Exemples : 5 km en 18:00 avant le 01/04/2027 ; 15 tractions ; 70 pompes en 2 min ; améliorer mon grip. Séparez les objectifs par un point-virgule. Pour d’autres précisions, utilisez les formulaires.")
        Field("Mes objectifs en une phrase",text,{text=it.take(4000);reviewed=null})
        WideButton("Préparer les propositions",text.isNotBlank()) {stamp=System.currentTimeMillis();reviewed=text}
        drafts.forEachIndexed {index,d -> Panel("Proposition ${index+1}") {
            Text(d.original)
            d.issue?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            d.goal?.let {g ->
                if(g.name!=d.original) Text(g.name)
                Text(g.target?.let {"Cible : ${number(it)} ${g.unit}"} ?: "Amélioration sans cible chiffrée")
                g.exerciseTarget?.let { Text(it.load.label()+(it.windowSeconds?.let {s->" · fenêtre $s s"} ?: " · sans fenêtre chronométrée")) }
                Text(g.deadline?.let {"Échéance : ${GoalDates.display(it)}"} ?: "Sans échéance")
                Text("Statut après confirmation : actif · priorité MOYENNE")
            }
        } }
        if(drafts.isNotEmpty()) {
            if(drafts.any {it.goal==null}) Empty("Corrigez toutes les formulations avant confirmation ; aucun objectif de ce lot n’a été enregistré.")
            WideButton("Confirmer ces objectifs",drafts.all {it.goal!=null} && !vm.busy.collectAsState().value) {
                vm.confirmGoalDrafts(drafts.mapNotNull {it.goal},dismiss)
            }
        }
    }
}

@Composable
fun GoalHistoryDialog(vm:AppModel,goal:Goal,entries:List<Entry>,dismiss:()->Unit) {
    var history by remember(goal.id,entries) {mutableStateOf<List<GoalRevision>?>(null)}
    var error by remember(goal.id,entries) {mutableStateOf(false)}
    var requested by rememberSaveable(goal.id,entries.size) {mutableIntStateOf(20)}
    LaunchedEffect(goal.id,entries,requested) {
        withContext(Dispatchers.Main.immediate) {
            try {
                val pages=mutableListOf<GoalRevision>()
                var offset=0
                while(offset<requested) {
                    val page=vm.repo.goalHistory(goal.id,offset,minOf(20,requested-offset))
                    pages+=page
                    if(page.size<20) break
                    offset+=page.size
                }
                history=pages.distinctBy {it.event};error=false
            } catch(e:CancellationException) {throw e} catch(e:Exception) {error=true}
        }
    }
    FormDialog("Historique de ${goal.name}",dismiss) {
        Empty("Historique chargé par pages de 20. Les dates ci-dessous sont les dates d’enregistrement, distinctes des dates des mesures.")
        when {error -> Empty("Historique indisponible ; aucune modification effectuée.")
            history==null -> Empty("Lecture de l’historique…")
            history!!.isEmpty() -> Empty("Aucune révision disponible.")
            else -> history!!.forEach {r -> Panel(date(r.recorded)) {
                Text(r.changes.joinToString(" · "))
                Text(r.goal.target?.let {"Cible : ${number(it)} ${r.goal.unit}"} ?: "Sans cible chiffrée")
                Text("${goalLabel(r.goal.status)} · priorité ${ProgrammingPriority.from(r.goal.priority).label}")
                r.goal.deadline?.let {Text("Échéance ${GoalDates.display(it)}")}
            } }
        }
        if(history?.size==requested) Secondary("Afficher 20 révisions de plus") {requested+=20}
    }
}

@Composable
fun CoachGoalAnalysis(vm:AppModel,state:Snapshot,goal:Goal,now:Long,calibration:()->Unit,activity:()->Unit) {
    var selected by rememberSaveable(goal.id) {mutableStateOf<String?>(null)}
    val calculation=computed(state.entries,goal,now/60000) {GoalProgress.series(vm.pack,goal,state.input(vm.pack),state.tests,state.observations,now)}
    val series=calculation.value
    if(series==null) {Empty(calculation.error ?: "Analyse des relevés comparables…");return}
    val chosen=series.find {it.id==selected} ?: series.first()
    Choose("Source suivie pour ${goal.name}",chosen.id,series.associate {it.id to it.label}) {selected=it}
    Empty("Chaque source conserve sa propre série. Changer de source ne mélange ni les tests guidés, ni les séries de travail, ni les mesures déclarées.")
    GoalAnalysisPanel(chosen.review)
    if(chosen.review.dataIssues.isNotEmpty()) Panel("Données à compléter") {
        chosen.review.dataIssues.forEach {Text("• $it")}
        Secondary("Construire ou actualiser mes repères",calibration)
        Secondary("Renseigner une activité réellement effectuée",activity)
    }
}

@Composable
fun CoachQualityDialog(vm:AppModel,state:Snapshot,id:String,now:Long,dismiss:()->Unit) {
    var limit by rememberSaveable(id) {mutableIntStateOf(20)}
    val calculation=computed(state.entries,id,now/60000) {QualityReview.build(vm.pack,state.input(vm.pack),id,now)}
    FormDialog(vm.pack.qualities.first {it.id==id}.name,dismiss) {
        val r=calculation.value
        if(r==null) Empty(calculation.error ?: "Calcul des contributions…") else {
            Text("Couverture du stimulus : ${number(r.state.coverage)} · fatigue du modèle : ${number(r.state.fatigue)}")
            Empty("Indices sans unité physiologique, calculés depuis les activités déclarées. Ils ne mesurent ni votre capacité ni votre récupération réelle.")
            Text("Dernier stimulus direct : ${r.state.directAt?.let(::date) ?: "non établi"}")
            if(r.events.isEmpty()) Empty("Aucune contribution enregistrée pour cette qualité.")
            r.events.takeLast(limit).asReversed().forEach {e -> Panel("${date(e.activity.at)} · ${sports[e.activity.sport] ?: e.activity.sport}") {
                Text(if(e.direct) "Stimulus direct retenu" else "Contribution partielle ou indirecte")
                Text("Stimulus ${number(e.stimulus)} · fatigue ${number(e.fatigue)}")
                Empty("Contexte : ${contextLabel(e.activity.context)}")
            } }
            if(r.events.size>limit) Secondary("Afficher 20 contributions de plus") {limit+=20}
            Empty("Une contribution d’un autre sport ne prouve pas une équivalence avec une performance spécifique.")
        }
    }
}
