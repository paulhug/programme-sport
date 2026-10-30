package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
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
        compose.onNodeWithText("Le fond OpenStreetMap est refusé. Vous pouvez essayer le plan IGN.").assertExists()
        compose.onNodeWithText("Aucune tuile géographique reçue. Le fond neutre n’est pas une carte chargée.").assertExists()
        compose.onNodeWithText("OpenStreetMap · HTTP 200 · image de refus, non affichée (403) · 6987 octets · réseau 56 ms · attente 12 ms").assertExists()
        assertFalse(switched)
        compose.onNodeWithTag("map-use-ign").performClick()
        assertTrue(switched);assertEquals(0,MapLoadCenter.state.value.received)
    }

    @Test fun nativeOsmQueueIsBoundedAndItsWaitingTimeIsMeasuredSeparately() {
        val owner=GuardedMapResources.openView();owner.setOnline(true)
        val active=AtomicInteger();val peak=AtomicInteger();val done=CountDownLatch(6)
        val requests=(0..5).map { i -> GuardedTileRequest(fetch={_,_,_->
            val n=active.incrementAndGet();peak.updateAndGet { maxOf(it,n) }
            try {delay(100);MapTileResponse(429,ByteArray(0))} finally {active.decrementAndGet()}
        }).also { request -> request.executeRequest(object:HttpResponder {
            override fun onResponse(c:Int,e:String,m:String,cache:String,x:String,r:String,rate:String,b:ByteArray) {done.countDown()}
            override fun handleFailure(t:Int,m:String) {done.countDown()}
        },0,owner.tileUrl(MapLayer.OSM.url(8505+i,5831,14)),"","","",false) } }
        try {
            assertTrue(done.await(8,TimeUnit.SECONDS));assertEquals(2,peak.get())
            val state=MapLoadCenter.state.value
            assertEquals(6,state.expected);assertEquals(6,state.completed);assertEquals(0,state.received)
            assertTrue(state.observations.any { it.queueMs>=80 });assertTrue(state.observations.all {it.networkMs>=80})
            assertFalse(state.toString().contains("8505"));assertFalse(state.toString().contains("https://"))
        } finally {requests.forEach {it.cancelRequest()};owner.close()}
    }

    @Test fun diagnosticIsBoundedAndAResponseFromBeforeRetryCannotPolluteTheNewAttempt() {
        repeat(12) {MapLoadCenter.observe(TileObservation(TileProvider.IGN,200,200,500,10,0))}
        assertEquals(8,MapLoadCenter.state.value.observations.size)
        MapLoadCenter.retry()
        MapLoadCenter.observe(TileObservation(TileProvider.OSM,403,403,0,30,0),attempt=0)
        MapLoadCenter.noteStatus(403,attempt=0)
        assertTrue(MapLoadCenter.state.value.observations.isEmpty());assertEquals(0,MapLoadCenter.state.value.refused)
    }
}
