package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OsmPathSurfaceTest {
    @Test fun `asphalt is paved`() {
        assertEquals(false, OsmPathSurface.unpaved("asphalt", null))
    }

    @Test fun `gravel is unpaved`() {
        assertEquals(true, OsmPathSurface.unpaved("gravel", null))
    }

    @Test fun `wood bridge is paved`() {
        assertEquals(false, OsmPathSurface.unpaved("wood", null))
    }

    @Test fun `track without surface is unpaved`() {
        assertEquals(true, OsmPathSurface.unpaved(null, "track"))
    }

    @Test fun `footway without surface is unknown`() {
        assertNull(OsmPathSurface.unpaved(null, "footway"))
        assertNull(OsmPathSurface.unpaved(null, "cycleway"))
        assertNull(OsmPathSurface.unpaved(null, "residential"))
    }

    @Test fun `unknown surface is unknown`() {
        assertNull(OsmPathSurface.unpaved("cobblestone", null))
        assertNull(OsmPathSurface.unpaved(null, "path"))
    }

    @Test fun `french labels are mapped`() {
        assertEquals("Bitume", OsmPathSurface.labelFr("asphalt"))
        assertEquals("Gravier", OsmPathSurface.labelFr("gravel"))
        assertEquals("Terre", OsmPathSurface.labelFr("dirt"))
        assertEquals("Herbe", OsmPathSurface.labelFr("grass"))
        assertEquals("Sable", OsmPathSurface.labelFr("sand"))
        assertEquals("Pavés", OsmPathSurface.labelFr("paving_stones"))
        assertEquals("Rocher", OsmPathSurface.labelFr("rock"))
        assertNull(OsmPathSurface.labelFr("cobblestone"))
        assertNull(OsmPathSurface.labelFr(null))
    }
}
