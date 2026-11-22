package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.sync.Mutex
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
import org.robolectric.util.ReflectionHelpers

/** Real Main/Room: faithful raw input and a confirmed correction that may finish after leaving its screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SetLoadEntryContinuityMainJourneyTest {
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
    private fun click(tag: String) = compose.onNodeWithTag(tag).capturedClick()
    private fun entries() = compose.repositoryFixture { vm().repo.backup().entries }
    private fun start(): Session {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val step = Step("SYNTHETIC-load-work", "bench", Block.MAIN, 3, reps = 8, rest = 90, rir = 4,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-load-plan", "Saisie fidèle", "strength", listOf(step), calibration = true)
        val source = SessionReducer.start("SYNTHETIC-load-source", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.forEach { gear -> model.repo.put("equipment", gear.id, Codec.json.encodeToString(
                if (gear.id == "bar20") gear.copy(confirmed = true, values = listOf(20.0, 50.0625, 55.125, 60.0)) else gear.copy(confirmed = true)), clock.wall) }
            model.repo.start(source, Decision("SYNTHETIC-load-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance disponible", 30000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-load-input")
        return source
    }

    @Test fun unfinishedDecimalSurvivesPauseAndRecreationButOnlyTheCompletedExplicitEntryCanBecomeAnActualSet() {
        val source = start()
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        val oldValidate = click("training-validate")
        input("training-load-input", "55,")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        tap("training-pause")
        compose.awaitOrDump("pause enregistrée", 30000) { vm().state.value.live?.stage == Stage.PAUSED && !vm().busy.value }
        compose.activityRule.scenario.recreate()
        tap("training-resume")
        compose.awaitOrDump("reprise sans série inventée", 30000) { vm().state.value.live?.stage == Stage.WORK && !vm().busy.value }
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("55,")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.runOnUiThread { oldValidate() }
        assertTrue(vm().state.value.live!!.actual.isEmpty())
        input("training-load-input", "55,125")
        tap("training-validate")
        compose.awaitOrDump("déclaration canonique", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        val actual = vm().state.value.live!!.actual.single()
        assertEquals(source.plan.steps.single().load.copy(kg = 55.125), actual.load)
        assertEquals(8.0, actual.rpe!!, 0.0)
        assertNull(actual.rir); assertNull(actual.realRest); assertNull(actual.seconds); assertNull(actual.distanceM)
        assertEquals(source.plan, vm().state.value.live!!.plan)
        assertEquals(Stage.REST, vm().state.value.live!!.stage)
    }

    @Test fun admittedCorrectionCanCommitAfterBackAndReopensExactlyOnceWithoutLosingItsLoadEffortOrIdentity() {
        val initial = start()
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        input("training-load-input", "55,125")
        tap("training-validate")
        compose.awaitOrDump("réalisé enregistré", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        tap("training-finish"); tap("training-finish-confirm")
        compose.awaitOrDump("bilan canonique", 30000) { has("training-recap") && vm().state.value.live == null && !vm().busy.value }
        val closed = vm().state.value.sessions.single { it.id == initial.id }
        val original = closed.actual.single()
        tap("training-correct-${original.id}")
        input("training-correct-load-input", "50,")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        input("training-correct-load-input", "50,0625")
        input("training-correct-rpe-input", "7,5")
        val oldSave = click("training-correct-save")
        val gate = ReflectionHelpers.getField<Mutex>(vm().repo, "mutex")
        compose.repositoryFixture { gate.lock() }
        try {
            // Main.immediate admits the first command before its repository mutex suspension.
            // A second callback in the same frame sees no new Compose busy value; the real VM still rejects it.
            compose.runOnUiThread { oldSave(); oldSave() }
            compose.awaitOrDump("commande admise avant transaction", 30000) { vm().busy.value }
            // Le bilan est une fenêtre Dialog (Training2027Host) : le retour de l'activité ne l'atteint pas.
            // On quitte par la sortie réelle du bilan (« Fermer », même rappel `close` que le retour système du Dialog).
            compose.onAllNodes(hasText("Fermer", substring = false) and hasClickAction() and hasAnyAncestor(isDialog())).onLast()
                .performScrollTo().assertIsDisplayed().performClick()
            compose.waitForIdle()
            assertFalse(has("training-recap"))
        } finally { gate.unlock() }
        compose.awaitOrDump("écriture confirmée après sortie", 45000) {
            !vm().busy.value && vm().state.value.sessions.single { it.id == initial.id }.actual.single().load.kg == 50.0625
        }
        assertFalse(has("training-recap"))
        val saved = compose.repositoryFixture { Snapshot(vm().repo.current(), true).sessions.single { it.id == initial.id } }
        assertEquals(original.copy(load = original.load.copy(kg = 50.0625), rpe = 7.5), saved.actual.single())
        assertEquals(closed.finished, saved.finished); assertEquals(Stage.ABORTED, saved.stage)
        assertEquals(1, saved.corrections.count { it.kind == ActionKind.EDIT_RESULT.name })
        assertEquals(1, vm().state.value.activities.count { it.id == initial.id })
        assertTrue(vm().state.value.tests.isEmpty())
        compose.openProductDestination("training")
        tap("training-home-recent-${initial.id}")
        compose.awaitOrDump("reçu reconnu dans le bilan repris", 30000) { has("training-recap") && !has("training-correction") }
        val beforeOldCallback = entries()
        compose.runOnUiThread { oldSave() }
        assertEquals(beforeOldCallback, entries())
        assertEquals(saved, vm().state.value.sessions.single { it.id == initial.id })
        compose.onNodeWithTag("training-recap-set-${original.id}").performScrollTo()
        compose.onNode(hasText("50,0625 kg", substring = true) and
            hasAnyAncestor(hasTestTag("training-recap-set-${original.id}"))).assertExists()
    }

    @Test fun historicalCorrectionAfterCurrentEquipmentChangesNeverUsesItsPerHandStockAsAnOldBarTotal() {
        val initial = start()
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        input("training-load-input", "55,125")
        tap("training-validate")
        compose.awaitOrDump("réalisé historique", 30000) { vm().state.value.live?.actual?.size == 1 && !vm().busy.value }
        tap("training-finish"); tap("training-finish-confirm")
        compose.awaitOrDump("bilan enregistré", 30000) { has("training-recap") && !vm().busy.value }
        val original = vm().state.value.sessions.single { it.id == initial.id }.actual.single()
        val gear = vm().pack.equipment.single { it.id == "bar20" }.copy(kind = LoadKind.PAIR, tare = null,
            values = listOf(100.0, 200.0), minKg = null, maxKg = null, confirmed = true)
        compose.repositoryFixture { vm().repo.put("equipment", gear.id, Codec.json.encodeToString(gear), System.currentTimeMillis()) }
        compose.awaitOrDump("matériel actuel différent", 30000) { vm().state.value.equipment.any { it.id == gear.id && it.kind == LoadKind.PAIR } }
        tap("training-correct-${original.id}")
        compose.onNodeWithTag("training-correct-stock-unrelated").performScrollTo().assertExists()
        compose.onNodeWithTag("training-correct-load-plus").assertIsNotEnabled()
        compose.onNodeWithTag("training-correct-load-minus").assertIsNotEnabled()
        assertEquals(original, vm().state.value.sessions.single { it.id == initial.id }.actual.single())
        input("training-correct-load-input", "50,0625")
        tap("training-correct-save")
        compose.awaitOrDump("correction historique explicite", 30000) {
            !vm().busy.value && vm().state.value.sessions.single { it.id == initial.id }.actual.single().load.kg == 50.0625
        }
        val corrected = vm().state.value.sessions.single { it.id == initial.id }.actual.single()
        assertEquals(original.copy(load = original.load.copy(kg = 50.0625)), corrected)
        assertEquals(LoadKind.BAR_TOTAL, corrected.load.kind)
        assertEquals(20.0, corrected.load.tare!!, 0.0)
        assertEquals(LoadKind.PAIR, vm().state.value.equipment.single { it.id == gear.id }.kind)
        assertEquals(1, vm().state.value.activities.count { it.id == initial.id })
    }
}
