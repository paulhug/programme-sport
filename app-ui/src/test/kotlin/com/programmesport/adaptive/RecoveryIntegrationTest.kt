package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class RecoveryIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun closedRecoveryRemainsReplayableAfterCorrectionAndRestore() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build().also(restoreOwner::attach)
        val day = 86400000L
        val now = 100 * day
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now + 2 * day), ZoneOffset.UTC))
        try {
            val pack = ContentPack.load()
            val work =
                Step(
                    "work",
                    "squat",
                    Block.MAIN,
                    2,
                    reps = 10,
                    rest = 90,
                    rir = 3,
                    instruction = "Test",
                    purpose = "Test",
                )
            val base = pack.templates.first().copy(id = "squat-test", calibration = false)
            val plan =
                base.copy(
                    steps =
                        base.steps.filter { it.block == Block.WARMUP } +
                            work +
                            base.steps.filter { it.block !in setOf(Block.WARMUP, Block.MAIN) }
                )
            val at = now - 10 * day
            val old =
                Activity(
                    "anchor",
                    "strength",
                    at,
                    "UTC",
                    sources = listOf(Source(Origin.MANUAL, "test", at = at)),
                    targets = listOf(work),
                    sets =
                        (1..2).map { n ->
                            SetResult(
                                "old-$n",
                                work.id,
                                work.exercise,
                                work.block,
                                n,
                                at + n * 1000,
                                work.load,
                                reps = 10,
                                rir = 3,
                                techniqueOk = true,
                            )
                        },
                )
            repo.put("activity", old.id, Codec.json.encodeToString(old), at)
            val prepared =
                PrescriptionPlanning(pack, now)
                    .prepare(
                        plan,
                        Input(listOf(old), emptyList(), emptyList(), pack.equipment, Settings()),
                    )
                    .plan
            val target = prepared.steps.first { it.id == "work" }
            assertEquals(7, target.reps)
            val actual =
                (1..2).map { n ->
                    SetResult(
                        "new-$n",
                        target.id,
                        target.exercise,
                        target.block,
                        n,
                        now + n * 1000,
                        target.load,
                        reps = 7,
                        rir = 3,
                        techniqueOk = true,
                    )
                }
            repo.start(
                SessionReducer.start("new", prepared, now).copy(actual = actual),
                Decision("d", now, prepared.id, prepared.reasons),
            )
            // V1.1 (e637fdcff) : une séance arrêtée (ABORT) reste partielle et ne fait pas avancer la reprise ;
            // ce rejeu porte sur une séance de reprise menée à son terme puis corrigée.
            repo.act(
                Action("finish", "new", ActionKind.FINISH, now + 1200000, now + 1200000, "test")
            )
            val original = Journal.inspect(Codec.json.encodeToString(repo.backup()))
            repo.reset()
            val restoreReceipt=repo.restore(original)
            assertAuthenticatedRestore(repo,restoreReceipt,original.entries,emptyList())
            val restored = Snapshot(repo.visible.first(), true)
            assertEquals("return", restored.activities.first { it.id == "new" }.context)
            assertEquals(
                target.adjustment,
                restored.sessions.single().plan.steps.first { it.id == "work" }.adjustment,
            )
            fun next(snapshot: Snapshot) =
                PrescriptionPlanning(pack, now + 2 * day)
                    .prepare(plan, snapshot.input(pack))
                    .plan
                    .steps
                    .first { it.id == "work" }
            assertEquals(2, next(restored).adjustment!!.phase)
            repo.act(
                Action(
                    "edit",
                    "new",
                    ActionKind.EDIT_RESULT,
                    now + 2 * day,
                    now + 2 * day,
                    "test",
                    actual.first().copy(rir = null),
                    actual.first().id,
                )
            )
            val corrected = Snapshot(repo.visible.first(), true)
            assertEquals(1, next(corrected).adjustment!!.phase)
            assertEquals(2, corrected.activities.size)
            val backup = Journal.inspect(Codec.json.encodeToString(repo.backup()))
            assertTrue(backup.entries.count { it.kind == "activity" && it.entity == "new" } >= 2)
            repo.reset()
            repo.restore(backup)
            assertEquals(1, next(Snapshot(repo.visible.first(), true)).adjustment!!.phase)
            assertEquals(backup.entries, repo.backup().entries)
        } finally {
            db.close()
        }
    }
}
