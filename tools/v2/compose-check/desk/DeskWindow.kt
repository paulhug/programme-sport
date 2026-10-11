package demo2027

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density

/**
 * Fenêtre des rendus de banc : 430 dp et police normale par défaut ; `DESK_WIDTH_DP=360 DESK_FONT_SCALE=2`
 * pour chercher ce qui casse sur un petit téléphone avec les grands caractères (pas une mesure Galaxy).
 */
object DeskWindow {
    val widthDp: Float = System.getenv("DESK_WIDTH_DP")?.toFloatOrNull() ?: 430f
    val fontScale: Float = System.getenv("DESK_FONT_SCALE")?.toFloatOrNull() ?: 1f
    /** Un écran de téléphone : la hauteur ne change pas avec la police (ce qui ne tient pas doit défiler). */
    fun size(heightDp: Float) = Size(widthDp * 2, heightDp * 2)
    /** Une longue page capturée d'un seul tenant : elle s'allonge avec la police pour que tout reste atteignable. */
    fun canvas(heightDp: Float) = Size(widthDp * 2, heightDp * 2 * fontScale.coerceAtLeast(1f))
    val density = Density(2f, fontScale)
}
