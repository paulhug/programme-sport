package com.programmesport.adaptive

import android.util.AtomicFile
import com.programmesport.InputLimits
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Checkpoint only, app UID only. Reuses the EXISTING journal wrap alias; never generates, exports or deletes a key. */
internal class NativeFiveContinuityVault private constructor(private val key:SecretKey,
    private val source:String,private val run:String,private val uid:Int) {
    enum class Purpose { ORIGINAL, STATE }
    private fun aad(purpose:Purpose)="ProgrammeSport/native-five-continuity/1|$source|$run|$uid|${purpose.name}"
        .toByteArray(Charsets.US_ASCII)

    fun write(file:File,purpose:Purpose,text:String) {
        check(!file.exists() && !File(file.path+".bak").exists() && !File(file.path+".new").exists()) {
            "FIVE_CONTINUITY_EXISTING_CHECKPOINT_REFUSED" }
        val plain=text.toByteArray(Charsets.UTF_8)
        check(plain.size<=MAX_PLAIN_BYTES) { "FIVE_CONTINUITY_CHECKPOINT_LIMIT" }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        val bytes=try {
            cipher.init(Cipher.ENCRYPT_MODE,key)
            cipher.updateAAD(aad(purpose))
            check(cipher.iv.size==12)
            MAGIC+cipher.iv+cipher.doFinal(plain)
        } finally {plain.fill(0)}
        val atomic=AtomicFile(file)
        val out=atomic.startWrite()
        try {out.write(bytes);atomic.finishWrite(out)}
        catch(error:Throwable) {atomic.failWrite(out);throw error}
        finally {bytes.fill(0)}
    }

    /** The caller supplies source/run/UID from the verified actors, never from an unauthenticated file. */
    fun read(file:File,purpose:Purpose):String {
        check(file.isFile && file.length() in (MAGIC.size+12+16).toLong()..MAX_CIPHER_BYTES.toLong()) {
            "FIVE_CONTINUITY_AUTHENTICATED_CHECKPOINT_REQUIRED" }
        val bytes=file.inputStream().use {InputLimits.read(it,MAX_CIPHER_BYTES)}
        try {
            check(bytes.copyOfRange(0,MAGIC.size).contentEquals(MAGIC)) { "FIVE_CONTINUITY_CHECKPOINT_VERSION" }
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes.copyOfRange(MAGIC.size,MAGIC.size+12)))
            cipher.updateAAD(aad(purpose))
            val plain=cipher.doFinal(bytes.copyOfRange(MAGIC.size+12,bytes.size))
            return try {check(plain.size<=MAX_PLAIN_BYTES);plain.toString(Charsets.UTF_8)} finally {plain.fill(0)}
        } finally {bytes.fill(0)}
    }

    companion object {
        // Existing DatabaseKeyStore alias. Access is deliberately read-only: absence refuses before reset.
        private const val JOURNAL_WRAP_ALIAS="programme-sport-database-wrap-v1"
        private val MAGIC=byteArrayOf(0x46,0x49,0x56,0x45,0x01)
        const val MAX_PLAIN_BYTES=16*1024*1024
        const val MAX_CIPHER_BYTES=MAX_PLAIN_BYTES+64
        fun existing(source:String,run:String,uid:Int):NativeFiveContinuityVault {
            check(Regex("[0-9a-f]{40}").matches(source) && source!="0".repeat(40) &&
                Regex("[a-zA-Z0-9_-]{8,64}").matches(run) && uid>=0)
            val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
            check(store.containsAlias(JOURNAL_WRAP_ALIAS)) { "FIVE_CONTINUITY_EXISTING_JOURNAL_ALIAS_REQUIRED" }
            val key=store.getKey(JOURNAL_WRAP_ALIAS,null) as? SecretKey
                ?: error("FIVE_CONTINUITY_EXISTING_JOURNAL_KEY_UNAVAILABLE")
            return NativeFiveContinuityVault(key,source,run,uid)
        }
        fun sha256(file:File):String {
            check(file.isFile && file.length()<=MAX_CIPHER_BYTES)
            val digest=MessageDigest.getInstance("SHA-256")
            file.inputStream().use {input ->
                val buffer=ByteArray(8192)
                while(true) {val n=input.read(buffer);if(n<0)break;digest.update(buffer,0,n)}
            }
            return digest.digest().joinToString("") {"%02x".format(it)}
        }
    }
}
