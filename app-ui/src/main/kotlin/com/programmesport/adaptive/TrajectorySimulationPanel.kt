@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.planning.WeeklyBudget2027
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Same command and Claude comparison in Planning and the Fil. A weekly budget can be proposed for explicit review; comparison never writes. */
@Composable internal fun TrajectorySimulationPanel(vm:AppModel,snapshot:SportJournalSnapshot,now:Long,arms:List<com.programmesport.experience.timeline.FutureArm>?=null) {
    val controller=vm.trajectoryController
    val state by controller.state.collectAsState()
    val hypotheses by controller.hypotheses.collectAsState()
    val horizon by controller.horizon.collectAsState()
    var open by rememberSaveable {mutableStateOf(false)}
    val current=controller.current(snapshot,now)
    Column(Modifier.fillMaxWidth().testTag("simulation-panel"),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        OutlinedButton({open=true},Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-open")) {Text("Et si…")}
        Text("Comparaison sur copie — aucune écriture",style=MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(14,90,400,730,2000).forEach {d->FilterChip(horizon==d,{controller.horizon(d)},{Text("$d jours")},
                Modifier.heightIn(min=48.dp).testTag("simulation-horizon-$d"))}
        }
        hypotheses.forEach {h->
            Text(h.label,style=MaterialTheme.typography.bodyMedium)
            TextButton({controller.remove(h.id)},modifier=Modifier.testTag("simulation-remove-${h.id}")) {Text("Retirer cette hypothèse")}
        }
        if(hypotheses.isNotEmpty()) Button({vm.simulateTrajectory(hypotheses,horizon)},
            Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-calculate"),enabled=!state.loading) {Text("Comparer ces hypothèses")}
        if(state.loading) Text("Calcul sur copie… Rien n'est écrit.",Modifier.testTag("simulation-loading").semantics {liveRegion=LiveRegionMode.Polite})
        state.message?.let {Text(it,Modifier.testTag("simulation-message").semantics {liveRegion=LiveRegionMode.Polite})}
        if(current!=null) {
            val zone=ZoneId.of(current.report.zoneId)
            Text("Lecture calculée le ${DateTimeFormatter.ofPattern("d MMM yyyy 'à' HH:mm",Locale.FRENCH).format(Instant.ofEpochMilli(current.report.now).atZone(zone))} · ${current.report.horizonDays} jours")
            TextButton({controller.refresh()},modifier=Modifier.testTag("simulation-refresh")) {Text("Recalculer maintenant")}
            FuturesCompare2027(arms ?: current.arms,chosenId=state.selectedId,onChoose=controller::choose,comparisons=current.comparisons)
            val selected=current.report.arms.firstOrNull {it.hypothesisId==state.selectedId}
            selected?.let {arm->
                Text("Échéances et limites",style=SportType.overline)
                arm.horizonReading.deadlines.forEach {d->Text("${d.name} · ${d.day}${if(!d.insideCalculable)" · au-delà de la fenêtre calculable" else ""}. Échéance déclarée, aucune réussite garantie.")}
                arm.notes.forEach {Text(it,style=MaterialTheme.typography.bodySmall)}
                current.report.causes.firstOrNull {it.afterId==arm.hypothesisId}?.effects?.forEach {effect->
                    val text=arm.horizonReading.deadlines.fold(effect.textFr) {line,d->line.replace("Échéance de ${d.goalId} :","Échéance de ${d.name} :")}
                    Text("${causeLabel(effect.code)} · $text · Source : ${effect.engine}",style=MaterialTheme.typography.bodySmall,
                        modifier=Modifier.testTag("simulation-cause-${effect.code}"))
                }
            }
            val selectedId=state.selectedId
            val budgetCandidate=current.request.hypotheses.singleOrNull {it.id==selectedId} is ReplaceWeeklyMinutesHypothesis &&
                selected?.accepted==true && selected.refusal==null
            if(budgetCandidate && selectedId!=null) {
                Text("Seules tes disponibilités hebdomadaires seront proposées au changement. Les séances et les échéances simulées ne seront pas enregistrées.",style=MaterialTheme.typography.bodySmall)
                OutlinedButton({vm.prepareSimulationWeeklyBudget(current,selectedId)},
                    Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-review-budget")) {Text("Relire ces disponibilités")}
                Text("Tu pourras vérifier le changement avant de le confirmer, puis l’annuler.",style=MaterialTheme.typography.bodySmall)
            } else Text("Cette comparaison reste sans modification. Seule une hypothèse de disponibilités hebdomadaires peut préparer un changement.",
                Modifier.testTag("simulation-read-only"),style=MaterialTheme.typography.bodySmall)
        } else if(!state.loading && state.message==null) Text("Choisis des hypothèses puis lance le calcul. Aucun avenir n'est calculé automatiquement.",Modifier.testTag("simulation-idle"))
        if(state.loading || current!=null || hypotheses.isNotEmpty()) OutlinedButton({controller.clear()},Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-clear")) {Text("Revenir à ma situation actuelle")}
    }
    if(open) ModalBottomSheet(onDismissRequest={open=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        SimulationHypothesisSheet(snapshot,now,{controller.stage(it);open=false},{open=false})
    }
}

@Composable private fun SimulationHypothesisSheet(snapshot:SportJournalSnapshot,now:Long,onAdd:(TrajectoryHypothesis)->Unit,onClose:()->Unit) {
    var kind by rememberSaveable(snapshot.revision) {mutableStateOf(SimulationChoice.UNCHANGED.name)}
    var amount by rememberSaveable(snapshot.revision) {mutableStateOf("")}
    var target by rememberSaveable(snapshot.revision) {mutableStateOf("")}
    val zone=ZoneId.of(snapshot.input.settings.timeZoneId ?: ZoneId.systemDefault().id)
    val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    var date by rememberSaveable(snapshot.revision) {mutableStateOf(DateTimeFormatter.ofPattern("dd/MM/yyyy").format(today))}
    val choice=SimulationChoice.valueOf(kind)
    if(choice==SimulationChoice.WEEKLY) {
        WeeklyBudgetSheet2027(WeeklyBudget2027(snapshot.input.settings.weeklyMinutes.orEmpty()),onSave={intent->
            val minutes=intent.budget.minutesByDay
            onAdd(ReplaceWeeklyMinutesHypothesis("weekly-${minutes.toSortedMap().entries.joinToString("-") {"${it.key}:${it.value}"}}","Autres temps hebdomadaires déclarés",minutes.toMap()))
        },onCancel={kind=SimulationChoice.UNCHANGED.name},modifier=Modifier.verticalScroll(rememberScrollState()),simulation=true)
        return
    }
    val built=simulationHypothesis(choice,snapshot,now,amount,target,date)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(20.dp).testTag("simulation-sheet"),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Sous hypothèse",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics {heading()})
        Text("Choisis jusqu'à trois lectures indépendantes. Ce brouillon ne modifie rien.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            SimulationChoice.entries.forEach {c->FilterChip(c==choice,{
                kind=c.name;target="";amount=when(c){SimulationChoice.SESSION->snapshot.input.settings.coachMaxMinutes?.toString().orEmpty();SimulationChoice.TRAVEL->"7";SimulationChoice.FEWER->"1";else->""}
            },{Text(c.label)},Modifier.heightIn(min=48.dp).testTag("simulation-kind-${c.name}"))}
        }
        when(choice) {
            SimulationChoice.SUSPEND->snapshot.engagements.filter {it.status==SportEngagement.Status.ACTIVE}.forEach {e->
                FilterChip(target==e.id,{target=e.id},{Text(e.label)},Modifier.heightIn(min=48.dp).testTag("simulation-target-${e.id}"))}
            SimulationChoice.DEADLINE->snapshot.input.goals.filter {it.status==GoalStatus.ACTIVE && it.deadline!=null}.forEach {g->
                FilterChip(target==g.id,{target=g.id},{Text(g.name)},Modifier.heightIn(min=48.dp).testTag("simulation-target-${g.id}"))}
            SimulationChoice.PAUSE_SPORT->(snapshot.input.activities.map {it.sport}+snapshot.engagements.map {it.sport}).distinct().forEach {sport->
                FilterChip(target==sport,{target=sport},{Text(SportNames.fr(sport))},Modifier.heightIn(min=48.dp).testTag("simulation-target-$sport"))}
            else->Unit
        }
        if(choice in setOf(SimulationChoice.SESSION,SimulationChoice.DEADLINE,SimulationChoice.TRAVEL,SimulationChoice.FEWER))
            OutlinedTextField(amount,{amount=it.take(6)},label={Text(when(choice){SimulationChoice.SESSION->"Plafond de séance (minutes)";SimulationChoice.DEADLINE->"Décalage de l'échéance (jours civils)";SimulationChoice.TRAVEL->"Nombre de jours indisponibles";else->"Propositions conditionnelles à retirer"})},
                singleLine=true,modifier=Modifier.fillMaxWidth().testTag("simulation-amount"))
        if(choice==SimulationChoice.TRAVEL) OutlinedTextField(date,{date=it.take(10)},label={Text("Début de l'indisponibilité (JJ/MM/AAAA)")},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("simulation-date"))
        built.reason?.let {Text(it,Modifier.testTag("simulation-parameter-limit"))}
        Button({built.value?.let(onAdd)},enabled=built.value!=null,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-add")) {Text("Ajouter cette hypothèse")}
        OutlinedButton(onClose,Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("simulation-close")) {Text("Abandonner ce brouillon")}
    }
}
private fun causeLabel(c:CauseCode)=when(c) {
    CauseCode.REDUCED_AVAILABILITY->"Disponibilité déclarée";CauseCode.GOAL_PRIORITY->"Priorité déclarée"
    CauseCode.CLOSER_DEADLINE,CauseCode.DEADLINE_MOVED->"Échéance déplacée";CauseCode.SPORT_RESTRICTION->"Restriction déclarée"
    CauseCode.ADDED_ENGAGEMENT->"Engagement ajouté";CauseCode.SUSPENDED_ENGAGEMENT->"Engagement suspendu"
    CauseCode.INSUFFICIENT_BUDGET->"Budget insuffisant";CauseCode.MISSING_DATA->"Données manquantes"
    CauseCode.EQUIPMENT_UNAVAILABLE->"Matériel indisponible";CauseCode.REALIZED_ACTIVITY->"Journal conservé"
    CauseCode.DECLARED_ZONE->"Fuseau déclaré";CauseCode.DECLARED_UNAVAILABILITY->"Indisponibilité déclarée"
    CauseCode.INDETERMINATE->"Cause indéterminée"
}
