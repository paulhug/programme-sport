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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/*
 * États d'attente partagés par les univers : une même grammaire partout (Santé l'a fixée). Une lecture en cours dit
 * ce qui se lit ; un calcul qui n'aboutit pas dit ce qui reste vrai et offre de réessayer. Jamais un cercle muet au
 * milieu d'une page, jamais un message d'exception.
 */

/** Un calcul local qui n'a pas abouti : rien n'est perdu, relancer a un sens. */
internal const val UNAVAILABLE_FR = "Calcul indisponible. Tes données sont conservées ; tu peux réessayer."

/**
 * Lecture ou calcul en cours : barre indéterminée et la phrase de ce qui se fait. TalkBack l'annonce ([announce]) ;
 * une phrase d'avancement qui change souvent (lecture de l'archive Santé) ne s'annonce pas à chaque pas.
 */
@Composable
internal fun Reading2027(textFr: String, modifier: Modifier = Modifier, tag: String = "reading", announce: Boolean = true) {
    // Première impression (18/11) : la forme de ce qui arrive plutôt qu'une barre et un « Lecture… » seuls.
    // Des cartes fantômes fixes (aucune animation), la phrase dessous pour TalkBack et la compréhension.
    val ghost = MaterialTheme.colorScheme.surfaceContainer
    val line = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier.fillMaxWidth().semantics {
        if (announce) liveRegion = LiveRegionMode.Polite
        progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo.Indeterminate
    }.testTag(tag), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(1f, .82f, .64f).forEach { width ->
            Row(Modifier.fillMaxWidth(width).clip(RoundedCornerShape(20.dp)).background(ghost).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(line))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(.7f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(line))
                    Box(Modifier.fillMaxWidth(.45f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(line))
                }
            }
        }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(SportIcons.Info, MaterialTheme.colorScheme.onSurfaceVariant, 32.dp)
            Text(textFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        retry?.let { FilledTonalButton(it, Modifier.heightIn(min = 48.dp).testTag("$tag-retry")) { Text("Réessayer") } }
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
