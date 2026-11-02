package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.experience.ambition.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
class AmbitionPathFeedBindingTest {
    private val pack = ContentPack.load()
    private var now = 1_800_000_000_000L
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC",
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
    private fun fixture(block: suspend (Repository, Goal) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(settings), now)
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val protocol = pack.tests.single { it.id == "run_10k" }
            val test = TestResult("SYNTHETIC-feed-test", protocol.id, 3600.0, now - 2 * 86_400_000L,
                true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-feed-test",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                    course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
            repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
            repo.saveActivity(Activity("SYNTHETIC-prior-run", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 4 * 86_400_000L))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes."), repo.ambitionFacts(pack))
            val review = repo.prepareAmbition(project, 0, pack)
            val gateway = AssistantGateway(clock)
            val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
            block(repo, repo.readAmbitionPath(receipt.entity, pack).goal)
        } finally { db.close() }
    }
    private suspend fun decision(repo: Repository, goal: Goal, decision: PathDecision): ActionReceipt {
        val review = repo.preparePathDecision(goal.id, decision, pack)
        val gateway = AssistantGateway(clock)
        return repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack)
    }

    @Test fun realHistoryIsReadOnlyIdempotentAndClockAloneDoesNotCreateABriefLine() = fixture { repo, goal ->
        val before = repo.backup()
        val first = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id, goal.id))
        assertEquals(1, first.events.size)
        assertEquals(AmbitionPathDecisionKind.ADOPTED, first.events.single().kind)
        assertTrue(first.notices.isEmpty()); assertTrue(first.unavailable.toString(), first.unavailable.isEmpty())
        assertEquals(first, AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id)))
        now += 86_400_000L
        val tomorrow = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(first.events, tomorrow.events)
        assertTrue(tomorrow.notices.isEmpty())
        assertEquals(before.entries, repo.backup().entries)
    }

    @Test fun realBudgetProposalKeepUndoAndAdoptProduceOnlySurvivingDecisionRows() = fixture { repo, goal ->
        now += 1000
        repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(weeklyMinutes = (1..7).associateWith { 90 })), now)
        val before = repo.backup()
        val proposal = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(proposal.unavailable.toString(), 1, proposal.notices.size)
        val head = repo.current().single { it.kind == "settings" }
        assertTrue(proposal.notices.single().sources.any { it.kind == "settings" && it.revision == head.id && it.at == head.recorded })
        assertEquals(before.entries, repo.backup().entries)
        val kept = decision(repo, goal, PathDecision.KEEP_CURRENT)
        val keptFeed = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(listOf(AmbitionPathDecisionKind.KEPT, AmbitionPathDecisionKind.ADOPTED), keptFeed.events.map { it.kind })
        assertTrue(keptFeed.notices.isEmpty())
        repo.undoJournalChange(requireNotNull(kept.undo))
        val restored = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(proposal.events, restored.events)
        assertEquals(proposal.notices.single().proposalId, restored.notices.single().proposalId)
        decision(repo, goal, PathDecision.ADOPT)
        val revised = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(AmbitionPathDecisionKind.REVISED, revised.events.first().kind)
        assertTrue(revised.notices.isEmpty())
        assertEquals(before.entries.filter { it.kind in setOf("activity", "raw_activity", "test", "session") },
            repo.backup().entries.filter { it.kind in setOf("activity", "raw_activity", "test", "session") })
    }

    @Test fun businessEditDoesNotDuplicateADecisionAndDeletionNeverReusesTheOldFeed() = fixture { repo, goal ->
        val initial = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        now += 1000
        repo.put("goal", goal.id, Codec.json.encodeToString(goal.copy(notes = "SYNTHETIC · note seulement")), now)
        assertEquals(initial.events, AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id)).events)
        repo.deleteGoal(goal.id)
        val gone = AmbitionPathFeedBinding.load(repo, pack, emptyList())
        assertTrue(gone.events.isEmpty()); assertTrue(gone.notices.isEmpty())
        val staleId = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertTrue(staleId.events.isEmpty()); assertTrue(staleId.notices.isEmpty())
        assertEquals(1, staleId.unavailable.size)
    }

    @Test fun anUnreadableCurrentConfigurationPreservesCanonicalHistoryWithoutAFalseStableNotice() = fixture { repo, goal ->
        val read = repo.readAmbitionPath(goal.id, pack)
        val stale = AmbitionConfiguration(goal.name, "unknown-pack", "a".repeat(64), emptyList())
        val scene = AmbitionPathFeedBinding.read(read.copy(goal = goal.copy(ambitionConfiguration = stale)))
        assertEquals(1, scene.events.size)
        assertTrue(scene.notices.isEmpty()); assertEquals(1, scene.unavailable.size)
    }

    @Test fun anActivePainCreatesASourcedSafetyLineWithoutRecordingADecision() = fixture { repo, goal ->
        now += 1000
        val pain = Pain("SYNTHETIC-feed-pain", "knee", "gauche", 4, now - 86_400_000L,
            "course", setOf("no_impact"))
        repo.put("pain", pain.id, Codec.json.encodeToString(pain), pain.at)
        val before = repo.backup()
        val scene = AmbitionPathFeedBinding.load(repo, pack, listOf(goal.id))
        assertEquals(scene.unavailable.toString(), 1, scene.notices.size)
        assertTrue(scene.notices.single().safetyHold)
        val head = repo.current().single { it.kind == "pain" }
        assertTrue(scene.notices.single().sources.any { it.kind == "pain" && it.revision == head.id })
        val read = repo.readAmbitionPath(goal.id, pack)
        val refusedSafety = AmbitionPathFeedBinding.read(read.copy(refusedProposalIds = setOf(scene.notices.single().proposalId)))
        assertTrue("Garder le document ne lève pas la sécurité.", refusedSafety.notices.single().safetyHold)
        assertEquals(scene.notices.single().sources, refusedSafety.notices.single().sources)
        assertEquals(1, scene.events.size)
        assertEquals(before.entries, repo.backup().entries)
    }
}
