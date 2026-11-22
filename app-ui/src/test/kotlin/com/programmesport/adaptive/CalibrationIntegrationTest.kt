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
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class CalibrationIntegrationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun referenceStatusReplaysThroughCorrectionBackupAndRestoreWithoutDuplicatingActivity() =
        runBlocking {
            val db =
                Room.inMemoryDatabaseBuilder(
                        ApplicationProvider.getApplicationContext<Context>(),
                        LocalDatabase::class.java,
                    )
                    .build()
            restoreOwner.attach(db)
            val now = 100 * 86400000L
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            try {
                val pack = ContentPack.load()
                val p =
                    CalibrationPlanning(pack)
                        .create(
                            "stored",
                            "squat",
                            Load(LoadKind.BODYWEIGHT),
                            Load(LoadKind.BODYWEIGHT),
                            pack.equipment,
                            acknowledged = true,
                        )
                val work = p.steps.single { it.block == Block.MAIN }
                val actual =
                    (1..2).map { n ->
                        SetResult(
                            "result-$n",
                            work.id,
                            work.exercise,
                            work.block,
                            n,
                            now - 1800000 + n * 1000,
                            work.load,
                            reps = 6,
                            rir = 4,
                            techniqueOk = true,
                        )
                    }
                repo.start(
                    SessionReducer.start("calibration", p, now - 1800000).copy(actual = actual),
                    Decision("d", now - 1800000, p.id, p.reasons),
                )
                // V1.1 (e637fdcff) : une séance arrêtée (ABORT) reste partielle et ne valide jamais de repère ;
                // ce rejeu porte sur une prise de repères menée à son terme puis corrigée.
                repo.act(
                    Action(
                        "finish",
                        "calibration",
                        ActionKind.FINISH,
                        now - 600000,
                        now - 600000,
                        "test",
                    )
                )
                fun usable(s: Snapshot) =
                    CalibrationPlanning.review(s.sessions.single().plan, s.activities.single(), now)
                        .usable
                assertTrue(usable(Snapshot(repo.visible.first(), true)))
                val first = Journal.inspect(Codec.json.encodeToString(repo.backup()))
                repo.reset()
                repo.restore(first)
                assertTrue(usable(Snapshot(repo.visible.first(), true)))
                repo.act(
                    Action(
                        "edit",
                        "calibration",
                        ActionKind.EDIT_RESULT,
                        now,
                        now,
                        "test",
                        actual.first().copy(rir = null),
                        actual.first().id,
                    )
                )
                val corrected = Snapshot(repo.visible.first(), true)
                assertFalse(usable(corrected))
                assertEquals(1, corrected.activities.size)
                assertEquals(2, corrected.activities.single().sets.size)
                val backup = Journal.inspect(Codec.json.encodeToString(repo.backup()))
                assertTrue(backup.entries.count { it.kind == "activity" } >= 2)
                repo.reset()
                repo.restore(backup)
                val restored = Snapshot(repo.visible.first(), true)
                assertFalse(usable(restored))
                assertTrue(restored.sessions.single().plan.calibration)
                assertNull(restored.activities.single().sets.first().rir)
                assertEquals(backup.entries, repo.backup().entries)
            } finally {
                db.close()
            }
        }
}
