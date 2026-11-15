package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import com.programmesport.*
import com.programmesport.outing.MeasuredTrace
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.SdkCameraHarness
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Production Compose delivery + real LifecycleRegistry/SDK dispatcher; source port is synthetic, no GL claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeMapResumeSourceJourneyTest {
    @get:Rule val compose=createComposeRule()
    /** La préparation encode 20 000 points sur Dispatchers.Default puis publie sur Main.immediate :
     *  waitUntil seul ne pompe pas ces reprises ; alterner waitForIdle et un sommeil réel. */
    private fun pumpUntil(timeoutMillis: Long = 10_000, condition: () -> Boolean) {
        val end=System.nanoTime()+timeoutMillis*1_000_000L
        while(!condition() && System.nanoTime()<end) { compose.waitForIdle(); Thread.sleep(10) }
        assertTrue(condition())
    }
    private class ActivityOwner:LifecycleOwner {
        val registry=LifecycleRegistry.createUnsafe(this)
        override val lifecycle:Lifecycle get()=registry
    }
    private class Host(val sdk:SdkCameraHarness,initialStyle:Any=Any()) {
        val activity=ActivityOwner().apply {registry.currentState=Lifecycle.State.RESUMED}
        val life=NativeMapLifecycle().apply {bind({},{},{},{},{},{})}
        val foreground=NativeMapForeground(activity.lifecycle.currentState)
        val styles=NativeMapStyleSession<Any>()
        var style by mutableStateOf(initialStyle)
        val encoder=NativeMapRouteEncoder()
        val trace=NativeMapMeasuredEncoder()
        val publication=NativeMapSourcePublication()
        val documents=java.util.concurrent.ConcurrentHashMap<String,String>()
        val preparations=AtomicInteger()
        var writes=0
        var installs=0
        var lastTicket:NativeMapStyleSession.Ticket?=null
        var cameraReads=0
        val listeners=NativeMapListenerOwner()
        private val observer=LifecycleEventObserver {_,event ->
            foreground.event(event,activity.lifecycle.currentState)
            life.event(event)
        }
        init {
            activity.lifecycle.addObserver(observer)
            val idle=MapLibreMap.OnCameraIdleListener {
                if(life.acceptsCallbacks(activity.lifecycle.currentState)){sdk.map.cameraPosition;cameraReads++}
            }
            listeners.register({sdk.map.addOnCameraIdleListener(idle)},{sdk.map.removeOnCameraIdleListener(idle)})
            val ticket=request("day")
            styles.receive(ticket,style)
        }
        fun request(key:String):NativeMapStyleSession.Ticket {
            val ticket=styles.begin(key)!!
            installs++
            lastTicket=ticket
            return ticket
        }
        fun pause() {activity.registry.currentState=Lifecycle.State.CREATED}
        fun resume() {activity.registry.currentState=Lifecycle.State.RESUMED}
        fun retire() {
            life.disposeOwnedResources(listeners::retire) {
                foreground.retire();styles.retire();activity.lifecycle.removeObserver(observer)
            }
        }
    }
    private val points=(0 until 20_000).map {GeoPoint(45.0+it*.00000001,6.0)}
    private fun route(points:List<GeoPoint>)=RunningRoute("same-id","Synthétique",points.first(),points,220.0,null,null,
        mode=RunMode.EASY,computedAt=1)
    @Composable private fun Sources(host:Host, route:RunningRoute, hold:AtomicBoolean,
        entered:CompletableDeferred<Unit>,release:CompletableDeferred<Unit>) {
        val data=remember(route){NativeMapRouteData.read(route,emptyList(),false,route.origin,null,emptyList())}
        val admitted=remember(host.styles.revision,host.style,host.foreground.active) {host.styles.admits(host.style)}
        NativeMapSourceDelivery(host.style,admitted,host.foreground,data,
            allowed={host.life.acceptsCallbacks(host.activity.lifecycle.currentState)},currentStyle={host.style},
            prepare={input ->
                host.preparations.incrementAndGet()
                if(hold.compareAndSet(true,false)) {
                    entered.complete(Unit)
                    withContext(NonCancellable){release.await()}
                }
                val job=currentCoroutineContext()
                host.encoder.prepare(input){job.ensureActive()} + mapOf(MeasuredTrace.MAP_SOURCE to
                    host.trace.trace(input.route){job.ensureActive()})
            },publish={style,json ->host.publication.publish(style,json){id,value ->host.documents[id]=value;host.writes++}})
    }
    private fun count(json:String)=Json.parseToJsonElement(json).jsonObject.getValue("features").jsonArray
        .sumOf {it.jsonObject.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.size}
    private fun idle(sdk:SdkCameraHarness) {
        sdk.dispatchCameraStarted(MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE)
        shadowOf(Looper.getMainLooper()).idle()
        sdk.dispatchCameraIdle();shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun pendingDefaultAndStyleCompletionWhilePausedResumeExactlyLatestGeometryWithoutDoubleInstall() {
        val sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(45.0,6.0)).zoom(13.0).build())
        val host=Host(sdk)
        var selected by mutableStateOf(route(points))
        val hold=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        compose.setContent {Sources(host,selected,hold,entered,release)}
        pumpUntil {host.documents.containsKey("route")}
        compose.runOnIdle {
            idle(sdk);assertEquals(1,host.cameraReads)
            hold.set(true)
            selected=route(points.toMutableList().also {it[5_000]=GeoPoint(45.1,6.1)})
        }
        pumpUntil {entered.isCompleted}
        val latest=points.toMutableList().also {it[5_000]=GeoPoint(45.222,6.333)}
        val expectedRoute=mapRouteJson(listOf(route(latest)))
        compose.runOnIdle {
            val ticket=host.request("night")
            host.pause()
            selected=route(latest)
            host.style=Any()
            assertTrue(host.styles.receive(ticket,host.style))
            idle(sdk);assertEquals(1,host.cameraReads)
        }
        compose.waitForIdle()
        val pausedWrites=host.writes
        release.complete(Unit)
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(pausedWrites,host.writes)
            assertEquals(2,host.installs)
            assertNull(host.styles.begin("night"))
            host.resume()
        }
        pumpUntil {host.documents["route"]==expectedRoute}
        compose.runOnIdle {
            assertEquals(20_000,count(host.documents.getValue("route")))
            assertEquals(MeasuredTrace.geoJson(listOf(latest)),host.documents[MeasuredTrace.MAP_SOURCE])
            assertEquals(2,host.installs)
            idle(sdk);assertEquals(2,host.cameraReads)
            host.retire()
        }
    }

    @Test fun pauseResumeWithoutAPausedComposeFrameStillRechecksSameKeysAndRetiredHostCannotPublishIntoReplacement() {
        val sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(45.0,6.0)).zoom(13.0).build())
        val original=Host(sdk)
        var host by mutableStateOf(original)
        val hold=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val selected=route(points)
        compose.setContent {Sources(host,selected,hold,entered,release)}
        pumpUntil {original.documents.containsKey("route")}
        val before=original.preparations.get()
        val writes=original.writes
        compose.runOnIdle {original.pause();original.resume()}
        pumpUntil {original.preparations.get()>before}
        compose.runOnIdle {
            assertEquals(writes,original.writes)
            assertEquals(1,original.installs)
            original.retire()
            // The first and only completion of this new view deliberately shares the cache identity.
            host=Host(sdk,original.style).also {next ->
                // Only foreground-owner identity distinguishes this host from the retired one.
                next.pause();next.resume()
            }
        }
        pumpUntil {host!==original && host.documents.containsKey("route")}
        compose.runOnIdle {
            idle(sdk)
            assertEquals(0,original.cameraReads)
            assertEquals(1,host.cameraReads)
            assertEquals(20_000,count(host.documents.getValue("route")))
            assertEquals(MeasuredTrace.geoJson(listOf(points)),host.documents[MeasuredTrace.MAP_SOURCE])
            assertEquals(1,host.installs)
            host.retire()
        }
    }
}
