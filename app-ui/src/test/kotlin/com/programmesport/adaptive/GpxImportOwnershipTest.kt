package com.programmesport.adaptive

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Entry
import com.programmesport.TravelMode
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/** Synthetic public coordinates and disposable Room only; no permission or journal import. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GpxImportOwnershipTest {
    // These cases idle the Android main looper. Main is installed for this class only and cleared
    // in @After, so the next class does not inherit a second owner.
    @Before fun mainOwner() { Dispatchers.setMain(android.os.Handler(android.os.Looper.getMainLooper()).asCoroutineDispatcher()) }
    @After fun clearMainOwner() { Dispatchers.resetMain() }

    /**
     * openFile blocks on an explicit latch, then returns a descriptor for a file that already
     * contains the whole GPX. A pipe can reach EOF before the writer thread runs; that is a
     * fixture race, not a planner defect. The two cases use distinct authorities so one open
     * cannot observe the other's file. ShadowContentResolver.reset() is not used: it also
     * drops the application's process-wide observers.
     */
    private class GpxFixture(authority: String) : ContentProvider() {
        val uri: Uri = Uri.parse("content://$authority/fixture")
        val opened = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(1)
        private val bytes = """<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Demonstration</name><trkseg><trkpt lat="45" lon="6"/><trkpt lat="45.001" lon="6.001"/></trkseg></trk></gpx>""".toByteArray()
        fun install() {
            attachInfo(ApplicationProvider.getApplicationContext(), android.content.pm.ProviderInfo().apply { this.authority = uri.authority })
            ShadowContentResolver.registerProviderInternal(uri.authority!!, this)
        }
        override fun onCreate() = true
        override fun getType(uri: Uri) = "application/gpx+xml"
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            opened.countDown()
            try {
                check(release.await(10, TimeUnit.SECONDS)) { "synthetic GPX was not released" }
                val file = File(context!!.cacheDir, "synthetic-${this.uri.authority}.gpx")
                file.writeBytes(bytes)
                return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } finally { finished.countDown() }
        }
        fun releaseAndJoin() {
            release.countDown()
            finished.await(2, TimeUnit.SECONDS)
        }
    }

    private var phase = "setup"

    private fun settleUntil(diagnostic: () -> String = { "Operation did not settle" }, condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition() && System.nanoTime() < deadline) {
            // Already-due tasks only, and only a bounded burst. idle() never returns
            // while a producer keeps posting work that is already due, so this deadline
            // would not be checked.
            repeat(32) { if (!condition()) pumpDueMainTask() }
            if (!condition()) Thread.sleep(10)
        }
        assertTrue("$phase: ${diagnostic()}", condition())
    }

    /**
     * Read the journal off the test thread and pump only due main work. runBlocking on the
     * Robolectric main thread cannot resume the session observer, which may still hold the
     * repository lock until that resumption runs.
     */
    private fun currentEntries(vm: AppModel): List<Entry> {
        phase = "repository-read"
        val result = CompletableDeferred<Result<List<Entry>>>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            scope.launch { result.complete(runCatching { vm.repo.current() }) }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (!result.isCompleted && System.nanoTime() < deadline) {
                pumpDueMainTask()
                if (!result.isCompleted) Thread.sleep(10)
            }
            assertTrue("$phase: the local journal read did not finish", result.isCompleted)
            return runBlocking { result.await().getOrThrow() }
        } finally { scope.cancel() }
    }

    @Test fun invalidatedPlannerNeverReceivesTheLateFileOrSuccessMessage() {
        val fixture = GpxFixture("synthetic-gpx-retired").also { it.install() }
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val owner = androidx.lifecycle.ViewModelStore().also { it.put("fixture", vm) }
        try {
            phase = "provider-open"
            vm.importGpx(fixture.uri, TravelMode.WALK)
            settleUntil({ "Provider unopened: busy=${vm.busy.value}, message=${vm.message.value}" }) { fixture.opened.count == 0L }
            phase = "invalidate"
            vm.routeController.invalidate()
            val previousMessage = vm.message.value
            fixture.release.countDown()
            phase = "retired-publication"
            settleUntil({
                val planner = vm.routeController.state.value
                "opened=${fixture.opened.count} finished=${fixture.finished.count} busy=${vm.busy.value} loading=${planner.loading} routes=${planner.routes.size} error=${planner.error} message=${vm.message.value}"
            }) { fixture.finished.count == 0L && !vm.busy.value && !vm.routeController.state.value.loading }
            repeat(10) {
                repeat(64) { pumpDueMainTask() }
                Thread.sleep(10)
            }
            val planner = vm.routeController.state.value
            assertTrue("Retired file republished a route", planner.routes.isEmpty())
            assertNull("Retired file published an error", planner.error)
            assertEquals("Retired file published a success message", previousMessage, vm.message.value)
        } finally { phase = "viewmodel-clear"; fixture.releaseAndJoin(); owner.clear() }
    }

    @Test fun acceptedImportKeepsTheRequestedTravelAndWritesNoCanonicalActivity() {
        val fixture = GpxFixture("synthetic-gpx-accepted").also { it.install() }
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val owner = androidx.lifecycle.ViewModelStore().also { it.put("fixture", vm) }
        try {
            phase = "provider-open"
            // The file is written inside openFile, before the descriptor is returned.
            fixture.release.countDown()
            vm.importGpx(fixture.uri, TravelMode.WALK)
            phase = "import-publish"
            settleUntil({
                val planner = vm.routeController.state.value
                "opened=${fixture.opened.count} finished=${fixture.finished.count} busy=${vm.busy.value} loading=${planner.loading} routes=${planner.routes.size} error=${planner.error} message=${vm.message.value}"
            }) {
                val planner = vm.routeController.state.value
                fixture.finished.count == 0L && !vm.busy.value && !planner.loading &&
                    (planner.routes.isNotEmpty() || planner.error != null)
            }
            phase = "walk-and-route"
            val planner = vm.routeController.state.value
            assertNull(planner.error)
            assertTrue(planner.routes.isNotEmpty())
            assertTrue(planner.routes.all { it.points.size >= 2 })
            assertEquals(TravelMode.WALK, planner.selected!!.travel)
            assertTrue(vm.message.value?.contains("GPX") == true)
            assertTrue(currentEntries(vm).none { it.kind in setOf("route", "activity", "session") })
        } finally { phase = "viewmodel-clear"; fixture.releaseAndJoin(); owner.clear() }
    }
}
