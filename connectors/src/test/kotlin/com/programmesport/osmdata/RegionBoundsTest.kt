package com.programmesport.osmdata

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class RegionBoundsTest {
    @Test fun theTableFollowsTheCatalogExactlyAndEveryBoxIsValid() {
        val ids = OsmRegionCatalog.ALL.map { it.id }.toSet()
        assertEquals(ids, RegionBounds.ids)
        OsmRegionCatalog.ALL.forEach { region ->
            val box = RegionBounds.of(region.id)
            assertNotNull("bbox manquante pour ${region.id}", box)
            assertTrue("bbox invalide pour ${region.id}", box!!.valid())
        }
    }

    @Test fun knownRegionBoxesContainTheirKnownExtremesAndRejectUnknownIds() {
        val corse = RegionBounds.of("europe/france/corse")!!
        // Ajaccio et le cap Corse : l'enveloppe contient les deux.
        assertTrue(corse.contains(GeoPoint(41.93, 8.74)))
        assertTrue(corse.contains(GeoPoint(43.00, 9.35)))
        val norway = RegionBounds.of("europe/norway")!!
        assertTrue(norway.contains(GeoPoint(59.9, 10.7)))  // Oslo
        assertTrue(norway.contains(GeoPoint(70.6, 23.7)))  // Tromsø
        assertNull(RegionBounds.of("europe/france/inconnue"))
        assertNull(RegionBounds.of(""))
    }
}
