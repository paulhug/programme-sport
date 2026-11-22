package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
class FinishedCorrectionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun input(tag: String, text: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(text)
    private fun assertInput(tag: String, text: String) = compose.onNodeWithTag(tag).performScrollTo().assert(
        SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString(text)))
    private fun callback(tag: String): () -> Boolean {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        return node.capturedClick()
    }
    private fun history() = compose.repositoryFixture { vm().repo.backup().entries }
    private fun finish(complete: Boolean = false): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val warm = model.pack.templates.single { it.id == "foundation" }.steps.first { it.block == Block.WARMUP }.copy(seconds = 10, rest = 0)
        val work = Step("SYNTHETIC-finished-work", "bench", Block.MAIN, if (complete) 1 else 2, reps = 8, rest = 90,
            tempo = "2 / 1 / 2", rir = 4, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0),
            dependsOn = setOf(warm.id), instruction = "Consigne synthétique", purpose = "Correction historique synthétique")
        val plan = Plan("SYNTHETIC-finished-plan", "Bilan à corriger synthétique", "strength", listOf(warm, work), calibration = true)
        val source = SessionReducer.start("SYNTHETIC-finished-session", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id, Codec.json.encodeToString(
                if (gear.id == "bar20") gear.copy(confirmed = true, values = listOf(40.0, 60.0)) else gear.copy(confirmed = true)), clock.wall) }
            model.repo.start(source, Decision("SYNTHETIC-finished-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance réelle", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        tap("training-validate")
        compose.awaitOrDump("échauffement déclaré séparément", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        tap("training-phrase-open")
        input("training-phrase-input", "8 à 40 kg, RPE 7,5, repos 83 s")
        tap("training-phrase-apply"); tap("training-validate")
        compose.awaitOrDump("travail réellement déclaré", 30_000) { model.state.value.live?.actual?.size == 2 && !model.busy.value }
        tap("training-finish"); tap("training-finish-confirm")
        compose.awaitOrDump("bilan fermé canonique", 30_000) { has("training-recap") && model.state.value.live == null && !model.busy.value }
        val closed = model.state.value.sessions.single { it.id == source.id }
        assertEquals(if (complete) Stage.COMPLETE else Stage.ABORTED, closed.stage)
        assertEquals(if (complete) ActivityState.COMPLETED else ActivityState.PARTIAL,
            model.state.value.activities.single { it.id == source.id }.state)
        assertEquals(2, closed.actual.size)
        return closed
    }
    private fun edit(s: Session) = tap("training-correct-${s.actual.last().id}")
    private fun saved(s: Session, predicate: (SetResult) -> Boolean): Session {
        compose.awaitOrDump("correction canonique publiée", 30_000) {
            !has("training-correction") && !vm().busy.value && vm().state.value.sessions.singleOrNull { it.id == s.id }?.actual?.lastOrNull()?.let(predicate) == true
        }
        return vm().state.value.sessions.single { it.id == s.id }
    }

    @Test fun aCompleteRecapCorrectsExactHistoricValuesAcrossRotationWithoutUsingTodaysDifferentBarOrAnOldSave() {
        val source = finish(complete = true)
        val original = source.actual.last()
        val previousActivity = vm().state.value.activities.single { it.id == source.id }
        compose.repositoryFixture {
            val bar = vm().state.value.equipment.single { it.id == "bar20" }.copy(tare = 25.0, values = listOf(80.0))
            vm().repo.put("equipment", bar.id, Codec.json.encodeToString(bar))
        }
        compose.awaitOrDump("matériel actuel distinct du matériel historique", 30_000) { vm().state.value.equipment.any { it.id == "bar20" && it.tare == 25.0 } }
        edit(source)
        input("training-correct-load-input", "57,125")
        tap("training-correct-seconds-open")
        assertInput("training-correct-seconds-input", "")
        input("training-correct-seconds-input", "64")
        input("training-correct-rest-input", "90")
        val oldSave = callback("training-correct-save")
        input("training-correct-rpe-input", "7,255")
        val before = history()
        compose.runOnIdle { oldSave() }
        compose.waitForIdle()
        assertEquals(before, history()); assertEquals(source, vm().state.value.sessions.single { it.id == source.id })
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("brouillon précis restauré", 30_000) { has("training-correct-load-input") }
        assertInput("training-correct-load-input", "57,125")
        assertInput("training-correct-rpe-input", "7,255")
        assertInput("training-correct-seconds-input", "64")
        assertInput("training-correct-rest-input", "90")
        tap("training-correct-save")
        val revised = saved(source) { it.load.kg == 57.125 && it.rpe == 7.255 && it.seconds == 64 && it.realRest == 90 }
        assertEquals(source.finished, revised.finished); assertEquals(Stage.COMPLETE, revised.stage); assertEquals(source.plan, revised.plan)
        assertEquals(source.actual.first(), revised.actual.first())
        val actual = revised.actual.last()
        assertEquals(original.id, actual.id); assertEquals(original.at, actual.at); assertEquals(original.step, actual.step)
        assertEquals(original.ordinal, actual.ordinal); assertEquals(original.perSide, actual.perSide)
        assertEquals(original.load.copy(kg = 57.125), actual.load)
        assertEquals(20.0, actual.load.tare!!, 0.0); assertNull(actual.rir); assertNull(actual.techniqueOk)
        val activity = vm().state.value.activities.single { it.id == source.id }
        assertEquals(ActivityState.COMPLETED, activity.state); assertEquals(previousActivity.duration, activity.duration)
        assertEquals(previousActivity.targets, activity.targets); assertEquals(revised.actual, activity.sets)
        compose.onNodeWithTag("training-recap-set-${actual.id}").performScrollTo()
        // The set row lays its facts out as separate texts; each fact must be shown inside that exact row.
        val inRow = hasAnyAncestor(hasTestTag("training-recap-set-${actual.id}")) or hasTestTag("training-recap-set-${actual.id}")
        compose.onAllNodes(inRow and hasText("RPE 7,255", substring = true), useUnmergedTree = true).onFirst().assertExists()
        compose.onAllNodes(inRow and hasText("repos réel avant série", substring = true), useUnmergedTree = true).onFirst().assertExists()
    }

    @Test fun aPartialRecapKeepsItsDraftOnConcurrentCorrectionAndReloadIsAnExplicitChoice() {
        val source = finish()
        edit(source)
        tap("training-correct-reps-plus"); tap("training-correct-rpe-remove"); tap("training-correct-rest-remove")
        val oldSave = callback("training-correct-save")
        val concurrent = source.actual.last().copy(load = source.actual.last().load.copy(kg = 45.0))
        compose.repositoryFixture {
            assertEquals(SessionCommit.APPLIED, vm().repo.commitSession(vm().activeSession.runtime.action(source,
                ActionKind.EDIT_RESULT, concurrent, concurrent.id)))
        }
        compose.awaitOrDump("conflit et brouillon conservé", 30_000) { has("training-correction-conflict") && !vm().busy.value }
        val before = history()
        compose.runOnIdle { oldSave() }
        compose.waitForIdle()
        assertEquals(before, history())
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("conflit conservé après rotation", 30_000) { has("training-correction-conflict") }
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        tap("training-correction-reload")
        assertInput("training-correct-load-input", "45")
        assertInput("training-correct-rpe-input", "7,5")
        assertInput("training-correct-rest-input", "83")
        compose.onNodeWithTag("training-correct-seconds-input").assertDoesNotExist()
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        tap("training-correct-reps-plus"); tap("training-correct-save")
        val revised = saved(source) { it.reps == 9 && it.load.kg == 45.0 }
        assertEquals(Stage.ABORTED, revised.stage); assertEquals(source.finished, revised.finished); assertEquals(source.plan, revised.plan)
        val result = revised.actual.last()
        assertNull(result.seconds); assertNull(result.distanceM); assertEquals(83, result.realRest); assertEquals(7.5, result.rpe!!, 0.0)
        assertEquals(concurrent.id, result.id); assertEquals(concurrent.at, result.at); assertEquals(concurrent.load, result.load)
        assertEquals(ActivityState.PARTIAL, vm().state.value.activities.single { it.id == source.id }.state)
        assertEquals(1, vm().state.value.activities.count { it.id == source.id })
    }

    @Test fun leavingAndReopeningTheSameRecapKeepsUnsubmittedValuesButExplicitCancelStartsAgainFromTheSource() {
        val source = finish()
        edit(source)
        input("training-correct-load-input", "44,75"); input("training-correct-rpe-input", "7,25")
        input("training-correct-rest-input", "90")
        val oldSave = callback("training-correct-save")
        val before = history()
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        compose.openProductDestination("training")
        tap("training-home-recent-${source.id}")
        compose.awaitOrDump("brouillon retrouvé dans le même bilan", 30_000) { has("training-correct-load-input") }
        assertInput("training-correct-load-input", "44,75")
        assertInput("training-correct-rpe-input", "7,25")
        assertInput("training-correct-rest-input", "90")
        compose.runOnIdle { oldSave() }
        compose.waitForIdle()
        assertEquals(before, history()); assertEquals(source, vm().state.value.sessions.single { it.id == source.id })
        tap("training-correct-cancel")
        edit(source)
        assertInput("training-correct-load-input", "40")
        assertInput("training-correct-rpe-input", "7,5")
        assertInput("training-correct-rest-input", "83")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        assertEquals(before, history())
    }
}
