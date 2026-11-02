package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.ambition.ProofSource
import java.util.UUID
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.channels.Channel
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
class ProofSourceControllerTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val p = pack.tests.single { it.id == "hang_max" }
    private val original = TestResult("synthetic-proof", p.id, 40.0, now, true, true,
        context = "standardized", version = p.version, attempt = "synthetic-proof", seconds = 40.0,
        conditions = BenchmarkConditions("pronation", warmupDose = 1))
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun fixture(body: suspend (Repository, LocalDatabase, CoroutineScope) -> Unit) = runBlocking {
        val name = "SYNTHETIC-proof-${UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try { body(Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)), db, scope) }
        finally { scope.cancel(); db.close(); context.deleteDatabase(name) }
    }
    private suspend fun head(repo: Repository, kind: String, id: String) = repo.currentKinds(setOf(kind)).single { it.entity == id }
    private suspend fun shown(controller: ProofSourceController, status: String) = withTimeout(10_000) {
        controller.state.first { it?.scene?.statusFr == status }!!
    }

    @Test fun anAmendmentKeepsTheExactCitedValueAndAnExplicitCurrentGestureIsDistinct() = fixture { repo, db, scope ->
        repo.put("test", original.id, Codec.json.encodeToString(original), original.at)
        val first = head(repo, "test", original.id)
        val source = ProofSource("test", original.id, original.at, "synthetic", first.id)
        val controller = ProofSourceController(scope, ProofSourceReader(db), pack)
        val before = db.events().all().size
        controller.open(source)
        val current = shown(controller, "Version citée · actuelle")
        assertTrue(current.scene!!.exactCitation)
        assertTrue(current.scene!!.fields.any { it.valueFr == "40 s" })
        assertEquals(before, db.events().all().size)
        repo.put("test", original.id, Codec.json.encodeToString(original.copy(value = 99.0, seconds = 99.0)), original.at)
        val archived = shown(controller, "Version citée · historique")
        assertTrue(archived.scene!!.fields.any { it.valueFr == "40 s" })
        assertTrue(archived.scene!!.fields.none { it.valueFr == "99 s" })
        controller.openCurrentVersion()
        val distinct = shown(controller, "Version actuelle · consultation distincte")
        assertFalse(distinct.scene!!.exactCitation)
        assertTrue(distinct.scene!!.fields.any { it.valueFr == "99 s" })
        assertEquals(source, distinct.source)
        controller.close()
        assertNull(controller.state.value)
        assertEquals(before + 1, db.events().all().size)
        val reread = ProofSourceReader(db).read(SourceRef("test", original.id, first.id, original.at))
        assertEquals(ProofSourceStatus.EXACT_ARCHIVED, reread.status)
        assertEquals(original, Codec.json.decodeFromString(TestResult.serializer(), reread.entry!!.payload))
    }

    @Test fun anExplicitCurrentConsultationMustKeepItsChosenRevisionAfterAnotherAmendment() = fixture { repo, db, scope ->
        repo.put("test", original.id, Codec.json.encodeToString(original), original.at)
        val reference = SourceRef("test", original.id, head(repo, "test", original.id).id, original.at)
        val events = Channel<ProofSourceRead>(Channel.UNLIMITED)
        val observing = scope.launch { ProofSourceReader(db).observe(reference, true).collect { events.send(it) } }
        val selected = withTimeout(10_000) { events.receive() }
        assertEquals(ProofSourceStatus.CURRENT_DISTINCT, selected.status)
        repo.put("test", original.id, Codec.json.encodeToString(original.copy(value = 99.0, seconds = 99.0)), original.at)
        val amended = withTimeout(10_000) { events.receive() }
        assertEquals("A second amendment must not silently substitute a new measure", selected.entry!!.id, amended.entry!!.id)
        assertEquals(ProofSourceStatus.DISTINCT_ARCHIVED, amended.status)
        assertTrue(amended.canOpenCurrent)
        observing.cancel(); events.close()
    }

    @Test fun aTombstoneClearsAnOpenConsultationAndNeverResurrectsArchivedPayloads() = fixture { repo, db, scope ->
        repo.put("test", original.id, Codec.json.encodeToString(original), original.at)
        val source = ProofSource("test", original.id, original.at, null, head(repo, "test", original.id).id)
        val controller = ProofSourceController(scope, ProofSourceReader(db), pack)
        controller.open(source); shown(controller, "Version citée · actuelle")
        repo.delete("test", original.id)
        val deleted = shown(controller, "Source supprimée")
        assertTrue(deleted.scene!!.fields.isEmpty()); assertFalse(deleted.scene!!.canOpenCurrent)
        val read = ProofSourceReader(db).read(SourceRef("test", source.id, source.revision, source.at), true)
        assertEquals(ProofSourceStatus.DELETED, read.status); assertNull(read.entry)
        controller.openCurrentVersion()
        assertTrue(controller.state.value!!.scene!!.fields.isEmpty())
        controller.close()
    }

    @Test fun aMissingRevisionOrProtocolVersionNeverSilentlyOpensTheCurrentMeasure() = fixture { repo, db, scope ->
        repo.put("test", original.id, Codec.json.encodeToString(original), original.at)
        val reader = ProofSourceReader(db)
        val noRevision = reader.read(SourceRef("test", original.id, null, original.at))
        assertEquals(ProofSourceStatus.REFERENCE_UNSPECIFIED, noRevision.status)
        assertNull(noRevision.entry); assertTrue(noRevision.canOpenCurrent)
        val protocolVersion = reader.read(SourceRef("test", original.id, p.version, original.at))
        assertEquals(ProofSourceStatus.REVISION_UNAVAILABLE, protocolVersion.status)
        assertNull(protocolVersion.entry)
        val controller = ProofSourceController(scope, reader, pack)
        controller.open(ProofSource("test", original.id, original.at, null))
        val waiting = shown(controller, "Révision de la preuve non fournie")
        assertTrue(waiting.scene!!.fields.isEmpty())
        controller.close()
        assertNull(controller.state.value)
    }

    @Test fun aSetUsesItsActualActivityRevisionAndNeverANearbySetOrAnotherEntity() = fixture { repo, db, _ ->
        val set = SetResult("exact-set", "step", "dead_hang", Block.MAIN, 1, now,
            Load(LoadKind.BODYWEIGHT), seconds = 20)
        val activity = Activity("synthetic-activity", "strength", now, "UTC", sources = emptyList(),
            sets = listOf(set, set.copy(id = "nearby-set", ordinal = 2, seconds = 30)))
        repo.put("activity", activity.id, Codec.json.encodeToString(activity), now)
        repo.put("test", original.id, Codec.json.encodeToString(original), original.at)
        val reader = ProofSourceReader(db)
        val revision = head(repo, "activity", activity.id).id
        assertEquals(ProofSourceStatus.EXACT_CURRENT, reader.read(SourceRef("set", set.id, revision, now)).status)
        assertNull(reader.read(SourceRef("set", "missing-set", revision, now)).entry)
        val wrong = reader.read(SourceRef("test", original.id, revision, now))
        assertEquals(ProofSourceStatus.REVISION_MISMATCH, wrong.status); assertNull(wrong.entry)
        val wrongDate = reader.read(SourceRef("activity", activity.id, revision, now + 1))
        assertEquals(ProofSourceStatus.REVISION_MISMATCH, wrongDate.status); assertNull(wrongDate.entry)
    }

    @Test fun healthAndUnknownSourcesRemainUnavailableWithoutNewPermissions() = fixture { repo, db, _ ->
        val observation = Observation("synthetic-private", "weight", 80.0, "kg", now, "UTC",
            Source(Origin.MANUAL, "synthetic", at = now, dataDomain = SourceDataDomain.HEALTH))
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), now)
        val reader = ProofSourceReader(db)
        val revision = head(repo, "observation", observation.id).id
        listOf(false, true).forEach { current ->
            val read = reader.read(SourceRef("observation", observation.id, revision, now), current)
            assertEquals(ProofSourceStatus.INACCESSIBLE, read.status)
            assertNull(read.entry); assertFalse(read.canOpenCurrent)
        }
        assertEquals(ProofSourceStatus.UNSUPPORTED, reader.read(SourceRef("source:unknown", "missing", null, now)).status)
        assertEquals(ProofSourceStatus.MISSING, reader.read(SourceRef("observation", "missing", "missing-revision", now)).status)
    }
}
