package com.programmesport.adaptive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.programmesport.*
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.encodeToString

/** Excluded from backup/restore, independent from journal reset and Health Connect permissions. */
internal class EncryptedCloudBudgetStore(context: Context,
    /** D-27 : un registre par fournisseur ; le premier (Mistral) garde le nom historique. */
    name: String = "assistant-cloud-budget-v1",
    private val key: ()->SecretKey = ::budgetKey): CloudBudgetStore {
    private val file=AtomicFile(File(context.noBackupFilesDir,name))
    override fun read():CloudBudgetState = synchronized(lock) {readLocked()}
    private fun readLocked():CloudBudgetState {
        if(!file.baseFile.exists() && !File(file.baseFile.path+".bak").exists()) return CloudBudgetState()
        val bytes=file.openRead().use {it.readNBytes(512*1024+1)}
        require(bytes.size in 28..512*1024) {"Budget cloud illisible : accès désactivé."}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        cipher.updateAAD(aad)
        val plain=cipher.doFinal(bytes.copyOfRange(12,bytes.size))
        return try {Codec.json.decodeFromString<CloudBudgetState>(plain.toString(Charsets.UTF_8))} finally {plain.fill(0)}
    }
    override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean = synchronized(lock) {
        if(readLocked().revision!=expectedRevision) return false
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(aad)
        check(cipher.iv.size==12)
        val plain=Codec.json.encodeToString(next).toByteArray()
        val encrypted=try {cipher.iv+cipher.doFinal(plain)} finally {plain.fill(0)}
        require(encrypted.size<=512*1024)
        val output=file.startWrite()
        try {
            output.write(encrypted)
            // AtomicFile can merely log a sync failure; surface it before acknowledging a charge.
            output.fd.sync()
            file.finishWrite(output)
        } catch(error:Exception) {file.failWrite(output);throw error}
        // finishWrite also logs a failed rename without throwing. A returned reservation must be
        // readable through the authenticated store, with exactly the state that was committed.
        check(readLocked()==next) {"\u00C9criture du budget cloud non confirm\u00E9e."}
        true
    }
    companion object {
        private val lock=Any()
        private val aad="Programme Sport private cloud budget v1".toByteArray()
        @Synchronized private fun budgetKey():SecretKey {
            val alias="programme-sport-cloud-budget-v1"
            val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
            (store.getKey(alias,null) as? SecretKey)?.let {return it}
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        }
    }
}
