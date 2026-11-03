package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D38PersonalLoadedWalk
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
class D38ManualBenchmarkJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)

    @Test fun explicitPersonalFormReviewsDurationMassAndFeelingThenReopensTheExactCanonicalResult() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val old = TestResult("SYNTHETIC-legacy-unchanged", "hang_max", 40.0, clock.millis() - 10_000, true, true)
            val oldEntry = compose.repositoryFixture { repo.put("test", old.id, Codec.json.encodeToString(old), old.at) }
            val before = compose.repositoryFixture { repo.backup().entries }
            val controller = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneOffset.UTC)
            val protocol = pack.tests.single { it.id == D38PersonalLoadedWalk.ID }
            compose.setContent { MaterialTheme { ManualBenchmark2027(protocol, listOf(old), controller, back = {}) } }
            compose.onNodeWithTag("manual-benchmark-carried-kg").performScrollTo().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
            compose.onNodeWithTag("manual-benchmark-effort").performScrollTo().assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
            fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
            enter("manual-benchmark-value", "3600")
            enter("manual-benchmark-day", "2026-11-03")
            enter("manual-benchmark-time", "10:17")
            enter("manual-benchmark-segment", "SYNTHETIC A to B via lake")
            compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
            assertEquals(before, compose.repositoryFixture { repo.backup().entries })
            enter("manual-benchmark-carried-kg", "5,5")
            enter("manual-benchmark-effort", "4,5")
            compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-preview").performScrollTo().assertExists()
            assertEquals(before, compose.repositoryFixture { repo.backup().entries })
            compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().performClick()
            compose.awaitOrDump("one D38 canonical manual time", 20_000) {
                compose.onAllNodesWithTag("manual-benchmark-saved").fetchSemanticsNodes().isNotEmpty()
            }
            val entries = compose.repositoryFixture { repo.current() }
            val newEntry = entries.single { it.kind == "test" && it.entity != old.id }
            val recorded = Codec.json.decodeFromString<TestResult>(newEntry.payload)
            assertEquals(2, entries.size)
            assertEquals(oldEntry, entries.single { it.entity == old.id })
            assertEquals(3600.0, recorded.value, 0.0); assertEquals(3600.0, recorded.seconds!!, 0.0)
            assertEquals(Instant.parse("2026-11-03T10:17:00Z").toEpochMilli(), recorded.at)
            assertEquals(ManualProtocolConditions(D38PersonalLoadedWalk.ID, segmentId = "SYNTHETIC A to B via lake",
                carriedKg = 5.5), recorded.conditions!!.manual)
            assertEquals("manual", newEntry.source); assertEquals(recorded.id, newEntry.sourceId)
            assertEquals(4.5, recorded.rpe!!, 0.0)
            assertNull(recorded.attempt)
            assertTrue(D38PersonalLoadedWalk.qualified(pack, recorded, clock.millis()))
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

    @Test fun theActualManualHubOpensThePersonalProtocolWithoutAGuidedAttemptOrAnImplicitFact() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val store = ViewModelStore()
        val vm = AppModel(app).also { store.put("d38-manual", it) }
        try {
            compose.repositoryFixture { vm.repo.reset() }
            compose.setContent { MaterialTheme { BenchmarkHub(vm, Snapshot(loaded = true), {}, {}, {}, started = {}) } }
            compose.onNodeWithTag("manual-protocol-open-${D38PersonalLoadedWalk.ID}").performScrollTo().performClick()
            compose.onNodeWithTag("manual-benchmark-instruction").assertTextEquals(pack.tests.single { it.id == D38PersonalLoadedWalk.ID }.instruction)
            compose.onNodeWithTag("manual-benchmark-carried-kg").performScrollTo().assertExists()
            compose.onNodeWithTag("manual-benchmark-effort").performScrollTo().assertExists()
            assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session", "goal")) }.isEmpty())
        } finally { store.clear() }
    }
}
