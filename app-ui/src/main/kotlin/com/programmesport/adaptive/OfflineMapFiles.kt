package com.programmesport.adaptive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.programmesport.OfflineMapStore
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

internal object OfflineMapFiles {
    private const val ALIAS="programme-sport-offline-maps-v1"
    fun open(context:Context):OfflineMapStore {
        val root=File(context.applicationContext.noBackupFilesDir,"outdoor-offline-v1")
        return OfflineMapStore(root) { key(root) }
    }
    @Synchronized private fun key(root:File):SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS,null) as? SecretKey)?.let { return it }
        check(!root.exists() || root.walkTopDown().maxDepth(2).none { it.isFile }) { "Clé cartographique indisponible ; les paquets sont conservés. Supprimez explicitement la zone pour la télécharger à nouveau." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }
    fun purge(context:Context) {
        open(context).deleteAll()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null);deleteEntry(ALIAS) }
    }
}
