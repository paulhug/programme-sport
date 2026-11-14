package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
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
class LiveBudgetJourneyTest {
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
    private fun start(multi: Boolean = false): Session {
        val model = vm()
        val foundation = model.pack.templates.single { it.id == "foundation" }
        val warm = foundation.steps.first { it.block == Block.WARMUP }
        val current = foundation.steps.single { it.exercise == "wall_pushup" }.let { if (multi) it.copy(rest = 90) else it }
        val future = foundation.steps.single { it.exercise == "squat" }.copy(sets = 4).let { if (multi) it.copy(reps = 20, rest = 120) else it }
        val cool = foundation.steps.last { it.block == Block.COOLDOWN }
        val extra = foundation.steps.single { it.exercise == "bridge" }.copy(sets = 4, reps = 20, rest = 120)
        val plan = foundation.copy(id = "SYNTHETIC-live-budget-plan", steps = if (multi) listOf(warm, current, future, extra, cool) else listOf(warm, current, future, cool))
        val clock = model.activeSession.runtime.clock.now()
        val session = SessionReducer.start("SYNTHETIC-live-budget", plan, clock.wall, clock).copy(
            current = current.id, stage = Stage.WORK, done = setOf(warm.id))
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.start(session, Decision("SYNTHETIC-live-budget-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(session.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance réelle disponible", 30_000) { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") }
        return session
    }
    private fun calculate(minutes: String = "6") {
        tap("training-budget-open")
        compose.onNodeWithTag("live-budget-minutes").performScrollTo().performTextReplacement(minutes)
        // Aucun sens n'est choisi implicitement pour les six minutes.
        compose.onNodeWithTag("live-budget-calculate").assertIsNotEnabled()
        tap("live-budget-remaining")
        tap("live-budget-calculate")
        compose.awaitOrDump("réduction calculée", 30_000) { has("live-budget-review") }
    }

    @Test fun shorteningRequiresAnExplicitBasisReviewAndApplyAndKeepsTheCurrentDraftUntilValidation() {
        val original = start()
        val model = vm()
        tap("training-reps-plus")
        tap("training-effort-mode-rpe")
        tap("training-rpe-9")
        val entries = compose.repositoryFixture { model.repo.backup().entries }
        calculate()
        assertEquals(original, model.state.value.live)
        assertEquals(entries, compose.repositoryFixture { model.repo.backup().entries })
        tap("live-budget-review")
        compose.awaitOrDump("revue canonique", 30_000) { has("live-budget-apply") && !model.busy.value }
        assertEquals(entries, compose.repositoryFixture { model.repo.backup().entries })
        tap("live-budget-apply")
        val target = original.plan.steps.single { it.exercise == "squat" }
        compose.awaitOrDump("réduction confirmée", 30_000) { model.state.value.live?.retired?.contains(target.id) == true && !model.busy.value }
        val changed = requireNotNull(model.state.value.live)
        assertEquals(original.current, changed.current)
        assertEquals(original.actual, changed.actual)
        assertNull(changed.finished)
        assertEquals(target, changed.plan.steps.single { it.id == target.id })
        assertEquals(1, changed.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        tap("training-validate")
        compose.awaitOrDump("réalisé confirmé séparément", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        assertEquals(7, model.state.value.live!!.actual.single().reps)
        assertEquals(9.0, model.state.value.live!!.actual.single().rpe!!, 0.0)
    }

    @Test fun aDismissedBudgetReviewHasNoAuthorityAfterReopeningTheSameBudget() {
        val original = start()
        val model = vm()
        calculate()
        tap("live-budget-review")
        compose.awaitOrDump("revue disponible", 30_000) { has("live-budget-apply") && !model.busy.value }
        val oldApply = compose.onNodeWithTag("live-budget-apply").capturedClick()
        tap("live-budget-cancel")
        calculate()
        val entries = compose.repositoryFixture { model.repo.backup().entries }
        compose.runOnUiThread { oldApply() }
        compose.waitForIdle()
        assertEquals(original, model.state.value.live)
        assertEquals(entries, compose.repositoryFixture { model.repo.backup().entries })
        assertFalse(model.busy.value)
        compose.onNodeWithTag("live-budget-apply").assertDoesNotExist()
        tap("live-budget-cancel")
        assertTrue(model.state.value.live!!.actual.isEmpty())
        assertNull(model.state.value.live!!.finished)
    }

    @Test fun aMultiStepBudgetShowsTheWholePlanAndChangesItOnlyAfterOneConfirmation() {
        val original = start(multi = true)
        val model = vm()
        tap("training-reps-plus")
        tap("training-effort-mode-rpe")
        tap("training-rpe-9")
        val before = compose.repositoryFixture { model.repo.backup().entries }
        calculate("12")
        tap("live-budget-review")
        compose.awaitOrDump("revue complète multi-étapes", 30_000) { has("live-budget-final-plan") && has("live-budget-apply") && !model.busy.value }
        compose.onNodeWithTag("live-budget-final-plan").performScrollTo().assertIsDisplayed()
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries })
        assertEquals(original, model.state.value.live)
        tap("live-budget-apply")
        compose.awaitOrDump("adaptation atomique des deux étapes", 30_000) {
            model.state.value.live?.timelineActions?.count { it.kind == ActionKind.EDIT_PLAN } == 2 && !model.busy.value
        }
        val final = requireNotNull(model.state.value.live)
        assertEquals(before.size + 1, compose.repositoryFixture { model.repo.backup().entries }.size)
        assertEquals(2, final.retired.size)
        assertEquals(original.current, final.current)
        assertEquals(original.actual, final.actual)
        assertEquals(original.timer, final.timer)
        assertEquals(original.plan.steps.filter { it.block in setOf(Block.WARMUP, Block.COOLDOWN) },
            final.plan.steps.filter { it.block in setOf(Block.WARMUP, Block.COOLDOWN) })
        assertNull(final.finished)
        assertTrue(model.state.value.activities.isEmpty())
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        assertTrue(LiveSessionEditing.canUndo(final))
    }

}
