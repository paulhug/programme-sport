package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.experience.timeline.*
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimelineSnapshotNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun touchingTheSelectedDateAfterAWeekendSnapshotKeepsThatDate() {
        val today = LocalDate.of(2026, 11, 6)
        val selected = today.minusDays(4)
        fun data(day: LocalDate): LifeThreadData {
            val zone = ZoneId.of("UTC")
            val input = TimelineInput(emptyList(), nowAt = day.atStartOfDay(zone).toInstant().toEpochMilli(), zone = zone)
            return LifeThreadData(TimeScale.entries.associateWith { LifeTimeline.scene(input, it) }, emptyMap(), true)
        }
        val first = data(today)
        val resumed = data(today.plusDays(2))
        assertEquals(first.scenes.getValue(TimeScale.DAYS).buckets.size, resumed.scenes.getValue(TimeScale.DAYS).buckets.size)
        val snapshot = mutableStateOf(first)
        val focus = mutableStateOf(selected.toString())
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(360.dp, 720.dp)) {
                    LifeThreadScreen(snapshot.value, TimeScale.DAYS, focus.value, {}, { focus.value = it }, open = {})
                }
            }
        }
        compose.onNodeWithTag("timeline-river").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("timeline-river").performTouchInput { click(center) }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(selected.toString(), focus.value) }
        compose.runOnIdle { snapshot.value = resumed }
        compose.waitForIdle()
        compose.runOnIdle {
            compose.onNodeWithTag("timeline-river").fetchSemanticsNode().config[SemanticsActions.CustomActions]
                .first { it.label == "Période précédente" }.action()
        }
        compose.waitForIdle()
        val displayed = selected.minusDays(1).toString()
        compose.runOnIdle { assertEquals("Accessible navigation uses the new calendar", displayed, focus.value) }
        compose.onNodeWithTag("timeline-river").performTouchInput { click(center) }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals("Touch and accessible navigation must use the same snapshot calendar", displayed, focus.value) }
    }
}
