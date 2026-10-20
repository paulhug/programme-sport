package com.programmesport

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hôtes autorisés et enchaînement hors ligne. Aucune socket n'est ouverte. */
class OpenDataPolicyTest {
    @Test fun reliefAndPlacesHostsAreNamedAndOsmTilesStayOnTheirOwnChannel() {
        val tile = "Copernicus_DSM_COG_10_N45_00_E006_00_DEM"
        val dem = MapNetworkPolicy.url(CopernicusDem.url(tile), MapChannel.RELIEF)
        assertEquals(CopernicusDem.HOST, dem.host)
        val terrain = MapNetworkPolicy.url(Terrarium.url(12, 2127, 1460), MapChannel.RELIEF)
        assertEquals(Terrarium.HOST, terrain.host)
        val box = OsmPlaces.Box(45.79, 6.96, 45.81, 6.98)
        val places = MapNetworkPolicy.url(OsmPlaces.url(box), MapChannel.PLACES)
        assertEquals(OsmPlaces.HOST, places.host)
        assertEquals("/api/interpreter", places.path)
        assertThrows(IllegalArgumentException::class.java) {
            MapNetworkPolicy.url(CopernicusDem.url(tile), MapChannel.TILE)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MapNetworkPolicy.url(Terrarium.url(12, 2127, 1460) + "?token=1", MapChannel.RELIEF)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MapNetworkPolicy.url("https://tile.openstreetmap.org/12/2127/1460.png", MapChannel.RELIEF)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MapNetworkPolicy.url(OsmPlaces.url(box), MapChannel.TILE)
        }
        assertEquals(
            "ProgrammeSport/0.5.0 (com.programmesport.adaptive; personal Android training app)",
            MapHttp.USER_AGENT,
        )
    }

    @Test fun worldReliefAsksIgnOnlyInsideFranceAndKeepsAHoleWhenTilesAreAbsent() { runBlocking {
        val french = GeoPoint(48.8566, 2.3522)
        assertTrue(FranceCoverage.contains(french.lat, french.lon))
        val home = WorldRelief({ listOf(35.5) }) { _, _ -> error("Aucune tuile pour un point déjà fourni par l'IGN") }
        val kept = home.cells(listOf(french), "2026-10-20").single()
        assertEquals(35.5, kept.zM!!, 0.001)
        assertTrue(kept.sourceFr.contains("IGN RGE ALTI"))
        val abroad = GeoPoint(45.796, 6.968)
        val asked = ArrayList<String>()
        val foreign = WorldRelief({ error("L'IGN n'est pas appelé hors France") }) { url, _ ->
            asked += url
            ReliefBlob(404, ByteArray(0))
        }
        val hole = foreign.cells(listOf(abroad), "2026-10-20").single()
        assertNull(hole.zM)
        assertTrue(hole.sourceFr.contains("Trou conservé"))
        assertTrue(asked.any { CopernicusDem.HOST in it })
        assertTrue(asked.any { Terrarium.HOST in it })
        val broken = WorldRelief({ throw IOException("réseau coupé") }) { _, _ -> error("pas atteint") }
        assertThrows(IOException::class.java) { runBlocking { broken.cells(listOf(french), "2026-10-20") } }
    } }

    @Test fun anOverpassFailureIsStoredAsAFailureAndNotAsAnEmptyPlaceList() { runBlocking {
        val box = OsmPlaces.Box(-43.74, 170.05, -43.71, 170.09)
        val search = OsmSearch { error("502") }
        val parsed = search.lookup(box, "2026-10-20")
        assertTrue(parsed.failed)
        assertTrue(parsed.places.isEmpty())
        assertEquals(OsmPlaces.FAILURE_FR, parsed.noticeFr)
        assertEquals(OsmPlaces.LICENCE, parsed.licenceFr)
    } }
}
