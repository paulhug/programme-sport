package com.programmesport.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.programmesport.ProgrammingPriority

/**
 * Small, centralized semantic color roles so priority/intensity read consistently across
 * screens instead of being re-decided ad hoc per composable. Reuses the theme's own palette
 * (see MainActivity's colorScheme) rather than introducing a second, disconnected set of
 * colors: priority/intensity are semantic roles on top of the same identity, not a new palette.
 */
/**
 * Shared spacing/shape scale for the two primitives every screen is built from (`Panel`,
 * `Page` in MainActivity.kt). One coherent, slightly more generous scale here changes the whole
 * application's density at once — the pattern this codebase already uses for navigation and
 * form-height fixes (`docs/DIAGNOSTIC-RECETTE-0.33.md`, défaut F) — rather than retouching
 * dozens of individual screens, which would drift back out of sync at the next one.
 */
object Spacing {
    val panelCorner = 20.dp
    val panelPadding = 16.dp
    val panelGap = 10.dp
    val pageGap = 16.dp
}

object Tokens {
    @Composable
    fun priorityColor(priority: ProgrammingPriority): Color = when (priority) {
        ProgrammingPriority.HIGH -> MaterialTheme.colorScheme.primary
        ProgrammingPriority.MEDIUM -> MaterialTheme.colorScheme.tertiary
        ProgrammingPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    /** Intensity is a free-form label from Coach.kt ("Difficile"/"Modérée"/"Facile"); the
     *  else branch keeps this safe if the engine ever introduces a new label. */
    @Composable
    fun intensityContainerColor(intensity: String): Color = when (intensity) {
        "Difficile" -> MaterialTheme.colorScheme.errorContainer
        "Modérée" -> MaterialTheme.colorScheme.tertiaryContainer
        "Facile" -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    @Composable
    fun intensityContentColor(intensity: String): Color = when (intensity) {
        "Difficile" -> MaterialTheme.colorScheme.onErrorContainer
        "Modérée" -> MaterialTheme.colorScheme.onTertiaryContainer
        "Facile" -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** Compact colored badge for a session's intensity label, reusing the same
 *  Surface+Text badge shape already used elsewhere (e.g. "100% Local", "SHA-256 Vérifié"). */
@Composable
fun IntensityBadge(intensity: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = Tokens.intensityContainerColor(intensity)) {
        Text(
            intensity,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Tokens.intensityContentColor(intensity),
        )
    }
}
