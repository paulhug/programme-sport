package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.regional.*
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual product style builder over a PMTiles file; not a native rendering proof. */
class MapLibreRegionalProductStyleTest {
    private val card=RegionalAtlas.Card("renderer-fixture","Région synthétique",0.0,-85.0,180.0,0.0,
        "ODbL-1.0","© OpenMapTiles · © OpenStreetMap contributors","inconnue","Fixture standard MVT")
    private val first=listOf(GeoPoint(-66.0,90.0),GeoPoint(-66.01,90.01))
    private val second=listOf(GeoPoint(-66.1,90.1),GeoPoint(-66.11,90.11))
    private val route=RunningRoute("SYNTHETIC-region-route","SYNTHETIC",first.first(),first+second,2000.0,null,null,
        mode=RunMode.TRAIL,computedAt=1,closed=false,segments=listOf(first,second))
    private fun mvt():ByteArray {
        val hex=requireNotNull(javaClass.getResourceAsStream("/maplibre/omt-local-style.hex")).bufferedReader().readText().trim()
        return hex.chunked(2).map {it.toInt(16).toByte()}.toByteArray()
    }
    private fun file(root:File,metadata:String):File {
        val mvt=mvt()
        assertTrue(VectorTile.decode(mvt,1,1,1,RegionalStyleProfile.Schema.OPENMAPTILES).any {it.kind=="town"})
        return File(root,"actual.pmtiles").apply {writeBytes(PmTiles.build(listOf(PmTiles.BuiltTile(1,1,1,mvt)),
            metadata,card.west,card.south,card.east,card.north,1,90.0,-66.5))}
    }

    @Test fun downloadedOpenMapTilesUsesItsActualProfileBelowUnchangedPrivateAndLiveLayers() {
        val root=Files.createTempDirectory("product-region-style-").toFile()
        try {
            val file=file(root,RegionalAtlas.metadata(card,RegionalStyleProfile.Schema.OPENMAPTILES))
            for(dark in listOf(false,true)) {
                val document=Codec.json.parseToJsonElement(routeMapStyle(listOf(MapLayer.OSM),route,emptyList(),
                    first.first(),null,emptyList(),null,false,measured=listOf(first),measuredAnchors=listOf(first.first()),
                    regionalPath=file.absolutePath,regionalAttribution=card.attribution,regionalMode=true,
                    regionalLabelPoints=listOf(GeoPoint(-66.5,90.0) to "Ville locale"),
                    tileResource={error("Offline must not request remote resources")},dark=dark)).jsonObject
                val layers=document.getValue("layers").jsonArray.map {it.jsonObject}
                fun layer(id:String)=layers.single {it["id"]==JsonPrimitive(id)}
                assertEquals("transportation",layer("regional-roads").getValue("source-layer").jsonPrimitive.content)
                assertEquals("fill",layer("regional-water").getValue("type").jsonPrimitive.content)
                assertEquals("vector",document.getValue("sources").jsonObject.getValue("regional").jsonObject.getValue("type").jsonPrimitive.content)
                assertFalse(document.containsKey("glyphs"));assertFalse(document.containsKey("sprite"))
                assertTrue(layers.filter {it["type"]==JsonPrimitive("symbol")}.all {"text-field" !in it.getValue("layout").jsonObject})
                val ids=layers.map {it.getValue("id").jsonPrimitive.content}
                assertTrue(ids.indexOf("regional-roads")<ids.indexOf("route-line"))
                assertTrue(ids.indexOf("route-line")<ids.indexOf("live-position-dot"))
                assertTrue(ids.contains("measured-line"));assertTrue(ids.contains("place-labels"))
                val features=document.getValue("sources").jsonObject.getValue("route").jsonObject.getValue("data").jsonObject.getValue("features").jsonArray
                assertEquals(2,features.size)
                assertEquals(card.attribution,document.getValue("metadata").jsonObject.getValue("attribution").jsonPrimitive.content)
            }
        } finally {root.deleteRecursively()}
    }

    @Test fun unknownRealMetadataCannotSilentlySelectTheLegacyProfile() {
        val root=Files.createTempDirectory("product-region-refusal-").toFile()
        try {
            val file=file(root,"{}")
            assertThrows(IllegalArgumentException::class.java) {
                routeMapStyle(emptyList(),null,emptyList(),null,null,emptyList(),null,false,
                    regionalPath=file.absolutePath,regionalMode=true)
            }
        } finally {root.deleteRecursively()}
    }
    @Test fun finalDownloaderKeepsRealParentZoomsHonestDatesAndPreviousReadyAfterCancellationOrFailure() {
        val root=Files.createTempDirectory("product-region-store-").toFile()
        try {
            val plan=RegionalVectorDownloadPlan.create(2.34,48.84,2.38,48.88)
            val store=RegionalMapStore(File(root,"maps"));val downloader=RegionalVectorDownloader(store,File(root,"staging"))
            val now=Instant.parse("2026-11-03T19:00:00Z");val bytes=mvt()
            val previous=immediate {downloader.download(plan,"previous-ready","Région synthétique",now,true,{},
                fetch={_,_->RegionalVectorDownloader.FetchedTile(bytes,bytes.size)})}
            val hash=RegionalMapStore.sha256(previous.file)
            val reopened=store.open(previous.card.slug)!!
            assertEquals(0,reopened.archive.header().minZoom);assertEquals(14,reopened.archive.header().maxZoom)
            assertEquals("inconnue",reopened.card.dataDate)
            assertEquals("source-date-unknown",reopened.card.dataDateKind)
            assertFalse(reopened.card.dateDescriptionFr().contains("Date de l’extrait source"))
            val metadata=Codec.json.parseToJsonElement(reopened.archive.metadataJson()).jsonObject
            assertEquals(now.toString(),metadata.getValue("downloadedAt").jsonPrimitive.content)
            for(z in 0..14) {
                val (x,y)=VectorTile.tileIndex(z,2.36,48.86)
                assertArrayEquals(bytes,reopened.archive.tile(z,x,y))
            }
            var cancelled=false
            assertThrows(CancellationException::class.java) {immediate {
                downloader.download(plan,"cancelled-region","Annulation",now,true,
                    {if(cancelled)throw CancellationException("synthetic")},
                    fetch={_,_->cancelled=true;RegionalVectorDownloader.FetchedTile(bytes,bytes.size)})
            }}
            assertThrows(IllegalStateException::class.java) {immediate {
                downloader.download(plan,"failed-region","Échec",now,true,{},fetch={_,_->error("synthetic")})
            }}
            assertEquals(RegionalMapStore.Presence.READY,store.presence(previous.card.slug))
            assertEquals(hash,RegionalMapStore.sha256(store.open(previous.card.slug)!!.file))
            assertEquals(RegionalMapStore.Presence.ABSENT,store.presence("cancelled-region"))
            assertEquals(RegionalMapStore.Presence.ABSENT,store.presence("failed-region"))
            assertTrue(File(root,"staging").listFiles().orEmpty().isEmpty())
        } finally {root.deleteRecursively()}
    }

    private fun <T> immediate(block:suspend ()->T):T {
        var result:Result<T>?=null
        block.startCoroutine(object:Continuation<T> {
            override val context=EmptyCoroutineContext
            override fun resumeWith(outcome:Result<T>) {result=outcome}
        })
        return requireNotNull(result).getOrThrow()
    }

}
