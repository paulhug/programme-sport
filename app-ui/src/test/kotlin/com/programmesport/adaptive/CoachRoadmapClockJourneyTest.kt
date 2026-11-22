package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.cancel
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachRoadmapClockJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anOpenRoadmapRefreshesExpiredPainWithoutChangingTheJournalOrSelectedGoal() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val now = System.currentTimeMillis()
        var wall = now
        val goal = Goal("clock-goal", "Mon 5 km", "run", "run_5k_seconds", 1080.0, "s", 1.0,
            now + 90 * 86_400_000L, GoalStatus.ACTIVE, now, now)
        val pain = Pain("clock-pain", "knee", "left", 3, now, "SYNTHETIC", emptySet(), until = now + 3_600_000)
        val snapshot = compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("goal", goal.id, Codec.json.encodeToString(goal))
            model.repo.put("pain", pain.id, Codec.json.encodeToString(pain))
            Snapshot(model.repo.current(), true)
        }
        compose.setContent {
            MaterialTheme {
                CoachScreen(model, snapshot, {}, {}, {}, {}, {}, {}, initialRoadmapId = goal.id, clockMillis = { wall })
            }
        }
        try {
            val painText = hasText("Douleur active en zone", substring = true)
            compose.awaitOrDump("current pain in selected roadmap") {
                compose.onAllNodes(painText).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(goal.name).assertExists()
            // The production default reads the JDK wall clock, which Robolectric uptime does not advance.
            // Advance the injected wall source and the Compose delay scheduler without waiting a real minute.
            compose.mainClock.autoAdvance = false
            wall += 2 * 3_600_000L
            compose.mainClock.advanceTimeBy(61_000)
            compose.mainClock.autoAdvance = true
            compose.awaitOrDump("expired pain removed from the same open roadmap") {
                compose.onAllNodesWithText(goal.name).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodes(painText).fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithText(goal.name).assertExists()
            val after = compose.repositoryFixture { model.repo.current() }
            assertEquals(snapshot.entries, after)
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { model.viewModelScope.cancel() }
        }
    }
}
