package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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

/** Actual Compose widgets at 360 dp / 200%; synthetic reducer data, no physical/Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp-mdpi", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LargeText2027IntegrationTest {
    @get:Rule val compose = createComposeRule()
    private val t0 = 1_791_540_000_000L
    private val exercises = mapOf("bench" to Exercise("bench", "Développé couché", "Développé couché", emptyList(),
        "strength", emptySet(), emptyMap(), emptyMap(), emptySet(),
        Technique("Installation", "Exécution contrôlée de démonstration.", "", "", "", "", "")))
    private val baseline = DoseReference(4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150)
    private val plan = Plan("large-demo", "Haut du corps de démonstration", "strength", listOf(
        Step("b", "bench", Block.MAIN, 3, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150,
            instruction = "Consigne de démonstration.", purpose = "Démonstration", adjustment =
                PrescriptionAdjustment("return", "Reprise · étape 2/3, cible 80 %…", listOf("a0"), baseline, "a0", 2, 18, 80)),
    ))

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes, content = content)
        }
    }

    private fun assertTextFits(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        assertTrue("A measured text layout exists", layouts.isNotEmpty())
        assertTrue("The text is fully laid out at 200%", layouts.none { it.hasVisualOverflow })
    }

    @Test fun previewKeepsTheRealReferenceAndStartReachableAtTwoHundredPercent() {
        var starts = 0
        show {
            TrainingPreview2027(PlanPreviews.of(plan, exercises, ZoneId.of("Europe/Paris")) { if (it == "a0") 1_790_150_400_000L else null },
                busy = false, error = null, onStart = { starts++ }, onDismiss = {}, openExercise = {})
        }
        assertTextFits("Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant.")
        assertTextFits("4 → 3 séries depuis le 23 septembre.")
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, starts) }
    }

    @Test fun liveSessionKeepsValidationAndHonestFinishReachableAtTwoHundredPercent() {
        var session by mutableStateOf(SessionReducer.start("large-session", plan, t0))
        val sent = mutableListOf<TrainingCommand>()
        fun send(command: TrainingCommand) {
            sent += command
            val id = "action-${sent.size}"
            val action = when (command) {
                is TrainingCommand.Act -> Action(id, session.id, command.kind, t0, 10_000, "fixture", target = command.target)
                is TrainingCommand.Validate -> Action(id, session.id, ActionKind.VALIDATE, t0, 10_000, "fixture", command.result)
                is TrainingCommand.Correct -> Action(id, session.id, ActionKind.EDIT_RESULT, t0, 10_000, "fixture", command.result, command.result.id)
                is TrainingCommand.UndoEdit -> Action(id, session.id, ActionKind.UNDO_PLAN_EDIT, t0, 10_000, "fixture")
            }
            session = SessionReducer.apply(session, action)
        }
        show {
            TrainingLive2027(LiveSessions.scene(LiveInputs(session, exercises, ProbeClock(t0, 10_000, "fixture"))),
                TimerReader { it.seconds * 1000L }, busy = false, send = ::send, openExercise = {},
                newId = { "set-${session.actual.size + 1}" }, now = { t0 })
        }
        compose.onNodeWithTag("training-set-ordinal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("training-validate").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, session.actual.size); assertEquals("b", session.actual.single().step) }
        compose.onNodeWithTag("training-finish").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("training-finish-body", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("training-finish-confirm").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { assertNotNull(session.finished); assertEquals(1, session.actual.size) }
    }

    @Test fun prototypeKeepsItsViewAndPhaseActionsReachableAtTwoHundredPercent() {
        var painted = 0
        val painter = Scene3DPainter { _, _ -> painted++ }
        show {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Movement3DEntry2027("bench", reducedMotion = true, painter = painter)
            }
        }
        compose.onAllNodesWithTag("m3d").assertCountEquals(0)
        compose.runOnIdle { assertEquals(0, painted) }
        compose.onNodeWithTag("m3d-toggle").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("m3d-view-top").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("m3d-view-label", useUnmergedTree = true).assertTextEquals("Dessus")
        compose.onNodeWithTag("m3d-phase-0").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("m3d-play").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("m3d-toggle").performScrollTo().performClick()
        compose.onAllNodesWithTag("m3d").assertCountEquals(0)
    }
}
