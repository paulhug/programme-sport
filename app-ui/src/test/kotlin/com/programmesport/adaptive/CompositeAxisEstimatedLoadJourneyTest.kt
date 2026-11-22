package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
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
class CompositeAxisEstimatedLoadJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun anEstimateWithoutEffortKeepsBothQualificationsInsteadOfBecomingARecordedMaximum() {
        val now = CompositeAxesFixture.now
        val set = SetResult("SYNTHETIC-work-set", "bench-step", "bench", Block.MAIN, 1, now - 500,
            Load(LoadKind.BAR_TOTAL, 50.0, tare = 20.0), reps = 5, techniqueOk = true) // No RIR/RPE was supplied.
        val activity = Activity("SYNTHETIC-activity", "strength", now - 1000, "Pacific/Auckland",
            sources = emptyList(), sets = listOf(set))
        val state = Snapshot(CompositeAxesFixture.state().entries + Entry("activity-head", activity.id, "activity",
            activity.at, activity.at, activity.zone, Codec.json.encodeToString(activity)), true)
        val reading = CompositeProgramAxesBinding.read(CompositeAxesFixture.goal, state.goalPrograms, state,
            CompositeAxesFixture.pack, now, ZoneOffset.UTC)
        val lift = reading.axes.single { it.goal.kind == ProgramSheet.Kind.LIFT }
        val point = requireNotNull(lift.point)
        assertTrue(point.estimated)
        assertEquals(ProgramProgress.ComparisonAdmission.UNKNOWN_EFFORT, ProgramProgress.comparisonAdmission(point))
        assertEquals(set.id, point.sourceId)
        assertTrue(lift.measuredFr.contains("Repère estimé depuis les séries enregistrées"))
        assertTrue(lift.measuredFr.contains("comparaison non confirmée"))
        assertTrue(lift.measuredFr.contains("kg au total"))
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CompositeProgramAxesContent(CompositeAxesFixture.goal, reading, null)
            }
        } }
        compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
        compose.onNodeWithText(lift.measuredFr).performScrollTo().assertTextContains("estimé", substring = true)
            .assertTextContains("comparaison non confirmée", substring = true)
        assertEquals(50.0, state.activities.single().sets.single().load.kg!!, 0.0)
        assertEquals(5, state.activities.single().sets.single().reps)
        assertNull(state.activities.single().sets.single().rir)
        assertNull(state.activities.single().sets.single().rpe)
        assertEquals(listOf(CompositeAxesFixture.goal), state.goals)
    }
}
