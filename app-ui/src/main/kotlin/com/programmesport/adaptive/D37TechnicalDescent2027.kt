package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.programmesport.Block
import com.programmesport.D37PracticeTexts
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c5.TechnicalDescent

/** Voluntary conditions, not a canonical declaration or a P4 approval. No defaults establish terrain. */
internal data class D37TechnicalDescentInput(val segmentStepId: String, val routeId: String,
    val stage: TechnicalDescent.TerrainStage, val poles: Boolean)

@Composable
internal fun D37TechnicalDescent2027(candidate: PathSessionCandidate, canonicalRevision: String,
    onInvalidateReview: () -> Unit, onChoose: (D37TechnicalDescentInput) -> Unit, onKeepEasy: () -> Unit) {
    var segment by remember(candidate, canonicalRevision) { mutableStateOf<String?>(null) }
    var route by remember(candidate, canonicalRevision) { mutableStateOf("") }
    var existing by remember(candidate, canonicalRevision) { mutableStateOf(false) }
    var marked by remember(candidate, canonicalRevision) { mutableStateOf(false) }
    var dry by remember(candidate, canonicalRevision) { mutableStateOf(false) }
    var stage by remember(candidate, canonicalRevision) { mutableStateOf<TechnicalDescent.TerrainStage?>(null) }
    var confirmedStage by remember(candidate, canonicalRevision) { mutableStateOf(false) }
    var poles by remember(candidate, canonicalRevision) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(candidate, canonicalRevision) { onInvalidateReview() }
    Column(Modifier.fillMaxWidth().testTag("d37-descent-form"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pratiquer la descente sur cette sortie", style = MaterialTheme.typography.titleMedium)
        Text("Choisis une descente déjà prévue. Sa durée reste la même ; aucune vitesse cible n'est ajoutée.")
        Text("Quelle partie contient déjà la descente ?")
        candidate.plan.steps.filter { it.block == Block.MAIN && it.exercise == "run" }.forEachIndexed { index, step ->
            FilterChip(segment == step.id, { segment = step.id; onInvalidateReview() },
                { Text("Partie ${index + 1} · ${step.seconds?.let { "${it / 60} min ${it % 60} s" } ?: "durée inconnue"}") },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-descent-segment-$index"))
        }
        OutlinedTextField(route, { if (it.length <= 200) { route = it; onInvalidateReview() } },
            label = { Text("Nom ou repère de l'itinéraire") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("d37-descent-route"))
        D37ConditionCheck("Cette partie contient déjà une descente.", existing, "existing") { existing = it; onInvalidateReview() }
        D37ConditionCheck("Je reste sur un sentier balisé.", marked, "marked") { marked = it; onInvalidateReview() }
        D37ConditionCheck("Le sol est sec.", dry, "dry") { dry = it; onInvalidateReview() }
        Text("Quel terrain choisis-tu explicitement ?")
        listOf(TechnicalDescent.TerrainStage.DRY_ROLLING to "Sec et roulant",
            TechnicalDescent.TerrainStage.ROOTS_AND_STONES to "Racines et cailloux",
            TechnicalDescent.TerrainStage.STEEP to "Raide").forEach { (value, label) ->
            FilterChip(stage == value, { stage = value; confirmedStage = false; onInvalidateReview() }, { Text(label) },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-descent-stage-${value.name.lowercase()}"))
        }
        D37ConditionCheck("Je confirme ce palier, sans progression automatique.", confirmedStage, "stage") {
            confirmedStage = it; onInvalidateReview()
        }
        Text("Utiliseras-tu des bâtons ?")
        listOf(false to "Sans bâtons", true to "Avec bâtons").forEach { (value, label) ->
            FilterChip(poles == value, { poles = value; onInvalidateReview() }, { Text(label) },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-descent-poles-$value"))
        }
        D37PracticeTexts.technicalDescent.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text(D37PracticeTexts.DESCENT_SAFETY, style = MaterialTheme.typography.bodySmall)
        Button({ onChoose(D37TechnicalDescentInput(requireNotNull(segment), route.trim(), requireNotNull(stage), requireNotNull(poles))) },
            enabled = segment != null && route.isNotBlank() && existing && marked && dry && stage != null && confirmedStage && poles != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-descent-choose")) { Text("Relire cette pratique") }
        TextButton({ onInvalidateReview(); onKeepEasy() }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-descent-keep")) { Text("Garder la sortie sans cette pratique") }
    }
}

@Composable
private fun D37ConditionCheck(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
        .testTag("d37-descent-check-$tag")) {
        Checkbox(checked, onCheckedChange = null)
        Text(label, Modifier.weight(1f))
    }
}
