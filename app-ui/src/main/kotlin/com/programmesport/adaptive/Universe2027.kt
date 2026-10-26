package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Univers 2027 — chaque domaine a sa lumière (refonte « Opération premium », 26/10/2026).
 *
 * Jusqu'ici toute l'application portait le même violet pastel : on ne savait pas, d'un regard, si l'on était dans
 * l'effort, la santé ou le terrain. Un univers donne désormais une signature (dégradé de héros, accent, encre posée
 * dessus) ; les surfaces calmes, la typographie et les comportements restent communs.
 *
 * - **Entraînement** — braise : corail → rose → violet. L'effort, la chaleur, l'élan.
 * - **Santé** — lagon : turquoise → bleu. La précision, le calme.
 * - **Outdoor** — forêt : vert → émeraude → bleu pétrole. L'espace, le terrain.
 * - **Assistant** — nuit : indigo → violet. La conversation, la mémoire.
 * - **Aujourd'hui** — aurore : le mélange des quatre.
 *
 * Contraste : l'encre posée sur un dégradé ([Palette.onHero]) est blanche, et chaque dégradé garde au moins 4,5:1
 * avec elle dans ses zones de texte (couleurs foncées en bas et à gauche, là où se posent titres et chiffres).
 */
@Immutable
data class UniversePalette(
    /** Dégradé du héros, du haut-gauche au bas-droite. */
    val hero: List<Color>,
    /** Encre sur le héros. */
    val onHero: Color,
    /** Encre secondaire sur le héros. */
    val onHeroMuted: Color,
    /** Accent de l'univers sur une surface ordinaire (bouton principal, sélection, progression). */
    val accent: Color,
    val onAccent: Color,
    /** Fond teinté discret de l'univers (puces, cartes secondaires). */
    val tint: Color,
    val onTint: Color,
) {
    val brush: Brush get() = Brush.linearGradient(hero)
}

enum class Universe { TODAY, TRAINING, HEALTH, OUTDOOR, ASSISTANT }

object Universes {
    fun palette(u: Universe, dark: Boolean): UniversePalette = when (u) {
        Universe.TRAINING -> if (dark) UniversePalette(
            hero = listOf(Color(0xFFB2361F), Color(0xFFA1245A), Color(0xFF4B2A9E)),
            onHero = Color.White, onHeroMuted = Color(0xFFFFE3DA),
            accent = Color(0xFFFF8A66), onAccent = Color(0xFF3A0E02),
            tint = Color(0xFF3A1F22), onTint = Color(0xFFFFD9CC),
        ) else UniversePalette(
            hero = listOf(Color(0xFFE5532F), Color(0xFFC8306C), Color(0xFF5B34C4)),
            onHero = Color.White, onHeroMuted = Color(0xFFFFE8E0),
            accent = Color(0xFFD9442A), onAccent = Color.White,
            tint = Color(0xFFFFE9E2), onTint = Color(0xFF5A1A0B),
        )
        Universe.HEALTH -> if (dark) UniversePalette(
            hero = listOf(Color(0xFF0E6A6A), Color(0xFF145A8C), Color(0xFF22346E)),
            onHero = Color.White, onHeroMuted = Color(0xFFD5F2F2),
            accent = Color(0xFF5ED6CF), onAccent = Color(0xFF00302E),
            tint = Color(0xFF14302F), onTint = Color(0xFFC8F1EE),
        ) else UniversePalette(
            hero = listOf(Color(0xFF0F8784), Color(0xFF1A6FB0), Color(0xFF2F4AA0)),
            onHero = Color.White, onHeroMuted = Color(0xFFE0F6F5),
            accent = Color(0xFF0E7C79), onAccent = Color.White,
            tint = Color(0xFFDDF4F2), onTint = Color(0xFF053B39),
        )
        Universe.OUTDOOR -> if (dark) UniversePalette(
            hero = listOf(Color(0xFF2F6B2C), Color(0xFF14674F), Color(0xFF16506A)),
            onHero = Color.White, onHeroMuted = Color(0xFFDDF0D8),
            accent = Color(0xFF8BD47F), onAccent = Color(0xFF0C3307),
            tint = Color(0xFF1C2E1B), onTint = Color(0xFFD3EFCC),
        ) else UniversePalette(
            hero = listOf(Color(0xFF3B8A33), Color(0xFF178060), Color(0xFF1B6684)),
            onHero = Color.White, onHeroMuted = Color(0xFFE5F5E1),
            accent = Color(0xFF2E7A28), onAccent = Color.White,
            tint = Color(0xFFE3F3DE), onTint = Color(0xFF13380F),
        )
        Universe.ASSISTANT -> if (dark) UniversePalette(
            hero = listOf(Color(0xFF2D2A7A), Color(0xFF4B2F94), Color(0xFF6A2E8E)),
            onHero = Color.White, onHeroMuted = Color(0xFFE5E0FF),
            accent = Color(0xFFB4A6FF), onAccent = Color(0xFF221A55),
            tint = Color(0xFF26233F), onTint = Color(0xFFE2DCFF),
        ) else UniversePalette(
            hero = listOf(Color(0xFF3B3AA8), Color(0xFF5C3BC0), Color(0xFF8A3CB4)),
            onHero = Color.White, onHeroMuted = Color(0xFFEDE9FF),
            accent = Color(0xFF5641C2), onAccent = Color.White,
            tint = Color(0xFFECE8FF), onTint = Color(0xFF231A5C),
        )
        Universe.TODAY -> if (dark) UniversePalette(
            hero = listOf(Color(0xFF4B2A9E), Color(0xFF145A8C), Color(0xFF14674F)),
            onHero = Color.White, onHeroMuted = Color(0xFFE5E8FF),
            accent = Color(0xFFC3B2FF), onAccent = Color(0xFF271850),
            tint = Color(0xFF25233C), onTint = Color(0xFFE9E0FF),
        ) else UniversePalette(
            hero = listOf(Color(0xFF5B34C4), Color(0xFF1A6FB0), Color(0xFF178060)),
            onHero = Color.White, onHeroMuted = Color(0xFFEAE6FF),
            accent = Color(0xFF6750B7), onAccent = Color.White,
            tint = Color(0xFFEAE2FF), onTint = Color(0xFF302056),
        )
    }
}

/** La palette de l'univers [u] dans le thème courant (clair ou sombre lu sur le fond). */
@Composable
internal fun universe(u: Universe): UniversePalette = Universes.palette(u, MaterialTheme.colorScheme.background.luminance() < .2f)

/** Un fond de héros : le dégradé de l'univers, avec une lumière douce en haut à droite. */
@Composable
internal fun HeroBackground(palette: UniversePalette, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(palette.brush).drawBehind {
        val c = androidx.compose.ui.geometry.Offset(size.width * .92f, 0f)
        val r = size.maxDimension * .75f
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .20f), Color.Transparent), center = c, radius = r), radius = r, center = c)
    }, content = content)
}
