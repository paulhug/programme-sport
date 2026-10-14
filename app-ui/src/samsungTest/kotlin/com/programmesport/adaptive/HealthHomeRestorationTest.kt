package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Accueil Santé après un sous-écran, un changement d'onglet et une restauration d'état.
 * L'hôte reprend le `SaveableStateProvider("tab-$tab")` de l'activité. Ce n'est pas un essai Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class HealthHomeRestorationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val noon: () -> Instant = { today.atTime(12, 0).atZone(zone).toInstant() }

    private fun heart(id: Int, day: LocalDate, vararg bpm: Int): RawHealthRecord {
        val from = day.atTime(10, 0).atZone(zone).toInstant()
        return EpisodeFixtures.record(id, "HeartRateRecord", buildJsonObject {
            putJsonArray("samples") { bpm.forEachIndexed { i, v -> add(buildJsonObject {
                put("time", from.plusSeconds(12 * 60 + 34 + i * 60L).toString())
                put("beatsPerMinute", buildJsonObject { put("value", v); put("unit", "bpm") })
            }) } }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
    }

    private fun waitTag(tag: String) =
        compose.awaitOrDump(tag, 20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun pressBack() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test fun homeRemainsReachableAfterTabChangeAndStateRestoration() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        data.confirm(EpisodeFixtures.put(data, listOf(heart(99, today, 62, 84, 70))).id, true)
        val restore = StateRestorationTester(compose)
        try {
            restore.setContent {
                var tab by rememberSaveable { mutableIntStateOf(6) }
                val holder = rememberSaveableStateHolder()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Column {
                        Button({ tab = 0 }, Modifier.testTag("fixture-today")) { Text("Aujourd’hui") }
                        Button({ tab = 6 }, Modifier.testTag("fixture-health")) { Text("Santé") }
                        holder.SaveableStateProvider("tab-$tab") {
                            if (tab == 6) Health2027({}, {}, { _, _ -> }, data, clock = noon)
                            else Text("Aujourd’hui", Modifier.testTag("fixture-today-page"))
                        }
                    }
                }
            }
            waitTag("health-home-fine-heart")
            compose.onNodeWithTag("health-home-fine-heart").performScrollTo().performClick()
            waitTag("health-metric-title")
            compose.onNodeWithTag("health-back").assertIsDisplayed()
            pressBack()
            waitTag("health-home-headline")
            compose.onNodeWithTag("health-metric-title").assertDoesNotExist()

            compose.onNodeWithTag("health-home-fine-heart").performScrollTo().performClick()
            waitTag("health-metric-title")
            compose.onNodeWithTag("fixture-today").performClick()
            compose.onNodeWithTag("fixture-today-page").assertIsDisplayed()
            compose.onNodeWithTag("fixture-health").performClick()
            waitTag("health-metric-title")
            compose.onNodeWithTag("health-back").performScrollTo().assertIsDisplayed()
            pressBack()
            waitTag("health-home-headline")

            compose.onNodeWithTag("health-home-fine-heart").performScrollTo().performClick()
            waitTag("health-metric-title")
            restore.emulateSavedInstanceStateRestore()
            waitTag("health-metric-title")
            pressBack()
            waitTag("health-home-headline")
            compose.onNodeWithTag("health-metric-title").assertDoesNotExist()

            compose.onNodeWithTag("health-home-fine-heart").performScrollTo().performClick()
            waitTag("health-metric-title")
            compose.onNodeWithTag("fixture-today").performClick()
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("fixture-today-page").assertIsDisplayed()
            compose.onNodeWithTag("fixture-health").performClick()
            waitTag("health-metric-title")
            pressBack()
            waitTag("health-home-headline")
        } finally { database.helper.close() }
    }

    @Test fun aConsumedMetricRequestDoesNotReplaceTheHomeAfterRestoration() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = heart(99, today, 62, 84, 70)
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val original = data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()
        val metric = HealthMetricExplorer.value(HealthEpisodes.points(original).first(), raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        val restore = StateRestorationTester(compose)
        try {
            restore.setContent {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                var request by rememberSaveable { mutableLongStateOf(0L) }
                var incoming by rememberSaveable { mutableStateOf<String?>(null) }
                val holder = rememberSaveableStateHolder()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Column {
                        Button({
                            incoming = null
                            tab = 0
                        }, Modifier.testTag("fixture-today")) { Text("Aujourd’hui") }
                        Button({
                            incoming = key
                            request++
                            tab = 6
                        }, Modifier.testTag("fixture-signal")) { Text("Signal") }
                        Button({
                            incoming = null
                            tab = 6
                        }, Modifier.testTag("fixture-health")) { Text("Santé") }
                        holder.SaveableStateProvider("tab-$tab") {
                            if (tab == 6) Health2027({}, {}, { _, _ -> }, data, incoming, request, clock = noon)
                            else Text("Aujourd’hui", Modifier.testTag("fixture-today-page"))
                        }
                    }
                }
            }
            compose.onNodeWithTag("fixture-signal").performClick()
            waitTag("health-metric-title")
            pressBack()
            waitTag("health-home-headline")
            restore.emulateSavedInstanceStateRestore()
            waitTag("health-home-headline")
            compose.onNodeWithTag("health-metric-title").assertDoesNotExist()
            compose.onNodeWithTag("fixture-today").performClick()
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("fixture-health").performClick()
            waitTag("health-home-headline")
            compose.onNodeWithTag("health-metric-title").assertDoesNotExist()
        } finally { database.helper.close() }
    }
}
