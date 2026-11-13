package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import com.programmesport.regional.RegionalVectorDownloadPlan

/** A prepared area is read-only. Only this second explicit action can start its network transfer. */
@Composable internal fun RegionalDownloadPanel(plan: RegionalVectorDownloadPlan?, busy: Boolean, publishing: Boolean,
    network: Boolean, onStart: (RegionalVectorDownloadPlan, String) -> Unit, onCancel: () -> Unit, onClose: () -> Unit) {
    if (plan == null) return
    var title by rememberSaveable(plan.west, plan.south, plan.east, plan.north) { mutableStateOf("Ma carte hors ligne") }
    Column(Modifier.fillMaxWidth().testTag("regional-download-review"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Préparer ma carte hors ligne", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(plan.maximumNoticeFr, Modifier.testTag("regional-download-maximum"))
        Text("C’est un plafond, pas une estimation : le volume réel peut être inférieur. La carte n’est disponible qu’après réception complète et vérification.")
        Text("La zone est celle affichée lors de la préparation. Déplacer la carte ne change pas cette proposition ; prépare-la à nouveau pour changer de zone.")
        OutlinedTextField(title, { title = it.take(120) }, label = { Text("Nom de cette carte") }, enabled = !busy,
            modifier = Modifier.fillMaxWidth().testTag("regional-download-title"))
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (publishing) "Vérification et installation de la carte…" else "Réception de la carte…",
                Modifier.testTag("regional-download-phase").semantics { liveRegion = LiveRegionMode.Polite })
            TextButton(onCancel, enabled = !publishing, modifier = Modifier.heightIn(min = 48.dp).testTag("regional-download-cancel")) { Text("Annuler le téléchargement") }
        } else {
            Button({ onStart(plan, title.trim()) }, enabled = network && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("regional-download-confirm")) { Text("Télécharger cette carte") }
            if (!network) Text("Une connexion est nécessaire pour télécharger cette carte.")
            TextButton(onClose, Modifier.heightIn(min = 48.dp).testTag("regional-download-close")) { Text("Fermer sans télécharger") }
        }
    }
}

/** Announce final outcomes and refusals without relying on the moving progress indicator. */
@Composable internal fun RegionalDownloadNotice(message: String?, error: String?) {
    message?.let { Text(it, Modifier.testTag("regional-map-message").semantics { liveRegion = LiveRegionMode.Polite }) }
    error?.let { Text(it, Modifier.testTag("regional-map-error").semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error) }
}
