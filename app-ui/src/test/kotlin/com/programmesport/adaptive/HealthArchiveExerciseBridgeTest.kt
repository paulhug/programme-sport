package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.MeasureTime
import com.programmesport.healtharchive.Provenance
import com.programmesport.healtharchive.RawHealthRecord
import com.programmesport.healtharchive.RecordKey
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pont archive Santé → journal (accord du 21/11/2026) : aperçu d'abord, confirmation ensuite, jamais de doublon. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class HealthArchiveExerciseBridgeTest {
    @get:org.junit.Rule val restoreOwner = RestoreBackupOwnerRule()
    private val clock = Clock.fixed(Instant.parse("2026-11-21T12:00:00Z"), ZoneOffset.UTC)
    private val now = clock.millis()

    private class MemoryStore : HealthSyncStore {
        var checkpoint = HealthSyncCheckpoint("r0", HealthSyncState()); var n = 0
        override suspend fun load() = checkpoint
        override suspend fun save(expectedRevision: String, state: HealthSyncState): HealthSyncCheckpoint {
            check(expectedRevision == checkpoint.revision); return HealthSyncCheckpoint("r${++n}", state).also { checkpoint = it }
        }
        override suspend fun clear() { checkpoint = HealthSyncCheckpoint("r${++n}", HealthSyncState()) }
    }

    private fun jog(id: String, start: String, minutes: Long, imported: String = "2026-11-21T08:00:00Z", type: Int = 56) = RawHealthRecord(
        RecordKey("health_connect", "ExerciseSessionRecord", id),
        MeasureTime(start, Instant.parse(start).plusSeconds(minutes * 60).toString(), 3600),
        Provenance("com.sec.android.app.shealth", sdkVersion = "SYNTHETIC"), imported,
        buildJsonObject { put("exerciseType", type); put("title", "SYNTHETIC jogging") })

    @Test fun archiveSessionsBecomeAPreviewThenActivitiesOnlyAfterConfirmationAndNeverTwice() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java)
            .build().also(restoreOwner::attach)
        val repo = Repository(db, clock)
        try {
            val store = MemoryStore()
            var archive = listOf(jog("hc-1", "2026-11-18T07:00:00Z", 52), jog("hc-2", "2026-11-19T07:00:00Z", 30))
            var through: Long? = null
            val bridge = HealthArchiveExerciseBridge(store, repo::healthSnapshot, { from, until -> archive.filter { Instant.parse(it.time.end!!) > from && Instant.parse(it.time.start) < until } }, { through }, { through = it })

            assertEquals(2, bridge.offer(now, "Europe/Paris"))
            assertTrue("rien au journal avant confirmation", repo.current().none { it.kind == "activity" })
            val state = store.checkpoint.state
            assertTrue(HealthCategory.EXERCISE in state.selected)
            val review = HealthImport.review(state.records.filter { it.category in state.selected }, repo.healthSnapshot())
            assertEquals(2, review.items.size)
            val first = Codec.json.decodeFromString<Activity>(state.records.first { it.sourceId == "record/hc-1" }.payload)
            assertEquals("run", first.sport); assertEquals(52 * 60L, first.duration)
            assertNull("aucune distance inventée", first.distanceM)
            assertEquals("record/hc-1", first.sources.single().recordId)

            assertEquals(2, repo.importHealth(review, HealthImport.defaults(review)))
            assertEquals(2, repo.current().count { it.kind == "activity" && !it.deleted })

            // Même séance vue par la synchronisation automatique : même identifiant source, donc même activité.
            assertEquals(HealthImport.activity("record/hc-1", "run", first.at, first.zone, first.duration!!, "x", now, "").entity, first.id)

            // Seconde passe, même en relisant toute l'archive : aucun doublon (déjà au journal ou encore en attente).
            through = null
            assertEquals(0, bridge.offer(now + 1, "Europe/Paris"))

            // Un historique plus ancien importé plus tard dans l'archive est bien proposé…
            archive = archive + jog("hc-3", "2026-11-02T07:00:00Z", 20, imported = "2026-11-21T12:30:00Z")
            assertEquals(1, bridge.offer(now + 3_600_000, "Europe/Paris"))
            // … et, refusé (retiré de l'aperçu sans import), il n'est pas reproposé au passage suivant.
            store.save(store.checkpoint.revision, store.checkpoint.state.copy(records = emptyList()))
            assertEquals(0, bridge.offer(now + 7_200_000, "Europe/Paris"))
            assertEquals(2, repo.current().count { it.kind == "activity" && !it.deleted })
        } finally { db.close() }
    }
}
