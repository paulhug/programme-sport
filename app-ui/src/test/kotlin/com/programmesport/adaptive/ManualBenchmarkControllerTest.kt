package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ManualBenchmarkControllerTest {
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneId.of("UTC"))
    private val contexts = listOf(
        ManualProtocolConditions("split_longitudinal_gap", axis = "flexion", side = "left", surface = "parquet"),
        ManualProtocolConditions("split_straddle_gap", axis = "abduction", surface = "parquet"),
        ManualProtocolConditions("side_plank_hold", side = "left"),
        ManualProtocolConditions("squat_bodyweight_max"),
        ManualProtocolConditions("run_continuous_minutes", terrain = "piste"),
        ManualProtocolConditions("ascent_rate_segment", modality = "walk", segmentId = "SYNTHETIC segment", ascentM = 300.0, weather = "sec"))
    private val values = listOf("20,5", "15", "45", "12", "25", "400")
    private fun draft(index: Int = 1) = ManualBenchmarkDraft(contexts[index].protocol, values[index], "2026-11-03", "10:17", contexts[index], true, true)

    @Test fun allSixProtocolsPrepareWithoutWritingAndOnlyConfirmationRecordsTheExactObservedFact() = runBlocking {
        val written = mutableListOf<TestResult>()
        val controller = ManualBenchmarkController(pack, { written += it }, clock, ZoneId.of("UTC"))
        contexts.indices.forEach { index ->
            val review = controller.review(draft(index))
            assertEquals(index, written.size)
            assertNull(review.result.attempt)
            assertEquals(0, review.result.conditions!!.warmupDose)
            assertEquals(contexts[index], review.result.conditions!!.manual)
            assertEquals(Instant.parse("2026-11-03T10:17:00Z").toEpochMilli(), review.result.at)
            val result = controller.confirm(review)
            assertEquals(index + 1, written.size)
            assertEquals(contexts[index], D35ManualProtocols.qualified(pack, result))
            assertEquals(values[index].replace(',', '.').toDouble(), result.value, 0.0)
            assertNull(result.seconds); assertNull(result.distanceM)
        }
    }

    @Test fun missingAttestationsConditionsDatesAndValuesNeverProduceAReviewOrWrite() {
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++ }, clock, ZoneId.of("UTC"))
        val good = draft()
        for (bad in listOf(good.copy(value = ""), good.copy(value = "NaN"), good.copy(value = "-1"),
            good.copy(measuredDay = ""), good.copy(measuredTime = ""), good.copy(measuredDay = "2030-01-01"),
            good.copy(warmupConfirmed = false), good.copy(protocolConfirmed = false),
            good.copy(conditions = good.conditions.copy(surface = null)), draft(2).copy(value = "91"),
            draft(3).copy(value = "12.5"), draft(4).copy(value = "61"), draft(5).copy(conditions = contexts[5].copy(ascentM = 199.0)))) {
            assertThrows(IllegalArgumentException::class.java) { controller.review(bad) }
        }
        assertEquals(0, writes)
        val paris = ManualBenchmarkController(pack, {}, clock, ZoneId.of("Europe/Paris"))
        assertThrows(IllegalArgumentException::class.java) { paris.review(good.copy(measuredDay = "2026-10-25", measuredTime = "02:30")) }
    }

    @Test fun repeatedCivilTimeRequiresItsRealOffsetAndAGapCanNeverBeShifted() {
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++ }, clock, ZoneId.of("Europe/Paris"))
        val repeated = draft().copy(measuredDay = "2026-10-25", measuredTime = "02:30")
        assertThrows(IllegalArgumentException::class.java) { controller.review(repeated) }
        assertThrows(IllegalArgumentException::class.java) { controller.review(repeated.copy(offsetSeconds = 0)) }
        val earlier = controller.review(repeated.copy(offsetSeconds = 7200))
        val later = controller.review(repeated.copy(offsetSeconds = 3600))
        assertEquals(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), earlier.result.at)
        assertEquals(Instant.parse("2026-10-25T01:30:00Z").toEpochMilli(), later.result.at)
        assertEquals(3_600_000L, later.result.at - earlier.result.at)
        for (offset in listOf(null, 3600, 7200)) {
            assertThrows(IllegalArgumentException::class.java) {
                controller.review(repeated.copy(measuredDay = "2026-03-29", offsetSeconds = offset))
            }
        }
        assertEquals(0, writes)
    }

    @Test fun changingOrDiscardingTheReviewedInputInvalidatesItsOldConfirmation() = runBlocking {
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++ }, clock, ZoneId.of("UTC"))
        val old = controller.review(draft())
        val current = controller.review(draft().copy(value = "16"))
        assertTrue(runCatching { controller.confirm(old) }.isFailure)
        controller.discard()
        assertTrue(runCatching { controller.confirm(current) }.isFailure)
        assertEquals(0, writes)
    }

    @Test fun simultaneousConfirmationsAppendOnceAndReturnTheSameCanonicalIdentity() = runBlocking {
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++; entered.complete(Unit); release.await() }, clock, ZoneId.of("UTC"))
        val review = controller.review(draft())
        val first = async { controller.confirm(review) }
        entered.await()
        val second = async { controller.confirm(review) }
        release.complete(Unit)
        assertEquals(first.await(), second.await())
        assertEquals(1, writes)
    }

    @Test fun canonicalReopenPreservesOldResultsAndFeedsRealC3ThenC4WithoutAnInventedActivity() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val old = TestResult("SYNTHETIC-old", "hang_max", 40.0, clock.millis() - 10_000, true, true)
            val oldEntry = repo.put("test", old.id, Codec.json.encodeToString(old), old.at)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })), clock.millis())
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), clock.millis()) }
            val phrase = "Je veux réussir le grand écart facial."
            val before = repo.ambitionFacts(pack, clock.millis())
            val question = AmbitionProtocols.catalogue(before, phrase).single { q -> q.options.any { it.protocol.id == "split_straddle_gap" } }
            val config = AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(question.requirement.id,
                "split_straddle_gap", D35ManualProtocols.VERSION, mapOf("surface" to "parquet"))))
            val selection = AmbitionProtocols.selections(phrase, pack, config)
            assertTrue(CheminProjector.project(AmbitionUnderstanding.understand(phrase), before, selection).sessions.isEmpty())
            val controller = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneId.of("UTC"))
            val review = controller.review(draft())
            assertEquals(1, Snapshot(repo.current(), true).tests.size)
            controller.confirm(review)
            val after = Snapshot(repo.current(), true)
            assertEquals(2, after.tests.size); assertTrue(after.activities.isEmpty()); assertTrue(after.benchmarks.isEmpty())
            assertEquals(oldEntry, repo.currentKinds(setOf("test")).singleOrNull { it.entity == old.id })
            val again = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(again, clock)
                assertEquals(review.result, Snapshot(reopened.current(), true).tests.single { it.id == review.result.id })
                val facts = reopened.ambitionFacts(pack, clock.millis())
                val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts, selection)
                assertEquals(15.0, project.capacities.states.single { it.selection.metric == "split_straddle_gap" }.value!!.value, 0.0)
                assertTrue(project.sessions.isNotEmpty())
                assertTrue(project.sessions.all { c -> c.sources.any { it.id == review.result.id } })
                assertFalse(AmbitionProtocols.catalogue(facts, phrase, config).single { it.requirement.id == question.requirement.id }.needsClarification)
            } finally { again.close() }
        } finally { db.close(); app.deleteDatabase(name) }
    }

    @Test fun theCanonicalWriterCannotOverwriteOrResurrectAnExistingTestIdentity() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val db = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, clock)
            val legacy = TestResult("SYNTHETIC-collision", "hang_max", 40.0, clock.millis() - 1000, true, true)
            val entry = repo.put("test", legacy.id, Codec.json.encodeToString(legacy), legacy.at)
            val controller = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneId.of("UTC"), { legacy.id })
            assertTrue(runCatching { controller.confirm(controller.review(draft())) }.isFailure)
            assertEquals(entry, repo.currentKinds(setOf("test")).singleOrNull { it.entity == legacy.id })
            repo.delete("test", legacy.id)
            val deleted = repo.backup().entries
            assertTrue(runCatching { controller.confirm(controller.review(draft())) }.isFailure)
            assertEquals(deleted, repo.backup().entries)
            assertTrue(repo.currentKinds(setOf("test")).isEmpty())
        } finally { db.close() }
    }
}
