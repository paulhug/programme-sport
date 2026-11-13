package com.programmesport.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.*
import org.junit.Test

/** Actual glyph/marker rectangles as consumed by Canvas; authored only, no rendering claim. */
class OfflineMapLabelPlacementTest {
    private val glyphs=Rect(0f,-13f,92f,3f)
    private val viewport=Size(300f,200f)
    @Test fun anUnobstructedNameKeepsItsExactExistingBaseline() {
        val baseline=Offset(105f,95f)
        assertEquals(baseline,mapLabelBaseline(baseline,glyphs,viewport,listOf(Rect(0f,0f,10f,10f))))
    }
    @Test fun realGpsAndSearchMarkerBoundsMoveTheSameNameWithoutChangingItsSize() {
        val marker=Rect(86f,86f,114f,114f)
        val moved=mapLabelBaseline(Offset(105f,95f),glyphs,viewport,listOf(marker))
        assertFalse(glyphs.translate(moved).overlaps(marker))
        assertEquals(92f,glyphs.translate(moved).width,0f)
        assertTrue(glyphs.translate(moved).left>=0f)
        assertTrue(glyphs.translate(moved).right<=viewport.width)
    }
    @Test fun edgeMarkerStillKeepsAllGlyphsInTheViewport() {
        val marker=Rect(280f,80f,308f,108f)
        val moved=mapLabelBaseline(Offset(299f,90f),glyphs,viewport,listOf(marker))
        val rect=glyphs.translate(moved)
        assertTrue(rect.left>=0f && rect.right<=viewport.width)
        assertTrue(rect.top>=0f && rect.bottom<=viewport.height)
        assertFalse(rect.overlaps(marker))
    }
    @Test fun aCompletelyOccupiedViewportReturnsANamePlacementInsteadOfDroppingTheName() {
        val at=mapLabelBaseline(Offset(105f,95f),glyphs,viewport,listOf(Rect(0f,0f,300f,200f)))
        assertTrue(at.x.isFinite() && at.y.isFinite())
        assertEquals(glyphs.size,glyphs.translate(at).size)
    }
}
