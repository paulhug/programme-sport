package com.programmesport

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.programmesport.outing.OutingPersistence
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Append-only private journal. Every frame is authenticated with its recording ID and sequence. */
class EncryptedOutingPersistence(private val root: File, private val key: () -> SecretKey = ::outdoorKey) : OutingPersistence {
    private data class Tail(val count: Int, val offset: Long)
    private val tails = mutableMapOf<String, Tail>()
    /** Shared by every instance on the same canonical root inside this process. */
    private val monitor: Any by lazy { monitors.computeIfAbsent(root.canonicalPath) { Any() } }
    private fun file(id: String): File {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,100}")))
        root.mkdirs()
        check(!Files.isSymbolicLink(root.toPath()))
        return File(root, "$id.outdoor").also { check(!Files.isSymbolicLink(it.toPath())) }
    }
    /** V1.1 lot 9 : la référence de clé est gardée ; le Keystore n'est plus rechargé à chaque point GPS.
     * Même clé matérielle, même format : seule la recherche répétée de l'alias disparaît. */
    @Volatile private var handle: SecretKey? = null
    private fun cachedKey(): SecretKey = handle ?: key().also { handle = it }
    private fun crypt(mode: Int, id: String, index: Int, data: ByteArray): ByteArray = try { cryptWith(mode, id, index, data, cachedKey()) }
        catch (e: java.security.GeneralSecurityException) {
            // Clé recréée ou invalidée depuis : relire l'alias une fois, puis laisser l'erreur remonter.
            if (e is javax.crypto.AEADBadTagException) throw e
            handle = null; cryptWith(mode, id, index, data, cachedKey())
        }
    private fun cryptWith(mode: Int, id: String, index: Int, data: ByteArray, secret: SecretKey): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        if (mode == Cipher.ENCRYPT_MODE) c.init(mode, secret)
        else { require(data.size >= 28); c.init(mode, secret, GCMParameterSpec(128, data.copyOfRange(0,12))) }
        c.updateAAD("programme-sport/outdoor/v1/$id/$index".toByteArray())
        return if (mode == Cipher.ENCRYPT_MODE) c.iv + c.doFinal(data) else c.doFinal(data.copyOfRange(12,data.size))
    }
    @Synchronized override fun append(id: String, line: String) {
        require(line.length <= 65536)
        val f = file(id)
        // Tail check and write under the root monitor: a concurrent no-replace restore of the same
        // identity can never be truncated by a stale tail (offset 0) computed before its rename.
        synchronized(monitor) {
            var tail = tails[id]
            if (tail == null || f.length() != tail.offset) { lines(id); tail = tails.getValue(id) }
            val frame = crypt(Cipher.ENCRYPT_MODE,id,tail.count,line.toByteArray(Charsets.UTF_8))
            RandomAccessFile(f,"rw").use { out -> out.channel.lock().use {
                out.setLength(tail.offset) // Only an incomplete final frame is removed, never a committed frame.
                out.seek(tail.offset); out.writeInt(frame.size); out.write(frame); out.fd.sync()
            } }
            tails[id] = Tail(tail.count+1,tail.offset+4+frame.size)
        }
        FileChannel.open(root.toPath(),StandardOpenOption.READ).use {it.force(true)}
    }
    @Synchronized override fun lines(id: String): List<String> = read(id,Long.MAX_VALUE,Int.MAX_VALUE)
    @Synchronized override fun boundedLines(id: String,maxBytes:Int,maxFrames:Int): List<String> = read(id,maxBytes.toLong(),maxFrames)
    private fun read(id: String,maxBytes:Long,maxFrames:Int): List<String> {
        val f = file(id); val lines = arrayListOf<String>(); var offset=0L;var bytes=0L
        if (f.exists()) RandomAccessFile(f,"r").use { input ->
            while (input.length()-input.filePointer >= 4) {
                val size=input.readInt(); require(size in 28..262144) { "Journal Outdoor illisible." }
                if (input.length()-input.filePointer < size) break // Incomplete power-loss tail, not a fabricated sample.
                val frame=ByteArray(size);input.readFully(frame)
                val plaintext=crypt(Cipher.DECRYPT_MODE,id,lines.size,frame)
                bytes+=plaintext.size
                if(lines.size>=maxFrames || bytes>maxBytes) throw com.programmesport.outing.OutdoorTraceFailure(com.programmesport.outing.OutdoorTraceProblem.TOO_LARGE)
                lines += String(plaintext,Charsets.UTF_8)
                offset=input.filePointer
            }
        }
        tails[id]=Tail(lines.size,offset)
        return lines
    }
    @Synchronized override fun importAbsent(id: String,lines:List<String>) {
        val destination=file(id)
        require(!destination.exists()) {"Cette identité Outdoor existe déjà."}
        val pending=File.createTempFile("restore-",".pending",root)
        try {
            RandomAccessFile(pending,"rw").use {out ->
                lines.forEachIndexed {index,line ->
                    require(line.length<=65536)
                    val frame=crypt(Cipher.ENCRYPT_MODE,id,index,line.toByteArray(Charsets.UTF_8))
                    out.writeInt(frame.size);out.write(frame)
                }
                out.fd.sync()
            }
            // Atomic no-replace publication without link(2): Android SELinux never grants `link` on
            // app_data_file to untrusted apps (avc denied → AccessDeniedException on every device, see
            // OutdoorJournalDeviceTest). rename(2) is atomic but replaces, so the no-follow existence
            // check and the rename run under the per-root monitor that every journal creation (append)
            // also takes. Outdoor journals are written only by the main process (service without
            // android:process), so an in-process monitor covers every writer.
            synchronized(monitor) {
                require(!Files.exists(destination.toPath(),LinkOption.NOFOLLOW_LINKS)) {"Cette identité Outdoor existe déjà."}
                Files.move(pending.toPath(),destination.toPath(),StandardCopyOption.ATOMIC_MOVE)
                FileChannel.open(root.toPath(),StandardOpenOption.READ).use {it.force(true)}
            }
            tails.remove(id)
        } finally {pending.delete()}
    }
    @Synchronized override fun ids(): List<String> = root.listFiles().orEmpty().filter {it.name.endsWith(".outdoor") && !Files.isSymbolicLink(it.toPath())}.map {it.name.removeSuffix(".outdoor")}
    @Synchronized override fun delete(id: String): Boolean { tails.remove(id); val removed=Files.deleteIfExists(file(id).toPath())
        if(removed) FileChannel.open(root.toPath(),StandardOpenOption.READ).use {it.force(true)}
        return removed }
    companion object {
        private val monitors=java.util.concurrent.ConcurrentHashMap<String,Any>()
        /** Read-ahead must not create an alias, even when an orphaned camera document exists. */
        fun existingOnly(root: File): EncryptedOutingPersistence = EncryptedOutingPersistence(root, ::existingOutdoorKey)
        @Synchronized private fun existingOutdoorKey(): SecretKey {
            val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
            return ks.getKey("programme-sport-outdoor-journal-v1",null) as? SecretKey
                ?: error("La clé du journal Outdoor est indisponible.")
        }
        @Synchronized private fun outdoorKey(): SecretKey {
            val alias="programme-sport-outdoor-journal-v1"
            val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
            (ks.getKey(alias,null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());generateKey()
            }
        }
    }
}
