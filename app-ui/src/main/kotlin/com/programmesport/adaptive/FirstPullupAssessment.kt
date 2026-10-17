package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*

/** Uses FirstAssessment and the ordinary session/result persistence. No parallel test store. */
@Composable
internal fun FirstPullupAssessment(vm: AppModel, state: Snapshot, started: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var gripName by rememberSaveable { mutableStateOf<String?>(null) }
    var bar by rememberSaveable { mutableStateOf(false) }
    var strict by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val busy by vm.busy.collectAsState()
    SignatureSurface(SignatureTone.CALM) {
        Text("Première évaluation de tractions", style = MaterialTheme.typography.titleLarge)
        Text("Sans historique, sans mesure obligatoire en centimètres. Une prise de repères sous-maximale, pas un test au maximum.")
        Secondary(if (open) "Fermer la préparation" else "Préparer ma première évaluation") { open = !open }
        if (open) {
            FilterChip(bar, { bar = !bar }, label = { Text("Une barre de traction est disponible ici") })
            Text("Votre prise")
            FirstAssessment.GripCategory.entries.forEach { category ->
                FilterChip(gripName == category.name, { gripName = category.name }, label = { Text(category.label) },
                    modifier = Modifier.testTag("first-pullup-grip-${category.name}"))
            }
            FilterChip(strict, { strict = !strict }, label = { Text("Je prévois une exécution stricte, sans balancement") })
            val grip = gripName?.let { FirstAssessment.GripWidth(FirstAssessment.GripCategory.valueOf(it)) }
            if (grip != null && bar) {
                val input = state.input(vm.pack)
                val report = FirstAssessment.build(vm.pack, input.copy(equipment = input.equipment.map {
                    if (it.id == "pullbar") it.copy(confirmed = true) else it
                }), System.currentTimeMillis(), grip, FirstAssessment.DeclaredTechnique(strict))
                report.blockers.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                val plan = report.plan
                if (plan != null) {
                    plan.steps.forEach { step ->
                        Text("${vm.pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise} : ${step.label()} · ${step.load.label()} · repos ${step.rest} s. ${step.instruction}")
                    }
                    plan.reasons.forEach { Text(it) }
                    Text("Validez uniquement les répétitions faites. Si vous ne pouvez pas réaliser une série, passez-la ou arrêtez la séance. Retrouvez vos séries dans le journal ; elles ne deviennent pas un score maximal.")
                    Button(enabled = !busy, onClick = {
                        vm.startFirstAssessment(plan, grip, FirstAssessment.DeclaredTechnique(strict), bar,
                            onError = { error = it }, onSaved = started)
                    }, modifier = Modifier.testTag("first-pullup-start")) { Text("Commencer la prise de repères") }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Text("Le test strict ou maximal reste soumis à ses contrôles habituels : référence récente, récupération et sécurité. Une première évaluation ne l’autorise pas automatiquement.")
    }
}
