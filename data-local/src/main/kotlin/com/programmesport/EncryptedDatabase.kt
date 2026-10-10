package com.programmesport

import android.content.Context
import android.database.Cursor
import android.system.Os
import android.system.OsConstants
import android.util.AtomicFile
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.Logger
import net.zetetic.database.NoopTarget
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper

/** No destructive recovery and no plaintext fallback, including on authentication failure. */
object EncryptedDatabase {
    const val NAME = "journal-v2-encrypted.db"
    const val LEGACY = "journal-v1.db"
    private const val RECEIPT = "journal-encryption-migration-v1.txt"
    private val gate = Any()
    private var loaded = false
    private val preserve = DatabaseErrorHandler { _, _ ->
        throw IllegalStateException("Le journal est illisible. Aucune donnée n’a été effacée.")
    }

    private fun native() =
        synchronized(gate) {
            if (!loaded) {
                Logger.setTarget(NoopTarget())
                System.loadLibrary("sqlcipher")
                loaded = true
            }
        }

    fun factory(context: Context) = SupportSQLiteOpenHelper.Factory { configuration ->
        // Room constructs its helper on the caller's thread. Key access and migration are deferred.
        object : SupportSQLiteOpenHelper {
            private var delegate: SQLiteOpenHelper? = null
            private var authenticated: SupportSQLiteDatabase? = null
            private var password: ByteArray? = null
            private var wal = false
            override val databaseName: String?
                get() = configuration.name

            @Synchronized
            private fun helper(): SQLiteOpenHelper {
                delegate?.let {
                    return it
                }
                native()
                // Called only inside database()'s process/file lock. Keep that lock until
                // the native connection and Room schema are ready, not just until key lookup.
                val target = context.getDatabasePath(NAME)
                val key = DatabaseKeyStore(context).load(target.exists()).also {
                    try { migrate(context, it) }
                    catch (e: Exception) { it.fill(0); throw e }
                }
                password = key
                val callback = configuration.callback
                return object :
                        SQLiteOpenHelper(
                            context,
                            configuration.name,
                            key,
                            null,
                            callback.version,
                            0,
                            preserve,
                            null,
                            wal,
                        ) {
                        override fun onConfigure(db: SQLiteDatabase) = callback.onConfigure(db)

                        override fun onCreate(db: SQLiteDatabase) = callback.onCreate(db)

                        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) =
                            callback.onUpgrade(db, old, new)

                        override fun onDowngrade(db: SQLiteDatabase, old: Int, new: Int) =
                            callback.onDowngrade(db, old, new)

                        override fun onOpen(db: SQLiteDatabase) {
                            callback.onOpen(db)
                            // Only after Room has validated/migrated the new schema successfully.
                            synchronized(gate) { removeVerifiedLegacy(context) }
                        }
                    }
                    .also { delegate = it }
            }

            @Synchronized
            override fun setWriteAheadLoggingEnabled(enabled: Boolean) {
                wal = enabled
                delegate?.setWriteAheadLoggingEnabled(enabled)
            }

            override val writableDatabase: SupportSQLiteDatabase
                get() =
                    try {
                        database()
                    } catch (failure: Exception) {
                        throw IllegalStateException(
                            "Le journal chiffré ne peut pas être ouvert. Aucune donnée n’a été réinitialisée.",
                            failure,
                        )
                    }

            @Synchronized
            private fun database(): SupportSQLiteDatabase {
                authenticated?.takeIf { it.isOpen }?.let { return it }
                return synchronized(gate) {
                    val lock = File(context.noBackupFilesDir, "journal-encryption.lock")
                    RandomAccessFile(lock, "rw").channel.use { channel ->
                        channel.lock().use {
                            helper().writableDatabase.also { authenticated = it }
                        }
                    }
                }
            }

            override val readableDatabase: SupportSQLiteDatabase
                get() = writableDatabase

            @Synchronized
            override fun close() {
                delegate?.close()
                authenticated = null
                delegate = null
                password?.fill(0)
                password = null
            }
        }
    }

    private fun open(file: File, password: ByteArray) =
        SQLiteDatabase.openDatabase(
            file.absolutePath,
            password,
            null,
            SQLiteDatabase.OPEN_READWRITE,
            preserve,
            null,
        )

    private fun verify(db: SQLiteDatabase) {
        db.rawQuery("PRAGMA cipher_integrity_check", emptyArray<String>()).use {
            check(!it.moveToFirst()) { "Échec du contrôle cryptographique." }
        }
        db.rawQuery("PRAGMA quick_check", emptyArray<String>()).use {
            check(it.moveToFirst() && it.getString(0) == "ok" && !it.moveToNext()) {
                "Journal endommagé."
            }
        }
    }

    private fun migrate(context: Context, key: ByteArray) {
        val target = context.getDatabasePath(NAME)
        val legacy = context.getDatabasePath(LEGACY)
        if (target.exists()) {
            check(target.length() > 16) { "Journal chiffré tronqué ; aucune réinitialisation." }
            // Do not replace an existing encrypted journal with stale plaintext after a downgrade.
            if (legacy.exists())
                check(
                    File(context.noBackupFilesDir, RECEIPT).exists() ||
                        File(context.noBackupFilesDir, "$RECEIPT.bak").exists()
                )
            return
        }
        if (!legacy.exists()) return
        check(legacy.length() > 0) { "Ancien journal vide ou endommagé." }
        val candidate = File(target.parentFile, "$NAME.migrating")
        family(candidate).forEach { check(!it.exists() || it.delete()) }
        // The legacy connection is deliberately opened without CREATE_IF_NECESSARY so a
        // concurrently missing source can never be replaced by an empty database. SQLCipher
        // reuses that connection's open flags for ATTACH, however, so create the empty private
        // destination explicitly before attaching it read/write.
        check(candidate.createNewFile()) { "La copie chiffrée temporaire ne peut pas être créée." }
        var expected: ByteArray
        var version: Int
        open(legacy, ByteArray(0)).use { source ->
            version = source.version
            expected = digest(source)
            // Bound arguments: neither paths nor the binary random key are interpolated in SQL.
            source.execSQL(
                "ATTACH DATABASE ? AS encrypted KEY ?",
                arrayOf(candidate.absolutePath, key),
            )
            try {
                source.rawQuery("SELECT sqlcipher_export('encrypted')", emptyArray<String>()).use {
                    check(it.moveToFirst())
                }
                source.execSQL("PRAGMA encrypted.user_version = $version")
            } finally {
                source.execSQL("DETACH DATABASE encrypted")
            }
        }
        open(candidate, key).use { encrypted ->
            verify(encrypted)
            check(encrypted.version == version && expected.contentEquals(digest(encrypted))) {
                "La copie chiffrée ne correspond pas au journal. L’original est conservé."
            }
        }
        RandomAccessFile(candidate, "rw").use { it.fd.sync() }
        // A receipt authorizes cleanup only if the old files are still exactly the verified files.
        val receipt = AtomicFile(File(context.noBackupFilesDir, RECEIPT))
        val bytes =
            family(legacy)
                .filter(File::exists)
                .joinToString("\n") {
                    it.name + " " + fileHash(it)
                }
                .toByteArray(Charsets.US_ASCII)
        val out = receipt.startWrite()
        try {
            out.write(bytes)
            receipt.finishWrite(out)
        } catch (e: Exception) {
            receipt.failWrite(out)
            throw e
        }
        Files.move(candidate.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        syncDirectory(requireNotNull(target.parentFile))
    }

    private fun family(file: File) =
        listOf(
            file,
            File(file.path + "-wal"),
            File(file.path + "-shm"),
            File(file.path + "-journal"),
        )

    private fun fileHash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun removeVerifiedLegacy(context: Context) {
        val old = context.getDatabasePath(LEGACY)
        val receipt = AtomicFile(File(context.noBackupFilesDir, RECEIPT))
        if (!(receipt.baseFile.exists() || File(receipt.baseFile.path + ".bak").exists())) {
            check(!old.exists())
            return
        }
        val text = receipt.openRead().use { String(InputLimits.read(it, 2048), Charsets.US_ASCII) }
        check(text.length <= 2048)
        val hashes =
            text.lines().associate {
                val parts = it.split(' ')
                check(parts.size == 2)
                parts[0] to parts[1]
            }
        val remaining = family(old).filter(File::exists)
        check(remaining.all { hashes[it.name] == fileHash(it) }) {
            "L’ancien journal a changé depuis la migration. Il est conservé."
        }
        remaining.forEach { check(it.delete()) { "Le nettoyage de l’ancien journal a échoué." } }
        syncDirectory(requireNotNull(old.parentFile))
        receipt.delete()
    }

    private fun syncDirectory(file: File) {
        val fd = Os.open(file.path, OsConstants.O_RDONLY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }

    /** Compare every stored value, including history, deletions and health checkpoints. */
    private fun digest(db: SQLiteDatabase): ByteArray {
        val hash = MessageDigest.getInstance("SHA-256")
        fun add(bytes: ByteArray) {
            hash.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
            hash.update(bytes)
        }
        val tables = mutableListOf<String>()
        db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name!='android_metadata' ORDER BY name",
                emptyArray<String>(),
            )
            .use {
                while (it.moveToNext()) tables += it.getString(0)
            }
        tables.forEach { table ->
            add(table.toByteArray(Charsets.UTF_8))
            val identifier = "\"" + table.replace("\"", "\"\"") + "\""
            db.rawQuery(
                    "SELECT * FROM $identifier ORDER BY " +
                        when (table) {
                            "journal",
                            "room_master_table" -> "id"
                            "heads" -> "`key`"
                            "health_sync" -> "slot"
                            else ->
                                error("Table inconnue dans l’ancien journal ; migration arrêtée.")
                        },
                    emptyArray<String>(),
                )
                .use { cursor ->
                    add(cursor.columnNames.joinToString("\u0000").toByteArray(Charsets.UTF_8))
                    while (cursor.moveToNext()) for (i in 0 until cursor.columnCount) {
                        hash.update(cursor.getType(i).toByte())
                        add(
                            when (cursor.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> ByteArray(0)
                                Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(i)
                                Cursor.FIELD_TYPE_INTEGER ->
                                    ByteBuffer.allocate(8).putLong(cursor.getLong(i)).array()
                                Cursor.FIELD_TYPE_FLOAT ->
                                    ByteBuffer.allocate(8).putDouble(cursor.getDouble(i)).array()
                                else -> cursor.getString(i).toByteArray(Charsets.UTF_8)
                            }
                        )
                    }
                }
        }
        return hash.digest()
    }
}
