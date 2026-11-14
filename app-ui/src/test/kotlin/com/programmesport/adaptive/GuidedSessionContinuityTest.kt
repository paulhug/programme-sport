package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuidedSessionContinuityTest {
    @get:Rule val compose = createComposeRule()
    private val step = Step("same-step", "pushup", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Démonstration", purpose = "Continuité")
    private val plan = Plan("same-plan", "Séance synthétique", "strength", listOf(step))
    private val exercise = Exercise("pushup", "Pompes", "Pompes", emptyList(), "strength", emptySet(),
        emptyMap(), emptyMap(), emptySet(), Technique("", "", "", "", "", "", ""))
    private val exercises = listOf(exercise, ContentPack.load().exercises.single { it.id == "swim_freestyle" }).associateBy { it.id }

    private inner class Memory(private val sessionPlan: Plan = plan) {
        var wall by mutableLongStateOf(T0)
        var mono by mutableLongStateOf(1_000)
        var session by mutableStateOf(start("first"))
        var refuseCorrection = false
        var busy by mutableStateOf(false)
        private var action = 0
        fun clock() = BenchmarkClock(wall, mono, "synthetic-boot")
        fun start(id: String) = SessionReducer.start(id, sessionPlan, wall, clock())
        fun advance(seconds: Int) { wall += seconds * 1_000L; mono += seconds * 1_000L }
        fun send(command: TrainingCommand) {
            if (command is TrainingCommand.Correct && refuseCorrection) return
            val next = when (command) {
                is TrainingCommand.Act -> Action("action-${++action}", session.id, command.kind, wall, mono, "synthetic-boot", target = command.target)
                is TrainingCommand.Validate -> Action("action-${++action}", session.id, ActionKind.VALIDATE, wall, mono, "synthetic-boot", command.result)
                is TrainingCommand.Correct -> Action("action-${++action}", session.id, ActionKind.EDIT_RESULT, wall, mono,
                    "synthetic-boot", command.result, command.result.id)
                else -> error("Commande inattendue dans ce parcours")
            }
            session = SessionReducer.apply(session, next)
        }
    }

    private fun show(memory: Memory, withGuide: Boolean = false): StateRestorationTester = StateRestorationTester(compose).also { tester ->
        val pack = if (withGuide) ContentPack.load().copy(exercises = exercises.values.toList()) else null
        tester.setContent {
            MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                val session = memory.session
                val guidance = remember(session, pack) { pack?.let { LiveStepGuidance.of(it, session) }.orEmpty() }
                CompositionLocalProvider(LocalLiveStepGuidance provides { id -> guidance[id] }) {
                TrainingLive2027(LiveSessions.scene(LiveInputs(session, exercises, ProbeClock(memory.wall, memory.mono, "synthetic-boot"))),
                    TimerReader { SessionTime.remaining(it, memory.clock()).millis }, memory.busy, memory::send, {},
                    correction = { id -> memory.session.actual.singleOrNull { it.id == id }?.let { result ->
                        memory.session.plan.steps.singleOrNull { it.id == result.step }?.let { SetDraft.correcting(it, result) }
                    } },
                    newId = { "set-${session.actual.size + 1}" }, now = { memory.wall })
                }
            }
        }
    }

    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun anUnvalidatedSetCannotLeakIntoAnotherSessionUsingTheSamePlan() {
        val memory = Memory(); show(memory)
        tap("training-reps-plus")
        val previous = memory.session
        compose.runOnIdle { memory.session = memory.start("second") }
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("8")
        assertTrue(previous.actual.isEmpty())
        compose.onNodeWithTag("training-validate").performClick()
        assertEquals("second", memory.session.id)
        assertEquals(8, memory.session.actual.single().reps)
        assertTrue(previous.actual.isEmpty())
    }

    @Test fun skippingAPrerequisiteShowsBlockedWorkAndLetsTheUserInspectAndExplicitlyRestoreItsSource() {
        val warm = step.copy(id = "warm", block = Block.WARMUP, sets = 1, reps = 5, rest = 0)
        val work = step.copy(dependsOn = setOf(warm.id))
        val memory = Memory(plan.copy(steps = listOf(work, warm)))
        show(memory, withGuide = true)
        assertEquals(warm.id, memory.session.current)
        tap("training-skip")
        compose.onNodeWithTag("training-waiting").assertExists()
        assertTrue(memory.session.actual.isEmpty())
        assertFalse(work.id in memory.session.done)
        tap("training-waiting-prerequisite-${warm.id}")
        compose.onNodeWithTag("training-step-detail").assertExists()
        tap("training-reset-step-${warm.id}")
        tap("training-reset-step-confirm")
        assertEquals(warm.id, memory.session.current)
        assertTrue(memory.session.actual.isEmpty())
        tap("training-ready")
        tap("training-validate")
        assertEquals(warm.id, memory.session.actual.single().step)
        tap("training-ready")
        assertEquals(work.id, memory.session.current)
        assertEquals(Stage.WORK, memory.session.stage)
        assertEquals(1, memory.session.actual.size)
        assertFalse(work.id in memory.session.done)
    }

    @Test fun aTimedRepetitionCountStartsEmptyAndRecordsOnlyTheExplicitCountAcrossRecreation() {
        val timed = plan.copy(steps = listOf(step.copy(reps = null, seconds = 180)))
        val memory = Memory(timed)
        val restoration = show(memory, withGuide = true)
        val input = compose.onNodeWithTag("training-optional-reps")
        input.performScrollTo().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,
            androidx.compose.ui.text.AnnotatedString("")))
        assertTrue(memory.session.actual.isEmpty())
        input.performTextReplacement("0")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(memory.session.actual.isEmpty())
        input.performTextReplacement("96")
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        compose.onNodeWithTag("training-optional-reps").performScrollTo().assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("96")))
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-validate").performClick()
        val counted = memory.session.actual.single()
        assertEquals(96, counted.reps)
        assertEquals(180, counted.seconds)
        assertNull(counted.rpe)
        assertNull(counted.rir)
        compose.runOnIdle { memory.session = memory.start("not-counted") }
        compose.onNodeWithTag("training-optional-reps").performScrollTo().assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithTag("training-validate").performClick()
        assertNull(memory.session.actual.single().reps)
        assertEquals(180, memory.session.actual.single().seconds)
        assertEquals(96, counted.reps)
    }

    @Test fun aPausedDraftSurvivesRecreationWithItsEffortUntilExplicitValidation() {
        val memory = Memory(); val restoration = show(memory)
        tap("training-reps-plus")
        tap("training-effort-mode-rpe")
        tap("training-rpe-9")
        tap("training-pause")
        val paused = memory.session
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(paused, memory.session)
        compose.onNodeWithTag("training-resume").performClick()
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("9")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-validate").performClick()
        assertEquals(9, memory.session.actual.single().reps)
        assertEquals(9.0, memory.session.actual.single().rpe!!, 0.0)
        assertNull(memory.session.actual.single().rir)
    }

    @Test fun anUnappliedQuickPhraseSurvivesPauseAndRecreationWithoutBecomingAResult() {
        val loaded = plan.copy(steps = listOf(step.copy(load = Load(LoadKind.OBJECT, 60.0, "object"))))
        val memory = Memory(loaded); val restoration = show(memory)
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextInput("12 à 55,5")
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-resume").performClick()
        compose.onNodeWithTag("training-phrase-input").performScrollTo().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("12 à 55,5")))
        assertTrue(memory.session.actual.isEmpty())
        tap("training-phrase-apply")
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-validate").performClick()
        assertEquals(12, memory.session.actual.single().reps)
        assertEquals(55.5, memory.session.actual.single().load.kg!!, 0.0)
    }

    @Test fun anAmbiguousQuickPhraseCannotValidateThePreviousDraftEvenAfterClosingAndRecreation() {
        val memory = Memory()
        val restoration = show(memory)
        tap("training-reps-plus")
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextInput("8 ou 12 répétitions")
        compose.onNodeWithTag("training-phrase-refused").assertExists()
        compose.onNodeWithTag("training-phrase-apply").assertIsNotEnabled()
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(memory.session.actual.isEmpty())
        tap("training-phrase-open") // Replier ne vaut pas abandonner cette saisie.
        compose.onNodeWithTag("training-phrase-input").assertDoesNotExist()
        compose.onNodeWithTag("training-phrase-pending").assertExists()
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(memory.session.actual.isEmpty())
        tap("training-phrase-open")
        tap("training-phrase-discard")
        compose.onNodeWithTag("training-phrase-pending").assertDoesNotExist()
        compose.onNodeWithTag("training-validate").assertIsEnabled().performClick()
        assertEquals(9, memory.session.actual.single().reps)
    }

    @Test fun evenARecognizedQuickPhraseMustBeReportedBeforeTheSetCanBeValidated() {
        val memory = Memory()
        show(memory)
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextInput("12 répétitions")
        compose.onNodeWithTag("training-phrase-preview").assertExists()
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        assertTrue(memory.session.actual.isEmpty())
        tap("training-phrase-apply")
        compose.onNodeWithTag("training-phrase-pending").assertDoesNotExist()
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-validate").assertIsEnabled().performClick()
        assertEquals(12, memory.session.actual.single().reps)
    }

    @Test fun aDecimalLoadBeingTypedSurvivesPauseAndRecreationAsEntered() {
        val loaded = plan.copy(steps = listOf(step.copy(load = Load(LoadKind.OBJECT, 60.0, "object"))))
        val memory = Memory(loaded); val restoration = show(memory)
        compose.onNodeWithTag("training-load-input").performScrollTo().performTextReplacement("55,")
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-resume").performClick()
        compose.onNodeWithTag("training-load-input").performScrollTo().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("55,")))
        assertTrue(memory.session.actual.isEmpty())
        compose.onNodeWithTag("training-load-input").performTextReplacement("55,5")
        compose.onNodeWithTag("training-validate").performClick()
        assertEquals(55.5, memory.session.actual.single().load.kg!!, 0.0)
    }

    @Test fun anOptionalMeasuredDistanceKeepsItsRawDraftAndNeverComesFromTheTimerOrBusyDetails() {
        val timed = plan.copy(steps = listOf(step.copy(exercise = "swim_freestyle", reps = null, seconds = 120)))
        val memory = Memory(timed)
        val restoration = show(memory)
        tap("training-more")
        tap("training-distance-add")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        compose.onNodeWithTag("training-measured-distance").performScrollTo().performTextReplacement("25,")
        tap("training-pause")
        restoration.emulateSavedInstanceStateRestore()
        tap("training-resume")
        tap("training-more")
        compose.onNodeWithTag("training-measured-distance").performScrollTo().assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("25,")))
        compose.runOnIdle { memory.busy = true }
        compose.onNodeWithTag("training-measured-distance").assertIsNotEnabled()
        compose.onNodeWithTag("training-technique-false").assertIsNotEnabled()
        compose.onNodeWithTag("training-context-illness").assertIsNotEnabled()
        compose.onNodeWithTag("training-real-rest-plus").assertIsNotEnabled()
        assertTrue(memory.session.actual.isEmpty())
        compose.runOnIdle { memory.busy = false }
        compose.onNodeWithTag("training-measured-distance").performScrollTo().performTextReplacement("")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        tap("training-distance-remove")
        tap("training-timer-start")
        compose.runOnIdle { memory.advance(120) }
        assertTrue(memory.session.actual.isEmpty())
        tap("training-validate")
        val recorded = memory.session.actual.single()
        assertEquals(120, recorded.seconds)
        assertNull(recorded.distanceM)
        assertNull(recorded.rir)
        assertNull(recorded.rpe)
        assertNull(recorded.techniqueOk)
        assertNull(recorded.realRest)
    }

    @Test fun restKeepsItsMeasuredOriginAcrossRecreationAndPauseNeverCompletesASet() {
        val memory = Memory(); val restoration = show(memory)
        compose.onNodeWithTag("training-validate").performClick()
        val recorded = memory.session.actual.single()
        compose.runOnIdle { memory.advance(30) }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-rest-timer-value", useUnmergedTree = true).assertTextEquals("0:30")
        tap("training-pause")
        compose.runOnIdle { memory.advance(100) }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-resume").performClick()
        compose.onNodeWithTag("training-rest-timer-value", useUnmergedTree = true).assertTextEquals("0:30")
        compose.runOnIdle { memory.advance(30) }
        compose.onNodeWithTag("training-rest-state").assertTextContains("Repos prévu terminé", substring = true)
        assertEquals(Stage.REST, memory.session.stage)
        assertEquals(listOf(recorded), memory.session.actual)
        compose.onNodeWithTag("training-ready").performClick()
        assertEquals(Stage.WORK, memory.session.stage)
        assertEquals(listOf(recorded), memory.session.actual)
    }

    @Test fun correctionSurvivesRecreationAndARefusedSaveKeepsTheDraftOpen() {
        val original = SetResult("record", step.id, step.exercise, step.block, 1, T0 + 1_000,
            Load(LoadKind.BODYWEIGHT), reps = 8)
        var session by mutableStateOf(SessionReducer.start("closed", plan, T0).copy(
            actual = listOf(original), stage = Stage.ABORTED, finished = T0 + 2_000))
        var attempts = 0
        var busy by mutableStateOf(false)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                TrainingRecap2027(TrainingReports.of(session, exercises, DurationView.Elapsed(2_000), ZoneId.of("Europe/Paris")), {}, {},
                    correction = { SetDraft.correcting(step, session.actual.single()) }, busy = busy,
                    saveCorrection = { result, saved ->
                        attempts++
                        if (attempts == 1) busy = true
                        if (attempts > 1) {
                            session = SessionReducer.apply(session, Action("correction", session.id, ActionKind.EDIT_RESULT,
                                T0 + 3_000, 4_000, "synthetic-boot", result, result.id))
                            saved()
                        }
                    })
            }
        }
        tap("training-correct-record")
        tap("training-correct-reps-plus")
        tap("training-correct-effort-mode-rpe")
        tap("training-correct-rpe-9")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        tap("training-correct-save")
        assertEquals(listOf(original), session.actual)
        compose.onNodeWithTag("training-correction").assertExists()
        compose.onNodeWithTag("training-correct-reps-plus").assertIsNotEnabled()
        compose.onNodeWithTag("training-correct-rpe-9").assertIsNotEnabled()
        compose.runOnIdle { busy = false } // The attempted write was refused; the original record remains.
        tap("training-correct-save")
        compose.onNodeWithTag("training-correction").assertDoesNotExist()
        val corrected = session.actual.single()
        assertEquals(original.id, corrected.id)
        assertEquals(original.at, corrected.at)
        assertEquals(9, corrected.reps)
        assertEquals(9.0, corrected.rpe!!, 0.0)
        assertNull(corrected.rir)
    }

    @Test fun aLiveCorrectionClosesOnlyAfterItsCanonicalWriteAndSurvivesARefusalAndRecreation() {
        val memory = Memory()
        val restoration = show(memory)
        tap("training-validate")
        val original = memory.session.actual.single()
        val restTimer = memory.session.timer
        tap("training-rail-${step.id}")
        tap("training-live-correct-${original.id}")
        tap("training-correct-reps-plus")
        tap("training-correct-effort-mode-rpe")
        tap("training-correct-rpe-9")
        compose.runOnIdle { memory.refuseCorrection = true }
        tap("training-correct-save")
        compose.onNodeWithTag("training-correction").assertExists()
        assertEquals(listOf(original), memory.session.actual)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        assertEquals(restTimer, memory.session.timer)
        compose.runOnIdle { memory.refuseCorrection = false }
        tap("training-correct-save")
        compose.onNodeWithTag("training-correction").assertDoesNotExist()
        val corrected = memory.session.actual.single()
        assertEquals(original.id, corrected.id)
        assertEquals(original.at, corrected.at)
        assertEquals(9, corrected.reps)
        assertEquals(9.0, corrected.rpe!!, 0.0)
        assertEquals(restTimer, memory.session.timer)
        assertEquals(Stage.REST, memory.session.stage)
    }

    @Test fun aPublishedCompetingCorrectionKeepsTheLiveDraftAndRequiresExplicitReloadAfterRecreation() {
        val memory = Memory()
        val restoration = show(memory)
        tap("training-validate")
        val original = memory.session.actual.single()
        val timer = memory.session.timer
        tap("training-rail-${step.id}")
        tap("training-live-correct-${original.id}")
        tap("training-correct-reps-plus")
        compose.runOnIdle { memory.refuseCorrection = true }
        tap("training-correct-save") // L'envoi de 9 est refusé, puis le brouillon évolue à 10.
        tap("training-correct-reps-plus")
        compose.runOnIdle {
            memory.session = SessionReducer.apply(memory.session, Action("competing-correction", memory.session.id,
                ActionKind.EDIT_RESULT, memory.wall, memory.mono, "synthetic-boot", original.copy(reps = 9), original.id))
        }
        compose.onNodeWithTag("training-correction-conflict").assertExists()
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("10")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-correction-conflict").assertExists()
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("10")
        compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
        assertEquals(9, memory.session.actual.single().reps)
        assertEquals(timer, memory.session.timer)
        tap("training-correction-reload")
        compose.onNodeWithTag("training-correction-conflict").assertDoesNotExist()
        compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        assertEquals(9, memory.session.actual.single().reps)
        compose.runOnIdle { memory.refuseCorrection = false }
        tap("training-correct-reps-plus")
        tap("training-correct-save")
        compose.onNodeWithTag("training-correction").assertDoesNotExist()
        assertEquals(10, memory.session.actual.single().reps)
        assertEquals(original.id, memory.session.actual.single().id)
        assertEquals(original.at, memory.session.actual.single().at)
        assertEquals(timer, memory.session.timer)
    }

    @Test fun aCorrectionCommittedAfterRecreationClosesOnlyWhenTheJournalShowsIt() {
        val original = SetResult("record", step.id, step.exercise, step.block, 1, T0 + 1_000,
            Load(LoadKind.BODYWEIGHT), reps = 8)
        var session by mutableStateOf(SessionReducer.start("closed", plan, T0).copy(
            actual = listOf(original), stage = Stage.ABORTED, finished = T0 + 2_000))
        var pending: SetResult? = null
        var oldCallback: (() -> Unit)? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                TrainingRecap2027(TrainingReports.of(session, exercises, DurationView.Elapsed(2_000), ZoneId.of("Europe/Paris")), {}, {},
                    correction = { SetDraft.correcting(step, session.actual.single()) },
                    saveCorrection = { result, saved -> pending = result; oldCallback = saved })
            }
        }
        tap("training-correct-record")
        tap("training-correct-reps-plus")
        tap("training-correct-save")
        assertEquals(listOf(original), session.actual)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("training-correction").assertExists()
        assertEquals(listOf(original), session.actual)
        compose.runOnIdle {
            val result = requireNotNull(pending)
            session = SessionReducer.apply(session, Action("delayed-correction", session.id, ActionKind.EDIT_RESULT,
                T0 + 3_000, 4_000, "synthetic-boot", result, result.id))
            oldCallback?.invoke()
        }
        compose.onNodeWithTag("training-correction").assertDoesNotExist()
        assertEquals(original.id, session.actual.single().id)
        assertEquals(original.at, session.actual.single().at)
        assertEquals(9, session.actual.single().reps)
    }

    private companion object { const val T0 = 1_800_000_000_000L }
}
