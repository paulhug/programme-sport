package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class EquipmentRangeIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun RangeRoundTripAndFutureInventoryChangeNeverRewritePerformedLoads() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo = Repository(db)
        try {
            val machine =
                Equipment(
                    "pulley",
                    "Poulie",
                    LoadKind.MACHINE,
                    confirmed = true,
                    minKg = 10.0,
                    maxKg = 70.0,
                )
            repo.put("equipment", machine.id, Codec.json.encodeToString(machine))
            val base = ContentPack.load().templates.first()
            val step =
                base.steps
                    .first { it.block == Block.MAIN }
                    .copy(
                        exercise = "lat_pulldown",
                        load = Load(LoadKind.MACHINE, 52.5, machine.id),
                    )
            val plan = base.copy(steps = base.steps.map { if (it.id == step.id) step else it })
            val actual =
                SetResult(
                    "r",
                    step.id,
                    step.exercise,
                    Block.MAIN,
                    1,
                    2000,
                    step.load,
                    reps = 6,
                    rir = 4,
                )
            val session =
                SessionReducer.start("s", plan, 1000)
                    .copy(current = step.id, actual = listOf(actual))
            repo.start(session, Decision("d", 1000, plan.id, emptyList()))
            repo.put("equipment", machine.id, Codec.json.encodeToString(machine.copy(maxKg = 50.0)))
            val backup = repo.backup()
            assertEquals(listOf(actual), Snapshot(repo.current(), true).live!!.actual)
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repo.put(
                        "equipment",
                        machine.id,
                        Codec.json.encodeToString(machine.copy(minKg = 80.0)),
                    )
                }
            }
            assertEquals(backup.entries, repo.backup().entries)
            repo.reset()
            restoreOwner.attach(db)
            val receipt = repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            assertEquals(0, receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db, receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup), repo.automaticJournalBackups())
            assertEquals(session, Snapshot(repo.current(), true).live)
            assertEquals(50.0, Snapshot(repo.current(), true).equipment.single().maxKg!!, 0.0)
        } finally {
            db.close()
        }
    }
}
