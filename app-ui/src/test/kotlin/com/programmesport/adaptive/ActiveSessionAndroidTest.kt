package com.programmesport.adaptive

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], manifest = Config.NONE, application = RuntimeTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class ActiveSessionAndroidTest {
    private val app get() = ApplicationProvider.getApplicationContext<RuntimeTestApplication>()
    private fun session(): Session {
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 7)
        val now = app.activeSession.runtime.clock.now()
        return SessionReducer.start("s", ContentPack.load().templates.first(), now.wall, now)
    }
    private fun waitFor(condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5) // Test-only bound, not a product ticker.
        }
        assertTrue("Expected asynchronous platform state", condition())
    }
    private fun notification(s: Session): Notification {
        ActiveSessionNotification.channel(app)
        return ActiveSessionNotification.build(app, s, app.activeSession.runtime.clock.now())
    }
    @Test fun notificationHasPrivateGenericLockscreenVersionAndNoPersonalContext() {
        val s = session().copy(plan = session().plan.copy(name = "PRIVATE HEALTH GPS NOTE ASSISTANT"))
        val n = notification(s)
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        assertEquals("Séance en cours", n.publicVersion.extras.getString(Notification.EXTRA_TEXT))
        assertNull(n.publicVersion.actions)
        assertFalse(n.extras.toString().contains("PRIVATE"))
        assertEquals(MainActivity::class.java.name, shadowOf(n.contentIntent).savedIntent.component!!.className)
        assertTrue(shadowOf(n.contentIntent).isImmutable)
    }
    private fun result(s: Session, id: String): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(id, step.id, step.exercise, step.block, s.actual.count { it.step == step.id } + 1,
            s.started, step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
    }
    private fun names(id: String) = app.activeSession.catalogExerciseFr(id)
    /** C-16 : l'avancement de GlanceLive (exercice du catalogue, « N séries sur M », barre), jamais le nom de plan. */
    @Test fun notificationShowsCatalogueExerciseAndRealProgressWithoutPlanName() {
        val base = session().copy(plan = session().plan.copy(name = "PRIVATE PLAN NOTE"))
        val step = base.plan.steps.first { it.id == base.current }
        val now = app.activeSession.runtime.clock.now()
        val s = SessionReducer.apply(base, Action("v", base.id, ActionKind.VALIDATE, now.wall, now.mono, now.boot, result(base, "r1")))
        ActiveSessionNotification.channel(app)
        val n = ActiveSessionNotification.build(app, s, app.activeSession.runtime.clock.now(), ::names)
        val planned = s.plan.steps.sumOf { it.sets }
        val text = n.extras.getString(Notification.EXTRA_TEXT)!!
        assertTrue(text, text.contains(names(step.exercise)!!))
        assertTrue(text, text.endsWith("1 série sur $planned"))
        assertEquals(planned, n.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(1, n.extras.getInt(Notification.EXTRA_PROGRESS))
        assertFalse(n.extras.toString().contains("PRIVATE"))
        assertEquals("Séance en cours", n.publicVersion.extras.getString(Notification.EXTRA_TEXT))
        // Un exercice hors catalogue n'est jamais nommé ; le verrou d'application masque aussi l'exercice du catalogue.
        val unknown = ActiveSessionNotification.build(app, s, app.activeSession.runtime.clock.now()) { null }
        assertTrue(unknown.extras.getString(Notification.EXTRA_TEXT)!!.endsWith("1 série sur $planned"))
        assertFalse(unknown.extras.getString(Notification.EXTRA_TEXT)!!.contains(step.exercise))
        app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", true).commit()
        try {
            val locked = ActiveSessionNotification.build(app, base, app.activeSession.runtime.clock.now(), ::names)
            assertFalse(locked.extras.getString(Notification.EXTRA_TEXT)!!.contains(names(step.exercise)!!))
            assertTrue(locked.extras.getString(Notification.EXTRA_TEXT)!!.endsWith("0 série sur $planned"))
        } finally { app.getSharedPreferences("device-lock", 0).edit().clear().commit() }
    }
    @Test fun serviceNotificationFollowsCommittedSetsAndIsRemovedWhenTheSessionCloses() = runBlocking {
        val s = session()
        app.repo.start(s, Decision("d", s.started, s.plan.id, emptyList()))
        val manager = app.getSystemService(NotificationManager::class.java)
        fun text() = manager.activeNotifications.firstOrNull { it.id == ActiveSessionNotification.ID }?.notification?.extras?.getString(Notification.EXTRA_TEXT)
        val planned = s.plan.steps.sumOf { it.sets }
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create(); val service = controller.get()
        try {
            service.onStartCommand(Intent(app, ActiveSessionService::class.java).setAction(ActiveSessionService.START).putExtra("session", s.id), 0, 1)
            waitFor { text()?.endsWith("0 série sur $planned") == true }
            // Même écriture que le runtime (store transactionnel) ; le service ne lit que l'état durable publié.
            val rt = app.activeSession.runtime
            val live = app.repo.activeSession()!!
            assertEquals(SessionCommit.APPLIED, app.repo.commitSession(rt.action(live, ActionKind.VALIDATE, result(live, "r1"))))
            waitFor { text()?.endsWith("1 série sur $planned") == true }
            // Verrou activé pendant la séance : la notification affichée ne nomme plus l'exercice, sans attendre une commande.
            val exercise = names(app.repo.activeSession()!!.let { l -> l.plan.steps.first { it.id == l.current }.exercise })!!
            waitFor { text()!!.contains(exercise) }
            app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", true).commit()
            try { app.activeSession.privacyChanged(); waitFor { text()?.contains(exercise) == false && text()!!.endsWith("1 série sur $planned") } }
            finally { app.getSharedPreferences("device-lock", 0).edit().clear().commit() }
            assertEquals(SessionCommit.APPLIED, app.repo.commitSession(rt.action(app.repo.activeSession()!!, ActionKind.FINISH)))
            waitFor { text() == null }
            assertNotNull(app.repo.backup().entries.single { it.kind == "activity" })
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
    @Test fun notificationCommandsBindImmutableRevisionAndDoNotRewriteOldIntent() {
        val s = session()
        val before = notification(s).actions.single().actionIntent
        val now = app.activeSession.runtime.clock.now()
        val paused = SessionReducer.apply(s, Action("pause", s.id, ActionKind.PAUSE, now.wall, now.mono, now.boot))
        val after = notification(paused).actions.single().actionIntent
        assertNotEquals(before, after)
        assertEquals("PAUSE", shadowOf(before).savedIntent.getStringExtra("kind"))
        assertEquals(SessionRevision.of(s), shadowOf(before).savedIntent.getStringExtra("revision"))
        assertEquals("RESUME", shadowOf(after).savedIntent.getStringExtra("kind"))
        assertTrue(shadowOf(before).isImmutable); assertTrue(shadowOf(after).isImmutable)
    }
    @Test fun chronoIsDerivedAndDoesNotRunWhilePausedOrUnknown() {
        val s = session(); val now = app.activeSession.runtime.clock.now()
        val rest = s.copy(stage = Stage.REST, timer = Timer(now.wall, now.mono, now.boot, 90))
        assertTrue(notification(rest).extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        val paused = rest.copy(stage = Stage.PAUSED, timer = rest.timer!!.copy(frozen = 45))
        assertFalse(notification(paused).extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        val unknown = rest.copy(timer = rest.timer!!.copy(boot = "another-boot"))
        val n = notification(unknown)
        assertFalse(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(n.extras.getString(Notification.EXTRA_TEXT)!!.contains("temps inconnu"))
    }
    @Test fun serviceWithNoSessionStopsInsteadOfInventingOrRestarting() {
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create()
        val service = controller.get()
        try {
            assertEquals(android.app.Service.START_NOT_STICKY, service.onStartCommand(Intent(app, ActiveSessionService::class.java)
                .setAction(ActiveSessionService.START).putExtra("session", "missing"), 0, 1))
            waitFor { shadowOf(service).isStoppedBySelf }
            assertEquals(0, service.resourceCounts()["deadline_jobs"])
        } finally { controller.destroy(); app.activeSession.runtime.release() }
        assertFalse(app.activeSession.runtime.diagnostics.serviceAlive)
    }
    @Test fun serviceRestoresSessionWithoutActivityAndHasOneDeadlineNotATicker() = runBlocking {
        val s = session(); val now = app.activeSession.runtime.clock.now()
        val rest = s.copy(stage = Stage.REST, timer = Timer(now.wall, now.mono, now.boot, 600))
        app.repo.start(rest, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create()
        val service = controller.get()
        try {
            service.onStartCommand(Intent(app, ActiveSessionService::class.java).setAction(ActiveSessionService.START).putExtra("session", s.id), 0, 1)
            waitFor { service.resourceCounts()["deadline_jobs"] == 1 }
            val updates = app.activeSession.runtime.diagnostics.snapshot()["notification_updated"]
            ShadowSystemClock.advanceBy(Duration.ofMinutes(5))
            assertEquals(1, service.resourceCounts()["deadline_jobs"])
            assertEquals(updates, app.activeSession.runtime.diagnostics.snapshot()["notification_updated"])
            assertEquals(300, app.activeSession.runtime.timer(rest.timer!!).seconds)
            assertTrue(app.activeSession.runtime.state.value.session!!.actual.isEmpty())
            assertTrue(app.activeSession.runtime.diagnostics.serviceAlive)
        } finally { controller.destroy(); app.activeSession.runtime.release() }
        assertEquals(0, service.resourceCounts()["deadline_jobs"])
    }
    @Test fun repeatedVisibleStartAcknowledgesTheExistingForegroundServiceWithoutDuplicateResources() = runBlocking {
        val s = session(); val now = app.activeSession.runtime.clock.now()
        val rest = s.copy(stage = Stage.REST, timer = Timer(now.wall, now.mono, now.boot, 600))
        app.repo.start(rest, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create()
        val service = controller.get()
        try {
            service.onStartCommand(Intent(app, ActiveSessionService::class.java)
                .setAction(ActiveSessionService.START).putExtra("session", s.id), 0, 1)
            waitFor { service.resourceCounts()["deadline_jobs"] == 1 }
            val resources = service.resourceCounts()
            val created = app.activeSession.runtime.diagnostics.snapshot()["service_created"]
            assertEquals(SessionBackgroundState.RUNNING, app.activeSession.backgroundState.value)
            assertTrue(app.activeSession.startFromVisibleUi(s.id))
            assertEquals(SessionBackgroundState.STARTING, app.activeSession.backgroundState.value)
            val request = shadowOf(app).nextStartedService
            assertEquals(ActiveSessionService.START, request.action)
            assertEquals(s.id, request.getStringExtra("session"))
            service.onStartCommand(request, 0, 2)
            waitFor { app.activeSession.backgroundState.value == SessionBackgroundState.RUNNING }
            assertEquals(resources, service.resourceCounts())
            assertEquals(created, app.activeSession.runtime.diagnostics.snapshot()["service_created"])
            assertFalse(shadowOf(service).isStoppedBySelf)
            assertEquals(rest, app.repo.activeSession())
            assertTrue(app.repo.activeSession()!!.actions.isEmpty())
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
    @Test fun pausedSessionUsesOrdinaryNotificationAndNoLiveService() = runBlocking {
        val s = session().copy(stage = Stage.PAUSED, previous = Stage.WARMUP)
        app.repo.start(s, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create()
        val service = controller.get()
        try {
            service.onStartCommand(Intent(app, ActiveSessionService::class.java).setAction(ActiveSessionService.START).putExtra("session", s.id), 0, 1)
            waitFor { shadowOf(service).isStoppedBySelf }
            assertEquals(0, service.resourceCounts()["deadline_jobs"])
            val n = app.getSystemService(NotificationManager::class.java).getActiveNotifications().first { it.id == ActiveSessionNotification.ID }.notification
            // C-16 : l'état reste en tête, suivi de l'avancement réel.
            assertTrue(n.extras.getString(Notification.EXTRA_TEXT)!!.startsWith("Séance en pause · "))
            assertTrue(n.extras.getString(Notification.EXTRA_TEXT)!!.endsWith("0 série sur ${s.plan.steps.sumOf { it.sets }}"))
            assertEquals("RESUME", shadowOf(n.actions.single().actionIntent).savedIntent.getStringExtra("kind"))
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
    @Test fun destroyedServiceCannotRewriteNotificationFromLateDeadline() = runBlocking {
        val s = session(); val now = app.activeSession.runtime.clock.now()
        val rest = s.copy(stage = Stage.REST, timer = Timer(now.wall, now.mono, now.boot, 10))
        app.repo.start(rest, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create(); val service = controller.get()
        service.onStartCommand(Intent(app, ActiveSessionService::class.java).setAction(ActiveSessionService.START).putExtra("session", s.id), 0, 1)
        waitFor { service.resourceCounts()["deadline_jobs"] == 1 }
        val receiverField = ActiveSessionService::class.java.getDeclaredField("timeChanged").apply { isAccessible = true }
        val delayedReceiver = receiverField.get(service) as android.content.BroadcastReceiver
        controller.destroy()
        val before = app.activeSession.runtime.diagnostics.snapshot()["notification_updated"]
        delayedReceiver.onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(5))
        assertEquals(before, app.activeSession.runtime.diagnostics.snapshot()["notification_updated"])
        assertEquals(0, service.resourceCounts()["deadline_jobs"])
        assertNull(app.repo.activeSession()!!.finished)
        app.activeSession.runtime.release()
    }
    @Test fun repeatedStartBeforePausedServiceDestructionRestoresTheResumeNotification() = runBlocking {
        val s = session().copy(stage = Stage.PAUSED, previous = Stage.WARMUP)
        app.repo.start(s, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create()
        val service = controller.get()
        val start = Intent(app, ActiveSessionService::class.java)
            .setAction(ActiveSessionService.START).putExtra("session", s.id)
        try {
            service.onStartCommand(start, 0, 1)
            waitFor { app.activeSession.backgroundState.value == SessionBackgroundState.PAUSED_NOTIFICATION }
            val updates = app.activeSession.runtime.diagnostics.snapshot()["notification_updated"]!!.toLong()
            // Android may deliver another start before the previously requested stop reaches onDestroy.
            service.onStartCommand(start, 0, 2)
            waitFor { app.activeSession.backgroundState.value == SessionBackgroundState.PAUSED_NOTIFICATION &&
                app.activeSession.runtime.diagnostics.snapshot()["notification_updated"]!!.toLong() > updates }
            val notification = app.getSystemService(NotificationManager::class.java).activeNotifications
                .single { it.id == ActiveSessionNotification.ID }.notification
            assertTrue(notification.extras.getString(Notification.EXTRA_TEXT)!!.startsWith("Séance en pause"))
            assertEquals("RESUME", shadowOf(notification.actions.single().actionIntent).savedIntent.getStringExtra("kind"))
            assertEquals(0, service.resourceCounts()["service_observers"])
            assertEquals(0, service.resourceCounts()["deadline_jobs"])
            assertEquals(s, app.repo.activeSession())
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
    @Test fun malformedNotificationCommandCannotCreateAnAction() = runBlocking {
        val s = session(); app.repo.start(s, Decision("d", s.started, s.plan.id, emptyList()))
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create(); val service = controller.get()
        try {
            service.onStartCommand(Intent(app, ActiveSessionService::class.java).setAction(ActiveSessionService.COMMAND)
                .putExtra("session", s.id).putExtra("kind", "VALIDATE").putExtra("revision", "bad"), 0, 1)
            waitFor { app.activeSession.runtime.state.value.session != null }
            assertTrue(app.repo.activeSession()!!.actions.isEmpty())
            assertEquals("1", app.activeSession.runtime.diagnostics.snapshot()["notification_command_rejected"])
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
    @Test fun resumeFromColdPausedNotificationWaitsForDurableSnapshotAndKeepsService() = runBlocking {
        val s = session().copy(stage = Stage.PAUSED, previous = Stage.REST,
            timer = Timer(0, 0, "old", 90, frozen = 45))
        app.repo.start(s, Decision("d", s.started, s.plan.id, emptyList()))
        app.activeSession.runtime.restore()
        waitFor { app.activeSession.runtime.state.value.session != null }
        val action = shadowOf(notification(s).actions.single().actionIntent).savedIntent
        val controller = Robolectric.buildService(ActiveSessionService::class.java).create(); val service = controller.get()
        try {
            service.onStartCommand(action, 0, 1)
            waitFor { app.activeSession.runtime.state.value.session?.stage == Stage.REST && service.resourceCounts()["command_jobs"] == 0 }
            assertFalse(shadowOf(service).isStoppedBySelf)
            assertEquals(1, service.resourceCounts()["deadline_jobs"])
            assertEquals(SessionBackgroundState.RUNNING, app.activeSession.backgroundState.value)
            assertEquals(1, app.repo.activeSession()!!.timelineActions.size)
        } finally { controller.destroy(); app.activeSession.runtime.release() }
    }
}
