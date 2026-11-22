package com.programmesport.adaptive

import com.programmesport.MapNetworkPolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

/** Choix de la source « terrain-dem » : module local couvrant la vue, sinon le serveur admis. */
class RouteMapStyleTerrainDemTest {
    private fun style(terrain3D: Boolean, demTiles: String?, demMaxZoom: Int = 12,
        local: Boolean = false, regionalMode: Boolean = false) = Json.parseToJsonElement(
        routeMapStyle(listOf(MapLayer.OSM), null, emptyList(), null, null, emptyList(), bounds = null,
            local = local, regionalMode = regionalMode, terrain3D = terrain3D,
            terrainDemTiles = demTiles, terrainDemTilesMaxZoom = demMaxZoom)
    ).jsonObject

    @Test fun aCoveringLocalModuleReplacesTheOnlineTerrainSource() {
        val doc = style(true, "pmtiles://file:///data/dem/corse.pmtiles")
        val source = doc["sources"]!!.jsonObject["terrain-dem"]!!.jsonObject
        assertEquals("raster-dem", source["type"]!!.jsonPrimitive.content)
        val tiles = source["tiles"]!!.jsonArray
        assertEquals(1, tiles.size)
        assertEquals("pmtiles://file:///data/dem/corse.pmtiles", tiles[0].jsonPrimitive.content)
        assertEquals("terrarium", source["encoding"]!!.jsonPrimitive.content)
        assertEquals(256, source["tileSize"]!!.jsonPrimitive.int)
        assertEquals(12, source["maxzoom"]!!.jsonPrimitive.int)
        assertEquals("terrain-dem", doc["terrain"]!!.jsonObject["source"]!!.jsonPrimitive.content)
        // Aucune tuile d'altitude réseau dans le style local.
        assertTrue(source.toString().indexOf("s3.amazonaws.com") < 0)
    }

    @Test fun withoutACoveringModuleTheAdmittedOnlineSourceServesTerrain() {
        val doc = style(true, null)
        val source = doc["sources"]!!.jsonObject["terrain-dem"]!!.jsonObject
        assertEquals(MapNetworkPolicy.TERRAIN_TILES, source["tiles"]!!.jsonArray[0].jsonPrimitive.content)
        assertEquals(14, source["maxzoom"]!!.jsonPrimitive.int)
        assertEquals("terrain-dem", doc["terrain"]!!.jsonObject["source"]!!.jsonPrimitive.content)
    }

    @Test fun offlineWithoutAModuleHasNoTerrainSourceButAModuleStillServesRelief() {
        val offline = style(true, null, local = true)
        assertNull(offline["sources"]!!.jsonObject["terrain-dem"])
        assertNull(offline["terrain"])
        val covered = style(true, "pmtiles://file:///data/dem/corse.pmtiles", local = true)
        assertEquals("pmtiles://file:///data/dem/corse.pmtiles",
            covered["sources"]!!.jsonObject["terrain-dem"]!!.jsonObject["tiles"]!!.jsonArray[0].jsonPrimitive.content)
        val regional = style(true, "pmtiles://file:///data/dem/corse.pmtiles", regionalMode = true)
        assertEquals("pmtiles://file:///data/dem/corse.pmtiles",
            regional["sources"]!!.jsonObject["terrain-dem"]!!.jsonObject["tiles"]!!.jsonArray[0].jsonPrimitive.content)
    }

    @Test fun noTerrainGridAtAllWhenTheCameraStaysFlat() {
        val doc = style(false, "pmtiles://file:///data/dem/corse.pmtiles")
        assertNull(doc["sources"]!!.jsonObject["terrain-dem"])
        assertNull(doc["terrain"])
    }
}
