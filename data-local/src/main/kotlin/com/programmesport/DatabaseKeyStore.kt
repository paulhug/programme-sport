package com.programmesport

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The database passphrase is random and is only persisted wrapped by Android Keystore. */
internal class DatabaseKeyStore(private val context: Context) {
    companion object {
        const val ALIAS = "programme-sport-database-wrap-v1"
        const val FILE = "journal-key-v1.bin"
        private val AAD = "ProgrammeSport/database-key/1".toByteArray(Charsets.US_ASCII)
    }

    fun load(databaseExists: Boolean): ByteArray {
        val file = AtomicFile(File(context.noBackupFilesDir, FILE))
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) {
            val key =
                store.getKey(ALIAS, null) as? SecretKey
                    ?: error(
                        "La clé du journal n’est plus accessible. Aucune donnée n’a été effacée."
                    )
            val bytes = file.openRead().use { InputLimits.read(it, 61) }
            check(bytes.size == 61 && bytes[0] == 1.toByte()) { "Clé du journal endommagée." }
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(1, 13)))
                updateAAD(AAD)
                doFinal(bytes.copyOfRange(13, bytes.size)).also { check(it.size == 32) }
            }
        }
        check(!databaseExists) { "La clé du journal est absente. Aucune donnée n’a été effacée." }
        val wrappingKey =
            (store.getKey(ALIAS, null) as? SecretKey)
                ?: KeyGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_AES,
                        "AndroidKeyStore",
                    )
                    .run {
                        init(
                            KeyGenParameterSpec.Builder(
                                    ALIAS,
                                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                                )
                                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                                .setKeySize(256)
                                .build()
                        )
                        generateKey()
                    }
        val password = ByteArray(32).also(SecureRandom()::nextBytes)
        try {
            val cipher =
                Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.ENCRYPT_MODE, wrappingKey)
                    updateAAD(AAD)
                }
            val wrapped = byteArrayOf(1) + cipher.iv + cipher.doFinal(password)
            val output = file.startWrite()
            try {
                output.write(wrapped)
                file.finishWrite(output)
                val fd =
                    android.system.Os.open(
                        context.noBackupFilesDir.path,
                        android.system.OsConstants.O_RDONLY,
                        0,
                    )
                try {
                    android.system.Os.fsync(fd)
                } finally {
                    android.system.Os.close(fd)
                }
            } catch (e: Exception) {
                file.failWrite(output)
                throw e
            }
            return password
        } catch (e: Exception) {
            password.fill(0)
            throw e
        }
    }
}
