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
@Config(sdk=[34], application=TestSportApplication::class)
class BackupConvergenceSafetyTest {
    private val app get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open() = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
    private fun fact(id:String, value:Double) = Observation(id,"weight",value,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC backup",at=1000))

    @Test fun olderSnapshotCannotDiscardANewerCorrection() = runBlocking {
        val db=open()
        try {
            val repo=Repository(db);val value=fact("SYNTHETIC-corrected",72.0)
            repo.put("observation",value.id,Codec.json.encodeToString(value),value.at)
            val older=repo.backup()
            repo.put("observation",value.id,Codec.json.encodeToString(value.copy(value=73.0)),value.at)
            val current=repo.backup()
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.restore(older) } }
            assertEquals(current.entries,repo.backup().entries)
        } finally { db.close() }
    }

    @Test fun unrelatedArchiveAddsItsFactsWithoutDroppingTheLocalJournalAndIsIdempotent() = runBlocking {
        val local=open();val source=open()
        try {
            val target=Repository(local);val foreign=Repository(source)
            val a=fact("SYNTHETIC-local",72.0);val b=fact("SYNTHETIC-portable",74.0)
            target.put("observation",a.id,Codec.json.encodeToString(a),a.at)
            foreign.put("observation",b.id,Codec.json.encodeToString(b),b.at)
            val original=target.backup().entries;val archive=foreign.backup()
            target.restore(archive)
            val merged=target.backup().entries
            assertEquals((original+archive.entries).toSet(),merged.toSet())
            target.restore(archive)
            assertEquals(merged,target.backup().entries)
        } finally { local.close();source.close() }
    }

    @Test fun olderBackupCannotUndoTheDeviceHealthRevocation() = runBlocking {
        val local=open();val source=open()
        try {
            val target=Repository(local);val foreign=Repository(source)
            foreign.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            val archive=foreign.backup()
            target.restore(archive)
            target.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val revoked=target.backup().entries
            assertThrows(IllegalArgumentException::class.java) { runBlocking { target.restore(archive) } }
            assertFalse(Snapshot(target.current(),true).settings.assistantHealthAccess)
            assertEquals(revoked,target.backup().entries)
            target.restore(target.backup())
            assertEquals(revoked,target.backup().entries)
        } finally { local.close();source.close() }
    }
}
