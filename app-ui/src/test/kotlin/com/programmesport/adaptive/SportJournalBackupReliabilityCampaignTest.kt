package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Multi-year sport journal encrypt → restore → reopen campaign (Repository / Room).
 * Reuses invariants covered elsewhere; does not duplicate Outdoor/Santé archives.
 * Framework SQLite host proof — not SQLCipher / Galaxy device qualification.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SportJournalBackupReliabilityCampaignTest {
    @get:org.junit.Rule val restoreOwner = RestoreBackupOwnerRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val tick = AtomicLong(1_700_000_000_000L)
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(tick.get())
    }

    private fun open(name: String) =
        Room.databaseBuilder(context, LocalDatabase::class.java, name).build().also(restoreOwner::attach)

    private fun advance(ms: Long = 1_000) { tick.addAndGet(ms) }

    private fun src(at: Long, label: String) =
        Source(Origin.MANUAL, label, at = at)

    private fun activity(id: String, sport: String, at: Long, duration: Long, note: String? = null) =
        Activity(
            id, sport, at, "Europe/Paris", duration = duration,
            distanceM = if (sport == "run") 5_000.0 + (at % 1_000) else null,
            sources = listOf(src(at, "SYNTHETIC-$id")),
            notes = note,
        )

    private fun observation(id: String, at: Long, value: Double) =
        Observation(id, "weight", value, "kg", at, "Europe/Paris", src(at, "SYNTHETIC-obs"))

    private suspend fun seedMultiYearLife(repo: Repository): Backup {
        val yearStarts = listOf(
            Instant.parse("2022-03-15T08:00:00Z").toEpochMilli(),
            Instant.parse("2023-06-20T08:00:00Z").toEpochMilli(),
            Instant.parse("2024-01-10T08:00:00Z").toEpochMilli(),
            Instant.parse("2025-09-01T08:00:00Z").toEpochMilli(),
            Instant.parse("2026-05-12T08:00:00Z").toEpochMilli(),
        )
        yearStarts.forEachIndexed { yi, base ->
            repeat(3) { i ->
                val at = base + i * 86_400_000L
                tick.set(at)
                val a = activity("act-$yi-$i", if (i % 2 == 0) "run" else "walk", at, 1_800 + i * 60L)
                repo.put("activity", a.id, Codec.json.encodeToString(a), at)
            }
            tick.set(base + 10_000)
            val obs = observation("obs-$yi", base + 10_000, 70.0 + yi)
            repo.put("observation", obs.id, Codec.json.encodeToString(obs), obs.at)
        }

        // Goal program + goals with P4-style status / target revisions across years.
        val created = yearStarts[2]
        tick.set(created)
        val program = GoalProgram(
            id = "prog-endurance",
            title = "Endurance pluriannuelle",
            description = "SYNTHETIC programme multi-années",
            status = GoalProgramStatus.ACTIVE,
            defaultPriority = 1.0,
            created = created,
            modified = created,
            goalOrder = listOf("goal-10k", "goal-volume"),
        )
        val goal10k = Goal(
            id = "goal-10k", name = "10 kilomètres", quality = null, metric = "distance",
            target = 10_000.0, unit = "m", priority = 1.0,
            deadline = Instant.parse("2025-12-31T00:00:00Z").toEpochMilli(),
            status = GoalStatus.ACTIVE, created = created, modified = created,
            programId = program.id, inheritProgramPriority = true,
        )
        val goalVolume = Goal(
            id = "goal-volume", name = "Volume hebdo", quality = null, metric = "duration",
            target = 180.0, unit = "min", priority = 0.9,
            deadline = Instant.parse("2025-06-30T00:00:00Z").toEpochMilli(),
            status = GoalStatus.ACTIVE, created = created, modified = created,
            programId = program.id,
        )
        repo.saveGoalProgram(program, listOf(goal10k, goalVolume))

        // P4-style program pause then reactivation (revision history).
        advance(86_400_000)
        repo.setGoalProgramStatus(program.id, GoalProgramStatus.PAUSED)
        advance(86_400_000)
        repo.setGoalProgramStatus(program.id, GoalProgramStatus.ACTIVE)

        // Goal target correction (newer revision of same entity).
        val revisedAt = Instant.parse("2025-03-01T12:00:00Z").toEpochMilli()
        tick.set(revisedAt)
        repo.put(
            "goal", goal10k.id,
            Codec.json.encodeToString(goal10k.copy(target = 12_000.0, modified = revisedAt)),
            revisedAt,
        )

        // Performance-like observation revision then deletion of an old activity.
        val perfAt = Instant.parse("2025-04-01T09:00:00Z").toEpochMilli()
        tick.set(perfAt)
        val perf = observation("obs-perf", perfAt, 68.5)
        repo.put("observation", perf.id, Codec.json.encodeToString(perf), perf.at)
        repo.put(
            "observation", perf.id,
            Codec.json.encodeToString(perf.copy(value = 68.0)),
            perfAt + 1,
        )
        tick.set(perfAt + 2)
        repo.delete("activity", "act-0-0")

        // Authorized conversation turns (assistant).
        val conv = "SYNTHETIC-sport-life"
        listOf(0, 1, 2).forEach { i ->
            val at = Instant.parse("2026-02-01T10:00:00Z").toEpochMilli() + i * 60_000L
            tick.set(at)
            val turn = AssistantTurn(
                id = "turn-$i",
                conversation = conv,
                at = at,
                userText = "SYNTHETIC question $i",
                answer = "SYNTHETIC answer $i",
                model = "fixture",
            )
            repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), at)
        }

        return repo.backup()
    }

    private fun semanticVisible(entries: List<Entry>) =
        Journal.visible(entries).sortedWith(compareBy({ it.kind }, { it.entity }, { it.id }))

    @Test
    fun multiYearEncryptedRoundTripPreservesLifeAndSurvivesReopen() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var db = open(name)
        val password = "SYNTHETIC sport life recovery phrase".toCharArray()
        try {
            val repo = Repository(db, clock)
            val original = seedMultiYearLife(repo)
            assertTrue(original.entries.size >= 20)
            assertTrue(original.entries.any { it.kind == "goal_program" })
            assertTrue(original.entries.any { it.kind == "goal" })
            assertTrue(original.entries.any { it.kind == "activity" && it.deleted })
            assertTrue(original.entries.count { it.kind == "assistant_turn" } >= 3)
            assertTrue(original.entries.map { it.kind }.toSet().containsAll(
                setOf("activity", "observation", "goal", "goal_program", "assistant_turn"),
            ))

            val encrypted = EncryptedBackup.encrypt(
                Codec.json.encodeToString(original).toByteArray(Charsets.UTF_8),
                password,
            )
            assertTrue(EncryptedBackup.isEncrypted(encrypted))
            assertFalse(String(encrypted, Charsets.ISO_8859_1).contains("Endurance pluriannuelle"))

            val plaintext = EncryptedBackup.decrypt(encrypted, password)
            val decoded = Codec.json.decodeFromString(Backup.serializer(), plaintext.decodeToString())
            assertEquals(original.schema, decoded.schema)
            assertEquals(original.entries, decoded.entries)

            db.close()
            context.deleteDatabase(name)
            db = open(name)
            val empty = Repository(db, clock)
            empty.restore(decoded)
            assertEquals(original.entries, empty.backup().entries)
            assertEquals(semanticVisible(original.entries), semanticVisible(empty.backup().entries))

            db.close()
            db = open(name)
            val reopened = Repository(db, clock)
            assertEquals(original.entries, reopened.backup().entries)
            val goals = Snapshot(reopened.current(), true).goals.associateBy { it.id }
            assertEquals(12_000.0, goals.getValue("goal-10k").target!!, 0.0)
            assertEquals(GoalProgramStatus.ACTIVE, Snapshot(reopened.current(), true).goalPrograms.single().status)
            assertTrue(Journal.visible(reopened.backup().entries).none { it.kind == "activity" && it.entity == "act-0-0" })
            assertEquals(3, reopened.conversation("SYNTHETIC-sport-life").size)

            // Idempotent second restore of the same archive.
            reopened.restore(decoded)
            assertEquals(original.entries, reopened.backup().entries)
        } finally {
            password.fill('\u0000')
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun exactOlderRestoreKeepsPriorLifeAndRefusalsPreserveItForConflictSchemaAndWrongPassword() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var db = open(name)
        val password = "SYNTHETIC sport refuse phrase".toCharArray()
        try {
            val repo = Repository(db, clock)
            seedMultiYearLife(repo)
            val before = repo.backup()

            // Incompatible schema (outside 1..Versions.DB): inspect names the refusal; restore rejects without write.
            val badSchema = before.copy(schema = Versions.DB + 1)
            val schemaError = assertThrows(IllegalArgumentException::class.java) {
                Journal.inspect(Codec.json.encodeToString(badSchema))
            }
            assertEquals("Version de sauvegarde incompatible", schemaError.message)
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.restore(badSchema) }
            }
            assertEquals(before.entries, repo.backup().entries)

            // Event-id collision (same id, different payload).
            val collided = before.copy(
                entries = before.entries.map {
                    if (it.kind == "observation" && it.entity == "obs-perf" && !it.deleted && it.supersedes != null)
                        it.copy(payload = Codec.json.encodeToString(observation("obs-perf", it.at, 99.0)))
                    else it
                },
            )
            // Ensure we actually mutated at least one entry; if supersedes filter missed, mutate head.
            val mutated = if (collided.entries == before.entries) {
                before.copy(entries = before.entries.map {
                    if (it.kind == "activity" && it.entity == "act-4-0" && !it.deleted)
                        it.copy(payload = Codec.json.encodeToString(
                            activity("act-4-0", "run", it.at, 999, "SYNTHETIC collided"),
                        ))
                    else it
                })
            } else collided
            assertNotEquals(before.entries, mutated.entries)
            val conflict = assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repo.restore(mutated) }
            }
            assertEquals("RESTORE_EVENT_ID_CONFLICT", conflict.message)
            assertEquals(before.entries, repo.backup().entries)

            // CW068: exact replacement, with the newer local revision preserved in an authenticated return archive.
            val staleArchive = before.copy(
                entries = before.entries.filterNot {
                    it.kind == "goal" && it.entity == "goal-10k" &&
                        Codec.json.decodeFromString<Goal>(it.payload).target == 12_000.0
                },
            )
            assertTrue(staleArchive.entries.any {
                it.kind == "goal" && it.entity == "goal-10k" &&
                    Codec.json.decodeFromString<Goal>(it.payload).target == 10_000.0
            })
            val receipt = repo.restore(staleArchive)
            assertEquals(staleArchive.entries, repo.backup().entries)
            assertEquals(10_000.0, Snapshot(repo.current(), true).goals.single { it.id == "goal-10k" }.target!!, 0.0)
            restoreOwner.assertPrivateArchive(db, receipt.automaticBackup)
            assertTrue(repo.automaticJournalBackups().any { it.id == receipt.automaticBackup.id })
            // This uses the production authenticated archive reader, not a copy of the pre-restore fixture.
            val previousJournal = repo.prepareAutomaticJournalBackup(receipt.automaticBackup.id)
            try {
                assertEquals(before.entries, previousJournal.entries.toList())
            } finally {
                (previousJournal.entries as? java.io.Closeable)?.close()
            }
            repo.restoreAutomaticJournalBackup(receipt.automaticBackup.id)
            assertEquals(before.entries, repo.backup().entries)
            assertEquals(12_000.0, Snapshot(repo.current(), true).goals.single { it.id == "goal-10k" }.target!!, 0.0)

            // Wrong password on encrypted life: journal untouched.
            val encrypted = EncryptedBackup.encrypt(
                Codec.json.encodeToString(before).toByteArray(Charsets.UTF_8),
                password,
            )
            val wrong = assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.decrypt(encrypted, "SYNTHETIC wrong passphrase!!".toCharArray())
            }
            assertEquals(EncryptedBackup.FAILURE, wrong.message)
            assertEquals(before.entries, repo.backup().entries)

            // Unsupported EncryptedBackup version byte.
            val badVersion = encrypted.copyOf().also { it[8] = 2 }
            val versionError = assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.decrypt(badVersion, password)
            }
            assertEquals("Version de sauvegarde non prise en charge.", versionError.message)
            assertEquals(before.entries, repo.backup().entries)

            db.close()
            db = open(name)
            assertEquals(before.entries, Repository(db, clock).backup().entries)
        } finally {
            password.fill('\u0000')
            db.close()
            context.deleteDatabase(name)
        }
    }
}
