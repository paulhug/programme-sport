package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D37PersonalDescent
import java.time.*
import java.util.UUID
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37ManualBenchmarkJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)

    @Test fun explicitPersonalFormReviewsConfirmsAndReopensOneExactCanonicalTimeWhileLegacyBytesStayIntact() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val old = TestResult("SYNTHETIC-legacy-unchanged", "hang_max", 40.0, clock.millis() - 10_000, true, true)
            val oldEntry = compose.repositoryFixture { repo.put("test", old.id, Codec.json.encodeToString(old), old.at) }
            val before = compose.repositoryFixture { repo.backup().entries }
            val controller = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneOffset.UTC)
            val protocol = pack.tests.single { it.id == D37PersonalDescent.ID }
            compose.setContent { MaterialTheme { ManualBenchmark2027(protocol, listOf(old), controller, back = {}) } }
            compose.onNodeWithTag("manual-benchmark-direction-forward").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-benchmark-direction-reverse").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-benchmark-poles-yes").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-benchmark-poles-no").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-benchmark-dry").performScrollTo().assertIsOff()
            fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
            enter("manual-benchmark-value", "180,5")
            enter("manual-benchmark-day", "2026-11-03")
            enter("manual-benchmark-time", "10:17")
            enter("manual-benchmark-segment", "SYNTHETIC marked personal section")
            compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
            assertEquals(before, compose.repositoryFixture { repo.backup().entries })
            compose.onNodeWithTag("manual-benchmark-direction-forward").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-poles-no").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-dry").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-preview").performScrollTo().assertExists()
            assertEquals(before, compose.repositoryFixture { repo.backup().entries })
            compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().performClick()
            compose.awaitOrDump("one D37 canonical manual time", 20_000) {
                compose.onAllNodesWithTag("manual-benchmark-saved").fetchSemanticsNodes().isNotEmpty()
            }
            val entries = compose.repositoryFixture { repo.current() }
            val newEntry = entries.single { it.kind == "test" && it.entity != old.id }
            val recorded = Codec.json.decodeFromString<TestResult>(newEntry.payload)
            assertEquals(2, entries.size)
            assertEquals(oldEntry, entries.single { it.entity == old.id })
            assertEquals(180.5, recorded.value, 0.0); assertEquals(180.5, recorded.seconds!!, 0.0)
            assertEquals(Instant.parse("2026-11-03T10:17:00Z").toEpochMilli(), recorded.at)
            assertEquals(ManualProtocolConditions(D37PersonalDescent.ID, segmentId = "SYNTHETIC marked personal section",
                weather = "dry", segmentDirection = "forward", poles = false), recorded.conditions!!.manual)
            assertEquals("manual", newEntry.source); assertEquals(recorded.id, newEntry.sourceId)
            assertNull(recorded.attempt)
            assertTrue(D37PersonalDescent.qualified(pack, recorded, clock.millis()))
            assertTrue(entries.none { it.kind in setOf("activity", "session", "benchmark", "goal") })
            compose.onNodeWithTag("manual-benchmark-review").performScrollTo().assertIsNotEnabled()
            val again = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(again, clock)
                assertEquals(entries, compose.repositoryFixture { reopened.current() })
                assertEquals(recorded, Codec.json.decodeFromString<TestResult>(compose.repositoryFixture {
                    reopened.currentKinds(setOf("test")).single { it.entity == recorded.id }.payload }))
            } finally { again.close() }
        } finally { db.close(); app.deleteDatabase(name) }
    }

    @Test fun dryWeatherChoiceHasATalkBackLabelAndOneToggleActionForTheWholeRow() {
        val controller = ManualBenchmarkController(pack, {}, clock, ZoneOffset.UTC)
        val protocol = pack.tests.single { it.id == D37PersonalDescent.ID }
        compose.setContent { MaterialTheme { ManualBenchmark2027(protocol, emptyList(), controller, back = {}) } }
        compose.onNodeWithText("Temps sec constaté pendant ce passage").performScrollTo()
            .assertHasClickAction().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithTag("manual-benchmark-dry").assertIsOn().performClick().assertIsOff()
    }

    @Test fun theActualManualHubOpensThePersonalProtocolWithoutAGuidedAttemptOrAnImplicitFact() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val store = ViewModelStore()
        val vm = AppModel(app).also { store.put("d37-manual", it) }
        try {
            compose.repositoryFixture { vm.repo.reset() }
            compose.setContent { MaterialTheme { BenchmarkHub(vm, Snapshot(loaded = true), {}, {}, {}, started = {}) } }
            compose.onNodeWithTag("manual-protocol-open-${D37PersonalDescent.ID}").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-instruction").assertTextEquals(pack.tests.single { it.id == D37PersonalDescent.ID }.instruction)
            compose.onNodeWithTag("manual-benchmark-direction-forward").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-benchmark-poles-no").performScrollTo().assertIsNotSelected()
            assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session", "goal")) }.isEmpty())
        } finally { store.clear() }
    }
}
