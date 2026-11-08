package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.ArtNature
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill

/** One immutable, size-specific picture owned by the current Corps composition, never persisted. */
internal data class BodyFigureRaster(val bitmap: Bitmap?)

internal data class BodySelectionOverlay(val figure: NativeDrawOps, val regionSurface: Boolean)

/** Selection is geometry already known from this atlas, not a new journal reading.
 * Compile its small replay layers on Default alongside the initial picture, never on a tap. */
internal fun compileBodySelectionOverlays(taxonomy: AnatomyTaxonomy, viewBox: Bounds): Map<String, BodySelectionOverlay> {
    val atlas = TodayAnatomy.shared.renderer.atlas
    return taxonomy.regions.mapNotNull { region ->
        val muscles = taxonomy.structuresIn(region.id).filter { it.id.value.startsWith("muscle:") }.mapTo(HashSet()) { it.id }
        val views = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR)
        val muscleShapes = views.map { view -> atlas[view].shapes.filter { it.site.structure in muscles && it.nature == ArtNature.MUSCLE } }
        // Knees, elbows, hands and feet have known atlas zones/skin rather than a
        // superficial muscle. Selecting them must not wait for a muscle-only rendering.
        val regionalSites = (taxonomy.childRegions(region.id).map { it.id } + region.id).toSet()
        val regionSurface = muscleShapes.all { it.isEmpty() }
        val selectedShapes = if (regionSurface) views.map { view ->
            atlas[view].shapes.filter { it.site.structure in regionalSites && it.nature in setOf(ArtNature.SKIN, ArtNature.ZONE) }
        } else muscleShapes
        val layers = selectedShapes.map { shapes ->
            shapes.flatMap { shape ->
                listOf(DrawOp.FillPath(shape.art, Fill.Solid(Argb.rgb(0x8C7BFF)), .78f),
                    DrawOp.StrokePath(shape.art, Argb.rgb(0xD9D2FF), 1.4f, .9f))
            }
        }
        if (layers.all { it.isEmpty() }) null else region.id.value to BodySelectionOverlay(
            NativeDrawOps.compile(layers, listOf(0f to 0f, 420f to 0f), viewBox), regionSurface)
    }.toMap()
}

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
