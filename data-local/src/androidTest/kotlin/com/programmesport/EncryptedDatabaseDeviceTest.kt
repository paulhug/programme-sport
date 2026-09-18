package com.programmesport

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseDeviceTest {
    private inline fun <T> LocalDatabase.use(block: (LocalDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun clean() {
        listOf(
                EncryptedDatabase.NAME,
                EncryptedDatabase.LEGACY,
                EncryptedDatabase.NAME + ".migrating",
            )
            .forEach { context.deleteDatabase(it) }
        context.noBackupFilesDir
            .listFiles()
            ?.filter { it.name.startsWith("journal-") }
            ?.forEach { it.delete() }
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            deleteEntry(DatabaseKeyStore.ALIAS)
        }
    }

    private fun seed(db: LocalDatabase) = runBlocking {
        db.events()
            .insert(
                EventRow(
                    "e1",
                    "entity",
                    "fixture",
                    1,
                    1,
                    "UTC",
                    "Secret santé à conserver",
                    null,
                    false,
                )
            )
        db.events()
            .insert(
                EventRow("e2", "entity", "fixture", 2, 2, "UTC", "Correction privée", "e1", false)
            )
        db.events().head(Head("fixture:entity", "e2"))
        db.events().healthCheckpoint(HealthCheckpointRow(1, "revision", "encrypted-preview"))
    }

    @Test
    fun freshDatabaseIsEncryptedAndReopensWithAllValues() {
        val db = LocalDatabase.open(context)
        seed(db)
        db.close()
        val file = context.getDatabasePath(EncryptedDatabase.NAME)
        assertFalse(
            file.readBytes().copyOfRange(0, 16).contentEquals("SQLite format 3\u0000".toByteArray())
        )
        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("Correction"))
        LocalDatabase.open(context).use { restored ->
            runBlocking {
                assertEquals(2, restored.events().all().size)
                assertEquals("e2", restored.events().current().single().id)
                assertEquals("revision", restored.events().healthCheckpoint()?.revision)
            }
        }
    }

    @Test
    fun migrationCopiesHistoryHeadsAndCheckpointThenRemovesPlaintext() {
        val old =
            Room.databaseBuilder(context, LocalDatabase::class.java, EncryptedDatabase.LEGACY)
                .build()
        seed(old)
        val expected = runBlocking { old.events().all() }
        old.close()
        LocalDatabase.open(context).use { db ->
            runBlocking {
                assertEquals(expected, db.events().all())
                assertEquals("e2", db.events().current().single().id)
                assertEquals("encrypted-preview", db.events().healthCheckpoint()?.encrypted)
            }
        }
        assertFalse(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
    }

    @Test
    fun interruptionAfterPromotionKeepsOriginalUntilNextValidatedOpen() {
        Room.databaseBuilder(context, LocalDatabase::class.java, EncryptedDatabase.LEGACY)
            .build()
            .use { seed(it) }
        val interrupted =
            Room.databaseBuilder(context, LocalDatabase::class.java, EncryptedDatabase.NAME)
                .openHelperFactory(EncryptedDatabase.factory(context))
                .addCallback(
                    object : RoomDatabase.Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            error("simulated interruption")
                        }
                    }
                )
                .build()
        try {
            assertThrows(Exception::class.java) { runBlocking { interrupted.events().all() } }
        } finally {
            interrupted.close()
        }
        assertTrue(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
        assertTrue(context.getDatabasePath(EncryptedDatabase.NAME).exists())
        LocalDatabase.open(context).use { assertEquals(2, runBlocking { it.events().all() }.size) }
        assertFalse(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
    }

    @Test
    fun missingKeystoreKeyCannotRecreateOrEraseExistingJournal() {
        LocalDatabase.open(context).use { seed(it) }
        val target = context.getDatabasePath(EncryptedDatabase.NAME)
        val before = target.readBytes()
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            deleteEntry(DatabaseKeyStore.ALIAS)
        }
        LocalDatabase.open(context).use { db ->
            assertThrows(Exception::class.java) { runBlocking { db.events().all() } }
        }
        assertArrayEquals(before, target.readBytes())
        assertFalse(
            KeyStore.getInstance("AndroidKeyStore")
                .apply { load(null) }
                .containsAlias(DatabaseKeyStore.ALIAS)
        )
    }

    @Test
    fun corruptedWrappedKeyCannotEraseExistingJournal() {
        LocalDatabase.open(context).use { seed(it) }
        val target = context.getDatabasePath(EncryptedDatabase.NAME)
        val before = target.readBytes()
        val wrapped = File(context.noBackupFilesDir, DatabaseKeyStore.FILE)
        wrapped.writeBytes(wrapped.readBytes().also { it[26] = (it[26].toInt() xor 1).toByte() })
        LocalDatabase.open(context).use { db ->
            assertThrows(Exception::class.java) { runBlocking { db.events().all() } }
        }
        assertArrayEquals(before, target.readBytes())
    }

    @Test
    fun incompatibleLegacySchemaIsKeptWhenRoomRefusesIt() {
        Room.databaseBuilder(context, LocalDatabase::class.java, EncryptedDatabase.LEGACY)
            .build()
            .use { db ->
                seed(db)
                db.openHelper.writableDatabase.version = 99
            }
        LocalDatabase.open(context).use { db ->
            assertThrows(Exception::class.java) { runBlocking { db.events().all() } }
        }
        assertTrue(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
    }

    @Test
    fun committedRowsStillInLegacyWalAreMigrated() {
        val source =
            Room.databaseBuilder(context, LocalDatabase::class.java, "wal-fixture.db")
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        try {
            source.openHelper.writableDatabase.query("PRAGMA wal_autocheckpoint=0").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            seed(source)
            val original = context.getDatabasePath("wal-fixture.db")
            val destination = context.getDatabasePath(EncryptedDatabase.LEGACY)
            original.copyTo(destination, true)
            val wal = File(original.path + "-wal")
            assertTrue(wal.length() > 0)
            wal.copyTo(File(destination.path + "-wal"), true)
        } finally {
            source.close()
            context.deleteDatabase("wal-fixture.db")
        }
        LocalDatabase.open(context).use { assertEquals(2, runBlocking { it.events().all() }.size) }
        assertFalse(context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
        assertFalse(File(context.getDatabasePath(EncryptedDatabase.LEGACY).path + "-wal").exists())
    }

    @Test
    fun missingWrappedKeyCannotGenerateAnotherDatabaseKey() {
        LocalDatabase.open(context).use { seed(it) }
        val file = context.getDatabasePath(EncryptedDatabase.NAME)
        val before = file.readBytes()
        val wrapped = File(context.noBackupFilesDir, DatabaseKeyStore.FILE)
        assertTrue(wrapped.delete())
        LocalDatabase.open(context).use { db ->
            assertThrows(Exception::class.java) { runBlocking { db.events().all() } }
        }
        assertFalse(wrapped.exists())
        assertArrayEquals(before, file.readBytes())
    }

    @Test
    fun unreadableDatabaseCannotTriggerDestructiveCorruptionRecovery() {
        LocalDatabase.open(context).use { seed(it) }
        val file = context.getDatabasePath(EncryptedDatabase.NAME)
        val broken = file.readBytes().also { for (i in 0..99) it[i] = 0 }
        file.writeBytes(broken)
        LocalDatabase.open(context).use { db ->
            assertThrows(Exception::class.java) { runBlocking { db.events().all() } }
        }
        assertArrayEquals(broken, file.readBytes())
    }

    @Test
    fun backupCanRestoreAfterFreshInstallationWithNewLocalKey() {
        val password = "Une phrase indépendante du téléphone".toCharArray()
        lateinit var before: Backup
        lateinit var encrypted: ByteArray
        LocalDatabase.open(context).use { db ->
            runBlocking {
                val repo = Repository(db)
                val at = System.currentTimeMillis()
                val activity =
                    Activity(
                        "portable",
                        "walk",
                        at,
                        "UTC",
                        duration = 120,
                        sources = listOf(Source(Origin.MANUAL, "Essai portable", at = at)),
                    )
                repo.put("activity", activity.id, Codec.json.encodeToString(activity), at)
                before = repo.backup()
                encrypted =
                    EncryptedBackup.encrypt(
                        Codec.json.encodeToString(before).toByteArray(),
                        password,
                    )
            }
        }
        val previousKey = File(context.noBackupFilesDir, DatabaseKeyStore.FILE).readBytes()
        clean() // Simulates another installation, exclusively inside this disposable test app.
        LocalDatabase.open(context).use { db ->
            runBlocking {
                val backup =
                    Journal.inspect(
                        String(EncryptedBackup.decrypt(encrypted, password), Charsets.UTF_8)
                    )
                Repository(db).restore(backup)
                assertEquals(before.entries, Repository(db).backup().entries)
            }
        }
        assertFalse(
            previousKey.contentEquals(
                File(context.noBackupFilesDir, DatabaseKeyStore.FILE).readBytes()
            )
        )
    }

    @Test
    fun portableUtf8FixtureAlsoDecryptsWithAndroidCryptoProvider() {
        val fixture =
            java.util.Base64.getDecoder()
                .decode(
                    "UFNCQUNLVVABAAknwAAAACoAAQIDBAUGBwgJCgsMDQ4PFBUWFxgZGhscHR4ftkPphWT9xXOqSfTnze63djVIY5+HUfZXWEaAFWOMAjPDlCXNlGd0+nk3FkZ0PrvQDKCY9VAPoWuxxw=="
                )
        assertEquals(
            "{\"fixture\":\"Données santé à restaurer\"}",
            String(
                EncryptedBackup.decrypt(fixture, "Été, montagne et café 🔑".toCharArray()),
                Charsets.UTF_8,
            ),
        )
    }
}
