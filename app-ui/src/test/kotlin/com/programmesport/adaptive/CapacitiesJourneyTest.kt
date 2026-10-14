package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CapacitiesJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val now = System.currentTimeMillis()

    private fun observation(id: String, value: Double, unit: String = "kg", origin: Origin = Origin.MANUAL,
        at: Long = now - 1000, metric: String = "weight") = Observation(id, metric, value, unit, at, "UTC",
        Source(origin, "Source $id", at = at))

    private fun snapshot(observations: List<Observation> = emptyList(), activities: List<Activity> = emptyList()) =
        Snapshot(observations.map { item -> Entry("event-${item.id}", item.id, "observation", item.at, item.at,
            "UTC", Codec.json.encodeToString(Observation.serializer(), item)) } + activities.map { item ->
            Entry("event-${item.id}", item.id, "activity", item.at, item.at, "UTC",
                Codec.json.encodeToString(Activity.serializer(), item)) }, true)

    @Test fun unlikeSourcesOriginsAndUnitsRemainDistinctAndAbsencesStayUnknown() {
        val source = Source(Origin.MANUAL, "Balance", at = now)
        val observations = listOf(observation("manual", 80.0).copy(source = source),
            observation("estimated", 83.0, origin = Origin.ESTIMATED).copy(source = source.copy(origin = Origin.ESTIMATED)),
            observation("pounds", 180.0, unit = "lb").copy(source = source),
            observation("future", 99.0, at = now + 1000),
            observation("negative", -5.0), observation("zero", 0.0, unit = "%", metric = "fat_pct"))
        val state = snapshot(observations)
        val before = state.entries.toList()
        val facts = capacityFacts(state, pack, now)
        assertEquals(setOf("manual", "estimated", "pounds", "zero"), facts.body.map { it.id }.toSet())
        assertEquals("0 %", facts.body.single { it.id == "zero" }.value)
        assertTrue(facts.body.single { it.id == "estimated" }.source.contains("estimation"))
        assertTrue(facts.body.single { it.id == "pounds" }.value.endsWith("lb"))
        assertTrue(facts.cardio.isEmpty())
        assertTrue(facts.strength.isEmpty())
        assertTrue(facts.endurance.isEmpty())
        assertTrue(facts.mobility.isEmpty())
        assertEquals(before, state.entries)
    }

    @Test fun unfinishedFutureAndWarmupResultsNeverBecomeStrengthOrEnduranceCapacity() {
        val result = SetResult("work", "step", "lat_pulldown", Block.MAIN, 1, now - 1000,
            Load(LoadKind.MACHINE, 30.0, "cable"), reps = 8, techniqueOk = true)
        val real = Activity("real", "strength", now - 1000, "UTC", sources = listOf(Source(Origin.MANUAL, "Journal", at = now)),
            sets = listOf(result))
        val warmup = real.copy(id = "warmup", sets = listOf(result.copy(id = "warmup-set", block = Block.WARMUP)))
        val planned = real.copy(id = "planned", state = ActivityState.PLANNED,
            sets = listOf(result.copy(id = "planned-set", at = now)))
        val future = real.copy(id = "future", at = now + 1000,
            sets = listOf(result.copy(id = "future-set", at = now + 1000)))
        val run = Activity("incomplete-run", "run", now - 1000, "UTC", sources = emptyList())
        val facts = capacityFacts(snapshot(activities = listOf(real, warmup, planned, future, run)), pack, now)
        assertEquals(listOf("work"), facts.strength.map { it.id })
        assertEquals("8 rép. · 30 kg affichés sur la machine", facts.strength.single().value)
        assertEquals("real", facts.strength.single().activity)
        assertEquals("Distance et durée inconnues", facts.endurance.single().value)
        assertEquals("incomplete-run", facts.endurance.single().activity)
        assertFalse(facts.endurance.single().value.contains("0"))
    }

    @Test fun allFiveAxesOpenAt360DpLargeTextWithoutAnInventedGlobalScore() {
        val opened = mutableListOf<String>()
        val state = snapshot(listOf(observation("body", 82.0)))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f), LocalSportHaptics provides false) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Surface(Modifier.width(360.dp)) {
                        CapacitiesScreen(state, pack, { opened += "body" }, { opened += "cardio" },
                            { opened += "exercise:${it ?: "all"}" }, { opened += "endurance" },
                            { opened += "mobility" }, { opened += "tests" })
                    }
                }
            }
        }
        compose.onNodeWithTag("capacities-global-unavailable").performScrollTo().assertTextContains("Indice global non fourni", substring = true)
        compose.onNodeWithText("82 kg").performScrollTo().assertIsDisplayed()
        val file = File("build/screenshots/v2-capacities-body-360-font130-SYNTHETIC.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { output -> compose.onRoot().captureToImage().asAndroidBitmap()
            .compress(Bitmap.CompressFormat.PNG, 100, output) }
        listOf("body", "cardio", "strength", "endurance", "mobility").forEach { axis ->
            compose.onNodeWithTag("capacity-$axis-open").performScrollTo().assertIsDisplayed().performClick()
        }
        compose.onNodeWithTag("capacity-mobility-unavailable", useUnmergedTree = true).assertTextEquals("Amplitude non mesurée")
        // Bêta 0.46 : les dimensions vides tiennent en lignes compactes, après celles qui ont des repères.
        compose.onNodeWithTag("capacity-body").assertExists()
        compose.onAllNodesWithTag("capacity-strength").assertCountEquals(0)
        compose.onNodeWithTag("capacities-empty").assertExists()
        compose.onNodeWithTag("capacities-tests").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("body", "cardio", "exercise:all", "endurance", "mobility", "tests"), opened) }
        compose.onNodeWithText("100").assertDoesNotExist()
        assertEquals(1, state.observations.size)
        assertTrue(state.activities.isEmpty())
    }
}
