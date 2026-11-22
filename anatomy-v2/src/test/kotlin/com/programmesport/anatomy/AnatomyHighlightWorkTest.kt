package com.programmesport.anatomy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnatomyHighlightWorkTest {
    @Test fun indexedSelectionKeepsEveryStructureFallbackAndDrawingOrder() {
        val taxonomy = AnatomyV2.default.taxonomy
        val geometries = listOf(AnatomyV2.default.geometry, AnatomyAtlas2027.load(taxonomy).geometry())
        geometries.forEach { geometry ->
            val highlighter = AnatomyHighlighter(taxonomy, geometry)
            BodyView.entries.forEach { view ->
                val figure = geometry[view]
                taxonomy.structures.forEach { structure ->
                    val direct = figure.shapesOf(structure.id)
                    val parts = taxonomy.parts(structure.id).flatMap { figure.shapesOf(it.id) }
                    val region = if (structure.kind == StructureKind.REGION) structure.id else structure.region
                    val fine = figure.shapes.filter { taxonomy.fineRegionOf(it.site.structure) == region }
                    val broad = figure.shapes.filter { taxonomy.broadRegionOf(it.site.structure) == taxonomy.broadRegionOf(region) }
                    val shapes = direct.ifEmpty { parts.ifEmpty { fine.ifEmpty { broad } } }
                    val via = structure.id.takeIf { direct.isEmpty() && parts.isEmpty() && structure.kind != StructureKind.REGION }
                    assertEquals("${geometry.version} $view ${structure.id}", shapes to via,
                        highlighter.shapesFor(figure, structure.id))
                }
                // A different figure of the same view must not receive cached shapes from this one.
                val trimmed = figure.copy(shapes = figure.shapes.take(1))
                val structure = trimmed.shapes.single().site.structure
                assertEquals(trimmed.shapes to null, highlighter.shapesFor(trimmed, structure))
            }
        }
    }

    @Test fun changingHighlightedRegionsDoesNotRescanTheAtlasForEveryHighlight() {
        val taxonomy = AnatomyV2.default.taxonomy
        val geometry = AnatomyAtlas2027.load(taxonomy).geometry()
        var visits = 0
        val figures = geometry.figures.mapValues { (_, figure) ->
            val original = figure.shapes
            figure.copy(shapes = object : AbstractList<AnatomyShape>() {
                override val size get() = original.size
                override fun get(index: Int): AnatomyShape { visits++; return original[index] }
            })
        }
        val indexed = AnatomyGeometry(geometry.version, geometry.provenance, figures)
        val highlighter = AnatomyHighlighter(taxonomy, indexed)
        val highlights = taxonomy.structures.map {
            Highlight(it.id, role = HighlightRole.PRIMARY, intensity = .5f)
        }
        BodyView.entries.forEach { view ->
            visits = 0
            val paints = highlighter.paint(view, highlights)
            assertTrue("every visible shape remains covered", paints.isNotEmpty())
            val fullAtlasVisits = visits
            assertTrue("$view: $fullAtlasVisits shape visits for ${figures.getValue(view).shapes.size} shapes",
                fullAtlasVisits <= figures.getValue(view).shapes.size * 3)
            val selected = Highlight(StructureId.muscle("pectoralis_major"), setOf(BodySide.LEFT), HighlightRole.SELECTED)
            val next = highlighter.paint(view, highlights + selected)
            val expectedSelected = highlighter.shapesFor(geometry[view], selected.structure).first
                .filter { it.site.side == BodySide.LEFT || it.site.side == BodySide.MIDLINE }.map { it.id }.toSet()
            assertEquals(expectedSelected, next.filter { it.role == HighlightRole.SELECTED }.map { it.shapeId }.toSet())
            assertEquals(paints.map { it.shapeId }, next.map { it.shapeId })
        }
    }
}
