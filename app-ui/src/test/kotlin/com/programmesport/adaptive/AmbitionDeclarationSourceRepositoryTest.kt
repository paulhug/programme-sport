package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Canonical source transactions, strict restoration and exact-reference invalidation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeclarationSourceRepositoryTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private class MutableClock(var now: Long) : Clock() {
        override fun instant() = Instant.ofEpochMilli(now)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }
    private val clock = MutableClock(1_800_000_000_000L)
    private val pack = ContentPack.load()
    private lateinit var db: LocalDatabase
    private lateinit var repo: Repository
    private val kind = AmbitionDeclarationDrafts.SOURCE_KIND
    private fun draft(sequence: String = "bike→run") = AmbitionDeclarationDrafts.configure(
        "SYNTHETIC · mon enchaînement", D35CanonicalDeclarations.BRICK, mapOf("sequence" to sequence), pack)
    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        repo = Repository(db, clock)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 180,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })), clock.now)
        pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), clock.now) }
    }
    @After fun close() = db.close()
    private suspend fun confirm(review: AmbitionDeclarationReview): ActionReceipt {
        val gateway = AssistantGateway(clock)
        return repo.confirmAmbitionDeclaration(review, gateway, gateway.approveReviewed(review.request, review.request.operation == AssistantOperation.DELETE), pack)
    }

    @Test fun creatingMetadataViaP4AddsNoCoachGoalPriorityDoseOrSportingFactAndRestoresExactly() = runBlocking {
        val before = repo.ambitionFacts(pack)
        val beforeHeads = repo.backup().entries
        val coach = Coach.build(pack, before.journal.input, before.journal.tests, clock.now, zone = ZoneOffset.UTC)
        val review = repo.prepareAmbitionDeclaration(draft(), pack)
        assertEquals(beforeHeads, repo.backup().entries)
        val receipt = confirm(review)
        val after = repo.ambitionFacts(pack)
        assertEquals(before.journal.input, after.journal.input)
        assertEquals(before.journal.tests, after.journal.tests)
        assertEquals(com.programmesport.chemin.c7.JournalFingerprint.of(before.journal), com.programmesport.chemin.c7.JournalFingerprint.of(after.journal))
        assertNotEquals(before.canonicalRevision, after.canonicalRevision)
        val afterCoach = Coach.build(pack, after.journal.input, after.journal.tests, clock.now, zone = ZoneOffset.UTC)
        assertEquals(coach.periodization, afterCoach.periodization)
        assertEquals(coach.candidates, afterCoach.candidates)
        assertEquals(emptyList<Entry>(), repo.currentKinds(setOf("goal", "activity", "session", "test", "observation")))
        val source = repo.currentKinds(setOf(kind)).single()
        assertEquals(receipt.revision, source.id)
        assertEquals(draft(), Codec.json.decodeFromString<AmbitionConfiguration>(source.payload))
        val otherDb = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            restoreOwner.attach(otherDb)
            val restored = Repository(otherDb, clock)
            restored.restore(repo.backup())
            assertEquals(listOf(source), restored.currentKinds(setOf(kind)))
            assertEquals(before.journal.input, restored.ambitionFacts(pack).journal.input)
        } finally { otherDb.close() }
        repo.undoJournalChange(requireNotNull(receipt.undo))
        assertTrue(repo.currentKinds(setOf(kind)).isEmpty())
        assertEquals(before.journal.input, repo.ambitionFacts(pack).journal.input)
    }

    @Test fun frozenEditsDeletionAndUndoOnlyTouchTheChosenMetadataSource() = runBlocking {
        val created = confirm(repo.prepareAmbitionDeclaration(draft(), pack))
        val before = repo.currentKinds(setOf(kind)).single()
        val mutableFields = mutableMapOf<String, String?>("scope_id" to D35CanonicalDeclarations.BRICK, "sequence" to "run→bike")
        val config = draft().copy(choices = listOf(AmbitionProtocolChoice("declaration", conditions = mutableFields)))
        val review = repo.prepareAmbitionDeclaration(config, pack, created.entity)
        mutableFields["sequence"] = "swim→bike"
        val edited = confirm(review)
        assertEquals("run→bike", Codec.json.decodeFromString<AmbitionConfiguration>(repo.currentKinds(setOf(kind)).single().payload)
            .choices.single().conditions["sequence"])
        repo.undoJournalChange(requireNotNull(edited.undo))
        assertEquals(before.payload, repo.currentKinds(setOf(kind)).single().payload)
        val unverifiedDelete = repo.prepareDeleteAmbitionDeclaration(created.entity, pack)
        val gateway = AssistantGateway(clock)
        assertEquals(GatewayDecision.REQUIRE_SYSTEM_AUTH, gateway.inspect(unverifiedDelete.request))
        assertTrue(runCatching { repo.confirmAmbitionDeclaration(unverifiedDelete, gateway,
            gateway.approveReviewed(unverifiedDelete.request, false), pack) }.isFailure)
        assertEquals(before.payload, repo.currentKinds(setOf(kind)).single().payload)
        val deletion = confirm(repo.prepareDeleteAmbitionDeclaration(created.entity, pack))
        assertTrue(repo.currentKinds(setOf(kind)).isEmpty())
        repo.undoJournalChange(requireNotNull(deletion.undo))
        assertEquals(before.payload, repo.currentKinds(setOf(kind)).single().payload)
        assertTrue(repo.currentKinds(setOf("goal", "activity", "test", "session")).isEmpty())
    }

    @Test fun cancellationExpiryChangedHeadsAndDuplicateConfirmationCannotWrite() = runBlocking {
        val canceled = repo.prepareAmbitionDeclaration(draft(), pack)
        repo.cancelAmbitionDeclarationReview(canceled)
        assertTrue(runCatching { confirm(canceled) }.isFailure)
        val expired = repo.prepareAmbitionDeclaration(draft(), pack)
        clock.now += com.programmesport.chemin.c6.AmbitionAdoption.REVIEW_MILLIS
        assertTrue(runCatching { confirm(expired) }.isFailure)
        val stale = repo.prepareAmbitionDeclaration(draft(), pack)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC")), clock.now)
        assertTrue(runCatching { confirm(stale) }.isFailure)
        assertTrue(repo.currentKinds(setOf(kind)).isEmpty())
        val valid = repo.prepareAmbitionDeclaration(draft(), pack)
        confirm(valid)
        val heads = repo.backup().entries
        assertTrue(runCatching { confirm(valid) }.isFailure)
        assertEquals(heads, repo.backup().entries)
        assertEquals(1, repo.currentKinds(setOf(kind)).size)
    }

    @Test fun rawJournalAndRestoreKeepTheSourceGrammarClosedAndAnOldBackupReadable() = runBlocking {
        val legacy = repo.backup()
        val good = draft()
        val choice = good.choices.single()
        val invalid = listOf(
            good.copy(choices = emptyList()),
            good.copy(choices = listOf(choice.copy(protocolId = "pushup_max", protocolVersion = "1"))),
            good.copy(choices = listOf(choice.copy(conditions = emptyMap(),
                declarationRef = AmbitionDeclarationReference("AMBITION_CONFIGURATION", "other", "revision", 1, "declaration")))),
            good.copy(choices = listOf(choice.copy(conditions = choice.conditions + ("dose" to "999")))),
            good.copy(choices = listOf(choice.copy(conditions = choice.conditions + ("sequence" to null)))),
        )
        invalid.forEachIndexed { index, bad ->
            assertTrue(runCatching { repo.put(kind, "SYNTHETIC-invalid-$index", Codec.json.encodeToString(bad), clock.now) }.isFailure)
        }
        assertTrue(repo.currentKinds(setOf(kind)).isEmpty())
        val old = good.copy(packVersion = "historical-pack", packFingerprint = "0".repeat(64))
        // Old declarations can remain readable; only current, explicitly rereviewed metadata can be admitted.
        repo.put(kind, "SYNTHETIC-historical", Codec.json.encodeToString(old), clock.now)
        assertTrue(runCatching { repo.prepareAmbitionDeclaration(old, pack, "SYNTHETIC-historical") }.isFailure)
        val otherDb = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            restoreOwner.attach(otherDb)
            val restored = Repository(otherDb, clock)
            restored.restore(legacy)
            assertEquals(emptyList<Entry>(), restored.currentKinds(setOf(kind, "goal")))
            restored.restore(repo.backup())
            assertEquals(old, Codec.json.decodeFromString<AmbitionConfiguration>(restored.currentKinds(setOf(kind)).single().payload))
            assertEquals(emptyList<Entry>(), restored.currentKinds(setOf("goal", "test", "activity", "session")))
        } finally { otherDb.close() }
    }

    @Test fun editingASelectedMetadataSourceDoesNotRewriteItsGoalAndPageAndBodyFailClosed() = runBlocking {
        val source = confirm(repo.prepareAmbitionDeclaration(draft(), pack))
        val phrase = DeclarationReferenceFixtures.PHRASE
        val facts = repo.ambitionFacts(pack)
        val question = com.programmesport.chemin.c6.AmbitionProtocols.catalogue(facts, phrase)
            .single { row -> row.declarations.any { it.reference.id == source.entity } }
        val reference = question.declarations.single().reference
        val cfg = com.programmesport.chemin.c6.AmbitionProtocols.configure(phrase, pack,
            listOf(AmbitionProtocolChoice(question.requirement.id, declarationRef = reference)))
        val project = com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase), facts,
            com.programmesport.chemin.c6.AmbitionProtocols.selections(phrase, facts, cfg))
        val review = repo.prepareAmbition(project, 0, pack, configuration = cfg)
        val gateway = AssistantGateway(clock)
        val adopted = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        clock.now += 10
        val goalHead = repo.currentHead("goal", adopted.entity)!!
        val goal = Codec.json.decodeFromString<Goal>(goalHead.payload)
        val body = BodyAmbitionBinding.read(repo, pack, com.programmesport.anatomy.AnatomyV2.default.taxonomy)
        assertNull(body.goals.single().unavailableFr)
        assertTrue(body.goals.single().demands.any { it.selection.conditions["declaration_revision"] == reference.revision })
        assertTrue(AmbitionPathFeedBinding.read(repo.readAmbitionPath(goal.id, pack)).unavailable.isEmpty())
        val restoredDb = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            restoreOwner.attach(restoredDb)
            val restored = Repository(restoredDb, clock)
            restored.restore(repo.backup())
            val restoredRead = restored.readAmbitionPath(goal.id, pack)
            assertEquals(goal, restoredRead.goal)
            assertEquals(reference.revision, com.programmesport.chemin.c6.AmbitionProtocols.selections(restoredRead.goal, restoredRead.facts)
                .getValue(question.requirement.id).conditions["declaration_revision"])
            assertTrue(AmbitionPathFeedBinding.read(restoredRead).unavailable.isEmpty())
            assertEquals(repo.currentKinds(setOf(kind)), restored.currentKinds(setOf(kind)))
        } finally { restoredDb.close() }

        clock.now += 10
        confirm(repo.prepareAmbitionDeclaration(draft("run→bike"), pack, source.entity))
        clock.now += 10
        assertEquals(goalHead, repo.currentHead("goal", goal.id))
        assertTrue(runCatching { com.programmesport.chemin.c6.AmbitionProtocols.selections(goal, repo.ambitionFacts(pack)) }.isFailure)
        val unavailable = AmbitionPageBinding.read(repo, pack, goal.id)
        assertFalse(unavailable.isCurrent)
        assertTrue(unavailable.path.sessions.isEmpty())
        assertTrue(AmbitionPathFeedBinding.read(repo.readAmbitionPath(goal.id, pack)).unavailable.isNotEmpty())
        val bodyAfter = BodyAmbitionBinding.read(repo, pack, com.programmesport.anatomy.AnatomyV2.default.taxonomy)
        assertNotNull(bodyAfter.goals.single().unavailableFr)
        assertTrue(bodyAfter.goals.single().demands.isEmpty())
        assertEquals(cfg, Codec.json.decodeFromString<Goal>(repo.currentHead("goal", goal.id)!!.payload).ambitionConfiguration)
        assertTrue(repo.currentKinds(setOf("activity", "session", "test", "observation")).isEmpty())
    }
}
