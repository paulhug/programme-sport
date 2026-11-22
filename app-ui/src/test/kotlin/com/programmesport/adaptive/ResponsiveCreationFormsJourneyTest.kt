package com.programmesport.adaptive

import android.view.inspector.WindowInspector
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Real forms and explicit confirmation, with synthetic Android IME insets.
 * Tests layout and accessibility semantics; this is not a physical Samsung/TalkBack qualification.
 */
abstract class ResponsiveCreationFormsJourney {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private data class KeyboardViewport(val rootHeight: Int, val bottom: Int, val density: Float)
    private fun showSyntheticKeyboard(): KeyboardViewport {
        var viewport: KeyboardViewport? = null
        compose.runOnIdle {
            val roots = WindowInspector.getGlobalWindowViews()
            assertTrue("The actual form dialog must own an Android window", roots.size >= 2)
            val dialogRoot = roots.last()
            val density = dialogRoot.resources.displayMetrics.density
            val bottom = (280 * density).toInt()
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, bottom))
                .setVisible(WindowInsetsCompat.Type.ime(), true).build()
            roots.forEach { ViewCompat.dispatchApplyWindowInsets(it, insets) }
            viewport = KeyboardViewport(dialogRoot.height, bottom, density)
        }
        compose.waitForIdle()
        return requireNotNull(viewport)
    }
    private fun aboveKeyboard(node: SemanticsNodeInteraction, viewport: KeyboardViewport) {
        node.performScrollTo().assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("The complete command must remain above the injected keyboard", bounds.bottom.value * viewport.density <= viewport.rootHeight - viewport.bottom + 2)
        assertTrue("The command must have a complete touch target", (bounds.bottom - bounds.top).value >= 48)
    }
    @Test fun measuredGoalCanBeCorrectedAfterAnAnnouncedErrorAndExplicitlySavedAboveTheKeyboard() {
        val deadline = Instant.parse("2027-03-20T12:34:56.789Z").toEpochMilli()
        val source = Goal("synthetic-responsive-goal", "SYNTHETIC objectif", null, "weight", 83.0, "kg", 2.0, deadline,
            GoalStatus.PAUSED, 100, 200, lowerIsBetter = true, notes = "SYNTHETIC metadata", programId = "synthetic-program")
        var saved: Goal? = null
        compose.setContent { MaterialTheme { GoalForm(source, pack, {}) { saved = it } } }
        val target = compose.onNodeWithText("Cible chiffrée · facultatif")
        target.performScrollTo().performClick().performTextReplacement("incorrect")
        val keyboard = showSyntheticKeyboard()
        val submit = compose.onNodeWithText("Enregistrer l’objectif")
        aboveKeyboard(submit, keyboard)
        submit.performClick()
        assertNull(saved)
        val error = compose.onNodeWithTag("goal-form-error").performScrollTo().assertIsDisplayed()
        assertEquals(LiveRegionMode.Polite, error.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        target.performScrollTo().performClick().performTextReplacement("84")
        target.performImeAction()
        target.assertIsNotFocused()
        assertNull(saved) // IME Done is never a durable confirmation.
        aboveKeyboard(submit, showSyntheticKeyboard())
        submit.performClick()
        val result = requireNotNull(saved)
        assertEquals(84.0, result.target!!, 0.0)
        assertEquals(source.id, result.id)
        assertEquals(source.deadline, result.deadline)
        assertEquals(source.priority, result.priority, 0.0)
        assertEquals(source.programId, result.programId)
        assertEquals(source.notes, result.notes)
        assertNull(result.baseline)
    }
    @Test fun exerciseGoalMenusHaveTheirOwnLabelsAndDoNotTurnKeyboardCompletionIntoASave() {
        val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, Load(LoadKind.BODYWEIGHT))
        val source = Goal("synthetic-responsive-exercise", "SYNTHETIC tractions", "strength", "exercise_pullup_reps", 15.0,
            GoalMeasure.REPS.unit, 2.0, null, GoalStatus.PAUSED, 100, 200, exerciseTarget = spec, lowerIsBetter = false)
        var saved: Goal? = null
        compose.setContent { MaterialTheme { ExerciseGoalForm(source, pack, pack.equipment, {}) { saved = it } } }
        val target = compose.onNodeWithText("Cible · répétitions")
        target.performScrollTo().performClick().performTextReplacement("18")
        showSyntheticKeyboard()
        target.performImeAction()
        target.assertIsNotFocused()
        assertNull(saved)
        compose.onNodeWithContentDescription("Performance suivie : ${GoalMeasure.REPS.label}").performScrollTo().performClick()
        compose.onNodeWithText(GoalMeasure.SECONDS.label).performClick()
        assertEquals("", compose.onNodeWithText("Cible · ${GoalMeasure.SECONDS.unit}").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertNull(saved)
        compose.onNodeWithContentDescription("Performance suivie : ${GoalMeasure.SECONDS.label}").performScrollTo().performClick()
        compose.onNodeWithText(GoalMeasure.REPS.label).performClick()
        target.performScrollTo().assertTextContains("18")
        val submit = compose.onNodeWithText("Enregistrer l’objectif")
        aboveKeyboard(submit, showSyntheticKeyboard())
        submit.performClick()
        val result = requireNotNull(saved)
        assertEquals(source.id, result.id)
        assertEquals(18.0, result.target!!, 0.0)
        assertEquals(spec, result.exerciseTarget)
        assertEquals(source.priority, result.priority, 0.0)
        assertNull(result.baseline)
        assertNull(result.baselineAt)
    }
    @Test fun planningTimeFocusAndAccessibleOffsetChoiceNeverPrepareAMoveBeforeTheExplicitReview() {
        val plan = pack.templates.first { it.id == "foundation" }
        val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
        val source = Activity("synthetic-responsive-move", plan.sport, now + 86_400_000, "Europe/Paris",
            sources = emptyList(), targets = plan.steps, state = ActivityState.PLANNED)
        var draft by mutableStateOf(PlannedWorkoutMoveDraft(source, "2027-10-31", "02:30", "Europe/Paris"))
        var reviewed: Long? = null
        compose.setContent { MaterialTheme {
            FormDialog("Déplacement de la séance", {}) {
                PlannedWorkoutMoveSheet(draft, now, false, { draft = it }, { reviewed = it }, {})
            }
        } }
        compose.onNodeWithTag("planning-workout-date").performScrollTo().performClick().performImeAction()
        compose.onNodeWithTag("planning-workout-time").assertIsFocused()
        showSyntheticKeyboard()
        val time = compose.onNodeWithTag("planning-workout-time")
        time.performImeAction()
        time.assertIsNotFocused()
        assertNull(reviewed)
        val review = compose.onNodeWithTag("planning-workout-review")
        review.performScrollTo().assertIsNotEnabled()
        val later = compose.onNodeWithContentDescription("Décalage UTC+01:00")
        later.performScrollTo().assertIsDisplayed()
        assertEquals(Role.RadioButton, later.fetchSemanticsNode().config[SemanticsProperties.Role])
        later.performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(later.fetchSemanticsNode().config[SemanticsProperties.Selected])
        assertNull(reviewed)
        aboveKeyboard(review, showSyntheticKeyboard())
        review.assertIsEnabled().performClick()
        assertEquals(Instant.parse("2027-10-31T01:30:00Z").toEpochMilli(), reviewed)
        assertEquals(source, draft.expected)
    }

}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", fontScale = 2f, application = TestSportApplication::class)
class ResponsiveCreationFormsJourneyTest : ResponsiveCreationFormsJourney()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", fontScale = 2f, application = TestSportApplication::class)
class ResponsiveCreationFormsS21JourneyTest : ResponsiveCreationFormsJourney()
