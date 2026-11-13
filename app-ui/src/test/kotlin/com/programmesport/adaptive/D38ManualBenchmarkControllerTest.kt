package com.programmesport.adaptive

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D38PersonalLoadedWalk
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
class D38ManualBenchmarkControllerTest {
    private val pack = ContentPack.load()
    private val clock = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC)
    private val c = ManualProtocolConditions(D38PersonalLoadedWalk.ID, segmentId = "SYNTHETIC A to B via lake", carriedKg = 5.5)
    private fun draft() = ManualBenchmarkDraft(c.protocol, "3600", "2026-11-19", "10:17", c, true, true, reportedEffort = "4,5")

    @Test fun durationMassAndEffortMustBeActualExplicitInputsBeforeReview() {
        var writes = 0
        val controller = ManualBenchmarkController(pack, { writes++ }, clock, ZoneOffset.UTC)
        val good = draft()
        for (bad in listOf(good.copy(conditions = c.copy(carriedKg = null)), good.copy(conditions = c.copy(carriedKg = 0.0)),
            good.copy(conditions = c.copy(segmentId = null)), good.copy(reportedEffort = ""), good.copy(reportedEffort = "NaN"),
            good.copy(reportedEffort = "11"), good.copy(reportedEffort = "-1"), good.copy(value = "0"), good.copy(warmupConfirmed = false))) {
            assertThrows(IllegalArgumentException::class.java) { controller.review(bad) }
        }
        val review = controller.review(good)
        assertEquals(c, review.result.conditions!!.manual)
        assertEquals(4.5, review.result.rpe!!, 0.0)
        assertEquals(3600.0, review.result.seconds!!, 0.0)
        assertNull(review.result.attempt)
        assertEquals(0, writes)
    }

    @Test fun confirmedPersonalTimingUsesTheExistingRoomStreamIdempotentlyWithoutCreatingAnActivityOrGoal() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val db = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, clock)
            val controller = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneOffset.UTC, { "SYNTHETIC-d38" })
            val pending = controller.review(draft())
            assertTrue(repo.backup().entries.isEmpty())
            val result = controller.confirm(pending)
            assertEquals(result, controller.confirm(pending))
            val head = repo.current().single()
            assertEquals("test", head.kind)
            assertEquals(result, Codec.json.decodeFromString<TestResult>(head.payload))
            assertTrue(D38PersonalLoadedWalk.qualified(pack, result, clock.millis()))
            repo.delete("test", result.id)
            val deleted = repo.backup().entries
            val retry = ManualBenchmarkController(pack, manualBenchmarkWriter(repo, pack), clock, ZoneOffset.UTC, { result.id })
            assertTrue(runCatching { retry.confirm(retry.review(draft())) }.isFailure)
            assertEquals(deleted, repo.backup().entries)
        } finally { db.close() }
    }
}
