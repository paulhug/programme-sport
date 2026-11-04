package com.programmesport.map

/** D48: same green/violet identities, with lightness selected for the displayed basemap mode.
 * Contrast is established for each line colour alone, never by including its separation contour.
 */
object RouteOverlayStyle {
    data class Palette(val route: String, val measured: String, val contour: String)
    fun palette(dark: Boolean): Palette = if (dark)
        Palette("#4FD1B3", "#B79CF0", "#111312")
        else Palette("#0A5A4B", "#55389F", "#FFFFFF")
    const val CONTOUR_EACH_SIDE_PX = 1.5f
    fun haloWidth(lineWidth: Float): Float = lineWidth + 2 * CONTOUR_EACH_SIDE_PX
}
