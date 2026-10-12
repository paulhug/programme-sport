package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class EditorialInterimMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun shown(id: String = "synthetic-original") = EditorialShown(id,"2026-10-08",EditorialSlot.DAILY,"2026-W41","synthetic-program")
    private val old get() = EditorialInterimMigration.preferences(context)
    private fun seed(state: EditorialUserState) {
        old.edit().clear().putString("history",Codec.json.encodeToString(state.history))
            .putString("favorites",Codec.json.encodeToString(state.favorites)).commit()
    }
    @Test fun committedBeforeCleanupRetryImportsExactlyAndColdRepositoryKeepsTheWinner() = runBlocking {
        val name = "SYNTHETIC-interim.db"; context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
        var db = open()
        val expected = EditorialUserState(listOf(shown()),listOf(EditorialFavorite("synthetic-missing-corpus","2026-10-08")))
        try {
            seed(expected)
            Repository(db).importEditorialInterim(expected) // deterministic interruption after commit, before cleanup
            db.close(); db = open()
            EditorialInterimMigration.migrate(context,Repository(db))
            EditorialInterimMigration.migrate(context,Repository(db))
            val store: EditorialPersonalStore = JournalEditorialPersonalStore(Repository(db))
            assertEquals(expected,store.snapshot())
            assertEquals(shown(),store.commit(shown("synthetic-losing-candidate")))
            assertEquals(2,Repository(db).backup().entries.size)
            assertFalse(old.contains("history")); assertFalse(old.contains("favorites"))
            assertEquals(setOf("work-journal-migrated-v1"),old.all.keys)
        } finally { db.close(); context.deleteDatabase(name); old.edit().clear().commit() }
    }
    @Test fun corruptionWrongTypeConflictsAndTombstonesNeverPartiallyImportOrClearTheSource() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val state = EditorialUserState(listOf(shown()),listOf(EditorialFavorite("synthetic-favorite","2026-10-08")))
            for (bad in listOf("{broken", "null", "[{}]")) {
                seed(state); old.edit().putString("history",bad).commit()
                assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
                assertEquals(bad,old.getString("history",null)); assertTrue(repo.backup().entries.isEmpty())
            }
            seed(state); old.edit().putInt("favorites",42).commit()
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertEquals(42,old.getInt("favorites",0)); assertTrue(repo.backup().entries.isEmpty())
            repo.recordEditorialShown(shown("synthetic-already-committed")); seed(state)
            val before = repo.backup().entries
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertEquals(before,repo.backup().entries); assertTrue(old.contains("history"))
            repo.deleteCategory("editorial"); seed(state)
            val erased = repo.backup().entries
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertEquals(erased,repo.backup().entries); assertTrue(old.contains("favorites"))
        } finally { db.close(); old.edit().clear().commit() }
    }
    @Test fun ambiguousWeeklyDuplicatesAndFutureVersionsAreRefusedAndErasureDisablesStaleImport() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val week = shown().copy(slot=EditorialSlot.WEEK_TITLE)
            for (history in listOf(listOf(week,week.copy(day="2026-10-09")),listOf(shown().copy(format=2)))) {
                seed(EditorialUserState(history,emptyList()))
                assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
                assertTrue(repo.backup().entries.isEmpty()); assertTrue(old.contains("history"))
            }
            EditorialInterimMigration.eraseSource(context)
            EditorialInterimMigration.migrate(context,repo)
            assertTrue(repo.editorialState().history.isEmpty())
            old.edit().putString("history","[]").commit()
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertTrue(old.contains("history"))
        } finally { db.close(); old.edit().clear().commit() }
    }
    @Test fun aStaleWriterDuringImportIsDetectedAndNeitherVersionIsDiscarded() = runBlocking {
        val first=EditorialUserState(listOf(shown()),emptyList())
        val newer=EditorialUserState(listOf(shown("synthetic-late-writer")),emptyList())
        seed(first)
        val db=Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).addCallback(object:RoomDatabase.Callback() {
            override fun onOpen(db:SupportSQLiteDatabase) {
                // Deterministic old writer interleaving after source read, before journal transaction commit.
                old.edit().putString("history",Codec.json.encodeToString(newer.history)).commit()
            }
        }).build()
        try {
            val repo=Repository(db)
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertEquals(first.history,repo.editorialState().history)
            assertEquals(Codec.json.encodeToString(newer.history),old.getString("history",null))
            assertFalse(old.contains("work-journal-migrated-v1"))
            assertTrue(runCatching {EditorialInterimMigration.migrate(context,repo)}.isFailure)
            assertEquals(first.history,repo.editorialState().history)
        } finally {db.close();old.edit().clear().commit()}
    }
}
