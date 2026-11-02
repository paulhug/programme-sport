package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.ambition.*
import com.programmesport.experience.timeline.*
import java.time.LocalDate
import java.time.ZoneId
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
class AmbitionPathTimeline2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun theActualFilLensShowsAnOldDocumentAt360And200PercentWithoutInventingASportingEvent() {
        val zone = ZoneId.of("UTC")
        val now = LocalDate.of(2026, 11, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val old = LocalDate.of(2022, 11, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val decisions = AmbitionPathFeedScenes.decisions("exact-canonical-goal", "SYNTHETIC · ambition ancienne", listOf(
            AmbitionPathDecisionFact("real-goal-event", old, HeldPathDecision("real-decision", "proposal", PathDecision.ADOPT,
                old, "facts", "a".repeat(64), "SYNTHETIC · adopté"))), zone)
        val input = TimelineInput(emptyList(), nowAt = now, zone = zone)
        val scenes = TimeScale.entries.associateWith { AmbitionPathTimeline.scene(input, it, decisions) }
        var opened: String? = null
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme {
                    Box(Modifier.size(360.dp, 720.dp)) {
                        LifeThreadScreen(LifeThreadData(scenes, emptyMap(), true), TimeScale.DAYS, "2022-11-02", {}, {},
                            pathFeed = AmbitionPathFeedScene(events = decisions), onReviewPath = { opened = it }, open = {})
                    }
                }
            }
        }
        compose.onNodeWithTag("timeline-river").performScrollTo().assertContentDescriptionContains("1 décision de chemin", substring = true)
        compose.onNodeWithText("Aucune activité sportive enregistrée sur cette période.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("path-event-real-decision-open").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("exact-canonical-goal", opened)
        assertTrue(scenes.values.all { scene -> scene.buckets.all { it.events.isEmpty() && it.doneTotalSeconds == 0L } })
    }
}
