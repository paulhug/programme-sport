package com.programmesport.adaptive

import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Recette native de C-15/C-16/C-17 (#218) : vrais AppWidgetManager/hôte, NotificationManager, FileProvider et service
 * de séance, dans la seule fixture debug jetable. Lancer par
 * `ui_platform.py --classes com.programmesport.adaptive.NativeOutsideAppTest` (l’identité shell BIND_APPWIDGET est limitée à l’attachement et libérée dans finally ;
 * aucune permission produit n’est ajoutée au manifeste).
 */
@RunWith(AndroidJUnit4::class)
class NativeOutsideAppTest {
    private val composeClock=androidx.compose.ui.test.junit4.createEmptyComposeRule()
    @get:org.junit.Rule val notificationLaunchClock=org.junit.rules.TestRule { base,description ->
        if(description.methodName=="sessionNotificationShowsCommittedProgressAndLeavesAtTheEnd")
            composeClock.apply(base,description) else base
    }
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as SportApplication
    private val plan = ContentPack.load().templates.first { it.id == "foundation" }
    private var host: AppWidgetHost? = null
    private val fixtureAdmission = NativeFixtureAdmission()

    @Before fun fixture() {
        fixtureAdmission.verify {
            check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture") == "true")
            requireExistingNativeDebugFixture(app.packageName,
                android.os.Build.HARDWARE in setOf("ranchu", "goldfish"),
                app.getSystemService(android.os.UserManager::class.java).isSystemUser,
                File(app.noBackupFilesDir, "native-durability-disposable"))
        }
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.FIXTURE_RESET_REQUESTED)
        runBlocking { app.repo.reset() }
        app.getSharedPreferences("device-lock", 0).edit().clear().commit()
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.FIXTURE_READY)
    }
    @After fun release() {
        if (!fixtureAdmission.admitted) return
        host?.let { h -> h.appWidgetIds.forEach(h::deleteAppWidgetId); h.stopListening(); h.deleteHost() }
        app.getSharedPreferences("device-lock", 0).edit().clear().commit()
        HomeWidgets.disarm(app)
        ChapterShareImage.purge(app, 0)
    }

    private fun waitFor(what: String, ms: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!condition() && System.currentTimeMillis() < end) { instrumentation.waitForIdleSync(); Thread.sleep(50) }
        assertTrue(what, condition())
    }
    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    } + listOfNotNull(v.contentDescription?.toString())

    /** Un vrai widget attaché à un hôte de test : les RemoteViews y sont appliquées par le système. */
    private fun widget(type: Class<*>): View {
        val manager = AppWidgetManager.getInstance(app)
        val h = host ?: AppWidgetHost(app, 7055).also { host = it; instrumentation.runOnMainSync { it.startListening() } }
        val id = h.allocateAppWidgetId()
        instrumentation.uiAutomation.adoptShellPermissionIdentity(android.Manifest.permission.BIND_APPWIDGET)
        try { assertTrue("Disposable native host binding", manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, type))) }
        finally { instrumentation.uiAutomation.dropShellPermissionIdentity() }
        var view: View? = null
        instrumentation.runOnMainSync { view = h.createView(app, id, manager.getAppWidgetInfo(id)) }
        HomeWidgets.refresh(app)
        return view!!
    }
    private fun commit(kind: ActionKind, result: ((Session) -> SetResult?)? = null) = runBlocking {
        val live = requireNotNull(app.repo.activeSession())
        val now = app.activeSession.runtime.clock.now()
        assertEquals(SessionCommit.APPLIED, app.repo.commitSession(SessionCommand(
            Action(UUID.randomUUID().toString(), live.id, kind, now.wall, now.mono, now.boot, result?.invoke(live)), SessionRevision.of(live))))
    }
    private fun set(s: Session): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(UUID.randomUUID().toString(), step.id, step.exercise, step.block, s.actual.count { it.step == step.id } + 1,
            s.started, step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
    }

    @Test fun widgetsFollowTheJournalNeverShowPainAndGoNeutralUnderTheAppLock() {
        val wide = widget(GlanceWideWidget::class.java)
        val small = widget(GlanceSmallWidget::class.java)
        waitFor("semaine vide sans invention") { texts(wide).any { it == "Aucune séance au planning" } && texts(small).contains("0") }
        runBlocking {
            val now = app.activeSession.runtime.clock.now()
            app.repo.put("pain", "p", Codec.json.encodeToString(Pain("p", "genou", "left", 6, now.wall, "rest", emptySet())), now.wall)
            val s = SessionReducer.start(UUID.randomUUID().toString(), plan, now.wall, now)
            app.repo.start(s, Decision(UUID.randomUUID().toString(), s.started, plan.id, emptyList()))
        }
        val planned = plan.steps.sumOf { it.sets }
        waitFor("séance en cours") { texts(wide).contains("0 série sur $planned") }
        commit(ActionKind.VALIDATE, ::set)
        waitFor("série engagée") { texts(wide).contains("1 série sur $planned") }
        assertTrue(texts(wide).none { it.contains("genou", true) || it.contains("douleur", true) && !it.contains("ni douleur") })
        // Séance close puis supprimée : ni « en cours », ni activité comptée dans la semaine.
        val id = requireNotNull(runBlocking { app.repo.activeSession() }).id
        commit(ActionKind.FINISH)
        waitFor("séance close comptée") { texts(wide).none { it == "EN COURS" } && texts(small).contains("1") }
        runBlocking { app.repo.deleteWorkout(id) }
        waitFor("séance supprimée retirée") { texts(small).contains("0") && texts(wide).any { it == "Aucune activité cette semaine" } }
        // Verrou : invitation neutre, rafraîchie au changement de réglage, sans attendre le journal.
        app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", true).commit()
        HomeWidgets.privacyChanged(app)
        waitFor("verrou neutre") { texts(wide).any { it.contains("verrouillé") } && texts(small).any { it.contains("verrouillé") } }
    }

    @Test fun sessionNotificationShowsCommittedProgressAndLeavesAtTheEnd() {
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.ACTIVITY_LAUNCH_REQUESTED)
        ActivityScenario.launch(MainActivity::class.java).use {
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.ACTIVITY_READY)
            val manager = app.getSystemService(NotificationManager::class.java)
            fun text() = manager.activeNotifications.firstOrNull { it.id == ActiveSessionNotification.ID }?.notification?.extras?.getString(android.app.Notification.EXTRA_TEXT)
            val s = runBlocking {
                val now = app.activeSession.runtime.clock.now()
                SessionReducer.start(UUID.randomUUID().toString(), plan, now.wall, now).also { app.repo.start(it, Decision(UUID.randomUUID().toString(), it.started, plan.id, emptyList())) }
            }
            instrumentation.runOnMainSync { app.activeSession.startFromVisibleUi(s.id) }
            val planned = plan.steps.sumOf { it.sets }
            waitFor("notification de séance") { text()?.endsWith("0 série sur $planned") == true }
            commit(ActionKind.VALIDATE, ::set)
            waitFor("série engagée") { text()?.endsWith("1 série sur $planned") == true }
            commit(ActionKind.PAUSE)
            waitFor("pause") { text()?.startsWith("Séance en pause") == true }
            // Pause intentionally detaches the foreground service. A repository write
            // alone is not a user resume: exercise the real notification command.
            val resume=manager.activeNotifications.first { it.id==ActiveSessionNotification.ID }
                .notification.actions.single().actionIntent
            assertTrue(resume.isImmutable)
            resume.send()
            waitFor("reprise") { text()?.startsWith("Séance en pause") == false && text()?.endsWith("1 série sur $planned") == true }
            val open = manager.activeNotifications.first { it.id == ActiveSessionNotification.ID }.notification.contentIntent
            assertTrue(open.isImmutable)
            commit(ActionKind.FINISH)
            waitFor("retirée à la clôture") { text() == null }
            NativePlatformEvidence.phase(NativePlatformEvidence.Phase.NOTIFICATION_CLEARED)
        }
        NativePlatformEvidence.phase(NativePlatformEvidence.Phase.ACTIVITY_CLOSED)
    }

    @Test fun sharedImageIsReadableOnlyThroughItsTemporaryUriAndErasedOnCancel() {
        val name = ChapterShareImage.prepare(app, Bitmap.createBitmap(ChapterShareImage.WIDTH, ChapterShareImage.HEIGHT, Bitmap.Config.ARGB_8888))
        val chooser = ChapterShareImage.chooser(app, name, "Octobre 2026")
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)!!
        assertEquals("${app.packageName}.partage", uri.authority)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("image/png", app.contentResolver.getType(uri))
        app.contentResolver.openInputStream(uri)!!.use { assertTrue(it.readBytes().size > 8) }
        // Le fournisseur n'est pas exporté : aucune autre application ne lit sans l'autorisation accordée au partage.
        assertFalse(app.packageManager.resolveContentProvider("${app.packageName}.partage", 0)!!.exported)
        ChapterShareImage.finished(app, name)
        waitFor("annulé : effacé", 10_000) { !File(File(app.cacheDir, ChapterShareImage.DIR), name).exists() }
    }
}
