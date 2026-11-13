package com.programmesport.adaptive

import android.Manifest
import android.content.Intent
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.util.ReflectionHelpers

/** Existing memory recording fixture; actual Service, reset admission, Intent and foreground/GPS owners. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = OutdoorResetAdmissionApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorStaleStartOwnershipTest {
    private val app get() = ApplicationProvider.getApplicationContext<OutdoorResetAdmissionApplication>()
    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) { shadowOf(Looper.getMainLooper()).idle(); Thread.yield() }
        assertTrue(label, condition())
    }
    private fun command(action: String, title: String = "SYNTHETIC current outing"): Intent {
        OutdoorRecordingService.command(app, action, OutdoorKind.WALK, title)
        return requireNotNull(shadowOf(app).nextStartedService)
    }
    private fun actorBarrier(service: OutdoorRecordingService) {
        val done = CompletableDeferred<Unit>()
        val work: suspend (OutdoorRecordingWorkScope) -> Unit = { done.complete(Unit); Unit }
        service.javaClass.getDeclaredMethod("enqueue", OutdoorRecordingWorkScope::class.java,
            kotlin.jvm.functions.Function2::class.java).apply { isAccessible = true }
            .invoke(service, OutdoorRecordingWorkScope(null, null), work)
        await("The actual command actor processes preceding deliveries") { done.isCompleted }
    }

    @Test fun anActualStartSentBeforeResetCannotReplaceTheNextOwnersForegroundOrStopItsService() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        val runtime = app.outdoorRecordingForReset
        val delayedStartA = Intent(command(OutdoorRecordingService.START, "SYNTHETIC before reset"))
        val ticketA = requireNotNull(delayedStartA.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        // A request sent to Android is not a recording acknowledgement: reset is genuinely admitted here.
        assertFalse(runtime.serviceAttached)
        assertEquals(OutdoorRecordingPhase.EMPTY, runtime.state.value.phase)
        assertTrue(runtime.store.ids().isEmpty())
        runBlocking { OutdoorLocalDataReset.purge(app) {} }
        assertNotEquals(ticketA, runtime.commandTicket())
        val freshStartB = command(OutdoorRecordingService.START, "SYNTHETIC after reset")
        assertNotEquals(ticketA, freshStartB.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        val controller = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            val service = controller.get()
            service.onStartCommand(freshStartB, 0, 1)
            await("B is the actual recording owner after reset") {
                runtime.serviceAttached && runtime.state.value.phase == OutdoorRecordingPhase.RECORDING
            }
            actorBarrier(service)
            val identityB = requireNotNull(runtime.state.value.metadata).id
            val noticeB = requireNotNull(shadowOf(service).lastForegroundNotification)
            val listenerB = ReflectionHelpers.getField<LocationListener>(service, "listener")
            val journalB = runtime.store.readJournal(identityB)
            val marksB = runtime.store.readMarks(identityB)
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).contains(listenerB))
            service.onStartCommand(delayedStartA, 0, 2)
            actorBarrier(service)
            assertSame("Old START must be refused before replacing B's foreground notice", noticeB, shadowOf(service).lastForegroundNotification)
            assertFalse("An old reset ticket cannot request stopping the current service", shadowOf(service).isStoppedBySelf)
            assertEquals(OutdoorRecordingPhase.RECORDING, runtime.state.value.phase)
            assertEquals(identityB, runtime.state.value.metadata?.id)
            assertTrue(runtime.serviceAttached)
            assertSame(listenerB, ReflectionHelpers.getField<LocationListener>(service, "listener"))
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).contains(listenerB))
            assertEquals(journalB, runtime.store.readJournal(identityB))
            assertEquals(marksB, runtime.store.readMarks(identityB))
            service.onStartCommand(command(OutdoorRecordingService.START), 0, 3)
            actorBarrier(service)
            assertEquals("A fresh voluntary START keeps the existing one-owner behavior", identityB, runtime.state.value.metadata?.id)
            assertEquals(listOf(identityB), runtime.store.ids())
            service.onStartCommand(command(OutdoorRecordingService.PAUSE), 0, 4)
            await("The current owner can still pause normally") { runtime.state.value.phase == OutdoorRecordingPhase.PAUSED }
            service.onStartCommand(command(OutdoorRecordingService.RESUME), 0, 5)
            await("The current owner can still resume normally") { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING }
            service.onStartCommand(command(OutdoorRecordingService.STOP), 0, 6)
            await("The current owner can still finish normally") { runtime.state.value.phase == OutdoorRecordingPhase.FINISHED }
            actorBarrier(service)
        } finally {
            controller.destroy()
            await("Actual service-owner destruction finishes") {
                app.outdoorRecordingScope.coroutineContext[Job]?.children?.none { !it.isCompleted } != false
            }
        }
    }
}
