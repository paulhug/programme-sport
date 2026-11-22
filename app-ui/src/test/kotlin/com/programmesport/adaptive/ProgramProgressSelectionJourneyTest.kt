package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.*
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class ProgramProgressSelectionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("UTC")
    private fun activity(id: String, at: Long, seconds: Long) = Activity(id, "run", at, "UTC", duration = seconds,
        distanceM = 5000.0, sources = listOf(Source(Origin.MANUAL, "Saisie synthétique", at = at)))
    private val sheet = ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.PACE, "Allure de course", exercise = "run")), null, null)
    private fun readings(activities: List<Activity>) = ProgramProgressBinding.read(ProgramProgress.read(sheet,
        Input(activities, emptyList(), emptyList(), emptyList(), Settings()), emptyList(), 1_000_000L), zone, "ambition-source")
    private fun snapshot(activities: List<Activity>) = Snapshot(activities.map {
        Entry("event-${it.id}", it.id, "activity", it.at, it.at, "UTC", Codec.json.encodeToString(it))
    }, true)

    @Test fun largeTextRestorationAndBackfillKeepTheExactSourceUntilItIsRemoved() {
        val chosen = activity("chosen-source", 1_000, 1500)
        var activities by mutableStateOf(listOf(chosen, activity("latest-source", 10_000, 1400)))
        val initial = readings(activities).single()
        val memory = ProgressPointSelectionMemory()
        memory.select(initial.key, initial.points.first().id)
        var opened: String? = null
        var asked: AssistantContextSelection? = null
        val restore = StateRestorationTester(compose)
        restore.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                MaterialTheme { Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        AmbitionProgress2027(readings(activities), memory,
                            onOpenSource = { opened = ProgressSources.resolve(it, snapshot(activities))?.navigation?.id },
                            onAskSource = { asked = ProgressSources.resolve(it, snapshot(activities))?.question?.selection })
                    }
                } }
            }
        }
        compose.onNodeWithTag("ambition-progress-readout").performScrollTo().assertTextContains("5:00/km", substring = true)
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            activities = listOf(activity("backfill-source", 500, 1600), chosen.copy(at = 2_000, duration = 1450), activity("latest-source", 10_000, 1400))
        }
        compose.onNodeWithTag("ambition-progress-readout").performScrollTo().assertTextContains("4:50/km", substring = true)
        compose.onNodeWithTag("ambition-progress-open-source").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("chosen-source", opened) }
        compose.onNodeWithTag("ambition-progress-ask-source").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AssistantContextSelection("activity", "chosen-source"), asked) }
        compose.runOnIdle { activities = listOf(activity("replacement-source", 2_000, 1450)) }
        compose.onNodeWithTag("ambition-progress-selection-missing").performScrollTo().assertExists()
        compose.onNodeWithTag("ambition-progress-open-source").assertDoesNotExist()
        compose.onNodeWithTag("ambition-progress-follow-latest").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-progress-open-source").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("replacement-source", opened) }
    }
}
