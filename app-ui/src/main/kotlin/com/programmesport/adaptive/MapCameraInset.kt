package com.programmesport.adaptive

/**
 * Camera inset for a map view covered by another surface.
 * A zero inset keeps the focal point at the view center and the usable size equal to the view.
 * The stored geographic target and the zoom stay owned by the caller: this only describes
 * where that target is drawn and how much of the view a fit may use.
 */
internal data class MapContentInset(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    val isZero: Boolean get() = left == 0 && top == 0 && right == 0 && bottom == 0

    fun focalX(width: Int): Double = (width + left - right) / 2.0

    fun focalY(height: Int): Double = (height + top - bottom) / 2.0

    fun usableWidth(width: Int): Int = (width - left - right).coerceAtLeast(0)

    fun usableHeight(height: Int): Int = (height - top - bottom).coerceAtLeast(0)
}

/**
 * Padding is expressed on the ancestor. Only the part that actually covers the child map
 * becomes camera padding. Zero ancestor padding returns a zero inset before any geometry,
 * so a map that is not hosted in the shell keeps today's center and fit.
 */
internal fun coveredMapInset(
    ancestorWidth: Int,
    ancestorHeight: Int,
    childX: Int,
    childY: Int,
    childWidth: Int,
    childHeight: Int,
    padLeft: Int,
    padTop: Int,
    padRight: Int,
    padBottom: Int,
): MapContentInset {
    if (padLeft == 0 && padTop == 0 && padRight == 0 && padBottom == 0) return MapContentInset()
    if (ancestorWidth <= 0 || ancestorHeight <= 0 || childWidth <= 0 || childHeight <= 0) return MapContentInset()
    val childRight = childX + childWidth
    val childBottom = childY + childHeight
    val left = (padLeft - childX).coerceIn(0, childWidth)
    val top = (padTop - childY).coerceIn(0, childHeight)
    val right = (childRight - (ancestorWidth - padRight)).coerceIn(0, childWidth - left)
    val bottom = (childBottom - (ancestorHeight - padBottom)).coerceIn(0, childHeight - top)
    return MapContentInset(left, top, right, bottom)
}
