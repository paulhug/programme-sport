package com.programmesport

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeMigrationDurabilityTest {
    private lateinit var h: NativeDurabilityHarness
    @Before fun setup() { h=NativeDurabilityHarness();h.close();h=NativeDurabilityHarness() }
    @After fun cleanup() = h.close()

    /** Published plaintext v9, before encrypted migration; not today's FTS schema in disguise. */
    private fun plaintextFixture(name: String): android.database.sqlite.SQLiteDatabase {
        val schema=JSONObject(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets
            .open("com.programmesport.LocalDatabase/9.json").bufferedReader().use {it.readText()}).getJSONObject("database")
        return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(h.context.getDatabasePath(name),null).also {db ->
            val entities=schema.getJSONArray("entities")
            for(i in 0 until entities.length()) {
                val e=entities.getJSONObject(i);val table=e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}",table))
                val indexes=e.optJSONArray("indices") ?: org.json.JSONArray()
                for(j in 0 until indexes.length())db.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}",table))
            }
            val setup=schema.getJSONArray("setupQueries")
            for(i in 0 until setup.length())db.execSQL(setup.getString(i))
            db.version=9
        }
    }

    private fun seedPlaintext(db: android.database.sqlite.SQLiteDatabase) {
        db.beginTransaction()
        try {
            db.execSQL("INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,supersedes,deleted) VALUES('legacy-event','legacy-entity','fixture',1,2,'UTC','SYNTHETIC_PRIVATE_MARKER',NULL,0)")
            db.execSQL("INSERT INTO heads VALUES('fixture:legacy-entity','legacy-event')")
            db.execSQL("INSERT INTO health_sync VALUES(1,'synthetic-revision','already-encrypted-checkpoint')")
            db.setTransactionSuccessful()
        } finally {db.endTransaction()}
    }

    @Test fun plaintextPromotionSurvivesFailureBeforeValidatedRoomOpenAndCleansOnlyOnSuccess() {
        plaintextFixture(EncryptedDatabase.LEGACY).use(::seedPlaintext)
        val interrupted=Room.databaseBuilder(h.context,LocalDatabase::class.java,EncryptedDatabase.NAME)
            .openHelperFactory(EncryptedDatabase.factory(h.context))
            .addMigrations(LocalDatabase.MIGRATION_9_10,LocalDatabase.MIGRATION_10_11,LocalDatabase.MIGRATION_11_12,
                LocalDatabase.MIGRATION_12_13,LocalDatabase.MIGRATION_13_14,LocalDatabase.MIGRATION_14_15,
                LocalDatabase.MIGRATION_15_16,LocalDatabase.MIGRATION_16_17,LocalDatabase.MIGRATION_17_18)
            .addCallback(object: RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {error("SYNTHETIC_INTERRUPTION_BEFORE_LEGACY_CLEANUP")}
            }).build()
        try {assertThrows(Exception::class.java) {runBlocking {interrupted.events().all()}}}
        finally {interrupted.close()}
        assertTrue(h.context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
        h.assertEncrypted()
        val restored=h.open()
        runBlocking {
            assertEquals("legacy-event",restored.events().current().single().id)
            assertEquals("synthetic-revision",restored.events().healthCheckpoint()!!.revision)
        }
        h.closeDatabases();h.assertNoPlaintextFiles()
        assertEquals("legacy-event",runBlocking {h.open().events().all().single().id})
    }

    @Test fun committedPlaintextWalIsIncludedInTheNativePromotion() {
        val original=h.context.getDatabasePath("legacy-wal-fixture.db")
        plaintextFixture(original.name).use {db ->
            assertTrue(db.enableWriteAheadLogging())
            db.rawQuery("PRAGMA wal_autocheckpoint=0",null).close()
            seedPlaintext(db)
            original.copyTo(h.context.getDatabasePath(EncryptedDatabase.LEGACY),true)
            assertTrue(File(original.path+"-wal").length()>0)
            File(original.path+"-wal").copyTo(File(h.context.getDatabasePath(EncryptedDatabase.LEGACY).path+"-wal"),true)
        }
        h.context.deleteDatabase(original.name)
        val restored=h.open()
        assertEquals("legacy-event",runBlocking {restored.events().current().single().id})
        h.closeDatabases();h.assertNoPlaintextFiles();h.assertEncrypted()
    }

    @Test fun everyPublishedRoomSchemaMigratesThroughTheProductionCipherFactory() {
        System.loadLibrary("sqlcipher")
        for(version in 3..17) {
            h.close();h=NativeDurabilityHarness()
            val secret=DatabaseKeyStore(h.context).load(false)
            try {
                val schema=JSONObject(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets
                    .open("com.programmesport.LocalDatabase/$version.json").bufferedReader().use {it.readText()}).getJSONObject("database")
                SQLiteDatabase.openDatabase(h.journal().path,secret,null,SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,{_,_->error("PRESERVE")},null).use { db ->
                    val entities=schema.getJSONArray("entities")
                    for(i in 0 until entities.length()) {
                        val entity=entities.getJSONObject(i);val table=entity.getString("tableName")
                        db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}",table))
                        val indexes=entity.optJSONArray("indices") ?: org.json.JSONArray()
                        for(j in 0 until indexes.length())db.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}",table))
                    }
                    val setup=schema.getJSONArray("setupQueries")
                    for(i in 0 until setup.length())db.execSQL(setup.getString(i))
                    db.execSQL("INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,supersedes,deleted) VALUES('old-event','old-entity','fixture',1,2,'UTC','SYNTHETIC_PRIVATE_MARKER',NULL,0)")
                    if(version>=3)db.execSQL("INSERT INTO heads VALUES('fixture:old-entity','old-event')")
                    db.version=version
                }
            } finally {secret.fill(0)}
            val db=h.open()
            runBlocking {
                val row=db.events().current().single()
                assertEquals("Migration $version", "old-event",row.id)
                assertEquals("SYNTHETIC_PRIVATE_MARKER",row.payload)
                assertEquals("manual",row.source)
                assertEquals(18,db.openHelper.writableDatabase.version)
            }
            h.closeDatabases();h.assertEncrypted()
        }
    }
}
