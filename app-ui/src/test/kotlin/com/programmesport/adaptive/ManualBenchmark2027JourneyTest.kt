package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D35ManualProtocols
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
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
class ManualBenchmark2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun manualInputRemainsVolatileUntilTheExactMeasurementIsReviewedAndConfirmed() {
        val pack = ContentPack.load()
        val protocol = pack.tests.single { it.id == "split_straddle_gap" }
        val saved = AtomicReference<TestResult?>(null)
        val controller = ManualBenchmarkController(pack, { saved.set(it) },
            Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneId.of("UTC")), ZoneId.of("UTC"))
        compose.setContent { MaterialTheme { ManualBenchmark2027(protocol, emptyList(), controller, back = {}) } }
        compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().assertIsOff()
        compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().assertIsOff()
        fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
        enter("manual-benchmark-value", "15,5")
        enter("manual-benchmark-day", "2026-11-03")
        enter("manual-benchmark-time", "10:17")
        enter("manual-benchmark-surface", "SYNTHETIC parquet")
        compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().performClick()
        assertNull(saved.get())
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-preview").performScrollTo().assertExists()
        assertNull(saved.get())
        compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().performClick()
        compose.waitUntil(10_000) { saved.get() != null }
        val result = saved.get()!!
        assertEquals(15.5, result.value, 0.0)
        assertEquals("split_straddle_gap", result.protocol)
        assertEquals("SYNTHETIC parquet", result.conditions!!.manual!!.surface)
        assertEquals(Instant.parse("2026-11-03T10:17:00Z").toEpochMilli(), result.at)
        assertNull(result.attempt)
        assertEquals(0, result.conditions!!.warmupDose)
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().assertIsNotEnabled()
    }

    @Test fun displayedMeasurementZoneOffersBothRealOffsetsWithoutChangingTheRepeatedTime() {
        val pack = ContentPack.load()
        val protocol = pack.tests.single { it.id == "split_straddle_gap" }
        val controller = ManualBenchmarkController(pack, {},
            Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneId.of("UTC")), ZoneId.of("Europe/Paris"))
        compose.setContent { MaterialTheme { ManualBenchmark2027(protocol, emptyList(), controller, back = {}) } }
        fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
        enter("manual-benchmark-value", "15")
        enter("manual-benchmark-day", "2026-10-25")
        enter("manual-benchmark-time", "02:30")
        compose.onNodeWithTag("manual-benchmark-zone", useUnmergedTree = true).assertTextEquals("Fuseau utilisé pour cette mesure : Europe/Paris")
        enter("manual-benchmark-surface", "parquet")
        compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-error").assertTextEquals("Cette heure a eu lieu deux fois. Choisis le décalage correspondant à ta mesure.")
        compose.onNodeWithTag("manual-benchmark-offset-7200").performScrollTo().assertIsNotSelected().performClick()
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
        compose.onNodeWithText("2026-10-25T02:30+02:00[Europe/Paris]").assertExists()
        compose.onNodeWithTag("manual-benchmark-offset-3600").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
        compose.onNodeWithText("2026-10-25T02:30+01:00[Europe/Paris]").assertExists()
        compose.onNodeWithTag("manual-benchmark-time").assertTextContains("02:30")
        enter("manual-benchmark-day", "2026-10-24")
        compose.onNodeWithTag("manual-benchmark-offset-3600").assertDoesNotExist()
        compose.onNodeWithTag("manual-benchmark-offset-7200").assertDoesNotExist()
    }

    @Test fun hubOpensEachExactManualProtocolWithoutAGuidedAttemptOrWriteAndRejectsAnUnknownId() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val store = ViewModelStore()
        val vm = AppModel(app).also { store.put("manual", it) }
        try {
            var request by mutableStateOf<String?>(null)
            compose.setContent { MaterialTheme { BenchmarkHub(vm, Snapshot(loaded = true), {}, {}, {},
                request = request, consumed = { request = null }, started = {}) } }
            D35ManualProtocols.ids.forEach { id ->
                val protocol = vm.pack.tests.single { it.id == id }
                compose.runOnIdle { request = id }
                compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("manual-benchmark-instruction").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text == protocol.instruction }.getOrDefault(false) }
                compose.onNodeWithTag("manual-benchmark-instruction").assertTextEquals(protocol.instruction)
                assertTrue(runBlocking { vm.repo.currentKinds(setOf("test", "benchmark", "activity")) }.isEmpty())
            }
            compose.runOnIdle { request = "split_straddle_gap_WRONG" }
            compose.waitForIdle()
            try { compose.waitUntil(10_000) { vm.message.value?.contains("plus disponibles") == true } }
            catch (failure: Throwable) { throw AssertionError("Unknown protocol not acknowledged: message=${vm.message.value}; request=$request; manualNodes=${compose.onAllNodesWithTag("manual-benchmark-instruction").fetchSemanticsNodes().size}", failure) }
            compose.onNodeWithTag("manual-benchmark-instruction").assertDoesNotExist()
            assertTrue(runBlocking { vm.repo.currentKinds(setOf("test", "benchmark", "activity")) }.isEmpty())
        } finally { store.clear() }
    }
}
