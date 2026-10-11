package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/*
 * Texte agrandi (jusqu'à 200 %) sur un écran étroit (360 dp) : des outils partagés pour que rien ne se coupe
 * lettre à lettre ni ne disparaisse. Constat du banc (pas une mesure Galaxy) : une étiquette posée dans une
 * rangée à côté d'une date, d'une valeur ou d'un bouton tombait à quelques pixels de large ; un titre coupait
 * ses mots ; la seconde action d'une paire « précédent / suivant » s'effondrait en colonne invisible.
 */

/** Texte nettement agrandi : quelques écrans choisissent alors une disposition plus simple (tout défile, moins de décor). */
@Composable
internal fun largeText(): Boolean = LocalDensity.current.fontScale >= 1.3f

/**
 * Une étiquette et ce qui l'accompagne (date, valeur, action) : côte à côte quand l'étiquette garde au moins
 * [labelShare] de la largeur (ou sa largeur naturelle si elle est plus courte) et son plus long mot ; sinon
 * l'un sous l'autre, chacun sur toute la largeur. Côte à côte, les deux sont centrés verticalement.
 * La décision lit les mesures intrinsèques : ni l'un ni l'autre ne doit contenir de `SubcomposeLayout`
 * (`BoxWithConstraints`, `FitText`, listes paresseuses).
 */
@Composable
internal fun LabelAndTrailing(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    labelShare: Float = .5f,
    stackedGap: Dp = 2.dp,
    /** Empilé : le compagnon à droite (une action « suivant ») plutôt qu'à gauche. */
    stackedEnd: Boolean = false,
    label: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Layout(content = { Box { label() }; Box { trailing() } }, modifier = modifier) { measurables, c ->
        val l = measurables[0]; val t = measurables[1]
        val gap = spacing.roundToPx()
        val lMax = l.maxIntrinsicWidth(Constraints.Infinity)
        val tMax = t.maxIntrinsicWidth(Constraints.Infinity)
        val w = if (c.hasBoundedWidth) c.maxWidth else lMax + gap + tMax
        val need = maxOf(l.minIntrinsicWidth(Constraints.Infinity), minOf(lMax, (w * labelShare).toInt()))
        if (tMax + gap + need <= w) {
            val tp = t.measure(Constraints(maxWidth = tMax.coerceAtMost(w)))
            val lp = l.measure(Constraints(maxWidth = (w - tp.width - gap).coerceAtLeast(0)))
            val h = maxOf(lp.height, tp.height).coerceIn(c.minHeight, c.maxHeight)
            layout(w, h) { lp.place(0, (h - lp.height) / 2); tp.place(w - tp.width, (h - tp.height) / 2) }
        } else {
            val lp = l.measure(Constraints(maxWidth = w))
            val tp = t.measure(Constraints(maxWidth = w))
            val g = stackedGap.roundToPx()
            layout(w, lp.height + g + tp.height) { lp.place(0, 0); tp.place(if (stackedEnd) w - tp.width else 0, lp.height + g) }
        }
    }
}

/** Deux actions opposées (précédent / suivant) : aux deux bords si elles tiennent entières, l'une sous l'autre sinon. */
@Composable
internal fun ActionPair(modifier: Modifier = Modifier, start: @Composable () -> Unit, end: @Composable () -> Unit) =
    LabelAndTrailing(modifier, spacing = 4.dp, labelShare = 1f, stackedGap = 0.dp, stackedEnd = true, label = start, trailing = end)

/**
 * Un titre dont aucun mot n'est coupé : la taille ne baisse (jusqu'à [minScale]) que si le plus long mot ne
 * tient pas dans la largeur ; sinon le style est rendu tel quel. [modifier] s'applique au texte (sémantique, tag).
 */
@Composable
internal fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null, minScale: Float = .55f) {
    val measurer = rememberTextMeasurer()
    val base = if (fontWeight != null) style.copy(fontWeight = fontWeight) else style
    BoxWithConstraints {
        val max = constraints.maxWidth
        val scale = remember(text, base, max) {
            if (!constraints.hasBoundedWidth || !base.fontSize.isSpecified) 1f else {
                // Unités insécables : les mots, et les morceaux d'un mot composé (la ligne peut casser après un trait d'union).
                val units = text.split(Regex("\\s+|(?<=-)")).filter { it.isNotBlank() }.distinct()
                fun widest(s: Float) = units.maxOfOrNull { measurer.measure(it, base.scaled(s), maxLines = 1, softWrap = false).size.width } ?: 0
                var s = 1f
                while (s > minScale && widest(s) > max) s -= .05f
                s.coerceAtLeast(minScale)
            }
        }
        Text(text, modifier, style = base.scaled(scale), color = color)
    }
}

private fun TextStyle.scaled(s: Float): TextStyle = if (s >= 1f || !fontSize.isSpecified) this else
    copy(fontSize = fontSize * s, lineHeight = if (lineHeight.isSpecified) lineHeight * s else lineHeight)
