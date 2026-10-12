package com.programmesport

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.KeyStore
import javax.crypto.KeyGenerator
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import net.zetetic.database.sqlcipher.SQLiteDatabase

@RunWith(AndroidJUnit4::class)
class NativeDatabaseDurabilityTest {
    private lateinit var h: NativeDurabilityHarness
    @Before fun setup() { h = NativeDurabilityHarness(); h.close(); h = NativeDurabilityHarness() }
    @After fun cleanup() = h.close()

    @Test fun productionFactoryUsesCipherKeystoreWalAndReopensExactly() = runBlocking {
        lateinit var db: LocalDatabase
        h.measure("journal_cold_open") { db = h.open(); runBlocking { db.events().all() } }
        val repo = Repository(db)
        h.measure("journal_simple_transaction") { runBlocking { repo.seedNativeTurn() } }
        val expected = repo.backup().entries
        db.openHelper.writableDatabase.apply {
            query("PRAGMA cipher_version").use { assertTrue(it.moveToFirst()); assertTrue(it.getString(0).startsWith("4.")) }
            query("PRAGMA journal_mode").use { assertTrue(it.moveToFirst()); assertEquals("wal", it.getString(0).lowercase()) }
            query("PRAGMA cipher_integrity_check").use { assertFalse(it.moveToFirst()) }
            query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok", it.getString(0)) }
            assertEquals(18, version)
        }
        assertTrue(h.keystore().containsAlias(DatabaseKeyStore.ALIAS))
        assertNull(h.keystore().getKey(DatabaseKeyStore.ALIAS, null).encoded) // non-exportable Android key
        h.measure("journal_warm_reopen", 3) { db = h.reopen(); assertEquals(expected, runBlocking { Repository(db).backup().entries }) }
        h.assertEncrypted(); h.assertNoPlaintextFiles()
    }

    @Test fun wrongTruncatedAndEmptySecretsFailWithoutReplacingCiphertext() = runBlocking {
        Repository(h.open()).seedNativeTurn(); h.closeDatabases()
        val before = h.journal().readBytes(); val secret = DatabaseKeyStore(h.context).load(true)
        try {
            for (wrong in listOf(ByteArray(32) { 42 }, secret.copyOf(7), byteArrayOf(), byteArrayOf(-1, 0, 1))) {
                assertThrows(Exception::class.java) {
                    SQLiteDatabase.openDatabase(h.journal().path, wrong, null, SQLiteDatabase.OPEN_READWRITE, { _, _ -> error("PRESERVE") }, null).use {
                        it.rawQuery("SELECT count(*) FROM journal", emptyArray<String>()).use { c -> c.moveToFirst() }
                    }
                }
                assertArrayEquals(before, h.journal().readBytes())
            }
        } finally { secret.fill(0) }
        assertEquals(1, runBlocking { Repository(h.open()).conversation("native-thread").size })
        h.assertNoPlaintextFiles()
    }

    @Test fun absentDeletedInvalidOrCryptoIncompatibleKeystoreEntryPreservesDatabase() = runBlocking {
        Repository(h.open()).seedNativeTurn(); h.closeDatabases()
        val before = h.journal().readBytes(); val envelope = h.keyEnvelope().readBytes()
        h.keystore().deleteEntry(DatabaseKeyStore.ALIAS)
        assertClosed(before)
        assertFalse(h.keystore().containsAlias(DatabaseKeyStore.ALIAS))
        // Existing entry of the wrong algorithm/purpose: cannot decrypt the GCM envelope.
        KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(DatabaseKeyStore.ALIAS, KeyProperties.PURPOSE_SIGN).build())
        }.generateKey()
        assertClosed(before)
        h.keystore().deleteEntry(DatabaseKeyStore.ALIAS)
        // Correct algorithm, but Android Keystore itself denies the missing decrypt purpose.
        val encryptOnly=KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(DatabaseKeyStore.ALIAS, KeyProperties.PURPOSE_ENCRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
        val encrypter=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        encrypter.init(javax.crypto.Cipher.ENCRYPT_MODE,encryptOnly)
        val probe=encrypter.doFinal(byteArrayOf(1,2,3))
        assertThrows(java.security.InvalidKeyException::class.java) {
            val decrypt=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            decrypt.init(javax.crypto.Cipher.DECRYPT_MODE,encryptOnly,javax.crypto.spec.GCMParameterSpec(128,encrypter.iv))
            decrypt.doFinal(probe)
        }
        assertClosed(before)
        assertArrayEquals(envelope, h.keyEnvelope().readBytes())
    }

    @Test fun missingTruncatedAndTamperedEnvelopeNeverGeneratesReplacement() = runBlocking {
        Repository(h.open()).seedNativeTurn(); h.closeDatabases()
        val before = h.journal().readBytes(); val original = h.keyEnvelope().readBytes()
        for (bad in listOf(byteArrayOf(), original.copyOf(20), original.copyOf().also { it[26] = (it[26].toInt() xor 1).toByte() })) {
            h.keyEnvelope().writeBytes(bad); assertClosed(before); assertArrayEquals(bad, h.keyEnvelope().readBytes())
        }
        h.keyEnvelope().delete(); assertClosed(before); assertFalse(h.keyEnvelope().exists())
        h.keyEnvelope().writeBytes(original)
        assertEquals(1, runBlocking { Repository(h.open()).conversation("native-thread").size })
    }

    @Test fun zeroHeaderPageTruncationAndForeignDatabaseFailClosed() = runBlocking {
        Repository(h.open()).seedNativeTurn(); h.closeDatabases()
        val good = h.journal().readBytes()
        val foreign = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(h.context.getDatabasePath("foreign.db"), null)
        foreign.execSQL("CREATE TABLE foreign_data(value TEXT)"); foreign.close()
        val cases = listOf(byteArrayOf(), good.copyOf(12), good.copyOf(good.size/2),
            good.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() },
            good.copyOf().also { it[4096+100] = (it[4096+100].toInt() xor 1).toByte() },
            h.context.getDatabasePath("foreign.db").readBytes())
        for (broken in cases) {
            h.journal().writeBytes(broken); assertClosed(broken)
        }
        h.context.deleteDatabase("foreign.db"); h.journal().writeBytes(good)
        assertEquals(1, runBlocking { Repository(h.open()).conversation("native-thread").size })
    }

    @Test fun unsupportedSchemaPreservesCiphertextAndNeverDestructivelyMigrates() = runBlocking {
        val db = h.open(); Repository(db).seedNativeTurn(); db.openHelper.writableDatabase.version = 99
        h.closeDatabases(); assertClosed(h.journal().readBytes())
    }

    @Test fun rollbackAndCancelledTransactionLeaveNoEventHeadOrMetadata() = runBlocking {
        val db = h.open(); val repo = Repository(db); repo.seedNativeTurn()
        val before = repo.backup().entries
        try {
            db.withTransaction {
                repo.seedNativeTurn("rolled-back")
                throw CancellationException("SYNTHETIC interruption")
            }
        } catch (_: CancellationException) { }
        val restored = h.reopen()
        assertEquals(before, Repository(restored).backup().entries)
        assertEquals(1, Repository(restored).conversationTurnCount("native-thread"))
        restored.openHelper.writableDatabase.query("SELECT count(*) FROM journal_metadata").use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
    }

    @Test fun independentConnectionsSeeCommittedTransactionsAndNeverHalfAWrite() = runBlocking {
        val first = h.open(); val second = h.open()
        Repository(first).seedNativeTurn()
        val ready = CompletableDeferred<Unit>(); val finish = CompletableDeferred<Unit>()
        val writer = async(Dispatchers.IO) {
            first.withTransaction {
                first.events().insert(EventRow("pending", "pending", "fixture", 2, 2, "UTC", "SYNTHETIC_PRIVATE_MARKER", null, false))
                ready.complete(Unit); finish.await()
                first.events().head(Head("fixture:pending", "pending"))
            }
        }
        withTimeout(20000) { ready.await() }
        assertEquals(1, second.events().all().size)
        assertNull(second.events().head("fixture:pending"))
        finish.complete(Unit); writer.await()
        assertEquals(2, second.events().all().size)
        assertNotNull(second.events().head("fixture:pending"))
        assertEquals(2, h.reopen().events().all().size)
    }

    @Test fun simultaneousFirstOpensReuseOneKeystoreEnvelope() = runBlocking {
        coroutineScope { (1..4).map { async(Dispatchers.IO) { h.open().events().all() } }.awaitAll() }
        val secret = DatabaseKeyStore(h.context).load(true)
        val again=DatabaseKeyStore(h.context).load(true)
        try { assertTrue(java.security.MessageDigest.isEqual(secret,again)) } finally { secret.fill(0);again.fill(0) }
        assertEquals(61L, h.keyEnvelope().length())
        assertTrue(h.reopen().events().all().isEmpty())
    }

    private fun assertClosed(expected: ByteArray) {
        val db = h.open()
        try { assertThrows(Exception::class.java) { runBlocking { db.events().all(); db.events().current() } } }
        finally { h.closeDatabases() }
        assertArrayEquals(expected, h.journal().readBytes())
        assertFalse(h.context.getDatabasePath(EncryptedDatabase.LEGACY).exists())
    }
}
