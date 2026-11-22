package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutingPersistence
import com.programmesport.outing.OutingStore
import java.time.Duration
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

class AcquisitionEpochTestApplication : TestSportApplication() {
    fun recordingNow(): Instant = Instant.ofEpochMilli(1_800_000_000_000L + SystemClock.elapsedRealtime())
    override fun createOutdoorRecordingRuntime() = OutdoorRecordingRuntime(createOutingStore(), ::recordingNow)
    override fun createOutingStore() = OutingStore(object : OutingPersistence {
        private val events = mutableMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { events.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String): List<String> = events[id]?.toList().orEmpty()
        override fun ids() = events.keys.toList()
        override fun delete(id: String) = events.remove(id) != null
    })
}

/** Android service/provider boundary with a synthetic journal, not a GPS or durability qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = AcquisitionEpochTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorRecordingAcquisitionEpochTest {
    private val app: AcquisitionEpochTestApplication get() = ApplicationProvider.getApplicationContext()
    private fun pump(condition: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue(app.outdoorRecording.state.value.toString(), condition())
    }
    private fun command(action: String) = Intent(app, OutdoorRecordingService::class.java).setAction(action)
        .putExtra(OutdoorRecordingService.COMMAND_TICKET, app.outdoorRecording.commandTicket())
        .putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID, app.outdoorRecording.state.value.metadata?.id)
        .putExtra("consent", action in setOf(OutdoorRecordingService.START, OutdoorRecordingService.RESUME))
        .putExtra("kind", "WALK").putExtra("title", "Synthetic acquisition epoch")
    private fun fix(lat: Double) = Location(LocationManager.GPS_PROVIDER).apply {
        latitude = lat; longitude = 6.0; accuracy = 4f
        time = app.recordingNow().toEpochMilli()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    @Test fun aFreshCachedObservationFromThePauseCannotAnchorTheResumedRecording() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        val controller = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service = controller.get()
        try {
            service.onStartCommand(command(OutdoorRecordingService.START), 0, 1)
            pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(45.0))
            pump { app.outdoorRecording.state.value.samples == 1 }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(45.0001))
            pump { app.outdoorRecording.state.value.samples == 2 }
            val before = requireNotNull(app.outdoorRecording.state.value.report)

            service.onStartCommand(command(OutdoorRecordingService.PAUSE), 0, 2)
            pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.PAUSED }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            val measuredWhilePaused = fix(45.0002)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            service.onStartCommand(command(OutdoorRecordingService.RESUME), 0, 3)
            pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            // A new provider callback can still return a recent cached observation.
            // It is only five seconds old, but was measured before this acquisition began.
            // Invoke the actual registered provider listeners synchronously so the following
            // PAUSE cannot retire a merely queued provider delivery before it is observed.
            gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).toList()
                .forEach { it.onLocationChanged(measuredWhilePaused) }
            // FIFO PAUSE is a real command barrier: any admitted sample would commit first.
            service.onStartCommand(command(OutdoorRecordingService.PAUSE), 0, 4)
            pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.PAUSED }
            assertEquals("A paused observation cannot be added by the new subscription", 2, app.outdoorRecording.state.value.samples)
            assertEquals(before.distanceM, app.outdoorRecording.state.value.report!!.distanceM, 0.001)
            assertEquals(before.movingMs, app.outdoorRecording.state.value.report!!.movingMs)

            service.onStartCommand(command(OutdoorRecordingService.RESUME), 0, 5)
            pump { gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(45.0003))
            pump { app.outdoorRecording.state.value.samples == 3 }
            assertEquals("The first actual post-resume fix only establishes its new anchor",
                before.distanceM, app.outdoorRecording.state.value.report!!.distanceM, 0.001)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
            gps.simulateLocation(LocationManager.GPS_PROVIDER, fix(45.0004))
            pump { app.outdoorRecording.state.value.samples == 4 }
            assertEquals(before.movingMs + 5_000, app.outdoorRecording.state.value.report!!.movingMs)
            assertTrue(app.outdoorRecording.state.value.report!!.distanceM - before.distanceM in 10.0..13.0)
        } finally { controller.destroy() }
    }
}
