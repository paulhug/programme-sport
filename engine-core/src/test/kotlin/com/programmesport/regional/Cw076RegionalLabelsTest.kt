package com.programmesport.regional

import com.programmesport.GeoPoint
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class Cw076RegionalLabelsTest {
    @Test fun archiveLabelsKeepTheirRoleAndRealElevationWhileStreetAndCommercialLabelsStayBounded() {
        val root=Files.createTempDirectory("cw076-local-labels-").toFile()
        try {
            val card=RegionalAtlas.Card("cw076","Carte synthétique",0.0,-85.0,180.0,0.0,
                "ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","unknown","Fixture MVT standard")
            val file=File(root,"labels.pmtiles")
            file.writeBytes(PmTiles.build(listOf(PmTiles.BuiltTile(1,1,1,OpenMapTilesMvtFixture.cw076Labels())),
                RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES),0.0,-85.0,180.0,0.0,1,90.0,-66.5))
            val archive=PmTiles.Archive(file);val before=RegionalMapStore.sha256(file)
            val labels=RegionalLabels.visible(archive,card,14,center=GeoPoint(90.0,-66.5))
            fun role(text:String)=labels.single {it.text==text}.role
            assertEquals(RegionalLabels.Role.PEAK,role("Sommet coté · 4810.5 m"))
            assertEquals(RegionalLabels.Role.PEAK,role("Sommet sans cote"))
            assertEquals(RegionalLabels.Role.PEAK,role("Sommet invalide"))
            assertFalse(labels.any {it.text.contains("42") || it.text.contains("NaN")})
            assertEquals(RegionalLabels.Role.WATER,role("Lac local"));assertEquals(RegionalLabels.Role.WATER,role("Rivière locale"))
            assertEquals(RegionalLabels.Role.PATH,role("Sentier local"))
            assertEquals(RegionalLabels.Role.OUTDOOR_POI,role("Refuge local"))
            assertEquals(RegionalLabels.Role.OUTDOOR_POI,role("Point d’eau"))
            assertFalse(labels.any {it.text=="Commerce exclu" || it.text=="Rue locale"})
            val detailed=RegionalLabels.visible(archive,card,15,center=GeoPoint(90.0,-66.5))
            assertEquals(RegionalLabels.Role.ROAD,detailed.single {it.text=="Rue locale"}.role)
            assertFalse(detailed.any {it.text=="Nom ferré exclu" || it.text=="Commerce exclu"})
            assertEquals(3,RegionalLabels.visible(archive,card,15,limit=3,center=GeoPoint(90.0,-66.5)).size)
            assertEquals(before,RegionalMapStore.sha256(file))
        } finally {root.deleteRecursively()}
    }
}
