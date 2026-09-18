package com.programmesport

import java.nio.ByteBuffer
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
