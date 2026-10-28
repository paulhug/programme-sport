package com.programmesport.adaptive

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/**
 * C-15 sur le vrai rendu Android : fournisseurs déclarés, RemoteViews appliquées par l'AppWidgetManager, journal Room réel.
 * Le widget lit `Glance.snapshot` seul ; une douleur du journal ne peut pas y apparaître ; un appareil n'est pas réveillé.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR", application = TestSportApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class HomeWidgetTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private val manager get() = AppWidgetManager.getInstance(app)
    private val plan = ContentPack.load().templates.first { it.id == "foundation" }

    @After fun clear() { app.getSharedPreferences("device-lock", 0).edit().clear().commit(); HomeWidgets.disarm(app) }

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 15_000_000_000L
        while (!condition() && System.nanoTime() < end) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertTrue(what, condition())
    }
    private fun view(id: Int): View = shadowOf(manager).getViewFor(id)
    private fun text(id: Int, view: Int) = view(id).findViewById<TextView>(view).text.toString()
    private fun shown(id: Int, view: Int) = view(id).findViewById<View>(view).visibility == View.VISIBLE
    private fun allText(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { allText(v.getChildAt(it)) }
        else -> emptyList()
    } + listOfNotNull(v.contentDescription?.toString())
    private fun widgets() = shadowOf(manager).createWidget(GlanceSmallWidget::class.java, R.layout.widget_glance_small) to
        shadowOf(manager).createWidget(GlanceWideWidget::class.java, R.layout.widget_glance_wide)
    private fun click(id: Int): Intent {
        view(id).findViewById<View>(R.id.widget_root).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        return shadowOf(app).nextStartedActivity
    }
    private fun commit(kind: ActionKind, result: (Session) -> SetResult? = { null }) = runBlocking {
        val live = requireNotNull(app.repo.activeSession())
        val now = app.activeSession.runtime.clock.now()
        assertEquals(SessionCommit.APPLIED, app.repo.commitSession(SessionCommand(
            Action(UUID.randomUUID().toString(), live.id, kind, now.wall, now.mono, now.boot, result(live)), SessionRevision.of(live))))
    }
    private fun set(s: Session): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(UUID.randomUUID().toString(), step.id, step.exercise, step.block, s.actual.count { it.step == step.id } + 1,
            s.started, step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
    }

    @Test fun emptyJournalShowsNothingInventedOpensTodayAndKeepsANonWakingHalfHourCadence() {
        val (small, wide) = widgets()
        waitFor("widgets rendus") { text(wide, R.id.widget_title) == "Aucune séance au planning" && text(small, R.id.widget_week_count) == "0" }
        assertEquals("Aucune activité cette semaine", text(wide, R.id.widget_week))
        assertFalse(shown(wide, R.id.widget_progress))
        assertFalse(shown(wide, R.id.widget_message))
        val root = view(wide).findViewById<View>(R.id.widget_root).contentDescription.toString()
        assertTrue(root, root.contains("Aucune séance prévue") && root.endsWith("Ouvrir Jour."))
        val open = click(wide)
        assertEquals(HomeWidgets.OPEN_TODAY, open.action)
        assertEquals(MainActivity::class.java.name, open.component!!.className)
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertEquals(AlarmManager.RTC, alarm.type)
        assertEquals(30 * 60_000L, alarm.interval)
    }

    @Test fun liveSessionProgressFollowsTheJournalNeverShowsPainAndOpensTheSession() {
        runBlocking {
            val clock = app.activeSession.runtime.clock.now()
            app.repo.put("pain", "p", Codec.json.encodeToString(Pain("p", "knee", "left", 6, clock.wall, "rest", emptySet())), clock.wall)
            val s = SessionReducer.start(UUID.randomUUID().toString(), plan.copy(name = "PRIVATE PLAN"), clock.wall, clock)
            app.repo.start(s, Decision(UUID.randomUUID().toString(), s.started, plan.id, emptyList()))
        }
        val planned = plan.steps.sumOf { it.sets }
        val (small, wide) = widgets()
        waitFor("séance en cours") { text(wide, R.id.widget_overline) == "EN COURS" && text(wide, R.id.widget_progress_text) == "0 série sur $planned" }
        commit(ActionKind.VALIDATE, ::set)
        // Le journal a changé : le widget suit sans geste dans l'application.
        waitFor("série engagée") { text(wide, R.id.widget_progress_text) == "1 série sur $planned" }
        val bar = view(wide).findViewById<ProgressBar>(R.id.widget_progress)
        assertEquals(planned, bar.max); assertEquals(1, bar.progress)
        val visible = allText(view(wide)) + allText(view(small))
        assertTrue(visible.none { it.contains("knee", true) || it.contains("genou", true) || it.contains("douleur", true) })
        assertEquals(ActiveSessionNotification.OPEN_SESSION, click(wide).action)
        commit(ActionKind.FINISH)
        waitFor("séance close") { text(wide, R.id.widget_overline) != "EN COURS" && !shown(wide, R.id.widget_progress) }
        waitFor("semaine comptée") { text(small, R.id.widget_week_count) == "1" }
        assertEquals(HomeWidgets.OPEN_TODAY, click(wide).action)
    }

    @Test fun aDeletedWorkoutLeavesTheWeekAndTogglingTheLockRedrawsAtOnce() {
        runBlocking {
            val clock = app.activeSession.runtime.clock.now()
            val s = SessionReducer.start("s", plan, clock.wall, clock)
            app.repo.start(s, Decision("d", s.started, plan.id, emptyList()))
        }
        commit(ActionKind.VALIDATE, ::set); commit(ActionKind.FINISH)
        val (small, wide) = widgets()
        waitFor("séance close comptée") { text(small, R.id.widget_week_count) == "1" }
        runBlocking { app.repo.deleteWorkout("s") }
        waitFor("séance supprimée retirée") { text(small, R.id.widget_week_count) == "0" && text(wide, R.id.widget_week) == "Aucune activité cette semaine" }
        // Le réglage du verrou n'est pas un changement du journal : le rendu suit quand même, aussitôt.
        app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", true).commit()
        HomeWidgets.privacyChanged(app)
        waitFor("verrou neutre") { shown(wide, R.id.widget_message) }
        app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", false).commit()
        HomeWidgets.privacyChanged(app)
        waitFor("déverrouillé") { !shown(wide, R.id.widget_message) && text(small, R.id.widget_week_count) == "0" }
    }

    @Test fun appLockShowsOnlyANeutralInvitation() {
        runBlocking {
            val clock = app.activeSession.runtime.clock.now()
            val s = SessionReducer.start("s", plan, clock.wall, clock)
            app.repo.start(s, Decision("d", s.started, plan.id, emptyList()))
        }
        app.getSharedPreferences("device-lock", 0).edit().putBoolean("enabled", true).commit()
        val (small, wide) = widgets()
        waitFor("invitation neutre") { shown(wide, R.id.widget_message) && shown(small, R.id.widget_message) }
        assertFalse(shown(wide, R.id.widget_wide_content)); assertFalse(shown(small, R.id.widget_small_content))
        assertTrue(text(wide, R.id.widget_message).contains("verrouillé"))
        assertTrue(allText(view(wide)).none { it.contains(plan.name) || it.contains("série") })
    }

    @Test @Config(fontScale = 2f) fun largeTextKeepsTheSessionAndWeekAndDropsOnlySecondaryLines() {
        val (_, wide) = widgets()
        waitFor("rendu") { text(wide, R.id.widget_title) == "Aucune séance au planning" }
        assertTrue(shown(wide, R.id.widget_week))
        assertFalse(shown(wide, R.id.widget_chapter))
        assertFalse(shown(wide, R.id.widget_figure_caption))
    }

    @Test fun removingTheLastWidgetStopsTheCadence() {
        HomeWidgets.arm(app)
        GlanceWideWidget().onDisabled(app)
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }
}
