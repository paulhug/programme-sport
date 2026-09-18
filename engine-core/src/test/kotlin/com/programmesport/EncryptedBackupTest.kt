package com.programmesport

import java.nio.ByteBuffer
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class EncryptedBackupTest {
    private val password = "Une phrase assez longue et privée".toCharArray()
    private val data = "Mesures et historique personnels éèà".toByteArray(Charsets.UTF_8)

    @Test
    fun roundTripIsRandomAndDoesNotExposePlaintext() {
        val a = EncryptedBackup.encrypt(data, password)
        val b = EncryptedBackup.encrypt(data, password)
        assertFalse(a.contentEquals(b))
        assertFalse(String(a, Charsets.ISO_8859_1).contains("Mesures"))
        assertArrayEquals(data, EncryptedBackup.decrypt(a, password))
        assertArrayEquals(data, EncryptedBackup.decrypt(b, password))
    }

    @Test
    fun interoperatesWithPythonUtf8Pbkdf2AndAesGcm() {
        val fixture =
            Base64.getDecoder()
                .decode(
                    "UFNCQUNLVVABAAknwAAAACoAAQIDBAUGBwgJCgsMDQ4PFBUWFxgZGhscHR4ftkPphWT9xXOqSfTnze63djVIY5+HUfZXWEaAFWOMAjPDlCXNlGd0+nk3FkZ0PrvQDKCY9VAPoWuxxw=="
                )
        assertEquals(
            "{\"fixture\":\"Données santé à restaurer\"}",
            String(
                EncryptedBackup.decrypt(fixture, "Été, montagne et café 🔑".toCharArray()),
                Charsets.UTF_8,
            ),
        )
    }

    @Test
    fun wrongPasswordAndCorruptedCiphertextReleaseNoPlaintext() {
        val encrypted = EncryptedBackup.encrypt(data, password)
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackup.decrypt(encrypted, "Un autre mot de passe".toCharArray())
        }
        for (offset in listOf(17, 33, 45, encrypted.lastIndex)) {
            val changed =
                encrypted.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
            assertEquals(
                EncryptedBackup.FAILURE,
                assertThrows(IllegalArgumentException::class.java) {
                        EncryptedBackup.decrypt(changed, password)
                    }
                    .message,
            )
        }
    }

    @Test
    fun rejectsTruncationTrailingDataAndUnsupportedFormat() {
        val encrypted = EncryptedBackup.encrypt(data, password)
        for (file in
            listOf(
                encrypted.copyOf(0),
                encrypted.copyOf(44),
                encrypted.copyOf(encrypted.size - 1),
                encrypted + byteArrayOf(1),
                encrypted.copyOf().also { it[8] = 2 },
            )) {
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.decrypt(file, password)
            }
        }
    }

    @Test(timeout = 2000)
    fun hostileLengthsAndWorkFactorsRejectedBeforeDerivation() {
        val template =
            Base64.getDecoder()
                .decode(
                    "UFNCQUNLVVABAAknwAAAACoAAQIDBAUGBwgJCgsMDQ4PFBUWFxgZGhscHR4ftkPphWT9xXOqSfTnze63djVIY5+HUfZXWEaAFWOMAjPDlCXNlGd0+nk3FkZ0PrvQDKCY9VAPoWuxxw=="
                )
        for (value in listOf(-1, 0, Int.MAX_VALUE)) {
            for (offset in listOf(9, 13)) {
                val changed = template.copyOf()
                ByteBuffer.wrap(changed).putInt(offset, value)
                assertThrows(IllegalArgumentException::class.java) {
                    EncryptedBackup.decrypt(changed, password)
                }
            }
        }
    }

    @Test
    fun refusesWeakOrUnboundedPasswordAndOversizedPayload() {
        for (p in listOf(CharArray(0), CharArray(11), CharArray(257))) assertThrows(
            IllegalArgumentException::class.java
        ) {
            EncryptedBackup.encrypt(data, p)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackup.encrypt(ByteArray(InputLimits.BACKUP_BYTES + 1), password)
        }
    }
}
