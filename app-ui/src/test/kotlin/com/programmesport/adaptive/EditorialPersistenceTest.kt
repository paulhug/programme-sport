package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Close/reopen file-backed Room via Framework SQLite, NOT native SQLCipher or a killed OS process. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class EditorialPersistenceTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private val clock=Clock.fixed(Instant.parse("2026-10-08T20:00:00Z"),ZoneOffset.UTC)
    private fun open(name:String)=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
    private fun shown(id:String="synthetic-a",day:String="2026-10-08",slot:EditorialSlot=EditorialSlot.DAILY)=
        EditorialShown(id,day,slot,EditorialUserData.week(LocalDate.parse(day)),"synthetic-program")
    @Test fun firstSelectionFavoritesAndRemovalSurviveDatabaseCloseBackupAndFreshRepositories()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        try {
            var repo=Repository(db,clock)
            repo.put("observation","synthetic-measure",Codec.json.encodeToString(Observation("synthetic-measure","weight",72.5,"kg",1000,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=1000))))
            val legacy=repo.backup();val first=shown()
            assertEquals(first,repo.recordEditorialShown(first))
            assertEquals(first,repo.recordEditorialShown(shown("synthetic-b")))
            val week=shown(slot=EditorialSlot.WEEK_TITLE)
            repo.recordEditorialShown(week)
            assertEquals(week,repo.recordEditorialShown(shown("synthetic-week-other","2026-10-09",EditorialSlot.WEEK_TITLE)))
            repo.setEditorialFavorite(first.entryId,true,"2026-10-08")
            repo.setEditorialFavorite(first.entryId,true,"2026-10-09")
            repo.setEditorialFavorite("synthetic-removed",true,"2026-10-08")
            repo.setEditorialFavorite("synthetic-removed",false,"2026-10-09")
            repo.setEditorialFavorite("synthetic-removed",false,"2026-10-10")
            val expected=repo.editorialState();val backup=repo.backup()
            assertEquals(2,expected.history.size);assertEquals(listOf(EditorialFavorite(first.entryId,"2026-10-08")),expected.favorites)
            assertEquals(1,repo.dashboard.first().size)
            assertTrue(DataInventory.uncategorisedKinds(repo.current()).isEmpty())
            assertEquals(5,backup.entries.count {it.kind.startsWith("editorial_")})
            val encrypted=EncryptedBackup.encrypt(Codec.json.encodeToString(backup).toByteArray(),"SYNTHETIC test passphrase only".toCharArray())
            val decoded=EncryptedBackup.decrypt(encrypted,"SYNTHETIC test passphrase only".toCharArray())
            val portable=Journal.inspect(decoded.toString(Charsets.UTF_8));assertEquals(backup,portable)
            db.close();db=open(name);repo=Repository(db,clock)
            assertEquals(expected,repo.editorialState());assertEquals(first,repo.recordEditorialShown(shown("synthetic-new-cold")))
            restoreOwner.attach(db)
            val receipt=repo.restore(portable);repo.restore(portable)
            assertEquals(backup.entries.size,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(2,repo.automaticJournalBackups().size)
            assertEquals(expected,repo.editorialState());assertEquals(backup.entries,repo.backup().entries)
            assertTrue(repo.editorialHistory().any {it.entryId==first.entryId})
            assertFalse(repo.editorialFavorites().any {it.entryId=="synthetic-removed"})
            // An older replacement cannot drop the local deletion receipt or resurrect a removed favorite.
            assertTrue(Journal.validate(legacy.entries).isEmpty())
            assertThrows(IllegalArgumentException::class.java) {runBlocking {repo.restore(legacy)}}
            assertEquals(expected,repo.editorialState());assertEquals(backup.entries,repo.backup().entries)
            repo.restore(portable);assertEquals(expected,repo.editorialState())
        } finally {db.close();context.deleteDatabase(name)}
    }
    @Test fun concurrentSelectionsHaveOneWinnerAndInvalidFuturePayloadCannotEraseAnyData()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        try {
            restoreOwner.attach(db)
            val a=Repository(db,clock);val b=Repository(db,clock)
            val winners=awaitAll(async(Dispatchers.Default) {a.recordEditorialShown(shown("synthetic-a"))},async(Dispatchers.Default) {b.recordEditorialShown(shown("synthetic-b"))})
            assertEquals(1,winners.distinct().size);assertEquals(1,a.editorialHistory().size)
            val before=a.backup();val row=before.entries.single()
            val invalid=before.copy(entries=listOf(row.copy(payload=Codec.json.encodeToString(shown().copy(format=2)))))
            assertThrows(IllegalArgumentException::class.java) {runBlocking {a.restore(invalid)}}
            assertEquals(before.entries,a.backup().entries)
            assertThrows(IllegalArgumentException::class.java) {runBlocking {a.recordEditorialShown(shown().copy(isoWeek="2026-W99"))}}
            assertEquals(before.entries,a.backup().entries)
        } finally {db.close()}
    }
    @Test fun historyBeyondOnePageIsCompleteAndSortedWithoutLoadingIntoTheDashboard()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,clock);val start=LocalDate.of(2024,1,1)
            repeat(510) {i->repo.recordEditorialShown(shown("synthetic-${i%30}",start.plusDays(i.toLong()).toString()))}
            val all=repo.editorialState().history
            assertEquals(510,all.size);assertEquals(510,all.map {it.key}.distinct().size)
            assertEquals(all.map {it.day}.sortedDescending(),all.map {it.day})
            assertEquals(all.take(100),repo.editorialHistory());assertEquals(all.drop(500),repo.editorialHistory(100,500))
            assertTrue(repo.dashboard.first().isEmpty())
        } finally {db.close()}
    }
}
