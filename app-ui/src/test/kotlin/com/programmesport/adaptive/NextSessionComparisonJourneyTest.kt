package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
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

/** Actual solver, report and recap components. Preview callbacks are observed, not journal writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NextSessionComparisonJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val exercises = pack.exercises.associateBy { it.id }
    private val facts = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
    private val now = 1_800_000_000_000L
    private val zone = ZoneId.of("Europe/Paris")
    private fun source(): Session {
        val offered = requireNotNull(NextSportSession.propose(pack, facts, now, 45).plan)
        val work = offered.steps.first { it.block == Block.MAIN && it.prepares == null }
        val recorded = SetResult("SYNTHETIC-comparison-set", work.id, work.exercise, work.block, 1, now - 1000,
            Load(LoadKind.BODYWEIGHT), reps = 6, rpe = 8.5, context = "calibration")
        return Session("SYNTHETIC-source", offered, now - 2000, null, stage = Stage.ABORTED,
            actual = listOf(recorded), finished = now - 500,
            corrections = listOf(SessionCorrection("SYNTHETIC-correction", ActionKind.EDIT_RESULT.name, now - 600, recorded.id)))
    }
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 45_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun realizedAndProposedComparisonReturnsToTheExactCorrectableSourceWithoutStarting() {
        val source = source()
        val scene = NextSportSessionBinding.of(pack, facts, now, source, 45, zone = zone)
        val row = scene.changes.single { it.sourceResultIds == source.actual.map { r -> r.id } }
        var previews = 0
        val report = TrainingReports.of(source, exercises, DurationView.Unknown("sans mesure"), zone)
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalTrainingSource provides source, LocalTrainingSourceCurrent provides { it == source }) {
                TrainingRecap2027(report, {}, {}, correction = { SetDraft.correcting(source.plan.steps.single { it.id == row.sourceStepId }, source.actual.single()) },
                    next = NextAfterSession.of(source.id, true, false, null, null, { exercises[it]?.fr ?: it }, zone, now, sport = scene),
                    openSportProposal = { _, _ -> previews++ })
            }
        } }
        tap("next-sport-session-source-${row.sourceStepId}")
        compose.onNodeWithTag("training-correct-${source.actual.single().id}").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("training-correction").assertExists()
        assertEquals(0, previews)
        assertEquals(6, source.actual.single().reps)
        assertEquals(8.5, source.actual.single().rpe!!, 0.0)
    }

    @Test fun aCorrectionRetiresTheOldPreviewCallbackAndNewlyRenderedProposalRemainsReviewable() {
        var current by mutableStateOf(source())
        var previews = 0
        compose.setContent { MaterialTheme {
            val scene = remember(current) { NextSportSessionBinding.of(pack, facts, now, current, 45, zone = zone) }
            CompositionLocalProvider(LocalTrainingSource provides current, LocalTrainingSourceCurrent provides { it == current }) {
                NextSportSession2027(scene, onPreview = { _, _ -> previews++ })
            }
        } }
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo()
        val oldClick = requireNotNull(compose.onNodeWithTag("next-sport-session-preview").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action)
        compose.runOnIdle { current = current.copy(actual = current.actual.map { it.copy(reps = 4, rpe = null, rir = 3) }) }
        compose.waitForIdle()
        compose.runOnIdle { oldClick() }
        assertEquals(0, previews)
        tap("next-sport-session-preview")
        assertEquals(1, previews)
        assertEquals(4, current.actual.single().reps)
        assertNull(current.actual.single().rpe)
        assertEquals(3, current.actual.single().rir)
    }
}
