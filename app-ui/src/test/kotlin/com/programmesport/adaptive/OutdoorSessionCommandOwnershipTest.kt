package com.programmesport.adaptive

import android.Manifest
import android.app.PendingIntent
import android.app.NotificationManager
import android.content.Intent
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutingNotification
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.util.ReflectionHelpers

/** Real service, notification PendingIntent and command producer; delayed delivery is controlled by this host. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorSessionCommandOwnershipTest {
    private val app get() = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private fun await(label: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) { shadowOf(Looper.getMainLooper()).idle(); Thread.yield() }
        assertTrue(label, condition())
    }
    private fun command(action: String, title: String = "SYNTHETIC session"): Intent {
        OutdoorRecordingService.command(app, action, OutdoorKind.WALK, title)
        return requireNotNull(shadowOf(app).nextStartedService)
    }
    private fun deliver(service: OutdoorRecordingService, intent: Intent) = service.onStartCommand(intent, 0, 1)
    private fun actorBarrier(service: OutdoorRecordingService) {
        val done = CompletableDeferred<Unit>()
        val work: suspend (OutdoorRecordingWorkScope) -> Unit = { done.complete(Unit); Unit }
        service.javaClass.getDeclaredMethod("enqueue", OutdoorRecordingWorkScope::class.java,
            kotlin.jvm.functions.Function2::class.java).apply { isAccessible = true }
            .invoke(service, OutdoorRecordingWorkScope(null, null), work)
        await("The real command actor must finish earlier deliveries") { done.isCompleted }
    }
    private fun pauseAction(): PendingIntent = app.getSystemService(NotificationManager::class.java).activeNotifications
        .single { it.id == OutdoorRecordingService.NOTICE }.notification
        .actions.single { it.title.toString() == OutingNotification.ACTION_PAUSE }.actionIntent
    private fun destroy(controller: ServiceController<OutdoorRecordingService>) {
        controller.destroy()
        await("Actual Outdoor owner teardown completes") {
            app.outdoorRecordingScope.coroutineContext[Job]?.children?.none { !it.isCompleted } != false
        }
    }

    @Test fun delayedNotificationAndSessionCommandsFromThePreviousOutingCannotControlTheNextOne() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        val runtime = app.outdoorRecording
        var first: ServiceController<OutdoorRecordingService>? = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        var second: ServiceController<OutdoorRecordingService>? = null
        try {
            val serviceA = requireNotNull(first).get()
            deliver(serviceA, command(OutdoorRecordingService.START, "SYNTHETIC first outing"))
            await("A really records with its own foreground action") {
                runtime.state.value.phase == OutdoorRecordingPhase.RECORDING && shadowOf(serviceA).lastForegroundNotification?.actions?.isNotEmpty() == true
            }
            actorBarrier(serviceA)
            val identityA = requireNotNull(runtime.state.value.metadata).id
            // publish() updates NotificationManager; ShadowService retains only the initial bootstrap card.
            val oldPause = pauseAction()
            val pauseIntentA = shadowOf(oldPause).savedIntent
            assertEquals(OutdoorRecordingService.PAUSE, pauseIntentA.action)
            assertEquals(identityA, pauseIntentA.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            assertEquals(runtime.commandTicket(), pauseIntentA.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
            oldPause.send() // Use the same real notification action once while A is current.
            deliver(serviceA, requireNotNull(shadowOf(app).nextStartedService))
            await("A is paused before its explicit resume is requested") { runtime.state.value.phase == OutdoorRecordingPhase.PAUSED }
            actorBarrier(serviceA)
            // These are actual UI-produced packets held before Android's service callback.
            val oldResume = Intent(command(OutdoorRecordingService.RESUME))
            val oldStop = Intent(command(OutdoorRecordingService.STOP))
            deliver(serviceA, command(OutdoorRecordingService.STOP))
            await("The explicit current STOP completes A") { runtime.state.value.phase == OutdoorRecordingPhase.FINISHED }
            actorBarrier(serviceA)
            destroy(requireNotNull(first)); first = null
            assertFalse(runtime.serviceAttached)

            second = Robolectric.buildService(OutdoorRecordingService::class.java).create()
            val serviceB = requireNotNull(second).get()
            deliver(serviceB, command(OutdoorRecordingService.START, "SYNTHETIC second outing"))
            await("A new explicit START still admits B normally") { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING && runtime.serviceAttached }
            actorBarrier(serviceB)
            val identityB = requireNotNull(runtime.state.value.metadata).id
            assertNotEquals(identityA, identityB)
            // Reset admission is intentionally unchanged: this is recording ownership, not a local purge.
            assertEquals(oldStop.getStringExtra(OutdoorRecordingService.COMMAND_TICKET), runtime.commandTicket())
            val notificationB = requireNotNull(shadowOf(serviceB).lastForegroundNotification)
            val journalB = runtime.store.readJournal(identityB)
            val marksB = runtime.store.readMarks(identityB)
            val gpsOwnerB = ReflectionHelpers.getField<LocationListener>(serviceB, "listener")
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).contains(gpsOwnerB))
            oldPause.send() // The old system capability may outlive removal/replacement of notification A.
            deliver(serviceB, requireNotNull(shadowOf(app).nextStartedService))
            deliver(serviceB, oldResume)
            deliver(serviceB, oldStop)
            actorBarrier(serviceB)
            assertEquals("Delayed A commands must not pause, resume or finish B", OutdoorRecordingPhase.RECORDING, runtime.state.value.phase)
            assertEquals(identityB, runtime.state.value.metadata?.id)
            assertTrue(runtime.serviceAttached)
            assertFalse(shadowOf(serviceB).isStoppedBySelf)
            assertSame("Stale RESUME must not replace B's foreground notification", notificationB, shadowOf(serviceB).lastForegroundNotification)
            assertSame(gpsOwnerB, ReflectionHelpers.getField<LocationListener>(serviceB, "listener"))
            assertTrue(gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).contains(gpsOwnerB))
            assertEquals(journalB, runtime.store.readJournal(identityB))
            assertEquals(marksB, runtime.store.readMarks(identityB))

            deliver(serviceB, command(OutdoorRecordingService.PAUSE))
            await("A fresh command still pauses B") { runtime.state.value.phase == OutdoorRecordingPhase.PAUSED }
            deliver(serviceB, command(OutdoorRecordingService.RESUME))
            await("A fresh explicit resume still resumes B") { runtime.state.value.phase == OutdoorRecordingPhase.RECORDING }
            deliver(serviceB, command(OutdoorRecordingService.STOP))
            await("A fresh STOP still finishes B") { runtime.state.value.phase == OutdoorRecordingPhase.FINISHED }
            actorBarrier(serviceB)
            assertEquals(identityB, runtime.state.value.metadata?.id)
            assertEquals(setOf(identityA, identityB), runtime.store.ids().toSet())
        } finally {
            second?.let(::destroy)
            first?.let(::destroy)
        }
    }
    @Test fun delayedPauseAfterItsOutingHasFinishedCannotAttachAnIdleServiceOrBlockErasure() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        val runtime = app.outdoorRecording
        var original: ServiceController<OutdoorRecordingService>? = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        var late: ServiceController<OutdoorRecordingService>? = null
        try {
            val first = requireNotNull(original).get()
            deliver(first, command(OutdoorRecordingService.START))
            await("The original outing really records") {
                runtime.state.value.phase == OutdoorRecordingPhase.RECORDING &&
                    app.getSystemService(NotificationManager::class.java).activeNotifications.any {
                        it.id == OutdoorRecordingService.NOTICE && it.notification.actions?.isNotEmpty() == true
                    }
            }
            actorBarrier(first)
            val oldPause = pauseAction()
            deliver(first, command(OutdoorRecordingService.STOP))
            await("STOP is committed before the old capability is delivered") {
                runtime.state.value.phase == OutdoorRecordingPhase.FINISHED
            }
            actorBarrier(first)
            destroy(requireNotNull(original)); original = null
            val id = requireNotNull(runtime.state.value.metadata).id
            val stopped = runtime.state.value
            val marks = runtime.store.readMarks(id)
            val journal = runtime.store.readJournal(id)
            assertFalse(runtime.serviceAttached)

            // Removing a notification does not revoke its already issued system capability.
            oldPause.send()
            late = Robolectric.buildService(OutdoorRecordingService::class.java).create()
            val cold = requireNotNull(late).get()
            deliver(cold, requireNotNull(shadowOf(app).nextStartedService))
            actorBarrier(cold)
            assertEquals(stopped, runtime.state.value)
            assertEquals(marks, runtime.store.readMarks(id))
            assertEquals(journal, runtime.store.readJournal(id))
            assertFalse("A delayed PAUSE must not claim a producer for a finished outing", runtime.serviceAttached)
            assertTrue("The cold service must retire instead of blocking local erasure", shadowOf(cold).isStoppedBySelf)
            assertNull(ReflectionHelpers.getField<LocationListener?>(cold, "listener"))
            kotlinx.coroutines.runBlocking { runtime.purgeForLocalReset {} }
            assertTrue(runtime.store.ids().isEmpty())
        } finally {
            late?.let(::destroy)
            original?.let(::destroy)
        }
    }

}
