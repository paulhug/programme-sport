package com.programmesport.adaptive

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.programmesport.TravelMode
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.Before
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Synthetic public coordinates and disposable Room only; no permission or journal import. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class GpxImportOwnershipTest {
    // Compose v2 uses a virtual Main in its own fixture. Use this Android looper explicitly
    // so these provider tests do not inherit a scheduler from a preceding Compose case.
    @Before fun mainOwner() { Dispatchers.setMain(android.os.Handler(android.os.Looper.getMainLooper()).asCoroutineDispatcher()) }
    @After fun clearMainOwner() { Dispatchers.resetMain() }
    /**
     * Robolectric serves [ContentResolver.openInputStream] from this supplier before any
     * ContentProvider. A provider registered only in the shadow map is not the stream the
     * product reads once another case has touched the process-wide resolver: the import then
     * parses an empty body and the test latch stays closed. Unique URIs keep the two cases apart.
     * ShadowContentResolver.reset() is intentionally not called: it also drops the application's
     * process-wide observers.
     */
    private class DelayedGpx(private val uri: Uri) {
        val opened=CountDownLatch(1)
        val release=CountDownLatch(1)
        val finished=CountDownLatch(1)
        fun install() {
            val bytes="""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Demonstration</name><trkseg><trkpt lat="45" lon="6"/><trkpt lat="45.001" lon="6.001"/></trkseg></trk></gpx>""".toByteArray()
            shadowOf(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver)
                .registerInputStreamSupplier(uri) {
                    opened.countDown()
                    try {
                        check(release.await(10,TimeUnit.SECONDS)) { "synthetic GPX was not released" }
                        ByteArrayInputStream(bytes)
                    } finally { finished.countDown() }
                }
        }
        fun releaseAndJoin() {
            release.countDown()
            finished.await(2,TimeUnit.SECONDS)
        }
    }
    private fun settleUntil(diagnostic:()->String={ "Operation did not settle" }, condition:()->Boolean) {
        val deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
        while(!condition() && System.nanoTime()<deadline) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(diagnostic(),condition())
    }
    @Test fun invalidatedPlannerNeverReceivesTheLateFileOrSuccessMessage() {
        val uri=Uri.parse("content://synthetic-gpx-retired/fixture")
        val provider=DelayedGpx(uri).also { it.install() }
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val owner=androidx.lifecycle.ViewModelStore().also {it.put("fixture",vm)}
        try {
            vm.importGpx(uri,TravelMode.WALK)
            settleUntil({ "Provider unopened: busy=${vm.busy.value}, message=${vm.message.value}" }) { provider.opened.count==0L }
            vm.routeController.invalidate()
            val previousMessage=vm.message.value
            provider.release.countDown()
            settleUntil { provider.finished.count==0L }
            // Wait for the legacy import to finish too, rather than asserting before publication.
            settleUntil { !vm.busy.value && !vm.routeController.state.value.loading }
            repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle();Thread.sleep(10) }
            assertTrue("Retired file republished a route",vm.routeController.state.value.routes.isEmpty())
            assertEquals("Retired file published a success message",previousMessage,vm.message.value)
        } finally { provider.releaseAndJoin();owner.clear() }
    }
    @Test fun acceptedImportKeepsTheRequestedTravelAndWritesNoCanonicalActivity() {
        val uri=Uri.parse("content://synthetic-gpx-accepted/fixture")
        val provider=DelayedGpx(uri).also { it.install() }
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val owner=androidx.lifecycle.ViewModelStore().also {it.put("fixture",vm)}
        try {
            provider.release.countDown()
            vm.importGpx(uri,TravelMode.WALK)
            settleUntil({
                val planner=vm.routeController.state.value
                "opened=${provider.opened.count} finished=${provider.finished.count} busy=${vm.busy.value} loading=${planner.loading} routes=${planner.routes.size} error=${planner.error} message=${vm.message.value}"
            }) { vm.routeController.state.value.routes.isNotEmpty() }
            assertEquals(TravelMode.WALK,vm.routeController.state.value.selected!!.travel)
            assertTrue(kotlinx.coroutines.runBlocking { vm.repo.current() }.none { it.kind in setOf("route","activity","session") })
        } finally { provider.releaseAndJoin();owner.clear() }
    }
}
