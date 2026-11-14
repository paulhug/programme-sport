package com.programmesport

import java.nio.ByteBuffer
import java.io.InputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import javax.crypto.spec.IvParameterSpec
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable authenticated backup. The entire versioned header is authenticated as AAD. */
object EncryptedBackup {
    private val magic = "PSBACKUP".toByteArray(Charsets.US_ASCII)
    private const val VERSION = 1
    private const val ITERATIONS = 600_000
    private const val HEADER = 8 + 1 + 4 + 4 + 16 + 12
    private const val TAG = 16
    const val MAX_BYTES = InputLimits.BACKUP_BYTES + HEADER + TAG
    const val FAILURE =
        "Mot de passe incorrect ou sauvegarde endommagée. Le journal n’a pas été modifié."

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size >= magic.size && magic.indices.all { bytes[it] == magic[it] }

    fun passwordValid(password: CharArray) = password.size in 12..256

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        require(passwordValid(password)) { "Choisissez un mot de passe de 12 à 256 caractères." }
        require(plaintext.size <= InputLimits.BACKUP_BYTES) { "Sauvegarde trop volumineuse." }
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val header =
            ByteBuffer.allocate(HEADER)
                .put(magic)
                .put(VERSION.toByte())
                .putInt(ITERATIONS)
                .putInt(plaintext.size)
                .put(salt)
                .put(nonce)
                .array()
        return header + crypt(Cipher.ENCRYPT_MODE, plaintext, password, salt, nonce, header)
    }

    /** Private completed v1 archive. The signed Int length matches the existing streaming reader.
     * No plaintext file or aggregate byte array is created. Publication belongs to the owner. */
    fun encryptToFile(length: Long, password: CharArray, directory: File,
                      writePlain: (OutputStream) -> Unit, checkActive: () -> Unit = {}): File {
        requireStreamArguments(length, password)
        checkActive()
        val file = privateTemporary(directory)
        try {
            FileOutputStream(file).use { output ->
                encryptToStream(length, password, output, writePlain, checkActive)
                checkActive()
                output.fd.sync()
            }
            checkActive()
            return file
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
    }

    /** Internal codec shared with the private-file writer; no filesystem admission is bypassed. */
    internal fun encryptToStream(length: Long, password: CharArray, output: OutputStream,
                                 writePlain: (OutputStream) -> Unit, checkActive: () -> Unit = {}) {
        requireStreamArguments(length, password)
        checkActive()
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER).put(magic).put(VERSION.toByte())
            .putInt(ITERATIONS).putInt(length.toInt()).put(salt).put(nonce).array()
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val key = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
                  finally { spec.clearPassword() }
        try {
            checkActive()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
                updateAAD(header)
            }
            output.write(header)
            val plain = object : OutputStream() {
                var count = 0L
                var closed = false
                @Synchronized override fun write(value: Int) {
                    val single = byteArrayOf(value.toByte())
                    try { write(single, 0, 1) } finally { single.fill(0) }
                }
                @Synchronized override fun write(bytes: ByteArray, offset: Int, size: Int) {
                    if (closed) throw IOException("Flux de sauvegarde fermé")
                    if (offset < 0 || size < 0 || offset > bytes.size - size) throw IndexOutOfBoundsException()
                    require(size.toLong() <= length - count) { "Longueur de sauvegarde différente de la longueur annoncée" }
                    var position = offset
                    var remaining = size
                    while (remaining > 0) {
                        checkActive()
                        val n = minOf(8192, remaining)
                        val encrypted = cipher.update(bytes, position, n)
                        if (encrypted != null) try { output.write(encrypted) } finally { encrypted.fill(0) }
                        count += n
                        position += n
                        remaining -= n
                    }
                }
                @Synchronized override fun flush() { checkActive(); output.flush() }
                @Synchronized override fun close() { closed = true }
            }
            try { writePlain(plain) } finally { synchronized(plain) { plain.closed = true } }
            require(plain.count == length) { "Longueur de sauvegarde différente de la longueur annoncée" }
            checkActive()
            val tail = cipher.doFinal()
            try { output.write(tail) } finally { tail.fill(0) }
            checkActive()
            output.flush()
        } finally { key.fill(0) }
    }

    private fun requireStreamArguments(length: Long, password: CharArray) {
        require(passwordValid(password)) { "Choisissez un mot de passe de 12 à 256 caractères." }
        require(length in 0..Int.MAX_VALUE.toLong()) { "Sauvegarde trop volumineuse pour ce format" }
    }

    fun decrypt(file: ByteArray, password: CharArray): ByteArray {
        require(file.size in HEADER + TAG..MAX_BYTES && isEncrypted(file)) { FAILURE }
        require(passwordValid(password)) { FAILURE }
        val header = file.copyOfRange(0, HEADER)
        val buffer = ByteBuffer.wrap(header).apply { position(magic.size) }
        require(buffer.get().toInt() == VERSION) { "Version de sauvegarde non prise en charge." }
        // Never accept work factors supplied by an untrusted file.
        require(buffer.int == ITERATIONS) { FAILURE }
        val length = buffer.int
        require(length in 0..InputLimits.BACKUP_BYTES && file.size == HEADER + length + TAG) {
            FAILURE
        }
        val salt = ByteArray(16).also(buffer::get)
        val nonce = ByteArray(12).also(buffer::get)
        try {
            return crypt(
                Cipher.DECRYPT_MODE,
                file.copyOfRange(HEADER, file.size),
                password,
                salt,
                nonce,
                header,
            )
        } catch (_: GeneralSecurityException) {
            throw IllegalArgumentException(FAILURE)
        }
    }

    /** Version 1's signed length permits large files without changing its wire format.
     * GCM decryption providers may buffer the entire ciphertext until doFinal. Instead use
     * standard CTR to spool privately, and a streaming GCM *encryption* to authenticate that
     * plaintext. Nothing is returned until its computed tag matches the original tag.
     */
    fun decryptToFile(input: InputStream, password: CharArray, directory: File,
                      checkActive: () -> Unit = {}): File {
        require(passwordValid(password)) { FAILURE }
        val header = ByteArray(HEADER)
        input.readFully(header, checkActive)
        require(isEncrypted(header)) { FAILURE }
        val buffer = ByteBuffer.wrap(header).apply { position(magic.size) }
        require(buffer.get().toInt() == VERSION) { "Version de sauvegarde non prise en charge." }
        require(buffer.int == ITERATIONS) { FAILURE }
        val length = buffer.int
        require(length >= 0) { FAILURE }
        val salt = ByteArray(16).also(buffer::get)
        val nonce = ByteArray(12).also(buffer::get)
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val key = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
                  finally { spec.clearPassword() }
        // V1.1 (décision 14/11) : vérifier d'abord, déchiffrer ensuite. Le texte chiffré est copié tel quel
        // (illisible), authentifié en mémoire sans rien écrire, puis seulement déchiffré vers le fichier privé.
        val sealed = try { privateTemporary(directory) } catch (error: Throwable) { key.fill(0); throw error }
        var file: File? = null
        try {
            val secret = SecretKeySpec(key, "AES")
            val expected = ByteArray(TAG)
            val bytes = ByteArray(8192)
            sealed.outputStream().use { output ->
                var remaining = length
                while (remaining > 0) {
                    checkActive()
                    val n = input.read(bytes, 0, minOf(remaining, bytes.size))
                    require(n > 0) { FAILURE }
                    remaining -= n
                    output.write(bytes, 0, n)
                }
            }
            input.readFully(expected, checkActive)
            checkActive()
            require(input.read() == -1) { FAILURE }
            // 96-bit IV is fixed by v1. At most Int.MAX_VALUE bytes: the low
            // 32-bit GCM counter cannot wrap (fewer than 2^27 blocks).
            fun pass(sink: ((ByteArray) -> Unit)?) {
                val counter = ByteArray(16).also { nonce.copyInto(it); it[15] = 2 }
                val ctr = Cipher.getInstance("AES/CTR/NoPadding").apply {
                    init(Cipher.DECRYPT_MODE, secret, IvParameterSpec(counter))
                }
                val auth = if (sink == null) Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.ENCRYPT_MODE, secret, GCMParameterSpec(128, nonce)); updateAAD(header)
                } else null
                sealed.inputStream().use { source ->
                    while (true) {
                        checkActive()
                        val n = source.read(bytes)
                        if (n < 0) break
                        val plain = ctr.update(bytes, 0, n) ?: continue
                        try { auth?.update(plain); sink?.invoke(plain) } finally { plain.fill(0) }
                    }
                }
                val tail = ctr.doFinal()
                try { auth?.update(tail); sink?.invoke(tail) } finally { tail.fill(0) }
                if (auth != null) {
                    val final = auth.doFinal()
                    require(final.size >= TAG && MessageDigest.isEqual(expected, final.copyOfRange(final.size - TAG, final.size))) { FAILURE }
                }
            }
            pass(null)
            checkActive()
            val plainFile = privateTemporary(directory).also { file = it }
            plainFile.outputStream().use { output -> pass { output.write(it) } }
            checkActive()
            return plainFile
        } catch (error: Throwable) {
            file?.delete()
            if (error is GeneralSecurityException) throw IllegalArgumentException(FAILURE, error)
            throw error
        } finally { sealed.delete(); key.fill(0) }
    }

    internal fun privateTemporary(directory: File): File {
        require(directory.isDirectory) { "Dossier temporaire indisponible" }
        return File.createTempFile("sport-restore-", ".tmp", directory).also { file ->
            if (!(file.setReadable(false, false) && file.setWritable(false, false) &&
                    file.setReadable(true, true) && file.setWritable(true, true))) {
                file.delete(); error("Fichier temporaire privé indisponible")
            }
        }
    }

    private fun InputStream.readFully(bytes: ByteArray, checkActive: () -> Unit) {
        var offset = 0
        while (offset < bytes.size) {
            checkActive()
            val n = read(bytes, offset, bytes.size - offset)
            require(n > 0) { FAILURE }
            offset += n
        }
    }

    private fun crypt(
        mode: Int,
        bytes: ByteArray,
        password: CharArray,
        salt: ByteArray,
        nonce: ByteArray,
        header: ByteArray,
    ): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val key =
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        try {
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
                updateAAD(header)
                doFinal(bytes)
            }
        } finally {
            key.fill(0)
        }
    }
}
