package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun AssistantScreen(vm:AppModel,state:Snapshot,dismiss:()->Unit) {
    var text by rememberSaveable {mutableStateOf("")}
    var completing by remember {mutableStateOf<Activity?>(null)}
    var proposal by remember {mutableStateOf<AssistantProposal?>(null)}
    Page("Assistant sportif","Une voie d’entrée vers les mêmes données canoniques ; aucune activité prévue n’est comptée comme réalisée.") {
        Secondary("Retour",dismiss)
        Panel("Discussion et déclaration") {
            Field("Que souhaitez-vous signaler ?",text,{text=it},"Mesure, douleur, activité réalisée ou prévue…")
            WideButton("Analyser avant d’enregistrer") {
                runCatching {AssistantIntake.parse(text,System.currentTimeMillis(),goals=state.goals)}
                    .onSuccess {proposal=it}
                    .onFailure {vm.message.value="Déclaration trop longue ou invalide"}
            }
        }
        Panel("Repères") {
            Empty("Import automatique · formulaire manuel · mode séance · Assistant : quatre entrées, un seul journal.")
            Empty("L’analyse de base fonctionne hors ligne. Les informations ambiguës restent à confirmer ou à préciser.")
            Empty("Activités canoniques : ${state.activities.size} · observations brutes conservées : ${state.rawActivities.size}")
        }
        val conflicts=state.activities.filter {it.reviewState==ReviewState.TO_REVIEW}
        if(conflicts.isNotEmpty()) Panel("Conflits à arbitrer") {
            Empty("Les valeurs ne sont jamais moyennées. Choisissez la mesure à conserver ; les observations brutes et leurs provenances restent enregistrées.")
            conflicts.forEach {activity ->
                Text("${if(activity.sport=="run") "Course" else activity.sport} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
                for((field,values) in activity.conflicts) {
                    Empty(if(field=="distanceM") "Distances incompatibles" else "Durées incompatibles")
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        values.forEach {value ->
                            OutlinedButton({vm.saveActivity(ActivityFusion.resolveConflict(activity,field,value,System.currentTimeMillis()))},Modifier.weight(1f)) {
                                Text(if(field=="distanceM") "${number(value/1000)} km" else "${number(value/60)} min")
                            }
                        }
                    }
                }
            }
        }
        val planned=state.activities.filter {it.state==ActivityState.PLANNED}.sortedBy {it.at}
        if(planned.isNotEmpty()) Panel("Activités prévues") {
            planned.forEach {activity ->
                Text("${if(activity.sport=="run") "Course" else "Musculation"} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
                Empty("Aucun volume, crédit, fatigue ou progression tant que la réalisation n’est pas confirmée.")
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({vm.saveActivity(activity.copy(state=ActivityState.CANCELLED))},Modifier.weight(1f)){Text("Annuler")}
                    Button({completing=activity.copy(state=ActivityState.COMPLETED,at=System.currentTimeMillis())},Modifier.weight(1f)){Text("Réalisée")}
                }
            }
        }
    }
    completing?.let {activity ->
        ActivityForm(activity,state.activities,{completing=null}) {confirmed ->
            vm.saveActivity(confirmed) {completing=null}
        }
    }
    proposal?.let {p -> AssistantReviewDialog(p,{proposal=null}) {
        vm.confirmAssistant(p) {text="";proposal=null}
    }}
}

@Composable
private fun AssistantReviewDialog(proposal:AssistantProposal,dismiss:()->Unit,confirm:()->Unit) {
    FormDialog("J’ai compris",dismiss) {
        proposal.intents.forEach {intent ->
            Text("• ${intentLabel(intent)}",style=MaterialTheme.typography.bodyMedium)
        }
        proposal.issues.forEach {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        if(proposal.intents.isEmpty()) Empty("Rien ne sera enregistré. Utilisez un formulaire ou reformulez sans perdre le texte actuel.")
        else {
            Empty("La provenance restera « déclaré via assistant ». Vous pourrez corriger les données depuis leurs écrans habituels.")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(dismiss,Modifier.weight(1f)) {Text("Modifier")}
                Button(confirm,Modifier.weight(1f),enabled=proposal.issues.isEmpty()) {Text("Tout enregistrer")}
            }
        }
    }
}

private fun intentLabel(intent:AssistantIntent):String=when(intent) {
    is AssistantIntent.GoalIdUpdate -> "Objectif ${intent.id} · ${goalLabel(intent.status)}"
    is AssistantIntent.Measurement -> "${intent.metric} : ${number(intent.value)} ${intent.unit}"
    is AssistantIntent.PainReport -> "Douleur déclarée : ${intent.zone} ${intent.side} · sans diagnostic"
    is AssistantIntent.PlannedActivity -> "${if(intent.sport=="run") "Course" else "Musculation"} prévue${intent.at?.let {" · ${date(it)}"} ?: ""}${if(intent.light) " · légère" else ""}"
    is AssistantIntent.CompletedActivity -> "${if(intent.sport=="run") "Course" else intent.sport} réalisée${intent.distanceM?.let {" · ${number(it/1000)} km"} ?: ""}${intent.rpe?.let {" · RPE ${number(it)}"} ?: ""}"
    is AssistantIntent.GoalStatement -> "Nouvel objectif proposé : ${intent.text}"
    is AssistantIntent.GoalUpdate -> "Modifier l’objectif « ${intent.query} »"+
        (intent.status?.let {" · ${goalLabel(it)}"} ?: "")+
        (intent.priority?.let {" · priorité ${ProgrammingPriority.from(it).label}"} ?: "")
}
