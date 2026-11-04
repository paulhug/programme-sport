package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapFundDiagnosticsTest {
    @get:Rule val compose=createComposeRule()
    @Before fun reset()=MapLoadCenter.resetForTest()
    @After fun cleanup()=MapLoadCenter.resetForTest()

    @Test fun refusalExplainsTheNeutralGroundAndOffersIgnOnlyByExplicitGesture() {
        MapLoadCenter.expect();MapLoadCenter.noteStatus(403)
        MapLoadCenter.observe(TileObservation(TileProvider.OSM,200,403,6987,56,12))
        var switched=false
        compose.setContent {
            val state by MapLoadCenter.state.collectAsState()
            MaterialTheme {
            androidx.compose.foundation.layout.Column {
                MapLoadStatus(true,false,true,state,TileProvider.OSM,{switched=true}) {}
                MapFundInformation("OpenStreetMap",true,state)
            }
        } }
        compose.onNodeWithText("Le fond OpenStreetMap est refusé. Tu peux essayer le plan IGN.").assertExists()
        compose.onNodeWithText("Aucune tuile géographique reçue. Le fond neutre n’est pas une carte chargée.").assertExists()
        compose.onNodeWithText("OpenStreetMap · HTTP 200 · image de refus, non affichée (403) · 6987 octets · transport 56 ms · préparation 12 ms").assertExists()
        compose.onNodeWithText("Les demandes sont ordonnancées par MapLibre. Transport peut inclure son attente et le réseau. Préparation est mesurée avant cet appel ; la file de MapLibre n’est pas isolée.").assertExists()
        assertFalse(switched)
        compose.onNodeWithTag("map-use-ign").performClick()
        assertTrue(switched);assertEquals(0,MapLoadCenter.state.value.received)
    }

    @Test fun sixInjectedFetchesEnterBeforeReleaseWithoutAnApplicationTwoRequestCeiling() {
        val owner=GuardedMapResources.openView();owner.setOnline(true)
        val active=AtomicInteger();val peak=AtomicInteger()
        val entered=CountDownLatch(6);val done=CountDownLatch(6)
        val release=CompletableDeferred<Unit>()
        val requests=(0..5).map { i -> GuardedTileRequest(fetch={_,_,_->
            val n=active.incrementAndGet();peak.updateAndGet { maxOf(it,n) };entered.countDown()
            try {release.await();MapTileResponse(429,ByteArray(0))} finally {active.decrementAndGet()}
        }).also { request -> request.executeRequest(object:HttpResponder {
            override fun onResponse(c:Int,e:String,m:String,cache:String,x:String,r:String,rate:String,b:ByteArray) {done.countDown()}
            override fun handleFailure(t:Int,m:String) {done.countDown()}
        },0,owner.tileUrl(MapLayer.OSM.url(8505+i,5831,14)),"","","",false) } }
        try {
            // Synthetic fetch boundary only: no SDK socket, HTTP/2 or SDK queue timing is measured here.
            assertTrue("All six fetches must enter before any response is released",entered.await(8,TimeUnit.SECONDS))
            assertEquals(6,active.get());assertEquals(6,peak.get());assertEquals(6L,done.count)
            assertEquals(6,MapLoadCenter.state.value.expected)
            release.complete(Unit)
            assertTrue(done.await(8,TimeUnit.SECONDS))
            val state=MapLoadCenter.state.value
            assertEquals(6,state.expected);assertEquals(6,state.completed);assertEquals(0,state.received)
            assertEquals(6,state.observations.size)
            assertTrue(state.observations.all {it.queueMs>=0 && it.networkMs>=0})
            assertFalse(state.toString().contains("8505"));assertFalse(state.toString().contains("https://"))
        } finally {release.complete(Unit);requests.forEach {it.cancelRequest()};owner.close()}
    }

    @Test fun diagnosticIsBoundedAndAResponseFromBeforeRetryCannotPolluteTheNewAttempt() {
        repeat(12) {MapLoadCenter.observe(TileObservation(TileProvider.IGN,200,200,500,10,0))}
        assertEquals(8,MapLoadCenter.state.value.observations.size)
        MapLoadCenter.retry()
        MapLoadCenter.observe(TileObservation(TileProvider.OSM,403,403,0,30,0),attempt=0)
        MapLoadCenter.noteStatus(403,attempt=0)
        assertTrue(MapLoadCenter.state.value.observations.isEmpty());assertEquals(0,MapLoadCenter.state.value.refused)
    }
    @Test fun openFreeMapRefusalOffersIgnOnlyAfterAnExplicitOnlineGesture() {
        MapLoadCenter.expect();MapLoadCenter.noteStatus(403)
        var online by mutableStateOf(true)
        var switched=0
        compose.setContent { MaterialTheme {
            val state by MapLoadCenter.state.collectAsState()
            MapLoadStatus(online,false,true,state,TileProvider.OPEN_FREE_MAP,{switched++}) {}
        } }
        compose.onNodeWithTag("map-loading-state").assertTextEquals(
            "Le fond OpenFreeMap est refusé. Tu peux essayer le plan IGN.")
        compose.onNodeWithTag("map-use-ign").assertExists()
        assertEquals("Refusal cannot silently enable IGN",0,switched)
        compose.onNodeWithTag("map-use-ign").performClick()
        assertEquals(1,switched)
        compose.runOnIdle {online=false}
        compose.onNodeWithTag("map-use-ign").assertDoesNotExist()
        compose.onNodeWithTag("map-retry").assertDoesNotExist()
        compose.onNodeWithTag("map-loading-state").assertTextEquals("Fond de repli · réseau désactivé")
        assertEquals(1,switched)
    }

}
