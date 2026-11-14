package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** V1.1 (14/11) : les filets de sécurité avant restauration sont limités aux 10 plus récents. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AutomaticBackupRotationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private val clock=Clock.fixed(Instant.parse("2026-11-14T08:00:00Z"),ZoneOffset.UTC)

    @Test fun onlyTheTenMostRecentSafetyBackupsAreKeptAndTheNewestAlwaysSurvives()=runBlocking {
        val db=Room.databaseBuilder(context,LocalDatabase::class.java,ShortFixtureDatabaseNames.next(context)).build()
        try {
            val repo=Repository(db,clock)
            repo.put("observation","synthetic-measure",Codec.json.encodeToString(Observation("synthetic-measure","weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))))
            val backup=repo.backup()
            restoreOwner.attach(db)
            var last:AutomaticJournalBackup?=null
            repeat(12) { last=repo.restore(backup).automaticBackup }
            val kept=repo.automaticJournalBackups()
            assertEquals(10,kept.size)
            assertTrue(kept.any { it.id==last!!.id })
            assertEquals(backup.entries,repo.backup().entries)
        } finally { db.close() }
    }
}
