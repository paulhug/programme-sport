package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.OutdoorStages
import com.programmesport.experience.outdoor.StageAction2027
import com.programmesport.experience.outdoor.StagesIntent2027
import com.programmesport.experience.outdoor.StagesScene2027

/**
 * « Étapes et pauses », dans « Avant de partir » (décision CV-OUTDOOR-13) : chaque étape, sa place sur le tracé, son
 * heure seulement quand elle est justifiée, le tronçon qui y mène. Pendant la sortie, la liste ne s'affiche pas : la
 * ligne « Ensuite : étape … » du bandeau de guidage suffit, et les ajouts sont dans les commandes de pause
 * ([OutdoorStageActions2027]).
 */
@Composable
internal fun OutdoorStages2027(scene: StagesScene2027, onIntent: (StagesIntent2027) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    var forgetting by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().testTag("stages"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(scene.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        val legs = scene.legs.associateBy { it.toId }
        scene.rows.forEach { r ->
            legs[r.id]?.let { l ->
                Column(Modifier.padding(start = 20.dp).testTag("stage-leg-${r.id}")) {
                    Text(l.textFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    l.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                }
            }
            Row(Modifier.fillMaxWidth().testTag("stage-${r.id}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(r.titleFr, style = MaterialTheme.typography.bodyLarge, fontWeight = if (r.next) FontWeight.Bold else FontWeight.Normal)
                    Text(listOfNotNull(r.placeFr, r.timeFr).joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
                        color = if (r.timeEstimated) c.onSurface else c.onSurfaceVariant, modifier = Modifier.testTag("stage-time-${r.id}"))
                    r.detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                    r.stateFr?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = c.primary, modifier = Modifier.testTag("stage-state-${r.id}")) }
                }
                if (r.removable) TextButton({ onIntent(StagesIntent2027.Remove(r.id)) }, Modifier.heightIn(min = 48.dp).testTag("stage-remove-${r.id}")) { Text("Retirer") }
            }
        }
        scene.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.testTag("stages-empty")) }
        scene.refusedFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("stages-refused")) }
        Text(scene.privacyFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        scene.forgetFr?.let { TextButton({ forgetting = true }, Modifier.heightIn(min = 48.dp).testTag("stages-forget")) { Text(it) } }
    }
    if (forgetting) {
        val q = OutdoorStages.forgetConfirm()
        AlertDialog(
            onDismissRequest = { forgetting = false },
            title = { Text(q.titleFr) },
            text = { Text(q.bodyFr) },
            confirmButton = { TextButton({ forgetting = false; onIntent(StagesIntent2027.Forget) }, Modifier.testTag("stages-forget-confirm")) { Text(q.confirmFr) } },
            dismissButton = { TextButton({ forgetting = false }, Modifier.testTag("stages-forget-cancel")) { Text(q.cancelFr) } },
        )
    }
}

/** Les ajouts des commandes de pause : « Ajouter une pause ici », « Ajouter un ravitaillement ici ». Sans position, désactivés et dits. */
@Composable
internal fun OutdoorStageActions2027(actions: List<StageAction2027>, onIntent: (StagesIntent2027) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("stage-actions"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { a ->
                OutlinedButton({ onIntent(a.intent) }, Modifier.heightIn(min = 48.dp).testTag("stage-action-${a.intent::class.simpleName}"), enabled = a.enabled) { Text(a.labelFr) }
            }
        }
        actions.firstNotNullOfOrNull { it.disabledFr }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("stage-actions-why"))
        }
    }
}
