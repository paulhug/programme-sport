package com.programmesport.regional

import com.programmesport.MapBounds
import org.junit.Assert.*
import org.junit.Test

class DemModulePlanTest {
    /** Vallée de Chamonix ; comptes vérifiés par un calcul slippy indépendant du code Kotlin. */
    private fun chamonix() = MapBounds(6.80, 45.85, 6.95, 45.98)

    @Test fun chamonixPyramidMatchesIndependentTileMath() {
        val plan = DemModulePlan.plan(chamonix())
        assertEquals(24, plan.tileCount)
        assertEquals((0..12).toSet(), plan.tiles().map { it.z }.toSet())
        val byZoom = plan.tiles().groupingBy { it.z }.eachCount()
        for (z in 0..10) assertEquals("zoom $z", 1, byZoom[z])
        assertEquals(4, byZoom[11])
        assertEquals(9, byZoom[12])
        // Tuile de niveau 10 contenant Chamonix, connue indépendamment.
        assertTrue(DemModulePlan.Tile(10, 531, 364) in plan.tiles())
        assertEquals(24L * 90 * 1024, plan.estimatedBytes)
    }

    @Test fun alpsAcceptedFranceRefusedWithClearFrenchLimit() {
        // 8 235 tuiles ≈ 0,76 Go estimés : accepté.
        assertEquals(8235, DemModulePlan.plan(MapBounds(5.0, 43.5, 12.0, 48.0)).tileCount)
        // 41 217 tuiles ≈ 3,7 Go estimés : refusé sur le plafond d'octets.
        val refused = assertThrows(IllegalArgumentException::class.java) {
            DemModulePlan.plan(MapBounds(-5.5, 41.0, 10.0, 51.5))
        }
        assertTrue(refused.message, refused.message!!.contains("1,5 Go"))
        assertTrue(refused.message!!.contains("Réduisez la zone"))
        // Europe entière : dépasse toutes les limites.
        assertThrows(IllegalArgumentException::class.java) {
            DemModulePlan.plan(MapBounds(-10.0, 35.0, 30.0, 70.0))
        }
    }

    @Test fun invalidBoundsOrZoomsAreRefused() {
        // Antiméridien, NaN, hors limite Mercator.
        listOf(
            MapBounds(179.0, 0.0, -179.0, 1.0),
            MapBounds(Double.NaN, 0.0, 1.0, 1.0),
            MapBounds(0.0, -86.0, 1.0, 86.0),
        ).forEach { box ->
            assertThrows(IllegalArgumentException::class.java) { DemModulePlan.plan(box) }
        }
        // La source Terrarium admise s'arrête à z15.
        assertThrows(IllegalArgumentException::class.java) { DemModulePlan.plan(chamonix(), 16) }
        // Niveau de détail réduit : pyramide complète jusqu'à z10, une tuile par niveau.
        val small = DemModulePlan.plan(chamonix(), 10)
        assertEquals(11, small.tileCount)
        assertEquals((0..10).toSet(), small.tiles().map { it.z }.toSet())
    }
}
