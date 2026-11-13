package com.programmesport.regional

import org.junit.Assert.*
import org.junit.Test

class RegionalVectorParentZoomPlanTest {
    @Test fun everyParentOfTheSelectedZoneIsExplicitlyRequestedWithinTheSameGlobalCaps() {
        val plan=RegionalVectorDownloadPlan.create(2.350,48.850,2.351,48.851)
        val tiles=plan.tiles().toSet()
        for(z in 0..14) {
            val (x,y)=VectorTile.tileIndex(z,2.3505,48.8505)
            assertTrue("Actual parent tile at zoom $z",RegionalVectorDownloadPlan.Tile(z,x,y) in tiles)
        }
        assertEquals((0..14).toSet(),tiles.map {it.z}.toSet())
        assertTrue(tiles.size<=3000)
        assertEquals(50_000_000L,plan.maximumDownloadBytes)
        assertEquals(50_000_000L,plan.maximumArchiveBytes)
        assertEquals(48_000_000L,RegionalVectorDownloadPlan.MAX_RAW_BYTES)
    }

    @Test fun parentCoverageDoesNotLiftTileCountOrAcceptAnAntimeridianRectangle() {
        assertThrows(IllegalArgumentException::class.java) {
            RegionalVectorDownloadPlan.create(-10.0,35.0,20.0,55.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RegionalVectorDownloadPlan.create(179.0,0.0,-179.0,1.0)
        }
    }
}
