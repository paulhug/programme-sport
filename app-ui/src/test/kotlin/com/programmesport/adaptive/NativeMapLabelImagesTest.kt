package com.programmesport.adaptive

import com.programmesport.regional.RegionalLabels
import org.junit.Assert.*
import org.junit.Test

class NativeMapLabelImagesTest {
    private fun key(text: String) = NativeMapLabelImageKey(text,2f,false,RegionalLabels.Role.SETTLEMENT)

    @Test fun unchangedTextAcrossViewportUpdatesReusesItsBitmapAndDroppingLabelsRetiresUnusedTextures() {
        val owner = NativeMapLabelImages()
        val style = Any()
        val first = listOf(key("Ceillac"),key("Lac Sainte-Anne"),key("Lac Miroir"))
        var bitmaps = 0
        val initial = NativeMapLabelImages.plan(owner.snapshot(style),first)
        bitmaps += initial.changed.size
        owner.published(style,initial)
        repeat(100) {
            val next = NativeMapLabelImages.plan(owner.snapshot(style),first.toList())
            bitmaps += next.changed.size
            assertTrue(next.removed.isEmpty())
            owner.published(style,next)
        }
        assertEquals(3,bitmaps)
        val reduced = NativeMapLabelImages.plan(owner.snapshot(style),first.take(1))
        assertTrue(reduced.changed.isEmpty())
        assertEquals(listOf(1,2),reduced.removed)
        owner.published(style,reduced)
        assertEquals(first.take(1),owner.snapshot(style))
    }

    @Test fun sameTextWithNewRolePaletteDensityOrActualStyleReceivesTheCorrectNewImage() {
        val owner = NativeMapLabelImages()
        val style = Any()
        val old = listOf(key("Lac Sainte-Anne"))
        owner.published(style,NativeMapLabelImages.plan(emptyList(),old))
        val corrected = old.map {it.copy(role=RegionalLabels.Role.WATER)}
        assertEquals(listOf(0),NativeMapLabelImages.plan(owner.snapshot(style),corrected).changed)
        assertEquals(listOf(0),NativeMapLabelImages.plan(owner.snapshot(style),old.map {it.copy(dark=true)}).changed)
        assertEquals(listOf(0),NativeMapLabelImages.plan(owner.snapshot(style),old.map {it.copy(density=3f)}).changed)
        val nextStyle = Any()
        assertTrue(owner.snapshot(nextStyle).isEmpty())
        assertEquals(listOf(0),NativeMapLabelImages.plan(owner.snapshot(nextStyle),old).changed)
        // An uncommitted preparation never changes which descriptors are actually in the current SDK style.
        assertEquals(old,owner.snapshot(style))
    }
}
