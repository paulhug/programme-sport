package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK scenarios written for CI; real Main/VM/Room and session commands, no claim of execution. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class LiveDraftEquipmentReturnJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 45000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun input(tag: String, text: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(text)
    private fun click(tag: String) = compose.onNodeWithTag(tag).captureApplicationClick()
    private fun entries() = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries } }

    private fun checkReturn(kind: LoadKind, remove: Boolean = false) {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val inventory = model.pack.equipment.single { it.id == "bar20" }.copy(kind = kind,
            tare = 20.125.takeIf { kind == LoadKind.BAR_TOTAL }, confirmed = true,
            values = listOf(20.125, 50.125, 55.125, 60.375), minKg = null, maxKg = null)
        // A real calibration prescription contains no measured kg. Resolving the stock supplies
        // its unit only. Both numeric declarations below must come from explicit human input.
        val step = Step("SYNTHETIC-equipment-draft-step", "bench", Block.MAIN, 2, reps = 8, rest = 90,
            load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = inventory.id),
            perSide = kind == LoadKind.PAIR, instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-equipment-draft-plan", "Brouillon de calibration", "strength", listOf(step), calibration = true)
        val started = SessionReducer.start("SYNTHETIC-equipment-draft-session", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("equipment", inventory.id, Codec.json.encodeToString(inventory), clock.wall)
            model.repo.start(started, Decision("SYNTHETIC-equipment-draft-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(started.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("calibration disponible", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-load-input")
        compose.onNodeWithTag("training-load-input").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        input("training-load-input", "55,125")
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        tap("training-phrase-open")
        input("training-phrase-input", "6 à 50,125 kg, RPE 7,5, repos 90 s")
        compose.onNodeWithTag("training-phrase-preview").performScrollTo().assertTextContains("50,125", substring = true)
        val oldPhrase = click("training-phrase-apply")
        compose.onNodeWithTag("training-validate").performScrollTo()
        val oldValidate = click("training-validate")
        tap("training-pause")
        compose.awaitOrDump("pause sans déclaration", 30000) { model.state.value.live?.stage == Stage.PAUSED && !model.busy.value }
        val paused = model.state.value.live!!
        val replacement = inventory.copy(kind = LoadKind.BAR_TOTAL, tare = 25.125,
            values = listOf(25.125, 75.0625), confirmed = true)
        compose.repositoryFixture {
            if (remove) model.repo.delete("equipment", inventory.id)
            else model.repo.saveEquipment(inventory, replacement)
        }
        compose.awaitOrDump("nouvelle source matériel publiée", 30000) {
            if (remove) model.state.value.equipment.none { it.id == inventory.id }
            else model.state.value.equipment.singleOrNull { it.id == inventory.id } == replacement
        }
        assertEquals(paused, model.state.value.live)
        compose.activityRule.scenario.recreate()
        await("training-resume")
        tap("training-resume")
        compose.awaitOrDump("retour au même exercice et ordinal", 30000) { vm().state.value.live?.stage == Stage.WORK && !vm().busy.value }
        await("training-load-input")
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,125")
        compose.onNodeWithTag("training-phrase-input").performScrollTo()
            .assertTextContains("6 à 50,125 kg, RPE 7,5, repos 90 s")
        val stockNotice = compose.onNodeWithTag("training-live-stock-unrelated").performScrollTo()
        stockNotice.assertExists()
        if (kind == LoadKind.BAR_TOTAL) stockNotice.assertTextContains("Tare conservée pour cette déclaration : 20,125 kg", substring = true)
        compose.onNodeWithTag("training-load-plus").assertIsNotEnabled()
        compose.onNodeWithTag("training-load-minus").assertIsNotEnabled()
        val before = entries()
        compose.runOnUiThread { oldPhrase(); oldValidate() }
        compose.waitForIdle()
        assertEquals(before, entries())
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,125")
        // A current click reports the pending phrase into its original convention, not the
        // replacement stock. It still creates no measured result until a separate Validate.
        tap("training-phrase-apply")
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("50,125")
        assertEquals(before, entries())
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        tap("training-validate")
        compose.awaitOrDump("déclaration unique engagée", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        val saved = vm().state.value.live!!
        val actual = saved.actual.single()
        assertEquals(started.id, saved.id)
        assertEquals(step.id, actual.step); assertEquals(step.exercise, actual.exercise)
        assertEquals(1, actual.ordinal)
        assertEquals(6, actual.reps)
        assertEquals(Load(kind, 50.125, inventory.id, inventory.tare), actual.load)
        assertEquals(step.perSide, actual.perSide)
        assertEquals(7.5, actual.rpe!!, 0.0)
        assertEquals(90, actual.realRest)
        assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.distanceM)
        assertEquals(plan, saved.plan)
        assertEquals(1, saved.timelineActions.count { it.kind == ActionKind.VALIDATE })
        assertEquals(Stage.REST, saved.stage)
        val recorded = vm().let { current -> compose.repositoryFixture { Snapshot(current.repo.current(), true).sessions.single { it.id == started.id } } }
        assertEquals(saved, recorded)
        val after = entries()
        compose.runOnUiThread { oldPhrase(); oldValidate() }
        compose.waitForIdle()
        assertEquals(after, entries())
        assertEquals(listOf(actual), vm().state.value.live!!.actual)
    }

    @Test fun pendingBarPhraseSurvivesChangedTareAndRotationWithoutChangingTheDeclaredTotal() = checkReturn(LoadKind.BAR_TOTAL)
    @Test fun pendingPairPhraseDoesNotBecomeATotalAfterTheSameEquipmentIdChangesKind() = checkReturn(LoadKind.PAIR)
    @Test fun removedEquipmentDoesNotEraseAnExplicitHistoricalPairDeclarationOrProvideNewStock() = checkReturn(LoadKind.PAIR, remove = true)
}
