package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.experience.ambition.AmbitionPathTimeline
import com.programmesport.experience.timeline.*
import java.time.*
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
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
class AmbitionPathFeedReviewFixesTest {
    private val pack = ContentPack.load()
    private var now = Instant.parse("2026-11-02T12:00:00Z").toEpochMilli()
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private fun fixture(zoneId: String? = "UTC", block: suspend (Repository, Goal) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = zoneId,
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val p = pack.tests.single { it.id == "run_10k" }
            fun result(id: String, daysAgo: Int, seconds: Double) = TestResult(id, p.id, seconds, now - daysAgo * 86_400_000L,
                true, true, context = "standardized", version = p.version, attempt = id,
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)),
                seconds = seconds, distanceM = 10000.0, lowerIsBetter = true)
            for (t in listOf(result("SYNTHETIC-target", 2, 3600.0), result("SYNTHETIC-neighbour", 4, 3700.0)))
                repo.put("test", t.id, Codec.json.encodeToString(t), t.at)
            repo.saveActivity(Activity("SYNTHETIC-prior-run", "run", now - 5 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · déclaré", at = now - 5 * 86_400_000L))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes."), repo.ambitionFacts(pack))
            val review = repo.prepareAmbition(project, 0, pack)
            val gateway = AssistantGateway(clock)
            val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
            block(repo, repo.readAmbitionPath(receipt.entity, pack).goal)
        } finally { db.close() }
    }

    @Test fun anOldAdoptionWithoutTimezoneRemainsFindableNearMidnightBeforeTheDstTransition() {
        val old = Instant.parse("2022-11-06T00:30:00Z").toEpochMilli()
        val originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        try {
            now = old
            fixture(zoneId = null) { repo, goal ->
                now = Instant.parse("2026-11-02T12:00:00Z").toEpochMilli()
                val scene = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
                val event = scene.events.single()
                val phone = ZoneId.systemDefault()
                assertEquals(LocalDate.of(2022, 11, 5), event.day)
                val canonicalDecision = repo.readAmbitionPath(goal.id, pack).history.single()
                assertEquals(canonicalDecision.recordedAt, event.at)
                val input = TimelineInput(emptyList(), nowAt = now, zone = phone)
                assertTrue(AmbitionPathTimeline.scene(input, TimeScale.DAYS, scene.events).bucketOf(event.day) >= 0)
                assertEquals(canonicalDecision.eventId, event.eventRevision)
            }
        } finally { TimeZone.setDefault(originalZone) }
    }

    @Test fun aCorrectedTestAloneShowsTheExactAuthenticatedEntryAndNeverTheNeighbour() = fixture { repo, goal ->
        val target = Codec.json.decodeFromString<TestResult>(repo.current().single { it.kind == "test" && it.entity == "SYNTHETIC-target" }.payload)
        now += 1000
        val corrected = target.copy(value = 3300.0, seconds = 3300.0)
        repo.put("test", target.id, Codec.json.encodeToString(corrected), target.at)
        val targetHead = repo.current().single { it.kind == "test" && it.entity == target.id }
        // Same protocol/version, newer recording time, different result and attempt: never a substitute witness.
        now += 1000
        val neighbour = repo.current().single { it.kind == "test" && it.entity == "SYNTHETIC-neighbour" }
        repo.put("test", neighbour.entity, neighbour.payload, neighbour.at)
        val beforeRead = repo.backup().entries
        val scene = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(scene.unavailable.toString(), 1, scene.notices.size)
        val proof = scene.notices.single().sources.single { it.kind == "test" }
        assertEquals(target.id, proof.id)
        assertEquals(targetHead.id, proof.revision)
        assertEquals(targetHead.recorded, proof.at)
        assertNotEquals(target.version, proof.revision)
        assertFalse(scene.notices.single().sources.any { it.id == neighbour.entity })
        assertEquals(beforeRead, repo.backup().entries)
    }

    @Test fun anExpiredRestrictionRemovesTheSuspensionWithoutAWriteOrAResolutionDecision() = fixture { repo, goal ->
        val pain = Pain("SYNTHETIC-until", "knee", "left", 4, now, "SYNTHETIC · déclaré", setOf("no_run"), until = now + 1000)
        repo.put("pain", pain.id, Codec.json.encodeToString(pain), pain.at)
        val active = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertTrue(active.notices.single().safetyHold)
        val raw = repo.backup().entries
        now = pain.until!!
        val expired = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertTrue(expired.notices.none { it.safetyHold })
        assertEquals(active.events, expired.events)
        assertEquals(raw, repo.backup().entries)
        assertEquals("active", Codec.json.decodeFromString<Pain>(repo.current().single { it.kind == "pain" }.payload).status)
    }
}
