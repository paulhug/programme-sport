package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D37PersonalDescent
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37ManualBenchmarkControllerTest {
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val context = ManualProtocolConditions(D37PersonalDescent.ID, segmentId = "SYNTHETIC marked section",
        weather = "dry", segmentDirection = "forward", poles = false)
    private fun draft() = ManualBenchmarkDraft(D37PersonalDescent.ID, "180,5", "2026-11-03", "10:17", context, true, true)

    @Test fun missingPersonalConditionsNeverBecomeDefaultsAndNeverProduceAWrite() {
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++ }, clock, ZoneOffset.UTC)
        val good = draft()
        for (bad in listOf(good.copy(conditions = context.copy(segmentId = null)),
            good.copy(conditions = context.copy(segmentDirection = null)), good.copy(conditions = context.copy(poles = null)),
            good.copy(conditions = context.copy(weather = null)), good.copy(conditions = context.copy(weather = "wet")),
            good.copy(value = "0"), good.copy(value = "NaN"), good.copy(warmupConfirmed = false),
            good.copy(protocolConfirmed = false), good.copy(measuredDay = "2030-01-01"))) {
            assertThrows(IllegalArgumentException::class.java) { controller.review(bad) }
        }
        assertEquals(0, writes)
        val review = controller.review(good)
        assertEquals(context, review.result.conditions!!.manual)
        assertEquals(180.5, review.result.seconds!!, 0.0)
        assertNull(review.result.attempt)
        assertEquals(0, writes)
    }

    @Test fun canonicalPersonalConfirmationIsIdempotentAndATombstoneCannotBeResurrected() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val db = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, clock)
            fun controller() = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneOffset.UTC, { "SYNTHETIC-d37-stable-id" })
            val first = controller()
            val review = first.review(draft())
            assertTrue(repo.backup().entries.isEmpty())
            val result = first.confirm(review)
            assertEquals(result, first.confirm(review))
            assertEquals(1, repo.backup().entries.size)
            val entry = repo.currentKinds(setOf("test")).single()
            assertEquals("manual", entry.source); assertEquals(result.id, entry.sourceId)
            assertEquals(result, Codec.json.decodeFromString<TestResult>(entry.payload))
            repo.delete("test", result.id)
            val deleted = repo.backup().entries
            val afterDelete = controller()
            assertTrue(runCatching { afterDelete.confirm(afterDelete.review(draft())) }.isFailure)
            assertEquals(deleted, repo.backup().entries)
            assertTrue(repo.currentKinds(setOf("test", "activity", "benchmark", "session", "goal")).isEmpty())
        } finally { db.close() }
    }
}
