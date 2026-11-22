package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c4.PathSeal
import com.programmesport.chemin.c6.HeldPathCodec
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** CW068 fixture/backup evidence only: no SQLCipher, encrypted restore or process-death claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class LargeSportHeldPathFixtureTest {
    private fun withSeed(body: suspend (Context, LocalDatabase, Repository, LargeSportArchive416.Seed, Pack) -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, "s.db").build()
        try {
            val repo = Repository(db, LargeSportArchive416.clock)
            val pack = ContentPack.load()
            body(context, db, repo, LargeSportArchive416.seed(repo, pack), pack)
        } finally { db.close() }
    }

    private fun heldGoal(backup: Backup, goalId: String): Goal {
        val event = backup.entries.filter { it.kind == "goal" && it.entity == goalId && !it.deleted }
            .single { Codec.json.parseToJsonElement(it.payload).jsonObject["heldPath"] is JsonObject }
        return Codec.json.decodeFromString<Goal>(event.payload).also { assertNotNull(it.heldPath) }
    }

    @Test fun realBackupContainsTheExactPersistentHeldPath() = withSeed { _, _, repo, seed, _ ->
        val real = Codec.json.decodeFromString<Backup>(Codec.json.encodeToString(repo.backup()))
        assertEquals(seed.small, real)
        assertEquals(5, real.entries.size)
        val saved = heldGoal(real, seed.goalId)
        assertEquals(seed.original.goal, saved)
        val held = requireNotNull(saved.heldPath)
        assertEquals(seed.original.current, HeldPathCodec.readProject(held))
        val before = requireNotNull(seed.original.before)
        assertEquals(before, HeldPathCodec.readBefore(held, before.entries))
        val projection = LargeSportArchive416.projection(seed.original)
        assertEquals(saved, Codec.json.decodeFromString<Goal>(projection[0]))
        assertEquals(held.project, Codec.json.parseToJsonElement(projection[1]))
        assertEquals(before.entries, Codec.json.decodeFromString<List<Entry>>(projection[2]))
        assertEquals(3 + seed.original.history.size, projection.size)
    }

    @Test fun comparisonRejectsMissingOrChangedHeldContent() = withSeed { _, _, repo, seed, _ ->
        val original = seed.original
        val current = requireNotNull(original.current)
        val before = requireNotNull(original.before)
        fun refuses(action: () -> Unit) {
            val failure = runCatching(action).exceptionOrNull()
            assertNotNull("The fixture must not conceal lost or changed held data", failure)
            assertFalse("A generic missing serializer must not masquerade as the held-data guard", failure is SerializationException)
        }
        refuses { LargeSportArchive416.projection(original.copy(goal = original.goal.copy(heldPath = null))) }
        refuses { LargeSportArchive416.projection(original.copy(current = current.copy(
            seal = if (current.seal == PathSeal.BUILT) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT))) }
        refuses { LargeSportArchive416.projection(original.copy(before = before.copy(entries = before.entries.dropLast(1)))) }
        assertTrue(original.history.isNotEmpty())
        val changedHistory = original.copy(history = original.history.map { it.copy(recordedAt = it.recordedAt + 1) })
        assertNotEquals(LargeSportArchive416.projection(original), LargeSportArchive416.projection(changedHistory))
        assertEquals(seed.small, repo.backup())
    }

    @Test fun canonicalReopenKeepsTheBackupAndItsHeldComparison() = withSeed { context, db, _, seed, pack ->
        val expected = LargeSportArchive416.projection(seed.original)
        db.close()
        val reopened = Room.databaseBuilder(context, LocalDatabase::class.java, "s.db").build()
        try {
            val repo = Repository(reopened, LargeSportArchive416.clock)
            assertEquals(seed.small, repo.backup())
            val saved = heldGoal(repo.backup(), seed.goalId)
            assertEquals(seed.original.goal.heldPath, saved.heldPath)
            assertEquals(expected, LargeSportArchive416.projection(repo.readAmbitionPath(seed.goalId, pack)))
        } finally { reopened.close() }
    }

    @Test fun theReal416EventArchivePassesProjectionBeforeExceeding50MiB() = withSeed { context, _, repo, seed, _ ->
        // Same ordering as NativeLargeSportBackupTest: the original S21 failure happened here.
        val projection = LargeSportArchive416.projection(seed.original)
        assertEquals(seed.original.goal, Codec.json.decodeFromString<Goal>(projection[0]))
        val plain = File(context.cacheDir, "SYNTHETIC-416.json")
        LargeSportArchive416.writePlain(seed.small, plain)
        assertTrue(plain.length() > 50L * 1024 * 1024)
        assertNotNull(heldGoal(seed.small, seed.goalId).heldPath)
        // Verify every actual small-backup event byte in the streamed archive, including heldPath.
        val suffix = ("," + seed.small.entries.joinToString(",") { Codec.json.encodeToString(it) } + "]}").toByteArray(Charsets.UTF_8)
        val actual = ByteArray(suffix.size)
        RandomAccessFile(plain, "r").use { input -> input.seek(input.length() - actual.size); input.readFully(actual) }
        assertArrayEquals(suffix, actual)
        assertEquals(seed.small, repo.backup())
        println("CW068_PERSISTENT_FIXTURE plainBytes=${plain.length()} events=416 heldPath=true; host generation, no restore or process death")
    }
}
