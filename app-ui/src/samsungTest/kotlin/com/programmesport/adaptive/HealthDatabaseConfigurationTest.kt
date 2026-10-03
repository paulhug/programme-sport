package com.programmesport.adaptive

import com.programmesport.healtharchive.HealthDataStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Native SQLite execution, not Robolectric's permissive legacy SQL shadow.
 * This exercises the production configuration; SQLCipher/Keystore still require Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDatabaseConfigurationTest {
    @Test fun fileLeftAtVersionZeroByFailedOpeningCanInitializeThenReopen() {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val name="SYNTHETIC-failed-run45.db"
        context.openOrCreateDatabase(name,0,null).use { assertEquals(0,it.version) }
        val db=SyntheticHealthDatabase(name)
        try {
            assertTrue(db.data.runs().isEmpty())
            db.data.setting("test_marker","SYNTHETIC-preserved")
            db.reopen()
            assertEquals("SYNTHETIC-preserved",db.data.setting("test_marker"))
        } finally { db.helper.close();context.deleteDatabase(name) }
    }
    @Test fun productionConfigurationAcceptsPragmaResultAndEnablesSecureDelete() {
        val db=SyntheticHealthDatabase()
        try {
            HealthDataStore.configureDatabase(db.helper.writableDatabase)
            db.helper.writableDatabase.query("PRAGMA secure_delete").use {
                assertTrue(it.moveToFirst());assertEquals(1,it.getInt(0))
            }
        } finally { db.helper.close() }
    }
}
