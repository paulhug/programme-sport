package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas

/** One immutable, size-specific picture owned by the current Corps composition, never persisted. */
internal data class BodyFigureRaster(val bitmap: Bitmap?)

/** Called on Default. Large surfaces keep vector replay rather than allocating an unbounded bitmap. */
internal fun rasterBodyFigure(figure: NativeDrawOps, width: Int, height: Int): BodyFigureRaster {
    require(width > 0 && height > 0)
    if (width.toLong() * height > 4L * 1024 * 1024) return BodyFigureRaster(null) // At most 16 MiB ARGB.
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.density = Bitmap.DENSITY_NONE // The dimensions already are measured physical pixels.
    bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
    figure.draw(Canvas(bitmap), width.toFloat(), height.toFloat())
    return BodyFigureRaster(bitmap)
}
