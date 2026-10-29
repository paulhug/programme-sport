package com.programmesport.healtharchive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.Logger
import net.zetetic.database.NoopTarget
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper

/** Independent indexed health store; encrypted metadata as well as payloads, excluded from backups.
 * No destructive recovery, no cleartext fallback and no modification of the application's journal. */
object HealthDataFiles {
    private const val ALIAS="programme-sport-health-data-wrap-v1"
    private const val NAME="health-data-v1.db"
    private const val KEY="health-data-key-v1.bin"
    private val aad="ProgrammeSport/health-data-key/1".toByteArray()
    private var helper: SQLiteOpenHelper?=null
    private var password: ByteArray?=null
    private var instance: HealthDataStore?=null
    private val mutableArchives=kotlinx.coroutines.flow.MutableStateFlow<HealthDataStore?>(null)
    /** Handle lifecycle only, never a copy of decrypted observations. */
    val archives:kotlinx.coroutines.flow.StateFlow<HealthDataStore?> = mutableArchives
    /** Passive readers must not create an archive or generate key material. */
    @Synchronized fun openExisting(context: Context): HealthDataStore? {
        instance?.let { return it }
        if (!File(context.applicationContext.noBackupFilesDir, NAME).exists()) return null
        return open(context)
    }
    @Synchronized fun open(context: Context): HealthDataStore {
        instance?.let { return it }
        val app=context.applicationContext
        Logger.setTarget(NoopTarget());System.loadLibrary("sqlcipher")
        val file=File(app.noBackupFilesDir,NAME)
        // SQLiteOpenHelper treats an existing zero-byte file as a new database. Authentication
        // cannot protect that case: refuse it before key access or CREATE_IF_NECESSARY.
        check(!file.exists() || file.length()>16) { "HEALTH_DATA_DATABASE_TRUNCATED" }
        val secret=loadKey(app,file.exists())
        var opening: SQLiteOpenHelper?=null
        try {
            val h=object: SQLiteOpenHelper(app,file.absolutePath,secret,null,HealthDataStore.SCHEMA_VERSION,0,
                DatabaseErrorHandler { _, _ -> error("HEALTH_DATA_DATABASE_UNREADABLE") },null,false) {
                override fun onCreate(db: SQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = HealthDataStore.upgradeSchema(db,old,new)
                override fun onConfigure(db: SQLiteDatabase) = HealthDataStore.configureDatabase(db)
            }
            opening=h
            val database=h.writableDatabase // Authentication must succeed before publishing the instance.
            helper=h;password=secret
            return HealthDataStore(database).also { instance=it;mutableArchives.value=it }
        } catch(t: Throwable) { opening?.close();secret.fill(0);throw t }
    }
    private fun loadKey(context: Context, exists: Boolean): ByteArray {
        val file=AtomicFile(File(context.noBackupFilesDir,KEY))
        // Fail before requesting/generating any Keystore material when an existing archive has
        // lost its envelope. Never replace a missing/corrupt key on an existing installation.
        val wrapped=if(file.baseFile.exists() || File(file.baseFile.path+".bak").exists()) {
            file.openRead().use { it.readNBytes(62) }.also { check(it.size==61 && it[0]==1.toByte()) { "HEALTH_DATA_KEY_INVALID" } }
        } else { check(!exists) { "HEALTH_DATA_KEY_MISSING" };null }
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if(wrapped!=null) {
            val key=ks.getKey(ALIAS,null) as? SecretKey ?: error("HEALTH_DATA_KEY_MISSING")
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,wrapped.copyOfRange(1,13)));updateAAD(aad)
                doFinal(wrapped,13,48).also { check(it.size==32) }
            }
        }
        val key=(ks.getKey(ALIAS,null) as? SecretKey) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
        val secret=ByteArray(32).also(SecureRandom()::nextBytes)
        try {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key);updateAAD(aad) }
            val out=file.startWrite()
            try { out.write(byteArrayOf(1)+cipher.iv+cipher.doFinal(secret));file.finishWrite(out)
                val dir=Os.open(context.noBackupFilesDir.absolutePath,OsConstants.O_RDONLY,0)
                try { Os.fsync(dir) } finally { Os.close(dir) }
            }
            catch(t: Throwable) { file.failWrite(out);throw t }
            return secret
        } catch(t: Throwable) { secret.fill(0);throw t }
    }
    /** Release native connections and decoded read sessions. Reopen authenticates the same files/key. */
    @Synchronized fun close() {
        try {
            val current = instance
            if(current != null) current.closeResources { helper?.close() } else helper?.close()
        } finally { helper=null;instance=null;mutableArchives.value=null;password?.fill(0);password=null }
    }
    /** Existing full reset is already explicitly confirmed. Verify removal; flash erasure is not promised. */
    @Synchronized fun purge(context: Context) {
        close()
        val root=context.applicationContext.noBackupFilesDir
        listOf(NAME,"$NAME-journal","$NAME-wal","$NAME-shm",KEY,"$KEY.bak","$KEY.new").forEach { name ->
            val f=File(root,name);check(!f.exists() || f.delete()) { "HEALTH_DATA_PURGE_FAILED" };check(!f.exists())
        }
        KeyStore.getInstance("AndroidKeyStore").apply { load(null);deleteEntry(ALIAS) }
    }
}
