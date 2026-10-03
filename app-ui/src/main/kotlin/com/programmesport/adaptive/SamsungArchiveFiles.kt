package com.programmesport.adaptive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.programmesport.healtharchive.ReviewedHealthPages
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Independent Keystore key, app-private noBackup directory, no regeneration over existing data. */
object SamsungArchiveFiles {
    private const val ALIAS="programme-sport-samsung-confirmed-v1"
    fun open(context: Context): ReviewedHealthPages {
        val root=File(context.applicationContext.noBackupFilesDir,"samsung-confirmed-v1")
        return ReviewedHealthPages(root) { key(root) }
    }
    @Synchronized private fun key(root: File): SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS,null) as? SecretKey)?.let { return it }
        check(!root.exists() || root.walkTopDown().none { it.name.endsWith(".hpage") }) {
            "SAMSUNG_ARCHIVE_KEY_MISSING"
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }
    /** Called by the existing, explicitly confirmed full local reset as well as the archive screen. */
    fun purge(context: Context) {
        open(context).deleteAll(userConfirmed=true)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null);deleteEntry(ALIAS) }
        com.programmesport.healtharchive.HealthDataFiles.purge(context)
    }
}
