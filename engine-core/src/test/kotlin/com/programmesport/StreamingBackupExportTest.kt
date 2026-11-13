package com.programmesport

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.CancellationException
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class StreamingBackupExportTest {
    private val password = "SYNTHETIC recovery archive password".toCharArray()
    private fun entry(index: Int, payload: String = "{\"notes\":\"SYNTHETIC café 😀 \\uD800\"}") = Entry(
        "event-$index", "entity-$index", "raw_activity", 1000, 1000L + index,
        "UTC", payload, null, true,
    )

    @Test fun streamedJsonIsTheExistingWireFormatAndCountsUtf8BytesExactly() {
        for (backup in listOf(Backup(1, -1, emptyList()),
            Backup(Versions.DB, Long.MAX_VALUE, listOf(entry(0), entry(1))))) {
            val expected = Codec.json.encodeToString(backup).toByteArray(Charsets.UTF_8)
            var closed = false
            val output = object : ByteArrayOutputStream() { override fun close() { closed = true } }
            StreamingBackup.write(backup, output)
            assertArrayEquals(expected, output.toByteArray())
            assertEquals(expected.size.toLong(), StreamingBackup.serializedSize(backup))
            assertFalse("The serializer does not own the caller's output", closed)
        }
    }

    @Test fun aJournalOverFiftyMiBIsWrittenOneEventAtATime() {
        val payload = "{\"notes\":\"" + "s".repeat(128 * 1024) + "\"}"
        var reads = 0
        val entries = object : AbstractList<Entry>() {
            override val size = 411
            override fun get(index: Int): Entry { reads++; return entry(index, payload) }
        }
        val backup = Backup(Versions.DB, 1, entries)
        val length = StreamingBackup.serializedSize(backup)
        assertTrue(length > InputLimits.BACKUP_BYTES)
        assertEquals(entries.size, reads)
        var written = 0L
        StreamingBackup.write(backup, object : OutputStream() {
            override fun write(value: Int) { written++ }
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                assertTrue("Every emitted block remains bounded", length <= 8192)
                written += length
            }
        })
        assertEquals(length, written)
        assertEquals(entries.size * 2, reads)
    }

    @Test fun theStreamCipherIsRandomAndInteroperatesWithTheExistingVersionOneDecoder() {
        val backup = Backup(Versions.DB, 2, listOf(entry(0)))
        val expected = Codec.json.encodeToString(backup).toByteArray(Charsets.UTF_8)
        fun encrypted(): ByteArray = ByteArrayOutputStream().also { output ->
            EncryptedBackup.encryptToStream(StreamingBackup.serializedSize(backup), password, output,
                { plain -> StreamingBackup.write(backup, plain) })
        }.toByteArray()
        val first = encrypted(); val second = encrypted()
        assertFalse(first.contentEquals(second))
        assertTrue(EncryptedBackup.isEncrypted(first))
        assertEquals(45 + expected.size + 16, first.size)
        assertEquals(expected.size, ByteBuffer.wrap(first).getInt(13))
        assertArrayEquals(expected, EncryptedBackup.decrypt(first, password))
        assertArrayEquals(expected, EncryptedBackup.decrypt(second, password))
        assertFalse(String(first, Charsets.ISO_8859_1).contains("SYNTHETIC"))
        for (offset in listOf(17, 33, 45, first.lastIndex)) {
            val corrupt = first.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
            assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decrypt(corrupt, password) }
        }
    }

    @Test fun theDeclaredLengthIsExactAndAProducerCannotWriteAfterCompletion() {
        for (declared in listOf(3L, 5L)) {
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.encryptToStream(declared, password, ByteArrayOutputStream(), { it.write(byteArrayOf(1, 2, 3, 4)) })
            }
        }
        lateinit var retained: OutputStream
        val output = ByteArrayOutputStream()
        EncryptedBackup.encryptToStream(4, password, output, { retained = it; it.write(byteArrayOf(1, 2, 3, 4)); it.close() })
        val completed = output.toByteArray()
        assertThrows(IOException::class.java) { retained.write(9) }
        assertArrayEquals(completed, output.toByteArray())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), EncryptedBackup.decrypt(completed, password))
        val empty = ByteArrayOutputStream()
        EncryptedBackup.encryptToStream(0, password, empty, {})
        assertArrayEquals(byteArrayOf(), EncryptedBackup.decrypt(empty.toByteArray(), password))
    }

    @Test fun producerFailureAndCancellationAreNotConvertedToCompletedArchives() {
        for (failure in listOf(IOException("SYNTHETIC producer interrupted"), CancellationException("SYNTHETIC cancelled"))) {
            val output = ByteArrayOutputStream()
            lateinit var retained: OutputStream
            val actual = assertThrows(failure.javaClass) {
                EncryptedBackup.encryptToStream(4, password, output, {
                    retained = it; it.write(byteArrayOf(1, 2)); throw failure
                })
            }
            assertSame(failure, actual)
            assertThrows(IOException::class.java) { retained.write(3) }
            assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decrypt(output.toByteArray(), password) }
        }
        assertThrows(CancellationException::class.java) {
            StreamingBackup.serializedSize(Backup(Versions.DB, 1, listOf(entry(0)))) { throw CancellationException() }
        }
    }

    @Test fun hostileLengthsAndWeakPasswordsAreRefusedBeforeTheProducerOrOutput() {
        for (length in listOf(-1L, Int.MAX_VALUE.toLong() + 1, Long.MAX_VALUE)) {
            val output = ByteArrayOutputStream()
            var called = false
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.encryptToStream(length, password, output, { called = true })
            }
            assertFalse(called); assertEquals(0, output.size())
        }
        val output = ByteArrayOutputStream()
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBackup.encryptToStream(0, CharArray(11), output, { fail("Producer must not run") })
        }
        assertEquals(0, output.size())
    }

    @Test fun privateFileAdmissionIsKeptAndNeverFallsBackToAnUnprotectedFile() {
        val path = Files.createTempFile("SYNTHETIC-not-a-directory-", ".tmp")
        val sentinel = byteArrayOf(7, 8, 9)
        Files.write(path, sentinel)
        try {
            var called = false
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedBackup.encryptToFile(0, password, path.toFile(), { called = true })
            }
            assertFalse(called)
            assertArrayEquals(sentinel, Files.readAllBytes(path))
        } finally { Files.delete(path) }
    }
}
