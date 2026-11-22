package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.PathRevisionEngine
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HeldPathRepositoryTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val pack get() = ContentPack.load()
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private var now = 1_800_000_000_000L
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build().also(restoreOwner::attach)
    private fun test(body: suspend (Repository, LocalDatabase, String) -> Unit) = runBlocking {
        val name = "s.db"; val db = open(name)
        try { body(Repository(db, clock), db, name) } finally { db.close(); context.deleteDatabase(name) }
    }
    private suspend fun project(repo: Repository) = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
    private suspend fun adopt(repo: Repository): ActionReceipt {
        val review = repo.prepareAmbition(project(repo), 0, pack)
        val gateway = AssistantGateway(clock)
        return repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
    }
    private suspend fun confirm(repo: Repository, review: PathDecisionReview): ActionReceipt {
        val gateway = AssistantGateway(clock)
        return repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack)
    }
    private suspend fun saved(repo: Repository): Goal = Codec.json.decodeFromString(repo.currentKinds(setOf("goal")).single().payload)
    private suspend fun refuse(block: suspend () -> Unit) {
        try { block(); fail("Expected refusal") } catch (_: IllegalArgumentException) { }
    }
    private suspend fun changedAvailability(repo: Repository) {
        now += 1000
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = mapOf(1 to 45))))
    }

    @Test fun initialAdoptionIsOneVisibleGoalTwoAtomicRevisionsExactPathBackupReopenAndUndo() = test { repo, db, name ->
        val shown = project(repo)
        val review = repo.prepareAmbition(shown, 0, pack)
        assertTrue(repo.backup().entries.isEmpty())
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        val all = repo.backup()
        assertEquals(2, all.entries.size); assertEquals(1, repo.current().size)
        assertTrue(Journal.validate(all.entries).toString(), Journal.validate(all.entries).isEmpty())
        val read = repo.readAmbitionPath(receipt.entity, pack)
        assertEquals(shown, read.current)
        assertEquals(listOf(all.entries.first().id), read.goal.heldPath!!.referenceEventIds)
        assertEquals(all.entries.first().id, read.before!!.entries.single().id)
        assertEquals(all.entries.last().id, receipt.revision)
        assertEquals(read.goal.modified, Codec.json.decodeFromString<Goal>(all.entries.first().payload).modified)
        assertEquals(1, read.history.size)
        assertNull(PathRevisionEngine.evaluate(read.current!!, read.before!!, read.facts))
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build().also(restoreOwner::attach)
        try {
            val restored = Repository(destination, clock)
            val restoreReceipt=restored.restore(Journal.inspect(Codec.json.encodeToString(all)))
            assertAuthenticatedRestore(restored,restoreReceipt,all.entries,emptyList())
            assertEquals(read.current, restored.readAmbitionPath(receipt.entity, pack).current)
            assertEquals(read.before, restored.readAmbitionPath(receipt.entity, pack).before)
        } finally { destination.close() }
        db.close()
        val reopened = open(name)
        try {
            val restored = Repository(reopened, clock)
            assertEquals(read.current, restored.readAmbitionPath(receipt.entity, pack).current)
            assertEquals(8, restored.undoSecondsLeft(receipt.undo))
            restored.undoJournalChange(receipt.undo)
            assertTrue(restored.current().isEmpty())
            assertEquals(3, restored.backup().entries.size)
        } finally { reopened.close() }
    }

    @Test fun legacyGoalRequiresSeparateVoluntaryP4AndUndoRestoresExactBusinessPayload() = test { repo, _, _ ->
        val goal = AmbitionAdoption.goal(project(repo), 0, now)
        val legacyJson = JsonObject(Codec.json.parseToJsonElement(Codec.json.encodeToString(goal)).jsonObject.filterKeys {
            it !in setOf("baseline", "baselineAt", "exerciseTarget", "lowerIsBetter", "programId", "inheritProgramPriority", "inheritProgramDeadline")
        }).toString()
        repo.put("goal", goal.id, legacyJson)
        val before = repo.backup().entries
        assertNull(repo.readAmbitionPath(goal.id, pack).current)
        refuse { repo.preparePathDecision(goal.id, PathDecision.KEEP_CURRENT, pack) }
        val review = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
        assertEquals(before, repo.backup().entries)
        val receipt = confirm(repo, review)
        assertEquals(goal, saved(repo).copy(heldPath = null))
        val heldRead = repo.readAmbitionPath(goal.id, pack)
        assertNotNull(heldRead.current)
        assertEquals(com.programmesport.chemin.c7.JournalFingerprint.of(heldRead.before!!),
            com.programmesport.chemin.c7.JournalFingerprint.of(heldRead.facts.journal))
        assertEquals(legacyJson, HeldPathCodec.strip(repo.currentKinds(setOf("goal")).single()).payload)
        repo.undoJournalChange(receipt.undo)
        assertEquals(goal, saved(repo)); assertNull(repo.readAmbitionPath(goal.id, pack).current)
        assertEquals(legacyJson, repo.currentKinds(setOf("goal")).single().payload)
        assertTrue(repo.currentKinds(setOf("activity", "session", "test", "observation")).isEmpty())
    }

    @Test fun keepDecisionPersistsSuppressesSameFactAndUndoRestoresProposalThenAdoption() = test { repo, _, _ ->
        val adopted = adopt(repo); val initial = saved(repo)
        changedAvailability(repo)
        val review = repo.preparePathDecision(initial.id, PathDecision.KEEP_CURRENT, pack)
        val beforeConfirm = repo.backup().entries
        assertEquals(beforeConfirm, repo.backup().entries)
        val keepReceipt = confirm(repo, review)
        val kept = repo.readAmbitionPath(initial.id, pack)
        assertEquals(initial.heldPath!!.project, kept.goal.heldPath!!.project)
        assertEquals(initial.heldPath!!.referenceContext, kept.goal.heldPath!!.referenceContext)
        assertEquals(initial.copy(heldPath = null), kept.goal.copy(heldPath = null))
        assertTrue(kept.refusedProposalIds.contains(review.decision.proposalId))
        assertTrue(kept.lastDecision!!.refs.any { it.kind == "settings" && it.revision != null })
        refuse { repo.preparePathDecision(initial.id, PathDecision.ADOPT, pack) }
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build().also(restoreOwner::attach)
        try {
            val restored = Repository(destination, clock); restored.restore(repo.backup())
            assertEquals(kept.refusedProposalIds, restored.readAmbitionPath(initial.id, pack).refusedProposalIds)
            refuse { restored.preparePathDecision(initial.id, PathDecision.ADOPT, pack) }
        } finally { destination.close() }
        repo.undoJournalChange(keepReceipt.undo)
        assertTrue(repo.readAmbitionPath(initial.id, pack).refusedProposalIds.isEmpty())
        val next = repo.preparePathDecision(initial.id, PathDecision.ADOPT, pack)
        val receipt = confirm(repo, next)
        val updated = repo.readAmbitionPath(initial.id, pack)
        assertEquals(initial.copy(heldPath = null), updated.goal.copy(heldPath = null))
        assertEquals(next.goalAfter.heldPath!!.project, updated.goal.heldPath!!.project)
        assertEquals(next.goalAfter.heldPath!!.sourceRevision, updated.current!!.canonicalRevision)
        assertTrue(updated.refusedProposalIds.isEmpty())
        assertEquals(2, updated.history.size)
        assertTrue(repo.currentKinds(setOf("activity", "session")).isEmpty())
        repo.undoJournalChange(receipt.undo)
        assertEquals(initial.heldPath, saved(repo).heldPath)
        assertNotEquals(adopted.revision, receipt.revision)
    }

    @Test fun reviewsAreSingleUseCancelledAndGuardAllHeadsAndPackWithoutAnyWrite() = test { repo, _, _ ->
        adopt(repo); val goal = saved(repo); changedAvailability(repo)
        val cancelled = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
        repo.cancelPathDecisionReview(cancelled)
        val before = repo.backup().entries
        refuse { confirm(repo, cancelled) }; assertEquals(before, repo.backup().entries)
        val stale = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
        val turn = AssistantTurn("SYNTHETIC-turn", "SYNTHETIC-conversation", now, "SYNTHETIC-question", "SYNTHETIC-answer", "fixture")
        repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
        val changed = repo.backup().entries
        refuse { confirm(repo, stale) }; refuse { confirm(repo, stale) }
        assertEquals(changed, repo.backup().entries)
        val packReview = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
        val gateway = AssistantGateway(clock)
        refuse { repo.confirmPathDecision(packReview, gateway, gateway.approveReviewed(packReview.request, false), pack.copy(version = "SYNTHETIC-new-pack")) }
        assertEquals(changed, repo.backup().entries)
        val accepted = repo.preparePathDecision(goal.id, PathDecision.ADOPT, pack)
        confirm(repo, accepted); val committed = repo.backup().entries
        refuse { confirm(repo, accepted) }; assertEquals(committed, repo.backup().entries)
    }

    @Test fun secondGoalRevisionFailureRollsBackCreationAndReviewCannotBeReused() = test { repo, db, _ ->
        val review = repo.prepareAmbition(project(repo), 0, pack)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_fail_held BEFORE INSERT ON journal WHEN NEW.payload LIKE '%\"heldPath\"%' BEGIN SELECT RAISE(ABORT,'SYNTHETIC-held-failure'); END")
        val gateway = AssistantGateway(clock)
        assertTrue(runCatching { repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack) }.isFailure)
        assertTrue(repo.backup().entries.isEmpty()); assertTrue(repo.current().isEmpty())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER synthetic_fail_held")
        refuse { repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack) }
        adopt(repo); assertEquals(1, repo.current().size)
    }

    @Test fun changedDeclaredConditionsReviseOnlyThePathAndPreserveTheNewCanonicalGoalOnUndo() = test { repo, _, _ ->
        adopt(repo)
        val initial = saved(repo)
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        val configuration = AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(requirement.id,
            protocol.id, protocol.version, mapOf("grip" to "supination", "load" to "bodyweight"))))
        now += 1000
        val declared = repo.prepareAmbitionConfiguration(initial.id, configuration, pack)
        val gateway = AssistantGateway(clock)
        repo.confirmAmbitionConfiguration(declared, gateway, gateway.approveReviewed(declared.request, false), pack)
        val goalWithConditions = saved(repo)
        assertEquals(initial.heldPath, goalWithConditions.heldPath)
        val before = repo.backup().entries
        val review = repo.preparePathDecision(initial.id, PathDecision.ADOPT, pack)
        assertEquals(before, repo.backup().entries)
        val proposed = HeldPathCodec.readProject(review.goalAfter.heldPath!!)
        assertEquals("supination", proposed.requirements.single { it.id == requirement.id }.selection.conditions["grip"])
        assertTrue(review.decision.refs.any { it.kind == "goal" && it.revision != null })
        val receipt = confirm(repo, review)
        assertEquals(goalWithConditions.copy(heldPath = null), saved(repo).copy(heldPath = null))
        repo.undoJournalChange(receipt.undo)
        assertEquals(goalWithConditions, saved(repo))
        assertEquals(configuration, saved(repo).ambitionConfiguration)
        assertTrue(repo.currentKinds(setOf("activity", "session", "test", "observation")).isEmpty())
        refuse { repo.preparePathDecision(initial.id, PathDecision.ADOPT, pack.copy(version = "SYNTHETIC-stale-pack")) }
    }

    @Test fun journalOverFiveThousandHeadsAndTwoMegabytesAdoptsExactlyWithoutCopyingItsFacts() = test { repo, _, _ ->
        val observations = (0 until 5000).map { index ->
            val id = "SYNTHETIC-weight-$index"
            Observation(id, "weight", 75.0, "kg", now - 10_000 - index, "UTC",
                Source(Origin.MANUAL, "SYNTHETIC declaration", id, now - 10_000 - index, SourceDataDomain.USER_FILE),
                "SYNTHETIC " + "x".repeat(200))
        }
        val entries = observations.map { observation -> Entry(
            UUID.nameUUIDFromBytes(observation.id.toByteArray(Charsets.UTF_8)).toString(), observation.id,
            "observation", observation.at, observation.at, "UTC", Codec.json.encodeToString(observation)) }
        assertTrue(entries.sumOf { it.payload.toByteArray(Charsets.UTF_8).size } > 2 * 1024 * 1024)
        assertTrue(Journal.validate(entries).isEmpty())
        repo.restore(Backup(Versions.DB, now, entries))
        val source = repo.ambitionFacts(pack)
        val shown = CheminProjector.project(AmbitionUnderstanding.understand(phrase), source)
        val review = repo.prepareAmbition(shown, 0, pack)
        assertEquals(entries.size, repo.backup().entries.size)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        val read = repo.readAmbitionPath(receipt.entity, pack)
        assertEquals(shown, read.current)
        assertEquals(observations, read.before!!.observations)
        assertEquals(5001, read.before!!.entries.size)
        val held = read.goal.heldPath!!
        assertEquals(5001, held.referenceEventIds.size)
        assertTrue(held.referenceContext.toString().toByteArray(Charsets.UTF_8).size < 32 * 1024)
        assertFalse(held.referenceContext.containsKey("observations"))
        assertFalse(held.referenceContext.containsKey("tests"))
        assertFalse(held.referenceContext.containsKey("input"))
        assertEquals(com.programmesport.chemin.c7.JournalFingerprint.of(source.journal), held.lastDecision.factFingerprint)
        assertTrue(Codec.json.encodeToString(held).toByteArray(Charsets.UTF_8).size <= HeldAmbitionPath.MAX_TOTAL_BYTES)
        val portable = repo.backup()
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build().also(restoreOwner::attach)
        try {
            val restored = Repository(destination, clock); restored.restore(portable)
            val reread = restored.readAmbitionPath(receipt.entity, pack)
            assertEquals(read.current, reread.current); assertEquals(read.before, reread.before)
            assertEquals(5001, restored.current().size)
        } finally { destination.close() }
        repo.undoJournalChange(receipt.undo)
        assertEquals(entries, repo.current())
    }

    @Test fun explicitReconfirmationPersistsOnlyFreshBaselineKeepsExactPathAndUndoRestoresIt() = test { repo, _, _ ->
        adopt(repo); val initial = saved(repo)
        refuse { repo.preparePathDecision(initial.id, PathDecision.RECONFIRM_CURRENT, pack) }
        now += 1000
        val activity = Activity("SYNTHETIC-observed", "walk", now - 100, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC actual activity", null, now - 100)), state = ActivityState.COMPLETED)
        repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        val before = repo.backup().entries
        val review = repo.preparePathDecision(initial.id, PathDecision.RECONFIRM_CURRENT, pack)
        assertEquals(before, repo.backup().entries)
        assertEquals(initial.heldPath!!.project, review.goalAfter.heldPath!!.project)
        assertTrue(review.after.contains("sans déduire de progression"))
        val receipt = confirm(repo, review)
        val read = repo.readAmbitionPath(initial.id, pack)
        assertEquals(initial.copy(heldPath = null), read.goal.copy(heldPath = null))
        assertEquals(initial.heldPath!!.project, read.goal.heldPath!!.project)
        assertEquals(initial.heldPath!!.sourceRevision, read.goal.heldPath!!.sourceRevision)
        assertEquals(PathDecision.RECONFIRM_CURRENT, read.lastDecision!!.decision)
        assertTrue(read.before!!.entries.any { it.kind == "activity" && it.entity == activity.id })
        assertEquals(2, read.history.size)
        assertTrue(read.lastDecision!!.refs.any { it.kind == "activity" && it.id == activity.id && it.revision != null })
        assertEquals(activity, Codec.json.decodeFromString<Activity>(repo.currentKinds(setOf("activity")).single().payload))
        refuse { confirm(repo, review) }
        refuse { repo.preparePathDecision(initial.id, PathDecision.RECONFIRM_CURRENT, pack) }
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build().also(restoreOwner::attach)
        try {
            val restored = Repository(destination, clock); restored.restore(repo.backup())
            assertEquals(read.before, restored.readAmbitionPath(initial.id, pack).before)
            assertEquals(read.current, restored.readAmbitionPath(initial.id, pack).current)
            assertEquals(read.history.map { it.decision }, restored.readAmbitionPath(initial.id, pack).history.map { it.decision })
        } finally { destination.close() }
        repo.undoJournalChange(receipt.undo)
        assertEquals(initial, saved(repo))
        assertEquals(activity, Codec.json.decodeFromString<Activity>(repo.currentKinds(setOf("activity")).single().payload))
        assertEquals(1, repo.readAmbitionPath(initial.id, pack).history.size)
    }

    @Test fun reconfirmationRejectsRawPlannedIntentAndChangedPackWithoutPublishingAnything() = test { repo, _, _ ->
        adopt(repo); val goal = saved(repo); now += 1000
        val planned = Activity("SYNTHETIC-intent", "walk", now + 86_400_000, "UTC", duration = 600,
            sources = emptyList(), state = ActivityState.PLANNED)
        repo.put("activity", planned.id, Codec.json.encodeToString(planned), planned.at)
        val before = repo.backup().entries
        refuse { repo.preparePathDecision(goal.id, PathDecision.RECONFIRM_CURRENT, pack) }
        refuse { repo.preparePathDecision(goal.id, PathDecision.RECONFIRM_CURRENT, pack.copy(version = "SYNTHETIC-pack-changed")) }
        assertEquals(before, repo.backup().entries)
        assertEquals(goal, saved(repo))
    }

    @Test fun missingBaselineOrUnknownCodecBackupIsRejectedWithoutPartialPublication() = test { repo, _, _ ->
        val receipt = adopt(repo); val backup = repo.backup()
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build().also(restoreOwner::attach)
        try {
            val restored = Repository(destination, clock)
            val entry = backup.entries.last()
            val goal = Codec.json.decodeFromString<Goal>(entry.payload)
            val missing = backup.copy(entries = listOf(entry.copy(supersedes = null)))
            refuse { restored.restore(missing) }; assertTrue(restored.backup().entries.isEmpty())
            val unknownGoal = goal.copy(heldPath = goal.heldPath!!.copy(version = 99))
            val unknown = backup.copy(entries = backup.entries.dropLast(1) + entry.copy(payload = Codec.json.encodeToString(unknownGoal)))
            refuse { restored.restore(unknown) }; assertTrue(restored.backup().entries.isEmpty())
            assertEquals(receipt.entity, goal.id)
            restored.restore(backup)
            assertNotNull(restored.readAmbitionPath(goal.id, pack).current)
        } finally { destination.close() }
    }
}
