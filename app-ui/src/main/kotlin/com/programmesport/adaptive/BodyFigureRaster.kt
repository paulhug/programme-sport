package com.programmesport.adaptive

import android.graphics.Bitmap
import android.graphics.Canvas
import com.programmesport.anatomy.AnatomyHitTester
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.BodySide
import com.programmesport.anatomy.BodySite
import com.programmesport.anatomy.Granularity
import com.programmesport.anatomy.Laterality
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.ArtNature
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill

/** One immutable, size-specific picture owned by the current Corps composition, never persisted. */
internal data class BodyFigureRaster(val bitmap: Bitmap?)

internal data class BodySelectionOverlay(val figure: NativeDrawOps, val regionSurface: Boolean,
    val sides: Map<BodySide, NativeDrawOps> = emptyMap())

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
            shapes.map { shape -> shape.site.side to listOf(
                DrawOp.FillPath(shape.art, Fill.Solid(Argb.rgb(0x8C7BFF)), .78f),
                DrawOp.StrokePath(shape.art, Argb.rgb(0xD9D2FF), 1.4f, .9f)) }
        }
        fun compile(side: BodySide?) = NativeDrawOps.compile(layers.map { shapes ->
            shapes.filter { side == null || it.first == side || it.first == BodySide.MIDLINE }.flatMap { it.second }
        }, listOf(0f to 0f, 420f to 0f), viewBox)
        if (layers.all { it.isEmpty() }) null else region.id.value to BodySelectionOverlay(
            compile(null), regionSurface,
            if (region.laterality == Laterality.PAIRED) listOf(BodySide.LEFT, BodySide.RIGHT).associateWith(::compile)
            else emptyMap())
    }.toMap()
}

/** Prepared with the raster on Default: no atlas load, path flattening or overlay compilation on a tap. */
internal class BodyFigureTouches private constructor(
    private val viewBox: Bounds,
    private val testers: List<Pair<Float, AnatomyHitTester>>,
    private val selections: Map<String, BodySelectionOverlay>,
) {
    fun hit(x: Float, y: Float, width: Float, height: Float): BodySite? {
        val viewport = AndroidSceneViewport.create(viewBox.left, viewBox.top, viewBox.right, viewBox.bottom, width, height) ?: return null
        val point = viewport.model(x, y) ?: return null
        return testers.firstNotNullOfOrNull { (offset, tester) ->
            tester.hit(point.first - offset, point.second, Granularity.REGION_BROAD)?.site
        }
    }

    fun selection(site: BodySite): BodySelectionOverlay? = selections[site.structure.value]?.let { overlay ->
        overlay.sides[site.side]?.let { overlay.copy(figure = it) } ?: overlay
    }

    companion object {
        fun compile(taxonomy: AnatomyTaxonomy, viewBox: Bounds, selections: Map<String, BodySelectionOverlay>): BodyFigureTouches {
            val geometry = TodayAnatomy.shared.renderer.atlas.hitGeometry(AnatomyLayerMode.MUSCLES)
            val testers = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).mapIndexed { index, view ->
                val figure = geometry[view]
                figure.shapes.forEach { it.path.bounds } // Real curves and bounds are cached off Main.
                index * 420f to AnatomyHitTester(taxonomy, figure)
            }
            return BodyFigureTouches(viewBox, testers, selections)
        }
    }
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
