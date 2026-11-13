package com.programmesport.adaptive

import android.Manifest
import android.app.Notification
import android.app.Service
import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibratorManager
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutingNotification
import java.time.Duration
import kotlinx.coroutines.Job
import org.robolectric.android.controller.ServiceController
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowService
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Non exécuté sans SDK Android. La recette est dans le contrat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorNotificationServiceTest {
    private val app: RecordingTestApplication get() = ApplicationProvider.getApplicationContext()

    private fun pump(until: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000L
        while (!until() && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue(app.outdoorRecording.state.value.toString(), until())
        // La phase et le compteur de refus sont écrits dans withContext(Dispatchers.IO).
        // La notification et le message « notifications refusées » sont publiés ensuite,
        // sur la continuation du thread principal. Avec un looper en pause, les voir
        // exige de laisser cette continuation s'exécuter.
        val settle = System.nanoTime() + 500_000_000L
        while (System.nanoTime() < settle) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    /** Attendre la vraie tâche de destruction avant de laisser une autre fixture réinitialiser les ombres. */
    private fun destroyService(ctrl: ServiceController<OutdoorRecordingService>) {
        ctrl.destroy()
        val deadline = System.nanoTime() + 10_000_000_000L
        fun pending() = app.outdoorRecordingScope.coroutineContext[Job]?.children?.any { !it.isCompleted } == true
        while (pending() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.yield()
        }
        assertFalse("Tâche de destruction Outdoor non terminée", pending())
    }

    private fun startIntent() = Intent(app, OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.START).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket())
        .putExtra("consent", true).putExtra("kind", "WALK").putExtra("title", "Col de Guillestre")
        .putExtra("plannedM", 15_000.0)

    private fun enableGps() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
    }

    private fun vibrator(): Vibrator {
        val found = app.getSystemService(VibratorManager::class.java).defaultVibrator
        shadowOf(found).setHasVibrator(true)
        return found
    }

    // Depuis 827f3155, le service demande aussi une position courante par fournisseur : Robolectric y ajoute un
    // écouteur temporaire. La position est livrée comme par Android, à tous les écouteurs du fournisseur ; le service
    // ignore une position déjà retenue (une seule mesure par position).
    private fun emit(lat: Double, accuracy: Float = 4f) {
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        assertTrue("aucun écouteur GPS", gps.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty())
        gps.simulateLocation(Location("gps").apply {
            latitude = lat
            longitude = 6.0
            this.accuracy = accuracy
            time = app.recordingNow().toEpochMilli()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        })
    }

    private fun notice(): Notification =
        app.getSystemService(NotificationManager::class.java).activeNotifications
            .single { it.id == OutdoorRecordingService.NOTICE }.notification

    private fun spacedPair() {
        emit(45.0)
        pump { app.outdoorRecording.state.value.samples >= 1 }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        emit(45.0001)
        pump { app.outdoorRecording.state.value.samples >= 2 }
    }

    @Test fun recordingShowsMeasuredDistancePauseAndOpenButNeverThePlaceOrThePlanOrFinish() {
        enableGps(); vibrator()
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service = ctrl.get()
        try {
            service.onStartCommand(startIntent(), 0, 1)
            pump { shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            val before = notice()
            assertEquals(OutingNotification.TITLE_RECORDING, before.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            assertFalse(before.actions.orEmpty().map { it.title }.contains("Terminer"))
            assertFalse(before.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().contains("Guillestre"))
            spacedPair()
            pump { app.outdoorRecording.state.value.samples >= 2 }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            val live = notice()
            val text = live.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            assertTrue(text, text.contains("m mesurés"))
            assertFalse(text, text.contains("15,0") || text.contains("15 km") || text.contains("Guillestre") || text.contains("45.0"))
            assertEquals(listOf("Pause", "Ouvrir"), live.actions.orEmpty().map { it.title.toString() })
            assertEquals(OutingNotification.OPEN_ACTION, shadowOf(live.contentIntent).savedIntent.action)
            assertEquals(app.outdoorRecording.state.value.metadata!!.id, shadowOf(live.contentIntent).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
            assertEquals(live.extras.getCharSequence(Notification.EXTRA_TITLE), live.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertFalse(live.publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().contains("Guillestre"))
            service.onStartCommand(Intent(app, OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.PAUSE).putExtra(OutdoorRecordingService.COMMAND_TICKET,app.outdoorRecording.commandTicket()).putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,app.outdoorRecording.state.value.metadata?.id), 0, 2)
            pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.PAUSED }
            val paused = notice()
            assertEquals(OutingNotification.TITLE_PAUSED, paused.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            assertEquals(OutingNotification.TEXT_PAUSED, paused.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            assertEquals(listOf("Ouvrir"), paused.actions.orEmpty().map { it.title.toString() })
            assertEquals(1, app.outdoorRecording.store.ids().size)
        } finally { destroyService(ctrl) }
    }

    @Test fun thirtySecondsIsNotAHoleAndSixtyOneVibratesOnceUntilTheSignalReturns() {
        enableGps(); vibrator()
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service = ctrl.get()
        try {
            service.onStartCommand(startIntent(), 0, 1)
            pump { shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            spacedPair()
            pump { app.outdoorRecording.state.value.samples >= 2 }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
            val at30 = notice().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            assertFalse(at30, at30.contains("trou"))
            assertEquals(0, service.lossVibrations)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(31))
            val lost = notice().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            assertEquals(OutingNotification.TEXT_LOST, lost)
            assertEquals(1, service.lossVibrations)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
            assertEquals(1, service.lossVibrations)
            emit(45.0002)
            pump { !notice().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().contains("trou") }
            assertEquals(1, service.lossVibrations)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(61))
            assertEquals(2, service.lossVibrations)
            assertEquals(1, app.outdoorRecording.store.ids().size)
        } finally { destroyService(ctrl) }
    }

    @Test fun silentModeDoesNotVibrateAndLowAccuracyIsNotALoss() {
        enableGps(); vibrator()
        app.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_SILENT
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service = ctrl.get()
        try {
            service.onStartCommand(startIntent(), 0, 1)
            pump { shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
            emit(45.0, accuracy = 80f)
            pump { app.outdoorRecording.state.value.rejected >= 1 }
            val coarse = notice().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            assertEquals(OutingNotification.TEXT_ACCURACY, coarse)
            assertEquals(0, service.lossVibrations)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(61))
            assertEquals(OutingNotification.TEXT_LOST, notice().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
            assertEquals(0, service.lossVibrations)
        } finally { destroyService(ctrl) }
    }

    @Test fun revokedPermissionAndProcessDeathDoNotLookLikeAGpsHoleAndDoNotStartAgain() {
        enableGps(); vibrator()
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service = ctrl.get()
        service.onStartCommand(startIntent(), 0, 1)
        pump { shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isNotEmpty() }
        val id = app.outdoorRecording.state.value.metadata!!.id
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.INTERRUPTED &&
            app.outdoorRecording.notice.value?.kind == OutingNotification.Kind.PERMISSION_REVOKED }
        assertEquals(OutingNotification.TEXT_PERMISSION, app.outdoorRecording.state.value.message)
        assertFalse(app.outdoorRecording.state.value.message.orEmpty().contains("trou"))
        assertEquals(listOf(id), app.outdoorRecording.store.ids())
        assertEquals(OutingNotification.Kind.PERMISSION_REVOKED, app.outdoorRecording.notice.value!!.kind)
        assertEquals(id, app.outdoorRecording.notice.value!!.outingId)
        assertEquals(listOf("Ouvrir"), notice().actions.orEmpty().map { it.title.toString() })
        assertEquals(0, notice().flags and Notification.FLAG_ONGOING_EVENT)
        val projected = outingRecordingInput(app.outdoorRecording.state.value, app.outdoorRecording.notice.value, null)
        assertEquals(com.programmesport.experience.outdoor.OutingNoticeKind2027.PERMISSION_REVOKED, projected.notice)
        destroyService(ctrl)
        assertEquals(OutingNotification.Kind.PERMISSION_REVOKED, app.outdoorRecording.notice.value!!.kind)
    }

    @Test
    @Config(shadows = [CompletedStopBeforeFrameworkDestroy::class])
    fun androidStoppingTheServiceKeepsOneOutingAndDoesNotResumeGps() {
        enableGps()
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        ctrl.get().onStartCommand(startIntent(), 0, 1)
        pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.RECORDING }
        val id = app.outdoorRecording.state.value.metadata!!.id
        destroyService(ctrl)
        pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.INTERRUPTED &&
            app.outdoorRecording.notice.value?.kind == OutingNotification.Kind.SERVICE_INTERRUPTED }
        assertEquals(OutingNotification.TEXT_SERVICE, app.outdoorRecording.state.value.message)
        assertEquals(OutingNotification.Kind.SERVICE_INTERRUPTED, app.outdoorRecording.notice.value!!.kind)
        assertEquals(id, app.outdoorRecording.notice.value!!.outingId)
        assertEquals(listOf("Ouvrir"), notice().actions.orEmpty().map { it.title.toString() })
        assertEquals(0, notice().flags and Notification.FLAG_ONGOING_EVENT)
        assertEquals(OutingNotification.TEXT_SERVICE, notice().publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(listOf(id), app.outdoorRecording.store.ids())
        assertTrue(shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun refusedNotificationsKeepTheRecording() {
        enableGps()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            ctrl.get().onStartCommand(startIntent(), 0, 1)
            pump { app.outdoorRecording.state.value.phase == OutdoorRecordingPhase.RECORDING }
            assertEquals(OutingNotification.TEXT_NOTIFICATIONS_OFF, app.outdoorRecording.state.value.message)
            assertFalse(shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        } finally { destroyService(ctrl) }
    }
    @Test fun aColdConsentRefusalCannotPublishThroughAnObsoleteCommandTicket() {
        enableGps()
        val expected=app.outdoorRecording.state.value
        val ctrl=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            ctrl.get().onStartCommand(startIntent().putExtra("consent",false)
                .putExtra(OutdoorRecordingService.COMMAND_TICKET,"synthetic-obsolete-ticket"),0,1)
            shadowOf(Looper.getMainLooper()).idle()
            assertSame(expected,app.outdoorRecording.state.value)
            assertTrue(app.outdoorRecording.store.ids().isEmpty())
            assertFalse(app.outdoorRecording.serviceAttached)
            assertTrue(shadowOf(app.getSystemService(LocationManager::class.java))
                .getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        } finally {destroyService(ctrl)}
    }
    @Test fun missingConsentDoesNotBecomeARevokedPermissionOrCreateAnOuting() {
        enableGps()
        val ctrl = Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            ctrl.get().onStartCommand(startIntent().putExtra("consent", false), 0, 1)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("Consentement nécessaire : aucun démarrage de sortie.", app.outdoorRecording.state.value.message)
            assertNull(app.outdoorRecording.notice.value)
            assertTrue(app.outdoorRecording.store.ids().isEmpty())
            assertTrue(shadowOf(app.getSystemService(LocationManager::class.java)).getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        } finally { destroyService(ctrl) }
    }
}

/** Force the legitimate fast-IO ordering: stopped publication finishes before
 * Android's foreground cleanup. All persistence, notifications and cleanup are real. */
@Implements(Service::class)
class CompletedStopBeforeFrameworkDestroy : ShadowService() {
    @Implementation
    public override fun onDestroy() {
        val app=RuntimeEnvironment.getApplication() as RecordingTestApplication
        val deadline=System.nanoTime()+10_000_000_000L
        fun pending()=app.outdoorRecordingScope.coroutineContext[Job]?.children?.any {!it.isCompleted}==true
        while(pending() && System.nanoTime()<deadline) Thread.yield()
        check(!pending()) {"Outdoor stop IO did not complete before framework destruction"}
        check(app.outdoorRecording.notice.value?.kind==OutingNotification.Kind.SERVICE_INTERRUPTED)
        check(app.getSystemService(NotificationManager::class.java).activeNotifications
            .count {it.id==OutdoorRecordingService.NOTICE}==1) {"Real stopped card was not published"}
        super.onDestroy()
    }
}
