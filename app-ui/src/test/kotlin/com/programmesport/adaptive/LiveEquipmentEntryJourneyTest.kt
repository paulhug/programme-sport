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

/** SDK written only. Real Main/Room: stock changes must not rewrite an in-progress physical convention. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveEquipmentEntryJourneyTest {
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
    private fun click(tag: String) = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun entries() = vm().let { model -> compose.repositoryFixture { model.repo.backup().entries } }
    private fun start(): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val step = Step("SYNTHETIC-load-work", "bench", Block.MAIN, 3, reps = 8, rest = 90, rir = 4,
            load = Load(LoadKind.BAR_TOTAL, 55.5, "bar20", 20.0), instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-load-plan", "Saisie fidèle", "strength", listOf(step), calibration = true)
        val source = SessionReducer.start("SYNTHETIC-load-source", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id, Codec.json.encodeToString(
                if (gear.id == "bar20") gear.copy(confirmed = true, values = listOf(20.0, 50.0625, 55.5, 57.125, 60.375)) else gear.copy(confirmed = true)), clock.wall) }
            model.repo.start(source, Decision("SYNTHETIC-load-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance disponible", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-load-input")
        return source
    }

    private fun change(gear: Equipment) {
        val model = vm()
        compose.repositoryFixture { model.repo.put("equipment", gear.id, Codec.json.encodeToString(gear), System.currentTimeMillis()) }
        compose.awaitOrDump("matériel modifié sans changement de séance", 30000) {
            vm().state.value.equipment.singleOrNull { it.id == gear.id } == gear
        }
        compose.waitForIdle()
    }

    @Test fun oldIncrementCannotPrepareRemovedStockWhileANewClickUsesTheExactNewDecimalWithoutWritingUntilValidate() {
        val initial = start()
        val oldPlus = click("training-load-plus")
        val gear = vm().state.value.equipment.single { it.id == "bar20" }.copy(values = listOf(20.0, 55.5, 58.0625))
        change(gear)
        assertEquals(initial, vm().state.value.live)
        val before = entries()
        compose.runOnUiThread { oldPlus() }
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,5")
        assertEquals(before, entries())
        tap("training-load-plus")
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("58,0625")
        assertEquals(before, entries())
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        tap("training-validate")
        compose.awaitOrDump("une seule déclaration réelle", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        val actual = vm().state.value.live!!.actual.single()
        assertEquals(initial.plan.steps.single().load.copy(kg = 58.0625), actual.load)
        assertEquals(initial.plan, vm().state.value.live!!.plan)
        assertNull(actual.rir); assertNull(actual.rpe); assertNull(actual.realRest)
        assertEquals(Stage.REST, vm().state.value.live!!.stage)
    }

    @Test fun changedPairOrMissingConfirmationDisablesLiveStockButKeepsExplicitBarEntryAcrossPauseRotationAndHistoricalCorrection() {
        val initial = start()
        val bar = vm().state.value.equipment.single { it.id == "bar20" }
        val oldPlus = click("training-load-plus")
        change(bar.copy(confirmed = false))
        compose.onNodeWithTag("training-live-stock-unrelated").performScrollTo().assertExists()
        compose.onNodeWithTag("training-load-plus").assertIsNotEnabled()
        compose.onNodeWithTag("training-load-minus").assertIsNotEnabled()
        val pair = bar.copy(kind = LoadKind.PAIR, tare = null, values = listOf(100.0, 200.0), minKg = null, maxKg = null)
        change(pair)
        compose.runOnUiThread { oldPlus() }
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,5")
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        input("training-load-input", "56,0625")
        tap("training-pause")
        compose.awaitOrDump("pause de la même déclaration", 30000) { vm().state.value.live?.stage == Stage.PAUSED && !vm().busy.value }
        compose.activityRule.scenario.recreate()
        tap("training-resume")
        compose.awaitOrDump("reprise de la même série", 30000) { vm().state.value.live?.stage == Stage.WORK && !vm().busy.value }
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("56,0625")
        compose.onNodeWithTag("training-load-plus").assertIsNotEnabled()
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        tap("training-validate")
        compose.awaitOrDump("charge réellement déclarée sans conversion", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        val actual = vm().state.value.live!!.actual.single()
        assertEquals(initial.plan.steps.single().load.copy(kg = 56.0625), actual.load)
        assertEquals(8.0, actual.rpe!!, 0.0)
        assertNull(actual.rir); assertNull(actual.realRest); assertNull(actual.seconds)
        assertEquals(initial.plan, vm().state.value.live!!.plan)
        tap("training-finish"); tap("training-finish-confirm")
        compose.awaitOrDump("bilan réellement publié", 30000) { has("training-recap") && !vm().busy.value }
        tap("training-correct-${actual.id}")
        compose.onNodeWithTag("training-correct-stock-unrelated").performScrollTo().assertExists()
        compose.onNodeWithTag("training-correct-load-plus").assertIsNotEnabled()
        input("training-correct-load-input", "54,125")
        tap("training-correct-save")
        compose.awaitOrDump("correction explicite du même résultat historique", 30000) {
            !vm().busy.value && vm().state.value.sessions.single { it.id == initial.id }.actual.single().load.kg == 54.125
        }
        val corrected = vm().state.value.sessions.single { it.id == initial.id }.actual.single()
        assertEquals(actual.copy(load = actual.load.copy(kg = 54.125)), corrected)
        assertEquals(actual.id, corrected.id); assertEquals(actual.at, corrected.at)
        assertEquals(LoadKind.BAR_TOTAL, corrected.load.kind)
        assertEquals(20.0, corrected.load.tare!!, 0.0)
        assertEquals(pair, vm().state.value.equipment.single { it.id == pair.id })
    }
}
