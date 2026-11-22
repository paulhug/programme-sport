package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class RestoreHealthConsentSafetyTest {
    @get:Rule val owner=RestoreBackupOwnerRule()
    private fun open()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()

    @Test fun explicitRefusalRejectsArchiveBeforeWritingAnyAutomaticBackup()=runBlocking {
        val db=open();val source=open()
        try {
            owner.attach(db)
            val target=Repository(db);val foreign=Repository(source)
            foreign.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            val archive=foreign.backup()
            target.restore(archive) // No local decision exists yet: preserve the existing import contract.
            target.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val before=target.backup().entries
            val backups=target.automaticJournalBackups()
            val refused=assertThrows(IllegalArgumentException::class.java) { runBlocking {target.restore(archive)} }
            assertEquals("RESTORE_HEALTH_CONSENT_CONFLICT",refused.message)
            assertEquals(before,target.backup().entries)
            assertEquals(backups,target.automaticJournalBackups())
            assertFalse(Snapshot(target.current(),true).settings.assistantHealthAccess)
            target.restore(target.backup())
            assertEquals(before,target.backup().entries)
            assertEquals(backups.size+1,target.automaticJournalBackups().size)
        } finally {db.close();source.close()}
    }

    @Test fun explicitDeviceAgreementAllowsExactSnapshotWithoutMergingLocalFacts()=runBlocking {
        val db=open();val source=open()
        try {
            owner.attach(db)
            val target=Repository(db);val foreign=Repository(source)
            foreign.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            val archive=foreign.backup()
            target.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            target.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            val previous=target.backup().entries
            assertNotEquals(previous,archive.entries)
            val receipt=target.restore(archive)
            assertEquals(previous.size,receipt.automaticBackup.entryCount)
            owner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(archive.entries,target.backup().entries)
            assertEquals(listOf(receipt.automaticBackup),target.automaticJournalBackups())
            assertTrue(Snapshot(target.current(),true).settings.assistantHealthAccess)
        } finally {db.close();source.close()}
    }
}
