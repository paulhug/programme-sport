package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Coverage is a verified local archive, never inferred from cache counters. */
@Composable internal fun MapBackgroundNotice(online: Boolean, covered: Boolean, network: Boolean,
    onEnable: () -> Unit, onDownload: (() -> Unit)?, modifier: Modifier = Modifier, fundUnavailable: Boolean = true, partialCoverage: Boolean = false, minimumLocalZoom: Int? = null,
    onZoomToLocal: (() -> Unit)? = null, enlargedFromZoom: Int? = null, checkingLocal: Boolean = false) {
    Column(modifier.testTag("map-background-notice").padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (checkingLocal) Text("Vérification de la carte hors ligne…")
        else if (minimumLocalZoom != null) {
            Text(if (minimumLocalZoom > 18) "Cette archive nécessite un niveau de zoom non pris en charge ici ($minimumLocalZoom)."
                else "Cette carte hors ligne est disponible à partir du zoom $minimumLocalZoom.")
            onZoomToLocal?.let { TextButton(it, Modifier.heightIn(min = 48.dp).testTag("map-background-zoom-local")) { Text("Afficher au zoom $minimumLocalZoom") } }
            TextButton(onEnable, Modifier.heightIn(min = 48.dp).testTag("map-background-enable")) { Text("Réactiver le fond en ligne") }
            onDownload?.let { TextButton(it, enabled = network, modifier = Modifier.heightIn(min = 48.dp).testTag("map-background-download")) { Text("Télécharger cette zone") } }
        } else if (covered) {
            Text("Carte hors ligne", Modifier.testTag("map-background-local"), style = MaterialTheme.typography.labelMedium)
            enlargedFromZoom?.let { Text("Détails du zoom $it agrandis : aucun détail supplémentaire.") }
            if (partialCoverage) {
                Text("Une partie de la vue est hors de la carte téléchargée.")
                if (!online) {
                    TextButton(onEnable, Modifier.heightIn(min = 48.dp).testTag("map-background-enable")) { Text("Réactiver le fond en ligne") }
                    onDownload?.let { TextButton(it, enabled = network, modifier = Modifier.heightIn(min = 48.dp).testTag("map-background-download")) { Text("Télécharger cette zone") } }
                }
            }
        }
        else if (!online) {
            Text("Fond de carte en ligne désactivé")
            Text("Zone non téléchargée", Modifier.testTag("map-background-not-downloaded"))
            TextButton(onEnable, Modifier.heightIn(min = 48.dp).testTag("map-background-enable")) { Text("Réactiver le fond en ligne") }
            onDownload?.let { TextButton(it, enabled = network, modifier = Modifier.heightIn(min = 48.dp).testTag("map-background-download")) { Text("Télécharger cette zone") } }
        } else if (!network) {
            // The absence of a downloaded archive says nothing about admissible ambient cache pixels.
            Text("Zone non téléchargée", Modifier.testTag("map-background-not-downloaded"))
            Text(if (fundUnavailable) "Pas de réseau : fond de carte indisponible ici" else "Sans réseau")
        }
    }
}
