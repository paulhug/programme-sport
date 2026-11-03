package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Named semantic action on the real body, with synthetic facts; this is not a physical TalkBack claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DigitalBodyComparisonAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun comparisonIsOneNamedSwitchWhoseActionAndRestorationKeepTheComparisonAtLargeText() {
        val pack = ContentPack.load()
        val anatomy = TodayAnatomy.shared.catalog
        val exercise = pack.exercises.first {
            anatomy[it.id]?.muscles?.containsValue(MuscleRole.PRIMARY) == true &&
                !it.type.lowercase().contains("mobil") && it.families.none { family -> family.lowercase().contains("mobil") }
        }
        val now = 1_800_000_000_000L
        fun activity(id: String, daysAgo: Long, count: Int): Activity {
            val at = now - daysAgo * 86_400_000L
            return Activity(id, "strength", at, "UTC", duration = 600,
                sources = listOf(Source(Origin.MANUAL, "SYNTHÉTIQUE", at = at)),
                sets = (1..count).map { i -> SetResult("$id-$i", "synthetic-step", exercise.id, Block.MAIN,
                    i, at + i, Load(LoadKind.BODYWEIGHT), reps = 8, techniqueOk = true) })
        }
        val activities = listOf(activity("current", 1, 1), activity("previous", 8, 2))
        val sessions = activities.map { activity ->
            Session(activity.id, Plan("plan-${activity.id}", "Synthetic bodyweight session", "strength", emptyList()),
                activity.at, null, stage = Stage.COMPLETE, actual = activity.sets, finished = activity.at + 600_000L)
        }
        val world = SelfWorld(activities = activities, sessions = sessions,
            pack = pack, anatomy = anatomy, now = now, zone = ZoneId.of("UTC"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme {
                Box(Modifier.size(360.dp, 800.dp)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DigitalBody2027(world, null, {}, {}, openPlan = {})
                    }
                }
            }
        }
        val label = "Comparer à la période d'avant"
        val control = compose.onNodeWithTag("body-compare")
        control.performScrollTo().assertIsDisplayed().assertTextContains(label).assertIsOff()
        assertEquals(Role.Switch, control.fetchSemanticsNode().config[SemanticsProperties.Role])
        control.assertHeightIsAtLeast(48.dp)
        compose.onAllNodes(hasText(label) and hasClickAction()).assertCountEquals(1)
        val labelLayouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(labelLayouts) }
        assertFalse("The visible name must remain complete at 200%", labelLayouts.single().hasVisualOverflow)
        val comparisonReading = SemanticsMatcher("body comparison is spoken") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("body-region-") == true &&
                it.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty().any { text -> text.contains(", avant ") }
        }
        control.performSemanticsAction(SemanticsActions.OnClick)
        control.assertIsOn()
        compose.awaitOrDump("comparison shown after the named accessible action", 20_000) {
            compose.onAllNodes(comparisonReading).fetchSemanticsNodes().isNotEmpty()
        }
        restoration.emulateSavedInstanceStateRestore()
        control.performScrollTo().assertTextContains(label).assertIsOn()
        control.performSemanticsAction(SemanticsActions.OnClick)
        control.assertIsOff()
        compose.awaitOrDump("comparison removed by the same accessible action", 20_000) {
            compose.onAllNodes(comparisonReading).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(2, world.activities.size)
        assertEquals(2, world.sessions.size)
    }
}
