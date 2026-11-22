package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingPhraseJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun start(swimming: Boolean = false): Session {
        val model = vm()
        val now = model.activeSession.runtime.clock.now()
        val warm = model.pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }
        val work = if (swimming) Step("SYNTHETIC-phrase-swim", "swim_freestyle", Block.MAIN, 2,
            seconds = 300, distanceM = 1000.0, rest = 60, instruction = "Consigne synthétique", purpose = "Saisie mesurée synthétique")
        else Step("SYNTHETIC-phrase-bench", "bench", Block.MAIN, 3, reps = 8, rest = 90,
            load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0), instruction = "Consigne synthétique", purpose = "Saisie synthétique")
        val plan = Plan("SYNTHETIC-phrase-plan", "Saisie synthétique", if (swimming) "swim" else "strength", listOf(warm, work))
        val source = SessionReducer.start("SYNTHETIC-phrase-session", plan, now.wall, now).copy(
            current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id,
                Codec.json.encodeToString(gear.copy(confirmed = true)), now.wall) }
            model.repo.start(source, Decision("SYNTHETIC-phrase-start", now.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance prête", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        return source
    }
    private fun enter(text: String) {
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement(text)
    }
    private fun history() = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries } }
    private fun validate(): SetResult {
        tap("training-validate")
        compose.awaitOrDump("série réellement enregistrée", 30_000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        return vm().state.value.live!!.actual.single()
    }

    @Test fun allExplicitFactsAreReviewedAndPreparedBeforeTheSeparateValidationAndOldApplyCannotReturnAfterPause() {
        val source = start()
        val before = history()
        enter("8 à 60 kg, RPE 7,5, repos 90 s")
        val preview = compose.onNodeWithTag("training-phrase-preview").performScrollTo()
        preview.assertTextContains("barre comprise", substring = true)
        preview.assertTextContains("RPE : 7,5", substring = true)
        preview.assertTextContains("RIR : inconnu", substring = true)
        preview.assertTextContains("Repos réellement effectué avant cette série", substring = true)
        preview.assertTextContains("Durée effectuée : inconnue", substring = true)
        preview.assertTextContains("Distance effectuée : inconnue", substring = true)
        preview.assertTextContains("Technique : inconnue", substring = true)
        assertEquals(before, history()); assertEquals(source, vm().state.value.live)
        val oldApply = compose.onNodeWithTag("training-phrase-apply").performScrollTo().captureApplicationClick()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { oldApply() }
        compose.onNodeWithTag("training-phrase-input").assertExists()
        assertEquals(before, history()); assertEquals(source, vm().state.value.live)
        tap("training-phrase-apply")
        assertEquals(before, history()); assertTrue(vm().state.value.live!!.actual.isEmpty())
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 7,5", substring = true)
        val actual = validate()
        assertEquals(8, actual.reps); assertEquals(60.0, actual.load.kg!!, 0.0)
        assertEquals(LoadKind.BAR_TOTAL, actual.load.kind); assertEquals(20.0, actual.load.tare!!, 0.0)
        assertEquals("bar20", actual.load.equipment)
        assertEquals(7.5, actual.rpe!!, 0.0); assertNull(actual.rir); assertEquals(90, actual.realRest)
        assertNull(actual.seconds); assertNull(actual.distanceM); assertNull(actual.techniqueOk)
        assertEquals(source.current, actual.step); assertEquals(source.plan, vm().state.value.live!!.plan)
    }

    @Test fun ambiguousEffortRefusesEverythingAndExplicitRirNeverManufacturesRpe() {
        val source = start()
        val before = history()
        enter("8 à 60 kg, RPE 7,5, repos 90 s")
        val oldReport = compose.onNodeWithTag("training-phrase-apply").performScrollTo().captureApplicationClick()
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement("8 à 60 kg, RPE 7,5, RIR 2, repos 90 s")
        compose.runOnIdle { oldReport() }
        compose.onNodeWithTag("training-phrase-preview").assertDoesNotExist()
        compose.onNodeWithTag("training-phrase-refused").assertExists()
        compose.onNodeWithTag("training-phrase-apply").assertIsNotEnabled()
        assertEquals(before, history()); assertEquals(source, vm().state.value.live)
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement("6 répétitions, RIR 3, repos 0 s")
        compose.onNodeWithTag("training-phrase-preview").performScrollTo().assertTextContains("RPE : inconnu · RIR : 3", substring = true)
        tap("training-phrase-apply")
        assertEquals(before, history())
        val actual = validate()
        assertEquals(6, actual.reps); assertEquals(source.plan.steps.last().load, actual.load)
        assertEquals(3, actual.rir); assertNull(actual.rpe); assertEquals(0, actual.realRest)
        assertNull(actual.seconds); assertNull(actual.distanceM)
    }

    @Test fun timedDistanceInputKeepsBothExactMeasuresThroughBackgroundWithoutInferringRepsOrBodyweightKilograms() {
        val source = start(swimming = true)
        val before = history()
        enter("durée 1,5 min, distance 0,25 km, RPE 7,25, repos 1,5 min")
        val preview = compose.onNodeWithTag("training-phrase-preview").performScrollTo()
        preview.assertTextContains("Distance effectuée : 250 m", substring = true)
        preview.assertTextContains("Répétitions : inconnues", substring = true)
        preview.assertTextContains("RPE : 7,25", substring = true)
        preview.assertTextContains("Poids du corps", substring = true)
        tap("training-phrase-apply")
        assertEquals(before, history())
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        val actual = validate()
        assertEquals(90, actual.seconds); assertEquals(250.0, actual.distanceM!!, 0.0)
        assertNull(actual.reps); assertEquals(7.25, actual.rpe!!, 0.0); assertNull(actual.rir)
        assertEquals(90, actual.realRest); assertEquals(LoadKind.BODYWEIGHT, actual.load.kind); assertNull(actual.load.kg)
        assertEquals(source.plan, vm().state.value.live!!.plan)
        assertEquals(300, source.plan.steps.last().seconds); assertEquals(1000.0, source.plan.steps.last().distanceM!!, 0.0)
        assertTrue(vm().state.value.activities.isEmpty()); assertNull(vm().state.value.live!!.finished)
    }
}
