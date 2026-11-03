package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Coverage is a verified local archive, never inferred from cache counters. */
@Composable internal fun MapBackgroundNotice(online: Boolean, covered: Boolean, network: Boolean,
    onEnable: () -> Unit, onDownload: (() -> Unit)?, modifier: Modifier = Modifier, fundUnavailable: Boolean = true, partialCoverage: Boolean = false) {
    Column(modifier.testTag("map-background-notice").padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (covered) {
            Text("Carte hors ligne", Modifier.testTag("map-background-local"), style = MaterialTheme.typography.labelMedium)
            if (partialCoverage) Text("Une partie de la vue est hors de la carte téléchargée.")
        }
        else if (!online) {
            Text("Fond de carte en ligne désactivé")
            Text("Pas de carte téléchargée ici.")
            TextButton(onEnable, Modifier.heightIn(min = 48.dp).testTag("map-background-enable")) { Text("Réactiver le fond en ligne") }
            onDownload?.let { TextButton(it, enabled = network, modifier = Modifier.heightIn(min = 48.dp).testTag("map-background-download")) { Text("Télécharger cette zone") } }
        } else if (!network) Text(if (fundUnavailable) "Pas de réseau : fond de carte indisponible ici" else "Sans réseau")
    }
}
