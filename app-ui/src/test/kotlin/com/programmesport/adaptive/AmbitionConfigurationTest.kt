package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionProtocols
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionConfigurationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private val pack get() = ContentPack.load()
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private var now = 1_800_000_000_000L
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
    private fun test(body: suspend (Repository, LocalDatabase, String) -> Unit) = runBlocking {
        val name = "c.db"; val db = open(name)
        try { body(Repository(db, clock), db, name) } finally { db.close(); context.deleteDatabase(name) }
    }
    private fun config(grip: String? = "pronation", unknown: Boolean = false): AmbitionConfiguration {
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val p = pack.tests.single { it.id == "hang_max" }
        return AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(requirement.id,
            if (unknown) null else p.id, if (unknown) null else p.version, mapOf("grip" to grip, "load" to if (unknown) null else "bodyweight"))))
    }
    private suspend fun adopt(repo: Repository, configuration: AmbitionConfiguration? = config()): ActionReceipt {
        val facts = repo.ambitionFacts(pack)
        val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts,
            AmbitionProtocols.selections(phrase, pack, configuration))
        val review = repo.prepareAmbition(project, 0, pack, configuration = configuration)
        val gateway = AssistantGateway(clock)
        return repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
    }
    private suspend fun saved(repo: Repository): Goal = repo.currentKinds(setOf("goal")).single()
        .let { Codec.json.decodeFromString(it.payload) }
    private suspend fun refuse(block: suspend () -> Unit) {
        try { block(); fail("Expected a refusal") } catch (_: IllegalArgumentException) { }
    }
    private suspend fun change(repo: Repository, goalId: String, configuration: AmbitionConfiguration?): ActionReceipt {
        val review = repo.prepareAmbitionConfiguration(goalId, configuration, pack)
        val gateway = AssistantGateway(clock)
        return repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack)
    }

    @Test fun chosenProtocolSurvivesAdoptionReopenAndCanonicalBackupRestoreWithoutMeasurements() = test { repo, db, name ->
        val expected = config()
        val receipt = adopt(repo, expected)
        val goal = saved(repo)
        assertEquals(expected, goal.ambitionConfiguration)
        assertEquals(phrase, goal.name); assertNull(goal.target); assertNull(goal.baseline); assertEquals("", goal.unit)
        assertEquals(1, repo.current().size)
        assertTrue(repo.currentKinds(setOf("test", "observation", "activity", "session", "benchmark")).isEmpty())
        assertEquals(receipt.entity, goal.id)
        val backup = Journal.inspect(Codec.json.encodeToString(repo.backup()))
        val destination = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        try {
            restoreOwner.attach(destination)
            val target = Repository(destination, clock)
            target.restore(backup)
            assertEquals(goal, saved(target))
            assertEquals(AmbitionProtocols.selections(goal, pack), AmbitionProtocols.selections(saved(target), pack))
        } finally { destination.close() }
        db.close()
        val reopened = open(name)
        try {
            val actual = saved(Repository(reopened, clock))
            assertEquals(goal, actual)
            val project = CheminProjector.project(AmbitionUnderstanding.understand(actual.name), Repository(reopened, clock).ambitionFacts(pack),
                AmbitionProtocols.selections(actual, pack))
            assertTrue(project.sessions.isEmpty())
            assertTrue(project.capacities.states.all { it.value == null })
        } finally { reopened.close() }
    }

    @Test fun updatingOnlyConfigurationUsesFreshP4RevisionAndEightSecondCanonicalUndo() = test { repo, _, _ ->
        adopt(repo, null)
        val before = saved(repo); val history = repo.backup().entries
        val review = repo.prepareAmbitionConfiguration(before.id, config(), pack)
        assertEquals(history, repo.backup().entries)
        assertEquals(before, review.goalBefore)
        assertEquals(before.copy(ambitionConfiguration = config(), modified = now), review.goalAfter)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack)
        assertEquals(config(), saved(repo).ambitionConfiguration)
        assertEquals(8, repo.undoSecondsLeft(receipt.undo))
        now += 7_999
        repo.undoJournalChange(receipt.undo)
        assertEquals(before, saved(repo))
        assertEquals(4, repo.backup().entries.size)
        assertEquals(receipt.revision, repo.backup().entries.last().supersedes)
        assertTrue(repo.currentKinds(setOf("test", "activity", "session")).isEmpty())
    }

    @Test fun explicitUnknownAndClearAreDifferentAndNeverChooseTheFirstProtocol() = test { repo, _, _ ->
        adopt(repo, null)
        val id = saved(repo).id
        change(repo, id, config(grip = null, unknown = true))
        val unknown = saved(repo).ambitionConfiguration!!
        assertNull(unknown.choices.single().protocolId)
        assertTrue(unknown.choices.single().conditions.containsKey("grip"))
        assertNull(unknown.choices.single().conditions["grip"])
        assertTrue(AmbitionProtocols.selections(saved(repo), pack).values.all { it.scopeId == null })
        change(repo, id, null)
        assertNull(saved(repo).ambitionConfiguration)
        assertFalse(Codec.json.encodeToString(saved(repo)).contains("ambitionConfiguration"))
    }

    @Test fun stalePhrasePackOrCanonicalRevisionAndMissingPermitNeverOverwriteTheGoal() = test { repo, _, _ ->
        adopt(repo)
        val original = saved(repo)
        val review = repo.prepareAmbitionConfiguration(original.id, config("supination"), pack)
        val changedPack = pack.copy(tests = pack.tests.map { if (it.id == "hang_max") it.copy(warmup = "SYNTHETIC changed warmup") else it })
        val gateway = AssistantGateway(clock)
        refuse { repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), changedPack) }
        assertEquals(original, saved(repo))
        refuse { repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack) }
        val second = repo.prepareAmbitionConfiguration(original.id, config("supination"), pack)
        repo.put("goal", original.id, Codec.json.encodeToString(original.copy(name = phrase + " Autrement.")))
        val edited = saved(repo)
        refuse { repo.confirmAmbitionConfiguration(second, gateway, gateway.approveReviewed(second.request, false), pack) }
        assertEquals(edited, saved(repo))
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(edited, pack) }
        refuse { repo.prepareAmbitionConfiguration(edited.id, config(), pack) }
        repo.put("goal", original.id, Codec.json.encodeToString(original))
        val missing = repo.prepareAmbitionConfiguration(original.id, config("supination"), pack)
        refuse { repo.confirmAmbitionConfiguration(missing, gateway, null, pack) }
        assertEquals(original, saved(repo))
    }

    @Test fun reviewPayloadIsFrozenAndCancellationExpiryAndASecondCallbackHaveNoAuthority() = test { repo, _, _ ->
        adopt(repo)
        val goal = saved(repo)
        val cancelled = repo.prepareAmbitionConfiguration(goal.id, config("supination"), pack)
        repo.cancelAmbitionConfigurationReview(cancelled)
        val gateway = AssistantGateway(clock)
        refuse { repo.confirmAmbitionConfiguration(cancelled, gateway, gateway.approveReviewed(cancelled.request, false), pack) }
        val expired = repo.prepareAmbitionConfiguration(goal.id, config("supination"), pack)
        now += com.programmesport.chemin.c6.AmbitionAdoption.REVIEW_MILLIS + 1 // V1.1 : délai de revue porté à 15 min
        refuse { repo.confirmAmbitionConfiguration(expired, gateway, gateway.approveReviewed(expired.request, false), pack) }
        val review = repo.prepareAmbitionConfiguration(goal.id, config("supination"), pack)
        @Suppress("UNCHECKED_CAST")
        val exposed = review.goalAfter.ambitionConfiguration!!.choices.single().conditions as MutableMap<String, String?>
        exposed["grip"] = "SYNTHETIC tampered after review"
        val receipt = repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack)
        assertEquals("supination", saved(repo).ambitionConfiguration!!.choices.single().conditions["grip"])
        val committed = repo.backup().entries
        refuse { repo.confirmAmbitionConfiguration(review, gateway, gateway.approveReviewed(review.request, false), pack) }
        assertEquals(committed, repo.backup().entries)
        assertNotNull(receipt.undo)
    }

    @Test fun failedCanonicalInsertRollsBackAndConsumesReviewAndMalformedConfigurationCannotRestore() = test { repo, db, _ ->
        adopt(repo)
        val goal = saved(repo); val before = repo.backup()
        val review = repo.prepareAmbitionConfiguration(goal.id, config("supination"), pack)
        val gateway = AssistantGateway(clock); val permit = gateway.approveReviewed(review.request, false)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_configuration_failure BEFORE INSERT ON journal WHEN NEW.kind='goal' BEGIN SELECT RAISE(ABORT,'synthetic configuration failure'); END")
        var failed = false
        try { repo.confirmAmbitionConfiguration(review, gateway, permit, pack) } catch (_: Exception) { failed = true }
        assertTrue(failed); assertEquals(before.entries, repo.backup().entries)
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER synthetic_configuration_failure")
        refuse { repo.confirmAmbitionConfiguration(review, gateway, permit, pack) }
        val invalid = goal.copy(ambitionConfiguration = goal.ambitionConfiguration!!.copy(packFingerprint = "invalid"))
        val malformed = before.copy(entries = before.entries.map { it.copy(payload = Codec.json.encodeToString(invalid)) })
        refuse { repo.restore(malformed) }
        assertEquals(before.entries, repo.backup().entries)
    }
}
