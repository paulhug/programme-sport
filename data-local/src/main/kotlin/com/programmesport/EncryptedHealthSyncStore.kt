package com.programmesport

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

/** Standard Android Keystore AES-GCM; no token is stored in plaintext or exported. */
class HealthSyncCipher(private val key: () -> SecretKey = ::androidKey) {
    fun encrypt(plain: String): String {
        require(plain.length <= 12 * 1024 * 1024)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(AAD)
        require(cipher.iv.size == 12)
        return Base64.getEncoder()
            .encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    fun decrypt(encoded: String): String {
        require(encoded.length <= 24 * 1024 * 1024)
        val bytes = Base64.getDecoder().decode(encoded)
        require(bytes.size in 28..(16 * 1024 * 1024))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cipher.updateAAD(AAD)
        return String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
    }

    companion object {
        private const val ALIAS = "programme-sport-health-sync-v1"
        private val AAD = "Programme Sport Health Connect staging v1".toByteArray(Charsets.UTF_8)

        @Synchronized
        private fun androidKey(): SecretKey {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(ALIAS, null) as? SecretKey)?.let {
                return it
            }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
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
        }
    }
}

class EncryptedHealthSyncStore(
    private val repo: Repository,
    private val cipher: HealthSyncCipher = HealthSyncCipher(),
) : HealthSyncStore {
    override suspend fun load(): HealthSyncCheckpoint =
        withContext(Dispatchers.IO) {
            val row = repo.healthCheckpoint()
            val state =
                row.encrypted?.let {
                    Codec.json.decodeFromString<HealthSyncState>(cipher.decrypt(it))
                } ?: HealthSyncState()
            checkState(state)
            HealthSyncCheckpoint(row.revision, state)
        }

    override suspend fun save(
        expectedRevision: String,
        state: HealthSyncState,
    ): HealthSyncCheckpoint =
        withContext(Dispatchers.IO) {
            checkState(state)
            val row =
                repo.saveHealthCheckpoint(
                    expectedRevision,
                    cipher.encrypt(Codec.json.encodeToString(state)),
                )
            HealthSyncCheckpoint(row.revision, state)
        }

    override suspend fun clear() {
        repo.clearHealthCheckpoint()
    }

    private fun checkState(state: HealthSyncState) {
        require(state.version == 1 && state.records.size + state.deletions.size <= 5000)
        require(state.records.all(HealthImport::validate))
        require(state.records.map { it.sourceId }.distinct().size == state.records.size)
        require(state.deletions.map { it.sourceId }.distinct().size == state.deletions.size)
        require(state.records.none { r -> state.deletions.any { it.sourceId == r.sourceId } })
        require(state.cursors.values.all { it.token.isNotBlank() && it.token.length <= 65536 })
    }
}
