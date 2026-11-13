package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** External-writer diagnostic, not a reproduction or closure of historical PHANTOM-02. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthContentionConvergenceTest {
    private fun open(name:String)=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(name)
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    @Test fun anExternalWriterRefusesAtomicallyThenTheArchiveReopensIntact() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val first=open(name);val second=open(name);val executor=Executors.newSingleThreadExecutor()
        try {
            val a=first.writableDatabase;val b=second.writableDatabase
            val data=HealthDataStore(a);data.setting("synthetic.durable","before")
            b.query("PRAGMA busy_timeout=25").close()
            val locked=CountDownLatch(1);val release=CountDownLatch(1)
            val writer=executor.submit {
                a.beginTransaction()
                try {a.execSQL("INSERT OR REPLACE INTO settings VALUES('synthetic.uncommitted','discard')");locked.countDown();check(release.await(15,TimeUnit.SECONDS))}
                finally {a.endTransaction()}
            }
            assertTrue(locked.await(10,TimeUnit.SECONDS))
            try {
                val failure=runCatching {HealthDataStore(b).setting("synthetic.durable","must-not-persist")}.exceptionOrNull()
                assertNotNull("A second native connection cannot commit through a held writer",failure)
            } finally {release.countDown();writer.get(10,TimeUnit.SECONDS)}
            assertEquals("before",HealthDataStore(b).setting("synthetic.durable"))
            assertNull(HealthDataStore(b).setting("synthetic.uncommitted"))
            HealthDataStore(b).setting("synthetic.retry","committed")
        } finally {executor.shutdownNow();first.close();second.close()}
        val reopened=open(name)
        try {
            val db=reopened.writableDatabase
            assertEquals("before",HealthDataStore(db).setting("synthetic.durable"))
            assertEquals("committed",HealthDataStore(db).setting("synthetic.retry"))
            db.query("PRAGMA integrity_check").use {assertTrue(it.moveToFirst());assertEquals("ok",it.getString(0))}
        } finally {reopened.close()}
    }
}
