@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.OutdoorKind2027
import com.programmesport.experience.outdoor.OutdoorStart
import com.programmesport.experience.outdoor.OutdoorStartScene2027
import com.programmesport.experience.outdoor.StartIntent2027

/**
 * « Commencer la sortie » (décision CV-OUTDOOR-1) : la feuille qu'ouvrent « Commencer » (parcours choisi) et « Démarrer
 * une sortie » (sans parcours), la seule entrée d'une sortie. Le type, présélectionné d'après le mode du parcours ; le
 * texte de consentement, lu avant d'enregistrer ; puis « Annuler » · « Suivre sans enregistrer » (avec un parcours) ·
 * « Enregistrer », le bouton plein, en bas, sous le pouce.
 *
 * Présentation pure de [OutdoorStart] : l'hôte (Work) garde le type touché, puis, sur « Enregistrer », demande les
 * autorisations Android, lance le service et ouvre la page sortie (adaptateur en tête de `OutdoorRecording.kt`).
 */
@Composable
internal fun OutdoorStart2027(
    scene: OutdoorStartScene2027,
    onKind: (OutdoorKind2027) -> Unit,
    onIntent: (StartIntent2027) -> Unit,
    modifier: Modifier = Modifier,
    /** La réponse de l'hôte (autorisation refusée, démarrage refusé), dite au-dessus des boutons. */
    messageFr: String? = null,
    preparation: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("outing-start"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(scene.titleFr, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }.testTag("outing-start-title"),
                fontWeight = FontWeight.SemiBold)
            scene.routeFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.testTag("outing-start-route")) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(scene.kindsTitleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            // Un seul choix : des pastilles qui passent à la ligne, jamais un mot coupé (« Vélo longue distance » à 200 %).
            FlowRow(Modifier.fillMaxWidth().selectableGroup().testTag("outing-start-kinds"),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scene.kinds.forEach { k ->
                    Surface(shape = RoundedCornerShape(20.dp), color = if (k.selected) c.primaryContainer else c.surfaceVariant.copy(alpha = .45f),
                        contentColor = if (k.selected) c.onPrimaryContainer else c.onSurface,
                        border = if (k.selected) BorderStroke(1.5.dp, c.primary) else BorderStroke(1.dp, c.outlineVariant),
                        modifier = Modifier.heightIn(min = 48.dp).selectable(k.selected, enabled = !scene.busy, role = Role.RadioButton) { onKind(k.kind) }
                            .testTag("outing-start-kind-${k.kind.name.lowercase()}")) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(k.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (k.selected) FontWeight.SemiBold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
        preparation?.invoke()
        // Le consentement : ce qui est gardé, où, et ce qu'Android peut faire. « Enregistrer » le vaut.
        Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceVariant.copy(alpha = .5f), modifier = Modifier.fillMaxWidth().testTag("outing-start-consent")) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Icon(SportIcons.Protection, null, Modifier.size(22.dp), c.primary)
                Text(scene.consentFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        messageFr?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outing-start-message"),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.tertiary) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionPair(Modifier.fillMaxWidth(), start = {
                TextButton({ onIntent(StartIntent2027.Cancel) }, Modifier.heightIn(min = 48.dp).testTag("outing-start-cancel")) { Text(scene.cancelFr) }
            }) {
                scene.followFr?.let { f ->
                    OutlinedButton({ onIntent(StartIntent2027.FollowOnly) }, Modifier.heightIn(min = 48.dp).testTag("outing-start-follow"),
                        enabled = !scene.busy, shape = RoundedCornerShape(24.dp)) { Text(f) }
                }
            }
            scene.recordWhyNotFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("outing-start-why")) }
            Button({ OutdoorStart.record(scene)?.let(onIntent) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("outing-start-record"),
                enabled = scene.recordEnabled, shape = RoundedCornerShape(26.dp)) {
                Text(scene.recordFr, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * La même feuille, posée sur Outdoor. Fermer (glisser, toucher le fond, retour) vaut « Annuler », sauf pendant un
 * démarrage : la feuille attend la réponse de l'hôte.
 */
@Composable
internal fun OutdoorStartSheet2027(
    scene: OutdoorStartScene2027,
    onKind: (OutdoorKind2027) -> Unit,
    onIntent: (StartIntent2027) -> Unit,
    messageFr: String? = null,
    preparation: (@Composable () -> Unit)? = null,
) {
    val busy by rememberUpdatedState(scene.busy)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != SheetValue.Hidden || !busy })
    ModalBottomSheet(onDismissRequest = { onIntent(StartIntent2027.Cancel) }, sheetState = state, modifier = Modifier.testTag("outing-start-sheet")) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            OutdoorStart2027(scene, onKind, onIntent, messageFr = messageFr, preparation = preparation)
        }
    }
}
