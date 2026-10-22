package com.programmesport.experience.outdoor

import com.programmesport.CellAltitude
import com.programmesport.GeoPoint
import com.programmesport.IgnRelief
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.OutingPersistence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Grille et lieux mémorisés depuis des cellules déjà obtenues. Pas de réseau. */
class OpenDataOutdoorTest {
    @Test fun eachCellKeepsItsOwnSourceAndAnOutOfRangeValueBecomesAHole() {
        val route = route()
        val probes = AltitudeCorridor2027.probes(route)
        assertTrue(probes.size >= 4)
        val cells = probes.mapIndexed { index, _ ->
            when (index) {
                0 -> CellAltitude(2012.0, IgnRelief.SOURCE_FR)
                1 -> CellAltitude(1202.52, "Copernicus WorldDEM-30, tuile N45 E006, lecture 2026-10-20.")
                2 -> CellAltitude(12_000.0, "Valeur hors plage")
                else -> CellAltitude(null, "Trou conservé")
            }
        }
        val store = OfflineAltitudeStore(MemoryPersistence())
        val summary = AltitudeCorridor2027.recordCells(route, probes, cells, store, 10, 80.0)
        assertTrue(summary.contains("Sources distinctes"))
        assertTrue(summary.contains("IGN RGE ALTI"))
        assertTrue(summary.contains("Copernicus WorldDEM-30"))
        val grid = checkNotNull(store.read(route.id))
        assertTrue(grid.holes >= 2)
        assertEquals(2012.0, grid.samples[0].zM!!, 0.001)
        assertEquals(1202.52, grid.samples[1].zM!!, 0.001)
        assertNull(grid.samples[2].zM)
        assertFalse(grid.samples[2].sourceFr.contains("12000"))
        assertFalse(grid.toString().contains("45.79"))
        assertFalse(grid.samples[1].toString().contains("6.96"))
        val sourced = AltitudeCorridor2027.sourced(grid)
        assertTrue(sourced.any { "IGN" in it.sourceFr })
        assertTrue(sourced.any { "Copernicus" in it.sourceFr })
        val model = Terrain2027.build(listOf(TerrainInput("j", "Journée", route)), sourced = sourced, sourcedHoles = grid.holes)
        assertTrue(model.explanationFr.contains("Sources distinctes par point, non mélangées."))
        assertTrue(model.explanationFr.contains("altitudes manquantes"))
    }

    @Test fun anOsmLookupReplacesTheSameBoxAndDoesNotPrintCoordinates() {
        val created = Expedition2027.create("Traversée", ExpeditionKind.TREK, 1, 1) as ExpeditionResult.Ok
        val place = CachedOsmPlace(
            "Fontaine cartographiée",
            StopKind.WATER,
            45.7914068,
            6.9690922,
            "© contributeurs OpenStreetMap, ODbL. Nœud reçu.",
            "Potabilité inconnue.",
            "Cartographié dans OpenStreetMap.",
        )
        val lookup = OsmLookup("45.79,6.96,45.81,6.98", 10, "© contributeurs OpenStreetMap, ODbL. Lecture 2026-10-20.", listOf(place))
        val saved = (Expedition2027.rememberOsm(created.expedition, lookup, 2) as ExpeditionResult.Ok).expedition
        val again = (Expedition2027.rememberOsm(saved, lookup.copy(fetchedAt = 3), 4) as ExpeditionResult.Ok).expedition
        assertEquals(1, again.osmLookups.size)
        assertEquals(3, again.osmLookups.single().fetchedAt)
        assertFalse(again.toString().contains("45.791"))
        assertFalse(again.osmLookups.single().toString().contains("6.969"))
        assertFalse(place.toString().contains("Fontaine"))
        val failure = OsmLookup("45.79,6.96,45.81,6.98", 5, "© contributeurs OpenStreetMap, ODbL", emptyList(), "La recherche de lieux n'a pas abouti. Cela ne signifie pas que le lieu n'existe pas.")
        val failed = (Expedition2027.rememberOsm(again, failure, 6) as ExpeditionResult.Ok).expedition
        assertTrue(failed.osmLookups.single().places.isEmpty())
        assertTrue(failed.osmLookups.single().failureFr.contains("n'existe pas"))
        val tooLong = lookup.copy(licenceFr = "x".repeat(401))
        assertTrue(Expedition2027.rememberOsm(failed, tooLong, 7) is ExpeditionResult.Rejected)
    }

    private fun route(): RunningRoute {
        val points = listOf(GeoPoint(45.796, 6.968), GeoPoint(45.797, 6.970))
        val distance = RouteMath.distance(points[0], points[1])
        return RunningRoute(
            "corridor",
            "corridor",
            points.first(),
            points,
            distance,
            null,
            null,
            ascentM = null,
            mode = RunMode.TRAIL,
            computedAt = 1,
            travel = TravelMode.WALK,
            segments = emptyList(),
            elevationSegments = emptyList(),
            imported = true,
        )
    }

    private class MemoryPersistence : OutingPersistence {
        private val data = linkedMapOf<String, List<String>>()
        override fun append(id: String, line: String) { data[id] = (data[id] ?: emptyList()) + line }
        override fun lines(id: String) = data[id] ?: emptyList()
        override fun importAbsent(id: String, lines: List<String>) {
            require(id !in data)
            data[id] = lines
        }
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    }
}
