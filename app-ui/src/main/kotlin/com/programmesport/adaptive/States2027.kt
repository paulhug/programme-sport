package com.programmesport.adaptive

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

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

/** Fenêtre pendant laquelle un reçu offre « Annuler » (décision D6). */
internal const val RECEIPT_UNDO_MS = 10_000L

/**
 * Reçu après effet réel (décision D6) : ce qui a été fait ([textFr]) et où le retrouver ([whereFr]). Une écriture
 * réversible offre « Annuler » ([undo]) pendant [RECEIPT_UNDO_MS] — davantage si le système le demande pour les
 * personnes qui ont besoin de plus de temps — ou jusqu'à ce que l'hôte retire le reçu à la prochaine action. Annuler
 * appelle l'hôte, qui écrit une correction (jamais un effacement silencieux) ; le bouton disparaît aussitôt, une seule
 * annulation possible. Une écriture irréversible s'est confirmée avant : `undo = null`, aucune annulation trompeuse.
 * Même place partout : au-dessus de la barre d'action, ou en bas de page sans barre. Un nouveau [key] (autre écriture)
 * rouvre la fenêtre ; [closed] prévient l'hôte quand elle se ferme sans annulation.
 */
@Composable
internal fun Receipt2027(
    textFr: String,
    undo: (() -> Unit)?,
    modifier: Modifier = Modifier,
    whereFr: String? = null,
    tag: String = "receipt",
    key: Any? = textFr,
    closed: (() -> Unit)? = null,
) {
    val a11y = LocalAccessibilityManager.current
    val window = remember(a11y) {
        a11y?.calculateRecommendedTimeoutMillis(RECEIPT_UNDO_MS, containsIcons = false, containsText = true, containsControls = true) ?: RECEIPT_UNDO_MS
    }
    var open by remember(key) { mutableStateOf(undo != null) }
    if (undo != null && open) LaunchedEffect(key) { delay(window); open = false; closed?.invoke() }
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), modifier = modifier.fillMaxWidth().testTag(tag)) {
        LabelAndTrailing(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), stackedEnd = true, label = {
            Column(Modifier.padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(textFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("$tag-text"))
                whereFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }) {
            if (undo != null && open) TextButton({ open = false; undo() }, Modifier.heightIn(min = 48.dp).testTag("$tag-undo")) { Text("Annuler") }
        }
    }
}

/**
 * Passage d'un lieu à l'autre dans un univers : le mouvement dit la profondeur. Un lieu plus précis ([deeper] > 0)
 * entre par la droite, le retour par la gauche ; un court glissement (un dixième de largeur) et un fondu. Mouvement
 * réduit ou hors premier plan : rien ne bouge.
 */
internal fun depthTransition(motion: Boolean, deeper: Int): ContentTransform =
    if (!motion) EnterTransition.None togetherWith ExitTransition.None
    else (slideInHorizontally(tween(240)) { deeper * it / 10 } + fadeIn(tween(200))) togetherWith
        (slideOutHorizontally(tween(200)) { -deeper * it / 10 } + fadeOut(tween(140)))
