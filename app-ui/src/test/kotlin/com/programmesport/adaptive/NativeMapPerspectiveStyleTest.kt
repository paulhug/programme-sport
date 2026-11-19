package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.map.VectorBasemapSource
import com.programmesport.map.VectorBasemapStyle
import com.programmesport.regional.RegionalAtlas
import com.programmesport.regional.RegionalStyleProfile
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual product style contracts. These tests make no claim about GPU rendering on an Android device. */
class NativeMapPerspectiveStyleTest {
    private fun style(layers: List<MapLayer>, dark: Boolean = false, local: Boolean = false) = Codec.json.parseToJsonElement(
        routeMapStyle(layers, null, emptyList(), null, null, emptyList(), null, local, dark = dark)).jsonObject
    private fun volumes(style: JsonObject) = style.getValue("layers").jsonArray.map { it.jsonObject }
        .filter { it["type"] == JsonPrimitive("fill-extrusion") }

    private fun evaluate(node: JsonElement, properties: Map<String, Any>): Any? {
        if (node !is JsonArray) return node.jsonPrimitive.let { if (it.isString) it.content else it.booleanOrNull ?: it.doubleOrNull }
        val args = node.drop(1)
        fun at(index: Int) = evaluate(args[index], properties)
        return when (node.first().jsonPrimitive.content) {
            "get" -> properties[args.single().jsonPrimitive.content]
            "has" -> properties.containsKey(args.single().jsonPrimitive.content)
            "typeof" -> when (at(0)) { is Number -> "number"; is String -> "string"; is Boolean -> "boolean"; else -> "null" }
            "all" -> args.all { evaluate(it, properties) == true }
            "==" -> at(0) == at(1)
            ">" -> (at(0) as Number).toDouble() > (at(1) as Number).toDouble()
            ">=" -> (at(0) as Number).toDouble() >= (at(1) as Number).toDouble()
            "<=" -> (at(0) as Number).toDouble() <= (at(1) as Number).toDouble()
            else -> error("Unsupported style expression $node")
        }
    }

    @Test fun nativeVolumesUseOnlyProvidedNumericSourceHeightsAndNeverInventMissingFloors() {
        val volume = volumes(style(listOf(MapLayer.OSM))).single()
        assertEquals(VectorBasemapSource.SOURCE_ID, volume.getValue("source").jsonPrimitive.content)
        assertEquals("building", volume.getValue("source-layer").jsonPrimitive.content)
        assertEquals(NativeMapBuildings.MIN_ZOOM, volume.getValue("minzoom").jsonPrimitive.int) // recette 19/11 : 13
        assertEquals("none", volume.getValue("layout").jsonObject.getValue("visibility").jsonPrimitive.content)
        val paint = volume.getValue("paint").jsonObject
        assertEquals(JsonArray(listOf(JsonPrimitive("get"), JsonPrimitive("render_height"))), paint["fill-extrusion-height"])
        assertEquals(JsonArray(listOf(JsonPrimitive("get"), JsonPrimitive("render_min_height"))), paint["fill-extrusion-base"])
        val filter = volume.getValue("filter")
        assertEquals(true, evaluate(filter, mapOf("render_height" to 18.5, "render_min_height" to 0.0)))
        for (properties in listOf(emptyMap(), mapOf("render_height" to 18.5), mapOf("building:levels" to 5),
            mapOf("render_height" to "18", "render_min_height" to 0), mapOf("render_height" to 8, "render_min_height" to -1),
            mapOf("render_height" to 8, "render_min_height" to 9), mapOf("render_height" to 8, "render_min_height" to 8), mapOf("render_height" to Double.POSITIVE_INFINITY, "render_min_height" to 0)))
            assertEquals("Unqualified building must stay flat: $properties", false, evaluate(filter, properties))
    }

    @Test fun themeChangesPreserveNativeVolumeSourceAndKeepLabelsAndPrivateTracesAboveIt() {
        for (dark in listOf(false, true)) {
            val document = style(listOf(MapLayer.OSM), dark)
            val volume = volumes(document).single()
            val layers = document.getValue("layers").jsonArray.map { it.jsonObject }
            val volumeAt = layers.indexOf(volume)
            val firstLabel = layers.indexOfFirst { it["type"] == JsonPrimitive("symbol") }
            assertTrue(volumeAt < firstLabel)
            for (id in listOf("route-halo", "measured-halo", "live-position-dot"))
                assertTrue(volumeAt < layers.indexOfFirst { it["id"] == JsonPrimitive(id) })
            val palette = VectorBasemapStyle.palette(dark)
            assertEquals(if (dark) palette.casing else palette.building,
                volume.getValue("paint").jsonObject.getValue("fill-extrusion-color").jsonPrimitive.content)
            assertEquals(1, document.getValue("sources").jsonObject.values.count { it.jsonObject["type"] == JsonPrimitive("vector") })
            assertTrue(document.getValue("sources").jsonObject.getValue(VectorBasemapSource.SOURCE_ID).toString().contains("OpenStreetMap"))
        }
    }

    @Test fun perspectiveAddsNoHeightSourceToIgnOrOfflineAndReusesTheExistingPhotoVectorSource() {
        assertTrue(volumes(style(listOf(MapLayer.IGN))).isEmpty())
        val offline = style(listOf(MapLayer.OSM), local = true)
        assertTrue(volumes(offline).isEmpty())
        assertFalse(offline.toString().contains("https://"))
        val photo = style(listOf(MapLayer.PHOTO))
        assertEquals(1, volumes(photo).size)
        val ids = photo.getValue("sources").jsonObject.keys
        assertTrue(ids.contains(VectorBasemapSource.SOURCE_ID))
        assertTrue(ids.contains("tiles-PHOTO"))
        assertFalse(ids.any { it.contains("height") })
        // Flat camera: no altitude grid, no terrain (recette 18/11 : chauffe et bannière d'échec).
        assertFalse(ids.any { "dem" in it || "terrain" in it }); assertFalse(photo.containsKey("terrain"))
        // Inclined camera: one altitude grid, the admitted Terrarium source, drives the 3D terrain.
        val inclined = Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.PHOTO), null, emptyList(), null, null, emptyList(), null, false,
            terrain3D = true)).jsonObject
        val dem = inclined.getValue("sources").jsonObject.getValue("terrain-dem").jsonObject
        assertEquals("terrarium", dem.getValue("encoding").jsonPrimitive.content)
        assertEquals("terrain-dem", inclined.getValue("terrain").jsonObject.getValue("source").jsonPrimitive.content)
    }

    @Test fun downloadedOpenMapTilesVolumesStayOnTheirAdmittedLocalArchive() {
        val card = RegionalAtlas.Card("perspective-fixture", "Région synthétique", 6.0, 44.0, 7.0, 45.0,
            "ODbL-1.0", "© OpenStreetMap contributors", "inconnue", "Données synthétiques")
        val document = Codec.json.parseToJsonElement(routeMapStyle(emptyList(), null, emptyList(), null, null, emptyList(), null, false,
            regionalPath = "/synthetic/map.pmtiles", regionalMode = true, regionalAttribution = card.attribution,
            regionalMetadataJson = RegionalAtlas.metadata(card, RegionalStyleProfile.Schema.OPENMAPTILES),
            tileResource = { error("A local archive must not request remote resources") })).jsonObject
        val volume = volumes(document).single()
        assertEquals("regional", volume.getValue("source").jsonPrimitive.content)
        assertFalse(document.toString().contains("https://"))
        assertTrue(document.getValue("sources").jsonObject.getValue("regional").toString().contains("pmtiles://file://"))
        assertTrue(document.toString().contains(card.attribution))
    }

    @Test fun regionalBuildingSelectionAndProviderZoomLimitsArePreserved() {
        val restriction = JsonArray(listOf(JsonPrimitive("=="),
            JsonArray(listOf(JsonPrimitive("get"), JsonPrimitive("class"))), JsonPrimitive("building")))
        val provider = buildJsonObject {
            put("source", "regional"); put("source-layer", "building"); put("type", "fill")
            put("minzoom", 16); put("maxzoom", 19); put("filter", restriction)
        }
        val volume = NativeMapBuildings.layers(listOf(provider), false).single()
        assertEquals(JsonPrimitive(16), volume["minzoom"])
        assertEquals(JsonPrimitive(19), volume["maxzoom"])
        val filter = volume.getValue("filter")
        val heights = mapOf<String, Any>("render_height" to 20, "render_min_height" to 0)
        assertEquals(false, evaluate(filter, heights + ("class" to "underground")))
        assertEquals(true, evaluate(filter, heights + ("class" to "building")))
        assertEquals(restriction, filter.jsonArray[1])
    }

    @Test fun cameraModeKeepsAdmittedTiltAndRetiredViewsCannotDetachTheCurrentControl() {
        assertEquals(57.0, NativeMapPerspective.admittedTilt(57.0), 0.0)
        assertEquals(0.0, NativeMapPerspective.admittedTilt(Double.NaN), 0.0)
        assertEquals(0.0, NativeMapPerspective.targetTilt(false), 0.0)
        assertTrue(NativeMapPerspective.targetTilt(true) in 5.0..60.0)
        val control = NativeMapPerspectiveControl()
        val previous = Any(); val current = Any()
        var selected: Boolean? = null
        control.bind(previous, true, false, true) { error("retired callback") }
        control.report(previous, "ancien rendu")
        control.bind(current, true, false, true) { selected = it }
        assertNull(control.message)
        control.report(previous, "retour obsolète")
        assertNull(control.message)
        control.detach(previous)
        assertTrue(control.ready)
        control.select(true)
        assertEquals(true, selected)
        control.detach(current)
        assertFalse(control.ready)
    }
}
