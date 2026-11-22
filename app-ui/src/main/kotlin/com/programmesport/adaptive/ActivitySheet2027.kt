package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.programmesport.experience.journal.ActivitySheetScene2027
import com.programmesport.experience.journal.JournalStatusKind2027
import com.programmesport.experience.journal.SheetIntent2027

/**
 * La fiche canonique d'une activité, en lecture (décisions CV-JOURNAL-5, 6 et 7) : « Sortie et sources » pour une sortie
 * Outdoor, ouverte depuis le reçu, Aujourd'hui, Progrès, Coach, la recherche et le journal. Dans l'ordre : sport et date
 * locale, état, provenance, distance, durées, trace, puis « Corriger les informations » et « Retirer du journal sportif ».
 *
 * Rien n'est écrit ici : « Retirer » n'est émis qu'après la confirmation ; « Corriger » ouvre le formulaire de l'hôte.
 * L'hôte (Work, Codex) fournit le cadre (dialogue plein écran ou page), le défilement et le reçu après un retrait réussi.
 */
@Composable
internal fun ActivitySheet2027(scene: ActivitySheetScene2027, onIntent: (SheetIntent2027) -> Unit, modifier: Modifier = Modifier, canCorrect: Boolean = true) {
    val c = MaterialTheme.colorScheme
    var removing by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().testTag("activity-sheet"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(scene.titleFr, style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }.testTag("activity-sheet-title"))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(scene.sportFr, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("activity-sheet-sport"))
            Text(scene.dateFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("activity-sheet-date"))
            scene.correctedFr?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.testTag("activity-sheet-corrected")) }
        }
        // Les chiffres clés d'abord, en tuiles (distance, durée, durée active), comme une fiche de séance Samsung Health.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact2027(scene.distanceLabelFr, scene.distanceFr, null, "activity-sheet-distance")
            val d = scene.durations
            Fact2027(d.totalLabelFr, d.totalFr ?: "", d.totalNoteFr, "activity-sheet-total")
            d.activeFr?.let { Fact2027("Durée active", it, d.activeNoteFr, "activity-sheet-active") }
        }
        scene.status.labelFr?.let { label ->
            // Une sortie non retenue n'est jamais une alerte : même ton neutre qu'une puce ; seul « À relire » prend la couleur d'action.
            val conflict = scene.status.kind == JournalStatusKind2027.TO_REVIEW
            Column(Modifier.testTag("activity-sheet-status"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = MaterialTheme.shapes.small, color = if (conflict) c.tertiaryContainer else c.surfaceContainerHigh) {
                    Text(label, Modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("activity-sheet-status-label"), style = MaterialTheme.typography.labelLarge,
                        color = if (conflict) c.onTertiaryContainer else c.onSurface)
                }
                scene.status.sentenceFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("activity-sheet-status-sentence")) }
                scene.status.actionFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.tertiary) }
            }
        }
        if (scene.provenanceFr.isNotEmpty()) FlowRow(Modifier.testTag("activity-sheet-provenance"), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            scene.provenanceFr.forEach { chip ->
                Surface(shape = MaterialTheme.shapes.small, color = c.surfaceContainerHigh) {
                    Text(chip, Modifier.padding(horizontal = 8.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        scene.trace?.let { t ->
            Column(Modifier.testTag("activity-sheet-trace"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val intent = t.intent
                val action = t.actionFr
                if (intent == SheetIntent2027.OpenTrace && action != null) {
                    OutlinedButton({ onIntent(intent) }, Modifier.heightIn(min = 48.dp).testTag("activity-sheet-trace-open")) { Text(action) }
                } else {
                    Text(t.labelFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("activity-sheet-trace-label"))
                    t.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                    if (intent != null && action != null) TextButton({ onIntent(intent) }, Modifier.heightIn(min = 48.dp).testTag("activity-sheet-trace-action")) { Text(action) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if(canCorrect) OutlinedButton({ onIntent(SheetIntent2027.Correct) }, Modifier.heightIn(min = 48.dp).testTag("activity-sheet-correct")) { Text(scene.correctFr) }
            scene.removeFr?.let { label ->
                TextButton({ removing = true }, Modifier.heightIn(min = 48.dp).testTag("activity-sheet-remove")) { Text(label) }
                scene.removeNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("activity-sheet-remove-note")) }
            }
        }
    }
    val q = scene.removeConfirm
    if (removing && q != null) AlertDialog(
        onDismissRequest = { removing = false },
        title = { Text(q.titleFr) },
        text = { Text(q.bodyFr) },
        confirmButton = { TextButton({ removing = false; onIntent(SheetIntent2027.Remove) }, Modifier.testTag("activity-sheet-remove-confirm")) { Text(q.confirmFr) } },
        dismissButton = { TextButton({ removing = false }, Modifier.testTag("activity-sheet-remove-cancel")) { Text(q.cancelFr) } },
    )
}

@Composable
private fun Fact2027(label: String, value: String, note: String?, tag: String) {
    // Une tuile calme : la valeur en grand (chiffres en Barlow quand elle est courte), son libellé dessous, la note éventuelle.
    val numeric = value.length <= 12 && value.any { it.isDigit() }
    Column(Modifier.widthIn(min = 104.dp, max = 220.dp).background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(18.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp).testTag(tag), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = if (numeric) SportType.metric.copy(fontSize = 24.sp, lineHeight = 26.sp) else MaterialTheme.typography.bodyLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
