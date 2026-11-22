package com.programmesport.adaptive

import android.provider.Settings as AndroidSettings
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.Duration
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

/** SDK written only. Real Main/runtime/Room/monotonic clock: navigation is not pause or Ready, and Ready cannot change another ordinal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnownRestReturnMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var previousBoot: String? = null
    @Before fun before() {
        releaseDeviceLock()
        previousBoot = AndroidSettings.Global.getString(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT)
        AndroidSettings.Global.putInt(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT, 41)
    }
    @After fun after() {
        AndroidSettings.Global.putString(compose.activity.contentResolver, AndroidSettings.Global.BOOT_COUNT, previousBoot)
        releaseDeviceLock()
    }
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 45000, predicate)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun click(tag: String): () -> Unit {
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        return node.performScrollTo().assertIsDisplayed().assertIsEnabled().captureApplicationClick()
    }
    private fun settle() = ready("canonical command published") { !vm().busy.value }
    private fun entries() = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries.filter {
        it.kind in setOf("session", "activity", "decision", "test", "benchmark", "observation", "raw_activity")
    } } }
    private fun startRest(): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val base = model.pack.templates.single { it.id == "foundation" }
        val step = base.steps.single { it.exercise == "squat" }.copy(id = "SYNTHETIC-known-rest-work", sets = 3, rest = 90)
        val source = SessionReducer.start("SYNTHETIC-known-rest-session", base.copy(id = "SYNTHETIC-known-rest-plan",
            name = "Repos connu et retour", steps = listOf(step)), clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(source, Decision("SYNTHETIC-known-rest-start", clock.wall, source.plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        ready("actual live UI") { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-reps-minus")
        tap("training-effort-mode-rpe"); tap("training-rpe-7")
        tap("training-validate")
        ready("one actual set and its canonical rest") { vm().state.value.live?.actual?.size == 1 && vm().state.value.live?.stage == Stage.REST && !vm().busy.value }
        val rest = requireNotNull(vm().state.value.live)
        assertEquals(7, rest.actual.single().reps)
        assertEquals(7.0, rest.actual.single().rpe!!, 0.0)
        assertNull(rest.actual.single().realRest); assertNull(rest.actual.single().seconds)
        assertNotNull(SessionTime.remaining(rest.timer!!, model.activeSession.runtime.clock.now()).millis)
        assertTrue(vm().state.value.activities.isEmpty())
        return rest
    }
    private fun openConserved() {
        compose.openProductDestination("training")
        tap("training-home-resume")
        ready("same conserved live screen") { has("training-live") }
    }

    @Test fun explicitPauseSurvivesNavigationRotationAndBackgroundWhileCorrectionKeepsItsRestAndOldReadyCannotAdvanceAnotherOrdinal() {
        val firstRest = startRest()
        val beforeExitReady = click("training-ready")
        compose.runOnUiThread { ShadowSystemClock.advanceBy(Duration.ofSeconds(20)) }
        tap("training-pause"); settle()
        val paused = requireNotNull(vm().state.value.live)
        val pausedTimer = requireNotNull(paused.timer)
        val frozenMillis = requireNotNull(SessionTime.remaining(pausedTimer, vm().activeSession.runtime.clock.now()).millis)
        assertTrue(frozenMillis > 0)
        assertTrue(frozenMillis < firstRest.plan.steps.single().rest * 1000L)
        tap("training-minimize")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        compose.activityRule.scenario.recreate()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        openConserved()
        assertEquals(paused, vm().state.value.live)
        assertEquals(Stage.PAUSED, vm().state.value.live!!.stage)
        assertEquals(frozenMillis, SessionTime.remaining(vm().state.value.live!!.timer!!, vm().activeSession.runtime.clock.now()).millis)
        compose.onNodeWithTag("training-progress").assertTextContains("pauses et repos compris", substring = true)
        assertEquals(firstRest.actual, vm().state.value.live!!.actual)
        tap("training-resume"); settle()
        val resumed = requireNotNull(vm().state.value.live)
        assertEquals(Stage.REST, resumed.stage)
        assertEquals(frozenMillis, resumed.timer!!.durationMillis)
        assertEquals(firstRest.actual, resumed.actual)
        val afterReturnReady = click("training-ready")
        val first = resumed.actual.single()
        tap("training-rail-${first.step}")  // the live step rail opens its recorded sets
        tap("training-live-correct-${first.id}")
        tap("training-correct-rpe-8")
        tap("training-correct-save")
        ready("corrected actual without restarting its resumed timer") {
            vm().state.value.live?.actual?.singleOrNull()?.rpe == 8.0 && !vm().busy.value && !has("training-correction")
        }
        val corrected = requireNotNull(vm().state.value.live)
        assertEquals(resumed.timer, corrected.timer)
        assertEquals(first.copy(rpe = 8.0), corrected.actual.single())
        compose.onNodeWithText("Fermer", substring = false).performClick()
        val beforeStale = entries()
        compose.runOnUiThread { beforeExitReady(); afterReturnReady() }
        assertEquals(corrected, vm().state.value.live)
        assertEquals(beforeStale, entries())
        tap("training-ready"); settle()
        assertEquals(Stage.WORK, vm().state.value.live!!.stage)
        assertEquals(corrected.actual, vm().state.value.live!!.actual)
        tap("training-reps-minus"); tap("training-reps-minus")
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        tap("training-validate")
        ready("second actual set creates its own rest") { vm().state.value.live?.actual?.size == 2 && vm().state.value.live?.stage == Stage.REST && !vm().busy.value }
        val secondRest = requireNotNull(vm().state.value.live)
        assertEquals(listOf(7, 6), secondRest.actual.map { it.reps })
        assertTrue(secondRest.actual.all { it.seconds == null && it.realRest == null && it.rir == null })
        assertNotEquals(corrected.timer, secondRest.timer)
        val beforeOtherOrdinal = entries()
        compose.runOnUiThread { afterReturnReady() }
        assertEquals(secondRest, vm().state.value.live)
        assertEquals(beforeOtherOrdinal, entries())
        assertEquals(2, vm().state.value.live!!.actual.size)
        assertNull(vm().state.value.live!!.finished)
        assertTrue(vm().state.value.activities.isEmpty())
    }

    @Test fun leavingWithoutPauseLetsKnownRestExpireButReturnAndAnOldReadyDoNotAdvanceOrCreateAResult() {
        val rest = startRest()
        val previousReady = click("training-ready")
        val before = entries()
        tap("training-minimize")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(180))
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        openConserved()
        assertEquals(rest, vm().state.value.live) // No action was dispatched by background time alone.
        assertEquals(0L, SessionTime.remaining(vm().state.value.live!!.timer!!, vm().activeSession.runtime.clock.now()).millis)
        compose.onNodeWithTag("training-rest-state").assertTextContains("Repos prévu terminé", substring = true)
        assertEquals(Stage.REST, vm().state.value.live!!.stage)
        compose.runOnUiThread { previousReady() }
        assertEquals(rest, vm().state.value.live)
        assertEquals(before, entries())
        tap("training-ready"); settle()
        assertEquals(Stage.WORK, vm().state.value.live!!.stage)
        assertEquals(rest.actual, vm().state.value.live!!.actual)
        assertNull(vm().state.value.live!!.timer)
        compose.onNodeWithTag("training-set-review-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("training-set-review").assertTextContains("Repos réellement effectué avant cette série : inconnu", substring = true)
        assertNull(vm().state.value.live!!.actual.single().realRest)
        assertTrue(vm().state.value.activities.isEmpty())
    }
}
