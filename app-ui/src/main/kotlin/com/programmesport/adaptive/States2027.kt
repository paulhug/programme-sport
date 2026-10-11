package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/*
 * États d'attente partagés par les univers : une même grammaire partout (Santé l'a fixée). Une lecture en cours dit
 * ce qui se lit ; un calcul qui n'aboutit pas dit ce qui reste vrai et offre de réessayer. Jamais un cercle muet au
 * milieu d'une page, jamais un message d'exception.
 */

/** Un calcul local qui n'a pas abouti : rien n'est perdu, relancer a un sens. */
internal const val UNAVAILABLE_FR = "Ce calcul n'a pas abouti. Vos données sont conservées ; vous pouvez le relancer."

/**
 * Lecture ou calcul en cours : barre indéterminée et la phrase de ce qui se fait. TalkBack l'annonce ([announce]) ;
 * une phrase d'avancement qui change souvent (lecture de l'archive Santé) ne s'annonce pas à chaque pas.
 */
@Composable
internal fun Reading2027(textFr: String, modifier: Modifier = Modifier, tag: String = "reading", announce: Boolean = true) {
    Column(modifier.fillMaxWidth().semantics { if (announce) liveRegion = LiveRegionMode.Polite }.testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(textFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Ce qui n'a pas abouti : la phrase (ce qui reste vrai, ce que l'on peut faire) et « Réessayer » quand relancer a un
 * sens. Pas la couleur d'erreur : rien n'est perdu, il s'agit d'une attente qui a échoué.
 */
@Composable
internal fun Unavailable2027(textFr: String, retry: (() -> Unit)?, modifier: Modifier = Modifier, tag: String = "unavailable") {
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(textFr, style = MaterialTheme.typography.bodyMedium)
        retry?.let { OutlinedButton(it, Modifier.testTag("$tag-retry")) { Text("Réessayer") } }
    }
}
