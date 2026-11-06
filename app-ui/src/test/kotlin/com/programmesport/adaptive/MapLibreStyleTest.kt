package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Pure renderer contracts. These tests intentionally do not claim a GPU/device validation. */
class MapLibreStyleTest {
    private val a=GeoPoint(44.6,6.7,1500.0)
    private val b=GeoPoint(44.61,6.71,1520.0)
    private val c=GeoPoint(44.8,6.9,1600.0)
    private val d=GeoPoint(44.81,6.91,1650.0)
    private val route=RunningRoute("SYNTHETIC-separated","SYNTHETIC",a,listOf(a,b,c,d),2800.0,null,null,
        mode=RunMode.TRAIL,computedAt=1,closed=false,segments=listOf(listOf(a,b),listOf(c,d)))

    @Test fun loadedOutdoorStylePaintsOmtFootwaysBelowStreetsAndKeepsTrailsOrange() {
        for(dark in listOf(false,true)) {
            val doc=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.OSM),null,emptyList(),null,null,
                emptyList(),null,false,dark=dark)).jsonObject
            val layers=doc.getValue("layers").jsonArray.map {it.jsonObject}
            fun layer(id:String)=layers.single {it.getValue("id").jsonPrimitive.content==id}
            val foot=layer("basemap-footways")
            assertEquals("experience-vector",foot.getValue("source").jsonPrimitive.content)
            assertEquals("transportation",foot.getValue("source-layer").jsonPrimitive.content)
            // Evaluate the actual loaded filter against OMT properties, including rural trails.
            fun evaluate(value:JsonElement,properties:Map<String,String>):Any? {
                if(value !is JsonArray) return value.jsonPrimitive.content
                val args=value.drop(1)
                return when(value[0].jsonPrimitive.content) {
                    "get" -> properties[args[0].jsonPrimitive.content]
                    "literal" -> args[0].jsonArray.map {it.jsonPrimitive.content}
                    "in" -> evaluate(args[0],properties) in (evaluate(args[1],properties) as List<*>)
                    "any" -> args.any {evaluate(it,properties)==true}
                    "all" -> args.all {evaluate(it,properties)==true}
                    "!" -> evaluate(args[0],properties)!=true
                    else -> error("Unexpected filter: $value")
                }
            }
            for(subclass in listOf("footway","pedestrian","steps")) {
                val urban=mapOf("class" to "path","subclass" to subclass)
                assertEquals("OMT subclass=$subclass",true,evaluate(foot.getValue("filter"),urban))
                assertEquals("OMT subclass=$subclass must not keep orange dashes",false,
                    evaluate(layer("basemap-paths").getValue("filter"),urban))
            }
            for(type in listOf("path","track")) {
                val properties=mapOf("class" to type,"subclass" to type)
                assertEquals(false,evaluate(foot.getValue("filter"),properties))
                assertEquals(true,evaluate(layer("basemap-${if(type=="track")"tracks" else "paths"}").getValue("filter"),properties))
            }
            val paint=foot.getValue("paint").jsonObject
            assertEquals(.5,paint.getValue("line-opacity").jsonPrimitive.double,0.0)
            assertEquals(com.programmesport.map.VectorBasemapStyle.palette(dark).road,paint.getValue("line-color").jsonPrimitive.content)
            assertEquals(.6,paint.getValue("line-width").jsonArray[6].jsonPrimitive.double,0.0)
            assertEquals(1.0,paint.getValue("line-width").jsonArray[8].jsonPrimitive.double,0.0)
            assertTrue(layers.indexOf(foot)<layers.indexOf(layer("basemap-secondary-roads")))
        }
    }

    @Test fun labelsYieldToTheActualPositionRouteAndMeasuredSourcesWithoutChangingTheirPaint() {
        for(dark in listOf(false,true)) {
            val doc=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.OSM),route,emptyList(),a,null,
                emptyList(),null,false,dark=dark)).jsonObject
            val layers=doc.getValue("layers").jsonArray.map {it.jsonObject}
            val symbols=layers.filter {it.getValue("type").jsonPrimitive.content=="symbol"}
            assertEquals(listOf("route-label-clearance","measured-label-clearance","position-label-clearance"),
                symbols.takeLast(3).map {it.getValue("id").jsonPrimitive.content})
            assertEquals(listOf("route",com.programmesport.outing.MeasuredTrace.MAP_SOURCE,"live-position"),
                symbols.takeLast(3).map {it.getValue("source").jsonPrimitive.content})
            for(l in symbols.takeLast(3)) assertTrue(doc.getValue("sources").jsonObject.containsKey(l.getValue("source").jsonPrimitive.content))
            fun paint(id:String)=layers.single {it.getValue("id").jsonPrimitive.content==id}.getValue("paint").jsonObject
            val colours=com.programmesport.map.RouteOverlayStyle.palette(dark)
            assertEquals(colours.route,paint("route-line").getValue("line-color").jsonPrimitive.content)
            assertEquals(colours.measured,paint("measured-line").getValue("line-color").jsonPrimitive.content)
            assertEquals("#267BC4",paint("live-position-dot").getValue("circle-color").jsonPrimitive.content)
        }
    }

    @Test fun incomingRasterDetailsUseAShortFadeInsteadOfAbruptReplacement() {
        val style=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.IGN,MapLayer.RELIEF),null,
            emptyList(),null,null,emptyList(),null,false)).jsonObject
        val raster=style.getValue("layers").jsonArray.map {it.jsonObject}
            .filter {it["type"]?.jsonPrimitive?.content=="raster"}
        assertEquals(2,raster.size)
        raster.forEach {assertEquals(150,it.getValue("paint").jsonObject.getValue("raster-fade-duration").jsonPrimitive.int)}
    }

    @Test fun corridorStyleDrawsEverySectionRatherThanTheEnvelope() {
        val boxes=listOf(MapBounds(6.0,44.0,6.1,44.1),MapBounds(7.0,45.0,7.1,45.1))
        val style=Codec.json.parseToJsonElement(routeMapStyle(emptyList(),null,emptyList(),null,null,emptyList(),OfflineMapGeometry.envelope(boxes),true,coverageAreas=boxes)).jsonObject
        val geometry=style.getValue("sources").jsonObject.getValue("coverage").jsonObject.getValue("data").jsonObject.getValue("geometry").jsonObject
        assertEquals("MultiLineString",geometry.getValue("type").jsonPrimitive.content)
        assertEquals(2,geometry.getValue("coordinates").jsonArray.size)
        assertEquals(6.0,geometry.getValue("coordinates").jsonArray[0].jsonArray[0].jsonArray[0].jsonPrimitive.double,0.0)
    }
    @Test fun denseLocalStyleKeepsGeometryCompleteAndLabelsBoundedWithoutRemoteAssets() {
        val points=List(20_000) { i->GeoPoint(44.6+i*.0000002,6.7) }
        val long=route.copy(points=points,segments=points.chunked(10_000),
            waypoints=List(16) { i->RouteWaypoint("SYNTHETIC-$i","SYNTHETIC step",points[i*1000]) })
        val features=List(2500) { i->OfflineMapFeature("SYNTHETIC-$i",OfflineMapLayer.SUMMIT_POI,"Point",
            listOf(listOf(a)),OfflineMapGeometry.bounds(listOf(a)),name="SYNTHETIC POI $i") }
        val started=System.nanoTime()
        val style=routeMapStyle(emptyList(),long,emptyList(),a,null,features,MapBounds(6.6,44.5,7.0,44.9),true)
        val source=Codec.json.parseToJsonElement(style).jsonObject.getValue("sources").jsonObject
        val lines=source.getValue("route").jsonObject.getValue("data").jsonObject.getValue("features").jsonArray
        assertEquals(2,lines.size)
        assertEquals(20_000,lines.sumOf { it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size })
        val labels=source.getValue("labels").jsonObject.getValue("data").jsonObject.getValue("features").jsonArray
        assertEquals(32,labels.size);assertFalse(style.contains("https://"));assertFalse(style.contains("\"glyphs\""))
        println("OUTDOOR_CASE style-json points=20000 poi=2500 labels=${labels.size} bytes=${style.toByteArray().size} elapsed_ms=${(System.nanoTime()-started)/1_000_000.0}")
    }

    @Test fun disconnectedSourceSegmentsRemainDisconnectedInNativeGeojson() {
        val raw=Codec.json.parseToJsonElement(mapRouteJson(listOf(route))).jsonObject
        val features=raw.getValue("features").jsonArray
        assertEquals(2,features.size)
        val lines=features.map {it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray}
        assertEquals(2,lines[0].size);assertEquals(2,lines[1].size)
        assertEquals(b.lon,lines[0].last().jsonArray[0].jsonPrimitive.double,0.0)
        assertEquals(c.lon,lines[1].first().jsonArray[0].jsonPrimitive.double,0.0)
        assertEquals(listOf(a,b,c,d),route.points)
    }

    @Test fun localStyleHasNoRemoteSourceGlyphSpriteOrRouteUrl() {
        val raw=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.IGN),route,emptyList(),a,null,
            emptyList(),MapBounds(6.6,44.5,7.0,44.9),true)).jsonObject
        assertNull(raw["glyphs"]);assertNull(raw["sprite"])
        val text=raw.toString()
        assertFalse(text.contains("https://"));assertFalse(text.contains("\"url\""))
        raw.getValue("sources").jsonObject.values.forEach { source->
            assertEquals("geojson",source.jsonObject.getValue("type").jsonPrimitive.content)
            assertTrue(source.jsonObject.getValue("data") is JsonObject)
        }
        assertEquals("#FFFFFF",raw.getValue("layers").jsonArray.map {it.jsonObject}
            .single {it["id"]?.jsonPrimitive?.content=="route-halo"}.getValue("paint").jsonObject.getValue("line-color").jsonPrimitive.content)
    }

    @Test fun regionalPmtilesStayOffTheHttpGateAndDoNotJoinARouteGap() {
        val path = "/data/user/0/com.programmesport.adaptive/files/regional-maps/it-courmayeur/published.pmtiles"
        val style = routeMapStyle(listOf(MapLayer.OSM), route, emptyList(), a, null, emptyList(), null, false,
            regionalPath = path, regionalAttribution = "© contributeurs OpenStreetMap",
            regionalMetadataJson = com.programmesport.regional.RegionalAtlas.metadata(
                com.programmesport.regional.RegionalAtlas.Card("style-fixture", "Fixture", 6.6, 44.5, 7.0, 44.9,
                    "ODbL-1.0", "© contributeurs OpenStreetMap", "inconnue", "Fixture")),
            regionalLabelPoints = listOf(GeoPoint(45.80, 6.97) to "Courmayeur"))
        assertTrue(style.contains("pmtiles://file://$path"))
        assertTrue(style.contains("\"source-layer\":\"roads\"") || style.contains("\"source-layer\": \"roads\""))
        assertFalse(style.contains("https://"))
        assertFalse(style.contains("tile.openstreetmap.org"))
        assertFalse(style.contains("glyphs"))
        assertFalse(nativeTileRequestAllowed("pmtiles://file://$path"))
        assertFalse(nativeTileRequestAllowed("file://$path"))
        assertTrue(style.indexOf("regional-paths") < style.indexOf("route-line"))
        assertEquals(2, Regex("\"LineString\"").findAll(style).count())
        assertTrue(style.contains("OpenStreetMap"))
    }

    @Test fun onlyExactPublishedTilesCanCrossTheNativeTransport() {
        MapLayer.entries.forEach { layer->
            val z=14
            val x=8505;val y=5831
            assertTrue("Published ${layer.name} tile",nativeTileRequestAllowed(layer.url(x,y,z)))
        }
        assertFalse(nativeTileRequestAllowed("https://data.geopf.fr/private-style.json"))
        assertFalse(nativeTileRequestAllowed("https://tile.openstreetmap.org/style.json"))
        assertFalse(nativeTileRequestAllowed("https://tile.openstreetmap.org/14/8505/5831.png?unknown=true"))
        assertFalse(nativeTileRequestAllowed(MapLayer.WINTER.url(8299,5636,14)))
        assertFalse(nativeTileRequestAllowed("https://evil.example/14/8505/5831.png"))
        assertFalse(nativeTileRequestAllowed("http://tile.openstreetmap.org/14/8505/5831.png"))
        assertFalse(nativeTileRequestAllowed("https://tile.openstreetmap.org/3/999/999.png"))
    }

    @Test fun nativePolygonRenderingPreservesHolesAndDisconnectedAreas() {
        fun ring(w:Double,s:Double,e:Double,n:Double)=listOf(GeoPoint(s,w),GeoPoint(n,w),GeoPoint(n,e),GeoPoint(s,e),GeoPoint(s,w))
        val outer=ring(6.0,44.0,7.0,45.0)
        val hole=ring(6.2,44.2,6.4,44.4)
        val separate=ring(8.0,44.0,8.5,44.5)
        val feature=OfflineMapFeature("SYNTHETIC-polygon",OfflineMapLayer.WATER,"MultiPolygon",listOf(outer,hole,separate),MapBounds(6.0,44.0,8.5,45.0))
        val native=offlineFeatureJson(listOf(feature)).getValue("features").jsonArray.single().jsonObject
        val geometry=native.getValue("geometry").jsonObject
        assertEquals("MultiPolygon",geometry.getValue("type").jsonPrimitive.content)
        val polygons=geometry.getValue("coordinates").jsonArray
        assertEquals(2,polygons.size)
        assertEquals(2,polygons.first().jsonArray.size)
        assertEquals(1,polygons.last().jsonArray.size)
        assertEquals(listOf(outer,hole,separate),feature.paths)
    }
    @Test fun cw076OverlaysKeepTheirPrescribedRolesAndMotionDoesNotTweenThemeColors() {
        for(dark in listOf(false,true)) for(motion in listOf(false,true)) {
            val style=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.IGN),route,emptyList(),a,null,
                emptyList(),null,false,dark=dark,motion=motion)).jsonObject
            fun paint(id:String)=style.getValue("layers").jsonArray.map {it.jsonObject}
                .single {it.getValue("id").jsonPrimitive.content==id}.getValue("paint").jsonObject
            val expected = com.programmesport.map.RouteOverlayStyle.palette(dark)
            assertEquals(expected.route,paint("route-line").getValue("line-color").jsonPrimitive.content)
            assertEquals(4.0,paint("route-line").getValue("line-width").jsonPrimitive.double,0.0)
            assertEquals(expected.contour,paint("route-halo").getValue("line-color").jsonPrimitive.content)
            assertEquals(7.0,paint("route-halo").getValue("line-width").jsonPrimitive.double,0.0)
            assertEquals(expected.measured,paint("measured-line").getValue("line-color").jsonPrimitive.content)
            assertEquals(4.5,paint("measured-line").getValue("line-width").jsonPrimitive.double,0.0)
            assertEquals(expected.contour,paint("measured-halo").getValue("line-color").jsonPrimitive.content)
            assertEquals(7.5,paint("measured-halo").getValue("line-width").jsonPrimitive.double,0.0)
            assertEquals("#7051CA",paint("measured-anchor").getValue("circle-color").jsonPrimitive.content)
            assertEquals("#267BC4",paint("live-position-dot").getValue("circle-color").jsonPrimitive.content)
            assertEquals(if(motion)150 else 0,paint("tiles-IGN").getValue("raster-fade-duration").jsonPrimitive.int)
            assertEquals(0,style.getValue("transition").jsonObject.getValue("duration").jsonPrimitive.int)
        }
    }

    @Test fun localLabelsRetainCategoryTypefaceAndPrescribedLightAndDarkInkWithoutGlyphs() {
        val roles=com.programmesport.regional.RegionalLabels.Role.entries
        for(dark in listOf(false,true)) for(role in roles) {
            val style=localMapLabelStyle(role,dark)
            assertEquals(if(dark)"#1E211F" else "#F0EEE5",style.halo)
            assertEquals(role==com.programmesport.regional.RegionalLabels.Role.SETTLEMENT,style.demiBold)
            assertEquals(role in setOf(com.programmesport.regional.RegionalLabels.Role.PEAK,
                com.programmesport.regional.RegionalLabels.Role.WATER),style.italic)
            val expected=when(role) {
                com.programmesport.regional.RegionalLabels.Role.WATER -> if(dark)"#7FC3B8" else "#237E73"
                com.programmesport.regional.RegionalLabels.Role.PATH -> if(dark)"#E7A07A" else "#9A5434"
                else -> if(dark)"#D8D2C6" else "#5C5346"
            }
            assertEquals(expected,style.color)
        }
    }

    @Test fun stylePaletteInstallsImmediatelyBeforeDetailFadesAndReadiness() {
        for(motion in listOf(false,true)) {
            val events=mutableListOf<String>()
            var complete:((String)->Unit)?=null
            installMapStyleAppearance<String>(motion,
                install={options,callback ->
                    assertEquals(0L,options.duration);assertEquals(0L,options.delay)
                    assertFalse(options.isEnablePlacementTransitions)
                    events+="palette-immediate";complete=callback
                },isCurrent={true},
                setTransition={style,options ->
                    assertEquals("new-style",style)
                    assertEquals(if(motion)150L else 0L,options.duration)
                    assertEquals(0L,options.delay);assertEquals(motion,options.isEnablePlacementTransitions)
                    events+="details-configured"
                },onReady={events+="ready"})
            assertEquals(listOf("palette-immediate"),events)
            requireNotNull(complete)("new-style")
            assertEquals(listOf("palette-immediate","details-configured","ready"),events)
        }
    }

    @Test fun retiredStyleCannotConfigureTransitionsOrAnnounceReadiness() {
        var complete:((String)->Unit)?=null
        installMapStyleAppearance<String>(true,install={_,callback->complete=callback},isCurrent={false},
            setTransition={_,_->fail("Retired style must not receive transitions")},
            onReady={fail("Retired style must not become ready")})
        requireNotNull(complete)("retired-style")
    }

}
