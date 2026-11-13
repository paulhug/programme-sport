package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.training.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only: real TrainingLive/reducer in bounded windows with explicit obstruction insets.
 * No claim of a device IME, hardware rotation, or Room transaction from this synthetic viewport test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingCompactViewportJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Memory(pair: Boolean = false) {
        val pack = ContentPack.load()
        val clock = BenchmarkClock(1800000000000, 1000, "SYNTHETIC-viewport")
        val load = if (pair) Load(LoadKind.PAIR, 12.0625, "dumbbells") else Load(LoadKind.BAR_TOTAL, 60.375, "bar20", 20.0)
        val step = Step("work", "bench", Block.MAIN, 2, reps = 8, rest = 90, load = load, perSide = pair, instruction = "", purpose = "")
        val inventory = listOf(if (pair) Equipment("dumbbells", "Haltères", LoadKind.PAIR, values = listOf(12.0625, 13.125, 14.5), confirmed = true)
            else Equipment("bar20", "Barre", LoadKind.BAR_TOTAL, values = listOf(20.0, 55.125, 60.375), tare = 20.0, confirmed = true))
        var session by mutableStateOf(SessionReducer.start("SYNTHETIC-viewport", Plan("plan", "Saisie et commandes", "strength", listOf(step)), clock.wall, clock))
        fun scene() = LiveSessions.scene(LiveInputs(session, pack.exercises.associateBy { it.id }, ProbeClock(clock.wall, clock.mono, clock.boot)))
        fun send(command: TrainingCommand) {
            check(expectedTrainingSource(command) == session)
            val kind = when (command) {
                is TrainingCommand.Act -> command.kind
                is TrainingCommand.Validate -> ActionKind.VALIDATE
                else -> error("Unsupported viewport fixture command")
            }
            val result = (command as? TrainingCommand.Validate)?.result
            session = SessionReducer.apply(session, Action("action-${session.actions.size}", session.id, kind,
                clock.wall, clock.mono, clock.boot, result, (command as? TrainingCommand.Act)?.target))
        }
    }
    private fun show(memory: Memory, height: State<Dp>, obstruction: State<Dp>, fontScale: Float, width: Dp): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale),
                LocalTrainingKeyboardInsets provides WindowInsets(bottom = obstruction.value),
                LocalTrainingSource provides memory.session, LocalTrainingSourceCurrent provides { it == memory.session }) {
                Box(Modifier.requiredSize(width, height.value).testTag("viewport-window")) {
                    TrainingLive2027(memory.scene(), TimerReader { SessionTime.remaining(it, memory.clock).millis }, false,
                        memory::send, {}, inventory = memory.inventory, now = { memory.clock.wall },
                        newId = { "set-${memory.session.actual.size + 1}" })
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(obstruction.value).testTag("viewport-obstruction"))
                }
            }
        } }
        compose.waitForIdle()
        return restoration
    }
    private fun fullyVisible(tag: String): SemanticsNodeInteraction {
        val node = compose.onNodeWithTag(tag)
        node.performScrollTo().assertIsDisplayed().assertIsEnabled()
        val bounds = node.getUnclippedBoundsInRoot()
        val window = compose.onNodeWithTag("viewport-window").getUnclippedBoundsInRoot()
        val obstruction = compose.onNodeWithTag("viewport-obstruction").getUnclippedBoundsInRoot()
        assertTrue("$tag top ${bounds.top} outside $window", bounds.top.value >= window.top.value - 1f)
        assertTrue("$tag bottom ${bounds.bottom} behind explicit obstruction ${obstruction.top}", bounds.bottom.value <= obstruction.top.value + 1f)
        assertTrue("$tag left outside viewport", bounds.left.value >= window.left.value - 1f)
        assertTrue("$tag right outside viewport", bounds.right.value <= window.right.value + 1f)
        assertTrue("$tag must keep a nonzero visible target", bounds.bottom.value - bounds.top.value > 0f)
        return node
    }
    private fun tap(tag: String) { fullyVisible(tag).performClick() }
    private fun untruncatedButton(tag: String) {
        val text = compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(" ") { it.text }
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, substring = false, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        assertTrue("$tag must expose its rendered full label", results.isNotEmpty())
        results.forEach { assertFalse("$tag truncated: $text size=${it.size} paragraph=${it.multiParagraph.width}x${it.multiParagraph.height}", it.hasVisualOverflow) }
    }

    @Test fun largeTextObstructedViewportCanScrollFieldsFullDeclarationReadyAndFinishAndKeepsDraftAcrossFocusAndRestoration() {
        val memory = Memory()
        val height = mutableStateOf(560.dp)
        val obstruction = mutableStateOf(220.dp)
        val restoration = show(memory, height, obstruction, 2f, 320.dp)
        fullyVisible("training-load-input").performClick().performTextReplacement("55,125")
        tap("training-phrase-open")
        fullyVisible("training-phrase-input").performClick().performTextReplacement("7 répétitions, RPE 7,5")
        assertTrue(memory.session.actual.isEmpty())
        // Move between actual decimal/text fields and a different explicit obstruction/window. No OS keyboard assertion.
        compose.runOnIdle { height.value = 480.dp; obstruction.value = 160.dp }
        restoration.emulateSavedInstanceStateRestore()
        fullyVisible("training-phrase-input").assertTextContains("7 répétitions, RPE 7,5")
        fullyVisible("training-load-input").assertTextContains("55,125")
        assertTrue(memory.session.actual.isEmpty())
        tap("training-phrase-apply")
        fullyVisible("training-validate").assertTextContains("55,125", substring = true).assertTextContains("RPE 7,5", substring = true)
        untruncatedButton("training-validate")
        tap("training-validate")
        assertEquals(1, memory.session.actual.size)
        val actual = memory.session.actual.single()
        assertEquals(7, actual.reps); assertEquals(55.125, actual.load.kg!!, 0.0)
        assertEquals(LoadKind.BAR_TOTAL, actual.load.kind); assertEquals(20.0, actual.load.tare!!, 0.0)
        assertEquals(7.5, actual.rpe!!, 0.0)
        assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.realRest)
        fullyVisible("training-ready")
        untruncatedButton("training-ready")
        tap("training-ready")
        assertEquals(Stage.WORK, memory.session.stage)
        assertEquals(listOf(actual), memory.session.actual)
        tap("training-finish")
        fullyVisible("training-finish-confirm")
        untruncatedButton("training-finish-confirm")
        // The complete confirmation can span the scroll; its final action still fits above the obstruction.
        tap("training-finish-confirm")
        assertEquals(Stage.ABORTED, memory.session.stage)
        assertEquals(listOf(actual), memory.session.actual)
        assertEquals(memory.step, memory.session.plan.steps.single())
    }

    @Test fun comfortableViewportKeepsTheActionStickyAndPerHandPrecisionSurvivesScrollingAndExplicitEntry() {
        val memory = Memory(pair = true)
        val obstruction = mutableStateOf(0.dp)
        show(memory, mutableStateOf(780.dp), obstruction, 1f, 400.dp)
        val before = compose.onNodeWithTag("training-validate").getUnclippedBoundsInRoot()
        fullyVisible("training-load-input").performClick().performTextReplacement("13,125")
        tap("training-effort-mode-rpe"); tap("training-rpe-8")
        val after = compose.onNodeWithTag("training-validate").getUnclippedBoundsInRoot()
        assertEquals(before.bottom.value, after.bottom.value, 1f)
        compose.onNodeWithTag("training-validate").assertIsDisplayed().assertIsEnabled()
        untruncatedButton("training-validate")
        val oldStickyValidate = compose.onNodeWithTag("training-validate").captureApplicationClick()
        compose.runOnIdle { obstruction.value = 220.dp }
        compose.waitForIdle()
        fullyVisible("training-load-input").assertTextContains("13,125")
        compose.runOnIdle { oldStickyValidate() }
        assertTrue(memory.session.actual.isEmpty()) // Moving the footer must retire its previous control, even with unchanged session/draft.
        fullyVisible("training-validate")
        untruncatedButton("training-validate")
        tap("training-validate")
        val actual = memory.session.actual.single()
        assertEquals(Load(LoadKind.PAIR, 13.125, "dumbbells"), actual.load)
        assertTrue(actual.perSide)
        assertEquals(8.0, actual.rpe!!, 0.0)
        assertNull(actual.rir); assertNull(actual.realRest); assertNull(actual.seconds)
        assertEquals(memory.step.load, memory.session.plan.steps.single().load)
    }
}
