package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.CatchUpAction
import com.programmesport.experience.health.CatchUpScene
import com.programmesport.experience.health.HealthSync

/**
 * Le rattrapage de l'historique d'un canal (CV-SANTE-7 à 10), sous l'état de lecture de son écran : un titre, trois
 * faits (« Lu et conservé », « Reste à relire », « Non lisible »), une action selon le plan, au plus une note ; la
 * lecture d'un coup quand plus de trois périodes restent ; la limite d'historique de Health Connect et son
 * autorisation quand elle existe. Présentation pure de `HealthSync.catchUp` : l'hôte lance la lecture, l'aperçu et la
 * confirmation existants (rien n'entre au journal sans eux).
 */
@Composable
internal fun HealthCatchUp2027(scene: CatchUpScene, onAction: (CatchUpAction) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, background: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = c.surfaceContainerLow, modifier = modifier.fillMaxWidth().testTag("catchup")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(scene.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            scene.facts.forEach { f ->
                Column(Modifier.semantics(mergeDescendants = true) { }.testTag("catchup-fact-${f.key}")) {
                    Text(f.labelFr, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(f.valueFr, style = MaterialTheme.typography.bodyLarge)
                }
            }
            scene.historyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("catchup-history")) }
            scene.historyActionFr?.let {
                OutlinedButton({ onAction(CatchUpAction.ALLOW_HISTORY) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("catchup-allow-history"), enabled = enabled) { Text(it) }
            }
            scene.noteFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("catchup-note")) }
            scene.primary?.let { a ->
                Button({ onAction(a) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("catchup-primary"), enabled = enabled) { Text(scene.primaryFr ?: "") }
                scene.primaryNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            scene.readAllFr?.let {
                OutlinedButton({ onAction(CatchUpAction.READ_ALL_REMAINING) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("catchup-read-all"), enabled = enabled) { Text(it) }
                Text(if(background) "La sélection déjà confirmée sera lue et conservée par tranches ; vous pourrez quitter cet écran." else READ_ALL_NOTE_FR, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            scene.secondary?.let { a ->
                TextButton({ onAction(a) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("catchup-secondary"), enabled = enabled) { Text(scene.secondaryFr ?: "") }
            }
        }
    }
}

/** Sous « Lire toute la période restante » : un seul aperçu, une seule confirmation (CV-SANTE-8). */
internal const val READ_ALL_NOTE_FR = "Les pages sont lues à la suite, puis un seul aperçu à vérifier avant « Importer et conserver »."

/** Pour les tests : la ligne d'un fait telle que TalkBack la lit. */
internal fun catchUpLineFr(scene: CatchUpScene, key: String) = scene.facts.firstOrNull { it.key == key }?.let(HealthSync::lineFr)
