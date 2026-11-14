package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real guided form, owned savers, result reducer and report; written for grouped Android CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BandSetDeclarationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val wall = 1_800_000_000_000L
    private val step = Step("work", "low_row", Block.MAIN, 2, reps = 8, rest = 60,
        load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bands"), instruction = "", purpose = "", perSide = true)
    private val gear = Equipment("bands", "Élastiques", LoadKind.BAND, bands = listOf("léger", "fort"), confirmed = true)
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun calibrationRequiresAnExplicitBandAndPreservesItsDraftAcrossPauseAndRestoration() {
        val pack = ContentPack.load()
        var source by mutableStateOf(SessionReducer.start("source", Plan("plan", "Élastique", "strength", listOf(step), calibration = true), wall))
        var writes = 0
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme {
            CompositionLocalProvider(LocalTrainingSource provides source, LocalTrainingSourceCurrent provides { it == source }) {
                TrainingLive2027(LiveSessions.scene(LiveInputs(source, pack.exercises.associateBy { it.id }, ProbeClock(wall, 1000, "boot"))),
                    TimerReader { SessionTime.remaining(it, BenchmarkClock(wall, 1000, "boot")).millis }, false,
                    { command ->
                        check(expectedTrainingSource(command) == source)
                        val action = when (command) {
                            is TrainingCommand.Act -> Action("action-${++writes}", source.id, command.kind, wall, 1000, "boot", target = command.target)
                            is TrainingCommand.Validate -> Action("action-${++writes}", source.id, ActionKind.VALIDATE, wall, 1000, "boot", command.result)
                            else -> error("Commande inattendue")
                        }
                        source = SessionReducer.apply(source, action)
                    }, {}, inventory = listOf(gear), now = { wall })
            }
        } }
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.onNodeWithTag("training-band-input").performScrollTo().performTextReplacement("fort")
        val oldValidate = requireNotNull(compose.onNodeWithTag("training-validate").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.onNodeWithTag("training-band-input").performScrollTo().performTextReplacement("léger")
        compose.runOnIdle { oldValidate() }
        assertTrue(source.actual.isEmpty())
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        compose.onNodeWithTag("training-band-input").performScrollTo().assertTextContains("léger")
        assertTrue(source.actual.isEmpty())
        tap("training-validate")
        val result = source.actual.single()
        assertEquals("léger", result.load.band)
        assertEquals(LoadKind.BAND, result.load.kind)
        assertNull(result.load.kg); assertNull(result.rir); assertNull(result.rpe); assertNull(result.realRest)
        assertTrue(result.perSide)
        assertEquals(step.load, source.plan.steps.single().load)
        assertEquals(Stage.REST, source.stage)
    }

    @Test fun correctingAnHistoricalBandUsesTheActualSourceEvenWithADifferentCurrentInventory() {
        val prescribed = step.copy(load = Load(LoadKind.BAND, equipment = "bands", band = "fort"))
        val result = requireNotNull(SetDraft.seed(prescribed, 1, null).build("actual", wall + 1000))
        var source by mutableStateOf(Session("source", Plan("plan", "Élastique", "strength", listOf(prescribed)), wall, null,
            stage = Stage.ABORTED, actual = listOf(result), finished = wall + 2000))
        var writes = 0
        compose.setContent { MaterialTheme {
            val frame = source
            val report = TrainingReports.of(frame, emptyMap(), DurationView.Unknown("origine inconnue"), ZoneId.of("Europe/Paris"))
            CompositionLocalProvider(LocalTrainingSource provides frame, LocalTrainingSourceCurrent provides { it == source }) {
                TrainingRecap2027(report, {}, {}, inventory = listOf(Equipment("bands", "Autre matériel", LoadKind.PAIR, values = listOf(12.5), confirmed = true)),
                    correction = { id -> frame.actual.find { it.id == id }?.let { SetDraft.correcting(prescribed, it) } },
                    saveCorrection = { revised, _ ->
                        source = SessionReducer.apply(source, Action("edit-${++writes}", source.id, ActionKind.EDIT_RESULT,
                            wall + 3000, 3000, "boot", revised, revised.id))
                    })
            }
        } }
        tap("training-correct-actual")
        compose.onNodeWithTag("training-correct-band-input").performScrollTo().assertTextContains("fort")
        compose.onNodeWithTag("training-correct-band-input").performTextReplacement("léger")
        assertEquals(0, writes)
        assertEquals(result, source.actual.single())
        tap("training-correct-save")
        assertEquals(1, writes)
        val revised = source.actual.single()
        assertEquals(result.copy(load = result.load.copy(band = "léger")), revised)
        assertEquals("fort", source.plan.steps.single().load.band)
        assertEquals(Stage.ABORTED, source.stage)
        assertEquals(wall + 2000, source.finished)
        assertNull(TrainingReports.loadVolume(revised))
        assertTrue(compose.onAllNodesWithText("léger", substring = true).fetchSemanticsNodes().isNotEmpty())
    }
}
