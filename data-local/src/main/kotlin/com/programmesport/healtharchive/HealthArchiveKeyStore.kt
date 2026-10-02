package com.programmesport.healtharchive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Dedicated non-exportable key for temporary health-archive pages.
 *
 * This key is deliberately independent from the SQLCipher journal passphrase: losing one
 * staging key must not make the canonical journal unreadable, and no raw key bytes ever leave
 * Android Keystore.
 */
class HealthArchiveKeyStore(private val context: Context) {
    companion object {
        const val ALIAS = "programme-sport-health-archive-staging-v1"
        private const val PROVIDER = "AndroidKeyStore"
    }

    fun getOrCreate(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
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
    }
}

/**
 * Production factory for the encrypted *pending* archive.
 *
 * Permanent multi-year storage is a separate indexed SQLCipher layer. Pending pages live under
 * noBackupFilesDir so Android backup never silently exports raw health data or opaque cursors.
 */
object HealthArchiveStorage {
    private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,100}")

    fun pending(context: Context, archiveId: String): EncryptedArchiveJournal {
        require(SAFE_ID.matches(archiveId))
        val app = context.applicationContext
        val root = File(app.noBackupFilesDir, "health-archive-pending-v1/$archiveId")
        val keys = HealthArchiveKeyStore(app)
        return EncryptedArchiveJournal(root, archiveId, keys::getOrCreate)
    }
}
