package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*

@Composable
fun RunningProgramsScreen(vm: AppModel, state: Snapshot, back: () -> Unit, goals: () -> Unit, preview: (Plan) -> Unit) {
    var manage by rememberSaveable { mutableStateOf(false) }
    if (manage) {
        androidx.activity.compose.BackHandler { manage = false }
        RunningGoalsScreen(vm,state,{ manage=false }) { manage=false; goals() }
        return
    }
    val candidates = state.goals.filter { it.status in setOf(GoalStatus.ACTIVE,GoalStatus.MAINTAIN) && RunningGoals.protocol(vm.pack,it)!=null }
        .sortedWith(compareByDescending<Goal>{it.priority}.thenBy{it.deadline?:Long.MAX_VALUE}.thenBy{it.id})
    var selected by rememberSaveable(candidates) { mutableStateOf(candidates.firstOrNull()?.id) }
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val calculation = computed(state.entries, selected, tick/60000) { RunningPrograms.build(vm.pack,state.input(vm.pack),state.tests,tick,selected) }
    val report = calculation.value
    LaunchedEffect(Unit) { while(true) { kotlinx.coroutines.delay(60000); tick=System.currentTimeMillis() } }
    if (report == null) {
        Page("Programme de course adaptatif", "Votre course, étape par étape. Sans dette de séance.") {
            Secondary("Retour", back)
            if (calculation.error != null) Text(calculation.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }
    Page("Programme de course adaptatif", "Votre course, étape par étape. Sans dette de séance.") {
        Secondary("Retour",back)
        if(candidates.isEmpty()) {
            Empty("Aucun objectif de course actif ou en entretien.")
            WideButton("Définir mes objectifs",onClick={ manage=true })
        } else {
            Choose("Objectif utilisé",selected!!,candidates.associate { it.id to it.name }) { selected=it }
            report.goal?.deadline?.let { due ->
                val days=GoalDates.days(due,tick)
                Empty("Échéance : ${GoalDates.display(due)} · " + when { days<0 -> "dépassée : modifiez-la ou archivez l’objectif"; days==0L -> "aujourd’hui"; else -> "dans $days jours" })
            }
            report.reference?.let { Empty("Référence spécifique : ${report.protocol?.name} · ${date(it.at)}. Les allures rapides viennent de ce résultat, jamais de la cible future.") }
            report.blockers.forEach { Empty(it) }
            if(report.plans.isEmpty() && report.blockers.isEmpty()) Empty("Aucune séance compatible avec les informations actuelles.")
            report.plans.forEachIndexed { index, plan ->
                SignatureSurface(if (index == 0) SignatureTone.WARM else SignatureTone.CALM) {
                    Overline(if (index == 0) "PROCHAINE OPTION" else "OPTION ${index + 1}")
                    Text(plan.name, style = if (index == 0) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    val main = plan.steps.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
                    main.forEach { step ->
                        Text("${vm.pack.exercises.first { it.id == step.exercise }.fr} · ${step.label()}", style = MaterialTheme.typography.bodyMedium)
                    }
                    plan.reasons.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    WideButton("Voir et adapter cette séance") { preview(plan) }
                }
            }
            Secondary("Modifier mes objectifs de course") { manage=true }
        }
        Empty("Aucun calendrier ne se termine : l’écran propose les prochaines options compatibles. Repos, refus ou séance manquée ne créent rien à rattraper.")
        Empty("Échauffement, tronc, mobilité et retour au calme sont inclus. Le réalisé reste saisi séparément pendant la séance.")
    }
}
