package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.JournalFingerprint
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real local P4/Room owner. No cloud capability, invented goal or Health permission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeadlineTransactionTest {
    private class Fixture {
        var wall = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "s.db"
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        val repo = Repository(db, clock)
        val gateway = AssistantGateway(clock)
        val pack = ContentPack.load()
        suspend fun seed(deadline: Long? = null, held: Boolean = false): Goal {
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC")), wall - 1000)
            val phrase = "Finir la Diagonale des Fous"
            var goal = Goal("ambition-${UUID.randomUUID()}", phrase, null, "free", null, "", 1.0, deadline,
                GoalStatus.ACTIVE, wall - 1000, wall - 500, notes = "SYNTHETIC existing notes",
                ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList()))
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.created + 123, "file", "SYNTHETIC-goal-source")
            wall += 10
            if (held) {
                val facts = repo.ambitionFacts(pack)
                val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts)
                val frozen = HeldPathCodec.capture(project, facts.journal, pack, wall, HeldPathDecision(
                    "SYNTHETIC-held-decision", "SYNTHETIC-held-proposal", PathDecision.ADOPT, wall,
                    JournalFingerprint.of(facts.journal), AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique."))
                goal = goal.copy(heldPath = frozen)
                repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.created + 123, "file", "SYNTHETIC-goal-source")
                wall += 10
            }
            return goal
        }
        suspend fun currentGoal(id: String) = Codec.json.decodeFromString<Goal>(repo.currentKinds(setOf("goal"))
            .single { it.entity == id }.payload)
    }
    private fun check(block: suspend Fixture.() -> Unit) = runBlocking {
        val f = Fixture()
        try { f.block() } finally { f.db.close(); f.context.deleteDatabase(f.name) }
    }

    @Test fun firstDeadlineKeepsEveryOtherFieldSourceAndHeldSnapshotThenReopensAndUndoes() = check {
        val original = seed(held = true)
        val originalRow = repo.currentKinds(setOf("goal")).single()
        val before = repo.backup()
        val deadline = wall + 30 * 86_400_000L
        val prepared = repo.prepareAmbitionDeadline(original, deadline)
        assertEquals(before, repo.backup())
        assertEquals("set_ambition_deadline", prepared.capability)
        val change = prepared.changes(ZoneOffset.UTC).single()
        assertEquals("Échéance", change.labelFr)
        assertEquals("absente", change.beforeFr)
        assertNotEquals("absente", change.afterFr)
        val receipt = repo.confirmAction(prepared, gateway, gateway.approveReviewed(prepared.request, false))
        val confirmed = currentGoal(original.id)
        assertTrue(confirmed.modified >= original.modified)
        val updated = original.copy(deadline = deadline, modified = confirmed.modified)
        assertEquals(updated, confirmed)
        val row = repo.currentKinds(setOf("goal")).single()
        assertEquals(originalRow.source, row.source)
        assertEquals(originalRow.sourceId, row.sourceId)
        assertEquals(originalRow.at, row.at)
        assertEquals(original.heldPath!!.snapshotId, currentGoal(original.id).heldPath!!.snapshotId)
        assertEquals(before.entries.filter { it.kind != "goal" }, repo.backup().entries.filter { it.kind != "goal" })
        val reopenedDb = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val reopened = Repository(reopenedDb, clock)
            assertEquals(updated, Codec.json.decodeFromString<Goal>(reopened.currentKinds(setOf("goal")).single().payload))
        } finally { reopenedDb.close() }
        wall += 7_999
        repo.undoJournalChange(receipt.undo)
        assertEquals(original, currentGoal(original.id))
        val undoneRow = repo.currentKinds(setOf("goal")).single()
        assertEquals(originalRow.payload, undoneRow.payload)
        assertEquals(originalRow.source, undoneRow.source)
        assertEquals(originalRow.sourceId, undoneRow.sourceId)
        assertTrue(repo.currentKinds(setOf("activity", "test", "observation", "session")).isEmpty())
    }

    @Test fun anExistingDeadlineCanBeMovedEarlierOrExplicitlyRemovedWithExactUndo() = check {
        val original = seed(deadline = wall + 60 * 86_400_000L)
        val nearer = wall + 20 * 86_400_000L
        val move = repo.prepareAmbitionDeadline(original, nearer)
        val moved = repo.confirmAction(move, gateway, gateway.approveReviewed(move.request, false))
        // A confirmed change records its modification instant; every other field stays exact.
        currentGoal(original.id).let { now -> assertTrue(now.modified >= original.modified)
            assertEquals(original.copy(deadline = nearer, modified = now.modified), now) }
        repo.undoJournalChange(moved.undo)
        val clear = repo.prepareAmbitionDeadline(currentGoal(original.id), null)
        assertEquals("absente", clear.changes(ZoneOffset.UTC).single().afterFr)
        val cleared = repo.confirmAction(clear, gateway, gateway.approveReviewed(clear.request, false))
        currentGoal(original.id).let { now -> assertTrue(now.modified >= original.modified)
            assertEquals(original.copy(deadline = null, modified = now.modified), now) }
        repo.undoJournalChange(cleared.undo)
        assertEquals(original, currentGoal(original.id))
    }

    @Test fun noChangePastDateOrdinaryGoalInactiveGoalAndForgedExpectedFieldsAreReadOnlyRefusals() = check {
        val original = seed()
        val before = repo.backup()
        listOf<Long?>(null, wall, wall - 1).forEach { deadline ->
            assertTrue(runCatching { repo.prepareAmbitionDeadline(original, deadline) }.isFailure)
            assertEquals(before, repo.backup())
        }
        listOf(original.copy(notes = "forged"), original.copy(name = "forged"), original.copy(modified = wall),
            original.copy(deadline = wall + 1000)).forEach { expected ->
            assertTrue(runCatching { repo.prepareAmbitionDeadline(expected, wall + 10_000) }.isFailure)
        }
        val future = wall + 10_000
        val tampered = repo.prepareAmbitionDeadline(original, future)
        val reviewedPermit = gateway.approveReviewed(tampered.request, false)
        // Test-only corruption, without adding any constructor or setter to the public API.
        ActionDraft::class.java.getDeclaredField("goalAfter").apply { isAccessible = true }
            .set(tampered, original.copy(deadline = future, notes = "forged after review"))
        val refused = runCatching { repo.confirmAction(tampered, gateway, reviewedPermit) }.exceptionOrNull()
        assertNotNull(refused)
        assertTrue(refused!!.message.orEmpty().contains("Ton ambition a changé"))
        assertEquals(before, repo.backup())
        assertTrue(runCatching { repo.confirmAction(tampered, gateway, reviewedPermit) }.isFailure)
        listOf(original.copy(status = GoalStatus.PAUSED), original.copy(status = GoalStatus.COMPLETE),
            original.copy(metric = "run_10k_seconds", quality = "run"), original.copy(id = "ordinary-goal")).forEach { invalid ->
            repo.put("goal", invalid.id, Codec.json.encodeToString(invalid), invalid.created)
            val stable = repo.backup()
            assertTrue(runCatching { repo.prepareAmbitionDeadline(invalid, wall + 10_000) }.isFailure)
            assertEquals(stable, repo.backup())
        }
        assertFalse(CapabilityCatalog.contracts.any { it.id == "set_ambition_deadline" })
    }

    @Test fun missingPermitRecreatedGatewayAndReusedPermitNeverWrite() = check {
        val original = seed()
        val prepared = repo.prepareAmbitionDeadline(original, wall + 86_400_000L)
        val before = repo.backup()
        assertTrue(runCatching { repo.confirmAction(prepared, gateway, null) }.isFailure)
        assertEquals(before, repo.backup())
        val permit = gateway.approveReviewed(prepared.request, false)
        assertTrue(runCatching { Repository(db, clock).confirmAction(prepared, AssistantGateway(clock), permit) }.isFailure)
        assertEquals(before, repo.backup())
        repo.confirmAction(prepared, gateway, permit)
        val after = repo.backup()
        assertTrue(runCatching { repo.confirmAction(prepared, gateway, permit) }.isFailure)
        assertEquals(after, repo.backup())
    }

    @Test fun realAssistantHealthConsentRevocationAndChangedGoalHeadRejectOldReviews() = check {
        val original = seed()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", assistantHealthAccess = true)))
        val beforeRevocation = repo.prepareAmbitionDeadline(original, wall + 86_400_000L)
        val permit = gateway.approveReviewed(beforeRevocation.request, false)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", assistantHealthAccess = false)))
        val revoked = repo.backup()
        assertTrue(runCatching { repo.confirmAction(beforeRevocation, gateway, permit) }.isFailure)
        assertTrue(runCatching { repo.confirmAction(beforeRevocation, gateway, permit) }.isFailure)
        assertEquals(revoked, repo.backup())
        val review = repo.prepareAmbitionDeadline(original, wall + 86_400_000L)
        repo.put("goal", original.id, Codec.json.encodeToString(original.copy(notes = "SYNTHETIC newer note")), original.created)
        val changed = repo.backup()
        assertTrue(runCatching { repo.prepareAmbitionDeadline(original, wall + 86_400_000L) }.isFailure)
        assertTrue(runCatching { repo.confirmAction(review, gateway, gateway.approveReviewed(review.request, false)) }.isFailure)
        assertEquals(changed, repo.backup())
        assertFalse(Snapshot(repo.current(), true).settings.assistantHealthAccess)
    }

    @Test fun aDeadlineThatPassesBeforeConfirmationIsRefusedAndThePermitIsConsumed() = check {
        val original = seed()
        val prepared = repo.prepareAmbitionDeadline(original, wall + 1000)
        val permit = gateway.approveReviewed(prepared.request, false)
        wall += 1001
        val stable = repo.backup()
        assertTrue(runCatching { repo.confirmAction(prepared, gateway, permit) }.isFailure)
        assertEquals(stable, repo.backup())
        assertTrue(runCatching { repo.confirmAction(prepared, gateway, permit) }.isFailure)
        assertEquals(stable, repo.backup())
    }
}
