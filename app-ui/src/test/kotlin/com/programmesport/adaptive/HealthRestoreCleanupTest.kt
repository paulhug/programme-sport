package com.programmesport.adaptive

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Fault injection at the SQLite boundary; no production hook, no SQLCipher/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthRestoreCleanupTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun helper() = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, old: Int, next: Int) = HealthDataStore.upgradeSchema(db, old, next)
            }).build()
    )

    private fun failingDrop(db: SupportSQLiteDatabase, failure: Throwable) =
        object : SupportSQLiteDatabase by db {
            override fun execSQL(sql: String) {
                if (sql == "DROP TABLE IF EXISTS portable_restore_seen") throw failure
                db.execSQL(sql)
            }
        }

    private fun assertRolledBack(db: SupportSQLiteDatabase) {
        db.query("SELECT 1 FROM sqlite_master WHERE name='portable_restore_seen'").use { assertFalse(it.moveToFirst()) }
        assertNull(HealthPortableStore.lastRestore(HealthDataStore(db)))
        db.query("SELECT COUNT(*) FROM revisions").use { assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0)) }
    }

    @Test fun cancellationStaysPrimaryWhenCleanupAlsoFails() {
        val target = helper()
        val primary = CancellationException("SYNTHETIC cancellation")
        val cleanup = IllegalStateException("SYNTHETIC cleanup failure")
        try {
            val caught = assertThrows(CancellationException::class.java) {
                HealthPortableStore.restore(HealthDataStore(failingDrop(target.writableDatabase, cleanup)),
                    object : InputStream() { override fun read(): Int = throw primary },
                    "SYNTHETIC restore phrase".toCharArray(), true)
            }
            assertSame(primary, caught)
            assertArrayEquals(arrayOf(cleanup), caught.suppressed)
            assertRolledBack(target.writableDatabase)
        } finally { target.close() }
    }

    @Test fun cleanupFailureAfterSuccessfulReadRollsBackReceiptAndDoesNotClaimSuccess() {
        val source = helper(); val target = helper()
        val password = "SYNTHETIC cleanup restore phrase".toCharArray()
        val spool = File(context.noBackupFilesDir, "SYNTHETIC-${UUID.randomUUID()}.parts")
        val cleanup = IllegalStateException("SYNTHETIC cleanup failure")
        try {
            val bytes = ByteArrayOutputStream().also {
                HealthPortableStore.export(HealthDataStore(source.writableDatabase), it, spool, password)
            }.toByteArray()
            val caught = assertThrows(IllegalStateException::class.java) {
                HealthPortableStore.restore(HealthDataStore(failingDrop(target.writableDatabase, cleanup)),
                    ByteArrayInputStream(bytes), password, true)
            }
            assertSame(cleanup, caught)
            assertEquals(0, caught.suppressed.size)
            assertRolledBack(target.writableDatabase)
            // The same connection remains usable after rollback; a real successful retry gets a receipt.
            HealthPortableStore.restore(HealthDataStore(target.writableDatabase), ByteArrayInputStream(bytes), password, true)
            assertNotNull(HealthPortableStore.lastRestore(HealthDataStore(target.writableDatabase)))
        } finally { password.fill('\u0000'); spool.delete(); source.close(); target.close() }
    }
}
