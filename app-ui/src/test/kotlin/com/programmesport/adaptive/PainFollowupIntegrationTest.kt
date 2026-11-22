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
class PainFollowupIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun painRevisionAndReviewSurviveBackupWithoutLosingPausedSession() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo = Repository(db)
        try {
            val session = SessionReducer.start("s", ContentPack.load().templates.first(), 1000)
            repo.start(session, Decision("d", 1000, session.plan.id, emptyList()))
            val p =
                Pain(
                    "pain",
                    "dos",
                    "central",
                    4,
                    2000,
                    "Effort",
                    setOf("zone"),
                    bodyView = "back",
                    medicalAdvice = "Note du patient",
                    reviewAt = 4000,
                )
            repo.put("pain", p.id, Codec.json.encodeToString(p))
            val paused = Snapshot(repo.current(), true).live!!
            assertEquals(Stage.PAUSED, paused.stage)
            assertEquals(session.actual, paused.actual)
            val corrected = p.copy(reviewAt = 5000, intensity = 2)
            repo.put("pain", p.id, Codec.json.encodeToString(corrected))
            val backup = repo.backup()
            assertEquals(2, backup.entries.count { it.kind == "pain" })
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repo.put(
                        "pain",
                        p.id,
                        Codec.json.encodeToString(p.copy(trigger = "x".repeat(501))),
                    )
                }
            }
            assertEquals(backup.entries, repo.backup().entries)
            repo.reset()
            restoreOwner.attach(db)
            val receipt=repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),repo.automaticJournalBackups())
            assertEquals(corrected, Snapshot(repo.current(), true).pain.single())
            assertEquals(paused, Snapshot(repo.current(), true).live)
            assertEquals(backup.entries, repo.backup().entries)
        } finally {
            db.close()
        }
    }
}
