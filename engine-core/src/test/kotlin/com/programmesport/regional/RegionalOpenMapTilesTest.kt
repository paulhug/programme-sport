package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.map.VectorBasemapStyle
import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RegionalOpenMapTilesTest {
    @Test fun standardNumericMvtValuesDoNotPreventReadingLocalNames() {
        val decoded=VectorTile.decode(OpenMapTilesMvtFixture.bytes(),1,1,1)
        assertTrue(decoded.any {it.layer=="place" && it.name=="English place"})
        assertTrue(decoded.any {it.layer=="transportation_name" && it.name=="English road"})
    }
    @Test fun openMapTilesArchiveImportsReopensAndUsesOnlyLocalGeometryAndNamesInBothThemes() {
        val root=Files.createTempDirectory("openmaptiles-local-").toFile()
        try {
            val card=RegionalAtlas.Card("omt-fixture","Carte synthétique",0.0,-85.0,180.0,0.0,
                "ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","non fournie par la source","Fixture MVT standard")
            val metadata=RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES)
            assertEquals(RegionalStyleProfile.Schema.OPENMAPTILES,RegionalStyleProfile.detect(metadata))
            val received=File(root,"received.pmtiles")
            received.writeBytes(PmTiles.build(listOf(PmTiles.BuiltTile(1,1,1,OpenMapTilesMvtFixture.bytes())),
                metadata,card.west,card.south,card.east,card.north,1,90.0,-66.5))
            val storeRoot=File(root,"store")
            val imported=RegionalMapStore(storeRoot).importFile(received)
            val reopened=RegionalMapStore(storeRoot).open(card.slug)!!
            assertEquals(imported.card.sha256,RegionalMapStore.sha256(reopened.file))
            assertEquals(received.length(),reopened.card.bytes)
            assertFalse(reopened.card.dateDescriptionFr().contains("Date de l’extrait source"))
            val labels=RegionalLabels.visible(reopened.archive,reopened.card,14,center=GeoPoint(90.0,-66.5))
            assertEquals(setOf("Ville locale"),labels.map {it.text}.toSet())
            assertEquals(setOf("town"),labels.map {it.kind}.toSet())
            val atStreetZoom=RegionalLabels.visible(reopened.archive,reopened.card,15,center=GeoPoint(90.0,-66.5))
            assertEquals(setOf("Ville locale","Route locale"),atStreetZoom.map {it.text}.toSet())
            assertEquals(RegionalLabels.Role.ROAD,atStreetZoom.single {it.text=="Route locale"}.role)
            for(dark in listOf(false,true)) {
                val local=RegionalMapStyle.fragments(reopened.file.absolutePath,reopened.archive.metadataJson(),card.attribution,dark)
                val expected=VectorBasemapStyle.fragments(dark).layers.map {it.jsonObject}.filter {it["type"]!=JsonPrimitive("symbol")}
                assertEquals(expected.map {it["paint"]},local.layers.map {it.jsonObject["paint"]})
                assertEquals(expected.map {it["source-layer"]},local.layers.map {it.jsonObject["source-layer"]})
                assertEquals("pmtiles://file://"+reopened.file.absolutePath,local.sources.getValue("regional").jsonObject.getValue("url").jsonPrimitive.content)
                assertFalse(local.sources.toString().contains("https://"))
                assertTrue(local.layers.none {it.jsonObject["type"]==JsonPrimitive("symbol")})
                assertEquals(card.attribution,local.attribution)
            }
        } finally {root.deleteRecursively()}
    }

    @Test fun legacySubsetsAndSharedWaterLayerAreDistinguishedByDeclaredProperties() {
        fun metadata(id:String,field:String)=buildJsonObject {put("vector_layers",buildJsonArray {add(buildJsonObject {
            put("id",id);put("fields",buildJsonObject {put(field,"String");put("name","String")})
        })})}.toString()
        assertEquals(RegionalStyleProfile.Schema.REGIONAL_LINES_V1,RegionalStyleProfile.detect(metadata("roads","kind")))
        assertEquals(RegionalStyleProfile.Schema.REGIONAL_LINES_V1,RegionalStyleProfile.detect(metadata("water","kind")))
        assertEquals(RegionalStyleProfile.Schema.OPENMAPTILES,RegionalStyleProfile.detect(metadata("water","class")))
        assertEquals(RegionalStyleProfile.Schema.UNSUPPORTED,RegionalStyleProfile.detect(metadata("water","unexpected")))
    }

    @Test fun truncatedNumericAndOversizedTilesRefuseBeforeReturningAFalseName() {
        assertTrue(runCatching {VectorTile.decode(OpenMapTilesMvtFixture.truncatedNumeric(),1,1,1)}.isFailure)
        assertTrue(runCatching {VectorTile.decode(ByteArray(PmTiles.MAX_INFLATE_TILE+1),1,1,1)}.isFailure)
    }

    @Test fun unrelatedPoiNamesCannotConsumeTheLocalPlaceLabelBudget() {
        val root=Files.createTempDirectory("openmaptiles-label-budget-").toFile()
        try {
            val card=RegionalAtlas.Card("omt-labels","Carte synthétique",0.0,-85.0,180.0,0.0,
                "ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","unknown","Fixture MVT standard")
            val file=File(root,"labels.pmtiles")
            file.writeBytes(PmTiles.build(listOf(PmTiles.BuiltTile(1,1,1,OpenMapTilesMvtFixture.crowdedPoiBeforePlace())),
                RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES),0.0,-85.0,180.0,0.0,1,90.0,-66.5))
            val labels=RegionalLabels.visible(PmTiles.Archive(file),card,14,center=GeoPoint(90.0,-66.5))
            assertEquals(listOf("Ville locale"),labels.map {it.text})
        } finally {root.deleteRecursively()}
    }

}
