package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import com.programmesport.GeoPoint
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.SdkCameraHarness
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** Actual production style/source effects and SDK camera; style writes replace JNI, no GPU verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeMapCachedStyleJourneyTest {
    @get:Rule val compose=createComposeRule()
    private data class StylePort(val styleJson:String)
    private class Host:LifecycleOwner {
        val registry=LifecycleRegistry.createUnsafe(this)
        override val lifecycle:Lifecycle get()=registry
        val foreground=NativeMapForeground(Lifecycle.State.RESUMED)
        val session=NativeMapStyleSession<StylePort>()
        var style by mutableStateOf(StylePort("OSM-day"),referentialEqualityPolicy())
        var loaded by mutableStateOf(true)
        val contents=java.util.Collections.synchronizedMap(IdentityHashMap<StylePort,Map<String,String>>())
        val decorations=java.util.Collections.synchronizedMap(IdentityHashMap<StylePort,Int>())
        val publication=NativeMapSourcePublication()
        val holding=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        private val observer=LifecycleEventObserver {_,event ->foreground.event(event,registry.currentState)}
        init {
            registry.currentState=Lifecycle.State.RESUMED
            registry.addObserver(observer)
            session.receive(session.begin("initial")!!,style)
        }
        fun replace(key:String,json:String=style.styleJson) {
            loaded=false
            val ticket=session.begin(key)!!
            style=StylePort(json)
            assertTrue(session.receive(ticket,style))
            loaded=true // cached completion before Compose renders the false value
        }
        fun pause() {registry.currentState=Lifecycle.State.CREATED}
        fun resume() {registry.currentState=Lifecycle.State.RESUMED}
        fun retire() {session.retire();foreground.retire();registry.removeObserver(observer)}
    }
    private val chosen=GeoPoint(48.8566,2.3522)
    /** La publication passe par de vrais dispatchers (Default puis Main.immediate) : waitUntil seul
     *  ne pompe pas ces reprises ; alterner waitForIdle et un sommeil réel jusqu'à la condition. */
    private fun pumpUntil(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        val end=System.nanoTime()+timeoutMillis*1_000_000L
        while(!condition() && System.nanoTime()<end) { compose.waitForIdle(); Thread.sleep(10) }
        assertTrue(condition())
    }
    private val documents=mapOf("inspection" to mapPointsJson(listOf(chosen)),
        "route" to mapPointsJson(listOf(GeoPoint(48.85,2.34),chosen,GeoPoint(48.86,2.36))))
    @Composable private fun Contents(host:Host) {
        val revision=host.session.revision
        val admitted=host.loaded && revision>=0 && host.session.admits(host.style)
        NativeMapStyleEffect(host.style,admitted,host.foreground,chosen,
            allowed={host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)},currentStyle={host.style}) {style ->
            host.decorations[style]=(host.decorations[style] ?: 0)+1
        }
        NativeMapSourceDelivery(host.style,admitted,host.foreground,documents,
            allowed={host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)},currentStyle={host.style},
            prepare={input ->
                if(host.holding.compareAndSet(true,false)) {
                    host.entered.complete(Unit)
                    withContext(NonCancellable){host.release.await()}
                }
                input
            },publish={style,json ->
                host.publication.publish(style,json) {id,value ->host.contents[style]=host.contents[style].orEmpty()+(id to value)}
            })
    }

    @Test fun instantEquivalentStyleRepopulatesChosenPointAndLabelsWithoutMovingTheActualSdkCamera() {
        val host=Host()
        lateinit var sdk:SdkCameraHarness
        compose.runOnIdle {sdk=SdkCameraHarness(CameraPosition.Builder().target(LatLng(chosen.lat,chosen.lon))
            .zoom(15.0).bearing(31.0).tilt(50.0).build())}
        val presentation=NativeMapCameraPresentation().apply {frame(true,true)}
        compose.setContent {
            Contents(host)
            MapLibreCameraUpdates(sdk.map,chosen,15.0,false,0L,MapContentInset(),presentation,
                requestedTilt=50.0,styleGeneration=host.session.revision)
        }
        pumpUntil {host.contents[host.style]==documents}
        val first=host.style
        compose.runOnIdle {host.replace("retry-offline")}
        // BUG produit B2 (HELPER-OUTDOOR.md) : l'effet de style n'est pas réexécuté pour le
        // remplacement reçu en cache pendant que l'hôte reste RESUMED ; assertion maintenue.
        pumpUntil {host.contents[host.style]==documents}
        compose.runOnIdle {
            assertEquals(first,host.style);assertNotSame(first,host.style)
            assertEquals(1,host.decorations[host.style])
            assertEquals(documents,host.contents[first])
            assertEquals(chosen.lat,sdk.actual.target!!.latitude,0.0)
            assertEquals(chosen.lon,sdk.actual.target!!.longitude,0.0)
            assertEquals(15.0,sdk.actual.zoom,0.0);assertEquals(31.0,sdk.actual.bearing,0.0)
            assertEquals(50.0,sdk.actual.tilt,0.0);assertEquals(0,sdk.nativeCommands)
        }
    }

    @Test fun styleReceivedWhilePausedPublishesExactlyLatestContentOnResume() {
        val host=Host()
        compose.setContent {Contents(host)}
        pumpUntil {host.contents[host.style]==documents}
        lateinit var hidden:StylePort
        compose.runOnIdle {host.pause();host.replace("IGN-cached","IGN-night");hidden=host.style}
        compose.waitForIdle()
        compose.runOnIdle {assertNull(host.contents[hidden]);assertNull(host.decorations[hidden]);host.resume()}
        pumpUntil {host.contents[hidden]==documents}
        compose.runOnIdle {assertEquals(1,host.decorations[hidden]);assertTrue(host.session.admits(hidden))}
    }

    @Test fun canceledOldPreparationCannotWriteIntoEquivalentReplacementStyle() {
        val host=Host().apply {holding.set(true)}
        compose.setContent {Contents(host)}
        pumpUntil {host.entered.isCompleted}
        val old=host.style
        compose.runOnIdle {host.replace("cached-replacement")}
        // BUG produit B2 (HELPER-OUTDOOR.md) : le remplacement reçu en cache pendant que l'hôte
        // reste RESUMED n'est pas republié ; assertion maintenue, non corrigée.
        pumpUntil {host.contents[host.style]==documents}
        compose.runOnIdle {host.release.complete(Unit)}
        compose.waitForIdle()
        compose.runOnIdle {assertNull(host.contents[old]);assertEquals(documents,host.contents[host.style])}
    }

    @Test fun retiredHostCannotPublishIntoAnIdenticalNewHostsStyle() {
        val first=Host().apply {holding.set(true)}
        var visible by mutableStateOf(first)
        compose.setContent {Contents(visible)}
        pumpUntil {first.entered.isCompleted}
        val next=Host()
        compose.runOnIdle {first.retire();visible=next}
        pumpUntil {next.contents[next.style]==documents}
        compose.runOnIdle {first.release.complete(Unit)}
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull(first.contents[first.style]);assertEquals(documents,next.contents[next.style])
            assertEquals(1,next.decorations[next.style]);assertEquals(first.style,next.style)
        }
    }
}
