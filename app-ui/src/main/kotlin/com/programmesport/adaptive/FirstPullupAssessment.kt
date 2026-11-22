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
internal fun FirstPullupAssessment(vm: AppModel, state: Snapshot, initiallyOpen: Boolean = false, exercise: (Exercise) -> Unit = {}, started: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    var gripName by rememberSaveable { mutableStateOf<String?>(null) }
    var bar by rememberSaveable { mutableStateOf(false) }
    var strict by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var centimeters by rememberSaveable { mutableStateOf("") }
    var preview by rememberSaveable { mutableStateOf(false) }
    // The preview carries its own freshness proof, captured when it is opened (same rule as the programme previews).
    var previewReview by remember { mutableStateOf<com.programmesport.experience.training.SessionPreviewReview?>(null) }
    val previewClock = rememberCivilClock(state.settings)
    var error by remember { mutableStateOf<String?>(null) }
    val busy by vm.busy.collectAsState()
    SignatureSurface(SignatureTone.CALM) {
        Text("Première évaluation de tractions", style = MaterialTheme.typography.titleLarge)
        Text("Une prise de repères facile, pas un test au maximum.")
        Secondary(if (open) "Fermer la préparation" else "Préparer ma première évaluation") { open = !open }
        if (open) {
            FilterChip(bar, { bar = !bar }, label = { Text("Une barre de traction est disponible ici") })
            Text("Ta prise")
            FirstAssessment.GripCategory.entries.forEach { category ->
                FilterChip(gripName == category.name, { gripName = category.name }, label = { Text(category.label) },
                    modifier = Modifier.testTag("first-pullup-grip-${category.name}"))
            }
            Text("Ton exécution")
            FilterChip(strict == true, { strict = true; preview = false }, label = { Text("Stricte, sans élan") },
                modifier = Modifier.testTag("first-pullup-strict"))
            FilterChip(strict == false, { strict = false; preview = false }, label = { Text("Avec de l'élan") },
                modifier = Modifier.testTag("first-pullup-momentum"))
            Field("Largeur en centimètres · facultatif", centimeters, { centimeters = it; preview = false },
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                help = "La catégorie de prise suffit. Indique seulement une mesure réellement connue.")
            val cm = if (centimeters.isBlank()) null else decimal(centimeters)
            val validCm = centimeters.isBlank() || cm != null && cm.isFinite() && cm > 0
            if (!validCm) Text("Vérifie la mesure facultative ou laisse-la vide.", color = MaterialTheme.colorScheme.error)
            val grip = gripName?.let { FirstAssessment.GripWidth(FirstAssessment.GripCategory.valueOf(it), cm) }
            val technique = strict?.let { FirstAssessment.DeclaredTechnique(strict = it, kipping = !it) }
            if (grip != null && bar && technique != null && validCm) {
                val input = state.input(vm.pack)
                val report = FirstAssessment.build(vm.pack, input.copy(equipment = input.equipment.map {
                    if (it.id == "pullbar") it.copy(confirmed = true) else it
                }), System.currentTimeMillis(), grip, technique)
                report.blockers.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                val plan = report.plan
                if (plan != null) {
                    Text("Validez seulement les répétitions faites. La technique prévue ne remplace pas la confirmation de chaque série réalisée.")
                    Button(enabled = !busy, onClick = {
                        previewReview = com.programmesport.experience.training.SessionPreviewAuthority.capture(plan,
                            vm.previewHeadIds(vm.state.value.entries), previewClock.now, previewClock.zone,
                            vm.sessionPreviewCatalogueDigest, vm.dataEpoch.value)
                        preview = true
                    },
                        modifier = Modifier.testTag("first-pullup-preview")) { Text("Voir la séance") }
                    if (preview) TrainingPreviewHost(vm, plan, busy, error,
                        onStart = {
                            vm.startFirstAssessment(plan, grip, technique, bar,
                                onError = { error = it }, onSaved = { preview = false; started() })
                        }, onDismiss = { preview = false }, exercise = exercise, route = { },
                        startLabel = "Commencer la prise de repères", previewReview = previewReview)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Text("Le test strict ou maximal reste soumis à ses contrôles habituels : référence récente, récupération et sécurité. Une première évaluation ne l’autorise pas automatiquement.")
    }
}
