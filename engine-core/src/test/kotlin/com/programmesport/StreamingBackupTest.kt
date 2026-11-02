package com.programmesport

import java.io.File
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.CancellationException
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class StreamingBackupTest {
    private val password = CharArray(24) { ('a'.code + it % 20).toChar() }
    private fun entry(index: Int, payload: String = "{}", deleted: Boolean = true) = Entry(
        "event-$index", "archive", "raw_activity", 1_450_000_000_000L, 1_450_000_000_000L + index,
        "UTC", payload, if (index > 0) "event-${index - 1}" else null, deleted,
    )
    private fun directory() = Files.createTempDirectory("synthetic-sport-backup-").toFile()

    /** Independent wire producer using JCA encryption, never production decrypt or whole-file arrays. */
    private fun encrypt(plain: File, target: File) {
        val salt = ByteArray(16) { it.toByte() }; val nonce = ByteArray(12) { (it + 20).toByte() }
        val header = ByteBuffer.allocate(45).put("PSBACKUP".toByteArray()).put(1.toByte())
            .putInt(600_000).putInt(plain.length().toInt()).put(salt).put(nonce).array()
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); updateAAD(header)
            }
            target.outputStream().use { output ->
                output.write(header)
                CipherOutputStream(output, cipher).use { encrypted -> plain.inputStream().use { it.copyTo(encrypted, 8192) } }
            }
        } finally { key.fill(0); spec.clearPassword() }
    }

    @Test fun restoresActualVersionOneOver50MiBWithDiskBackedHistory() {
        val dir = directory()
        try {
            val plain = File(dir, "synthetic.json"); val encrypted = File(dir, "synthetic.psbackup")
            val payload = Codec.json.encodeToString(RawActivityObservation("archive",
                Activity("ride", "bike", 1_450_000_000_000L, "UTC", duration = 3600, sources = emptyList(), notes = "s".repeat(128 * 1024)),
                receivedAt = 1_450_000_000_000L))
            val activityPayload = Codec.json.encodeToString(Activity("archive", "bike", 1_450_000_000_000L,
                "UTC", duration = 3600, sources = emptyList(), notes = "s".repeat(128 * 1024)))
            // Hundreds of visible heads as well as revisions: validators must not retain
            // their aggregate payloads, even when almost nothing is hidden by history.
            fun fixture(index: Int): Entry {
                val entityIndex = when { index < 400 -> index; index < 410 -> index - 400; else -> 0 }
                val template = if (entityIndex % 2 == 0) activityPayload else payload
                val value = template.replaceFirst("\"id\":\"archive\"", "\"id\":\"archive-$entityIndex\"")
                return entry(index, if (index == 410) "{}" else value, index == 410).copy(
                    entity = "archive-$entityIndex",
                    kind = if (entityIndex % 2 == 0) "activity" else "raw_activity",
                    supersedes = when { index < 400 -> null; index < 410 -> "event-${index - 400}"; else -> "event-400" },
                )
            }
            plain.bufferedWriter().use { output ->
                output.write("{\"schema\":${Versions.DB},\"at\":1,\"entries\":[")
                repeat(410) { index ->
                    if (index > 0) output.write(",")
                    output.write(Codec.json.encodeToString(fixture(index)))
                }
                output.write("," + Codec.json.encodeToString(fixture(410)) + "]}")
            }
            assertTrue(plain.length() > InputLimits.BACKUP_BYTES)
            encrypt(plain, encrypted)
            encrypted.inputStream().use { input ->
                BackupImportFile.capture(input, dir).use { capture ->
                    assertTrue(capture.encrypted)
                    val backup = capture.inspect(password, dir)
                    (backup.entries as StagedEntries).use {
                        assertEquals(411, it.size)
                        assertEquals(fixture(0), it.first())
                        assertEquals(fixture(410), it.last())
                        assertEquals(399, Journal.visible(it).size)
                    }
                }
            }
            assertEquals(setOf(plain.name, encrypted.name), dir.list()!!.toSet())
        } finally { dir.deleteRecursively() }
    }

    @Test fun legacySmallEncryptionAuthenticatesEveryPartBeforePublishing() {
        val dir = directory()
        try {
            val bytes = EncryptedBackup.encrypt(Codec.json.encodeToString(Backup(Versions.DB, 1, listOf(entry(0)))).toByteArray(), password)
            for (offset in listOf(17, 33, 45, bytes.lastIndex)) {
                val corrupt = bytes.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
                assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decryptToFile(corrupt.inputStream(), password, dir) }
                assertEquals(0, dir.list()!!.size)
            }
            for (invalid in listOf(bytes.copyOf(bytes.size - 1), bytes + byteArrayOf(0))) {
                assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decryptToFile(invalid.inputStream(), password, dir) }
                assertEquals(0, dir.list()!!.size)
            }
            assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decryptToFile(bytes.inputStream(), "SYNTHETIC wrong phrase".toCharArray(), dir) }
            val plain = EncryptedBackup.decryptToFile(bytes.inputStream(), password, dir)
            assertEquals(EncryptedBackup.decrypt(bytes, password).decodeToString(), plain.readText()); plain.delete()
            assertEquals(0, dir.list()!!.size)
        } finally { dir.deleteRecursively() }
    }

    @Test fun rejectsDuplicateIdsBrokenRevisionInvalidJsonAndUtf8AndCleansCancellation() {
        val dir = directory()
        try {
            val good = Codec.json.encodeToString(Backup(Versions.DB, 1, listOf(entry(0), entry(1))))
            val bad = listOf(
                Codec.json.encodeToString(Backup(Versions.DB, 1, listOf(entry(0), entry(0)))),
                Codec.json.encodeToString(Backup(Versions.DB, 1, listOf(entry(1)))),
                good + "{}", good.dropLast(2), good.replace("\"at\":1", "\"at\":1,\"at\":2"),
            )
            for (text in bad) {
                assertThrows(IllegalArgumentException::class.java) { StreamingBackup.inspect(text.byteInputStream(), dir) }
                assertEquals(0, dir.list()!!.size)
            }
            assertThrows(Exception::class.java) { StreamingBackup.inspect(ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)), dir) }
            assertThrows(CancellationException::class.java) { StreamingBackup.inspect(good.byteInputStream(), dir) { throw CancellationException() } }
            val encrypted = EncryptedBackup.encrypt(good.toByteArray(), password)
            var checks = 0
            assertThrows(CancellationException::class.java) {
                EncryptedBackup.decryptToFile(encrypted.inputStream(), password, dir) { if (++checks == 3) throw CancellationException() }
            }
            assertThrows(CancellationException::class.java) { BackupImportFile.capture(good.byteInputStream(), dir) { throw CancellationException() } }
            assertEquals(0, dir.list()!!.size)
        } finally { dir.deleteRecursively() }
    }
}
