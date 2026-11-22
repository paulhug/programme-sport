package com.programmesport

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.file.Files
import java.lang.management.ManagementFactory
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class StagedEntriesReadTest {
    private fun entry(index: Int, payload: String) = Entry(
        "SYNTHETIC-event-$index", "SYNTHETIC-entity", "raw_activity", 1_450_000_000_000L,
        1_450_000_000_000L + index, "UTC", payload,
        if (index == 0) null else "SYNTHETIC-event-${index - 1}", deleted = index == 7,
        source = "SYNTHETIC-source", sourceId = "SYNTHETIC-identity")

    @Test fun repeatedReadsDecodeOnlySmallHeadersAndRetainExactEscapedPayloads() {
        val directory = Files.createTempDirectory("synthetic-staging-reread-").toFile()
        try {
            val payload = Codec.json.encodeToString(mapOf("note" to "été \n\t\"\\".repeat(16_384)))
            val expected = (0..7).map { entry(it, payload) }
            StagedEntries.create(directory).use { staged ->
                expected.forEach(staged::append)
                val spool = directory.listFiles()!!.single()
                RandomAccessFile(spool, "r").use { raw ->
                    // A re-read may deserialize metadata, but not the escaped payload a second time.
                    val headerLength = raw.readInt()
                    val expectedHeader = Codec.json.encodeToString(expected.first().copy(payload = ""))
                    assertEquals("Large payload was still submitted to the Entry JSON decoder", expectedHeader.length * Char.SIZE_BYTES, headerLength)
                    val header = ByteArray(headerLength).also(raw::readFully)
                    assertEquals(expected.first().copy(payload = ""), Codec.json.decodeFromString<Entry>(ByteBuffer.wrap(header).asCharBuffer().toString()))
                    val payloadLength = raw.readInt()
                    assertEquals(payload.length * Char.SIZE_BYTES, payloadLength)
                    assertEquals(payload, ByteBuffer.wrap(ByteArray(payloadLength).also(raw::readFully)).asCharBuffer().toString())
                }
                // Representative random and repeated metadata/validation passes; never keep decoded entries in staging.
                repeat(8) { pass -> expected.indices.reversed().forEach { index -> assertEquals(expected[index], staged[index]) } }
                val extra = entry(8, "\uFEFF{\"note\":\"SYNTHETIC exact leading BOM / 雪 / 🚲\"}")
                staged.append(extra)
                assertEquals(extra, staged.last())
                assertEquals(expected.first(), staged.first())
            }
            assertTrue(directory.listFiles()!!.isEmpty())
        } finally { directory.deleteRecursively() }
    }

    @Test fun reportSyntheticRepeatedReadCostAgainstPreviousPrivateEncoding() {
        val directory = Files.createTempDirectory("synthetic-staging-cost-").toFile()
        try {
            val payload = Codec.json.encodeToString(RawActivityObservation("SYNTHETIC-entity",
                Activity("SYNTHETIC-activity", "bike", 1_450_000_000_000L, "UTC", duration = 600,
                    sources = emptyList(), notes = "synthetic \" \\ é".repeat(8_192)),
                receivedAt = 1_450_000_000_000L))
            val expected = (0..7).map { entry(it, payload) }
            val previousFile = java.io.File(directory, "previous-private-encoding")
            RandomAccessFile(previousFile, "rw").use { previous ->
                val offsets = expected.map { value ->
                    val offset = previous.filePointer
                    val bytes = Codec.json.encodeToString(value).toByteArray()
                    previous.writeInt(bytes.size); previous.write(bytes)
                    offset
                }
                fun previousGet(index: Int): Entry {
                    previous.seek(offsets[index])
                    val bytes = ByteArray(previous.readInt()).also(previous::readFully)
                    return Codec.json.decodeFromString(InputLimits.utf8(bytes))
                }
                StagedEntries.create(directory).use { staged ->
                    expected.forEach(staged::append)
                    val allocation = (ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean)
                        ?.takeIf { it.isThreadAllocatedMemorySupported && it.isThreadAllocatedMemoryEnabled }
                    fun exercise(get: (Int) -> Entry): Pair<Long, Long> {
                        val threadId = Thread.currentThread().id
                        val bytesBefore = allocation?.getThreadAllocatedBytes(threadId) ?: -1L
                        val started = System.nanoTime()
                        repeat(8) { expected.indices.forEach { index -> assertEquals(expected[index], get(index)) } }
                        return (System.nanoTime() - started) to
                            (allocation?.let { it.getThreadAllocatedBytes(threadId) - bytesBefore } ?: -1L)
                    }
                    // Warm both paths, then record; elapsed time is evidence, never a machine-speed assertion.
                    expected.indices.forEach { previousGet(it); staged[it] }
                    val old = exercise(::previousGet)
                    val current = exercise { staged[it] }
                    var validationReads = 0
                    val counted = object : AbstractList<Entry>() {
                        override val size get() = staged.size
                        override fun get(index: Int): Entry { validationReads++; return staged[index] }
                    }
                    assertTrue(Journal.validate(counted).isEmpty())
                    assertTrue(Journal.heldPathReferenceIssues(counted).isEmpty())
                    assertTrue(BenchmarkReducer.journalIssues(counted).isEmpty())
                    assertTrue(SportJournalValidation.referenceIssues(counted).isEmpty())
                    println("SYNTHETIC_STAGING_VALIDATION entries=8 getCalls=$validationReads")
                    println("SYNTHETIC_STAGING_REREAD entries=8 passes=8 payloadUtf8Bytes=${payload.toByteArray().size} " +
                        "previousNanos=${old.first} currentNanos=${current.first} " +
                        "previousAllocatedBytes=${old.second} currentAllocatedBytes=${current.second}")
                }
            }
        } finally { directory.deleteRecursively() }
    }

    @Test fun escapedArchivePayloadRetainsEveryUtf16CodeUnitIncludingIsolatedSurrogates() {
        val directory = Files.createTempDirectory("synthetic-staging-utf16-").toFile()
        try {
            val isolated = String(charArrayOf('\uD800'))
            val canonicalPayload = Codec.json.encodeToString(RawActivityObservation("SYNTHETIC-entity",
                Activity("SYNTHETIC-activity", "bike", 1_450_000_000_000L, "UTC", duration = 600,
                    sources = emptyList(), notes = isolated), receivedAt = 1_450_000_000_000L))
            val canonicalEntry = entry(0, canonicalPayload)
            assertTrue(Journal.validate(listOf(canonicalEntry)).isEmpty())
            val escapedWire = Codec.json.encodeToString(canonicalEntry).replace(isolated, "\\uD800")
            assertEquals(canonicalEntry, Codec.json.decodeFromString<Entry>(escapedWire))
            val values = listOf(
                String(charArrayOf('\uD800')),
                String(charArrayOf('\uDC00')),
                "{\"note\":\"" + String(charArrayOf('\uD800')) + "\"}",
                "{\"note\":\"\\uD800\"}",
                "\uFEFFété 雪 🚲\u0000",
                canonicalPayload,
            )
            StagedEntries.create(directory).use { staged ->
                values.forEachIndexed { index, payload ->
                    val expected = entry(index, payload)
                    val previous = Codec.json.decodeFromString<Entry>(InputLimits.utf8(
                        Codec.json.encodeToString(expected).toByteArray(Charsets.UTF_8)))
                    println("SYNTHETIC_STAGING_UTF16 index=$index previousExact=${previous == expected} " +
                        "expectedCodeUnits=${payload.map { it.code }} previousCodeUnits=${previous.payload.map { it.code }}")
                    staged.append(expected)
                    assertEquals("Private spool changed payload UTF16 code units at index=$index", expected, staged[index])
                }
            }
        } finally { directory.deleteRecursively() }
    }

    @Test fun privateSpoolCleanupAndClosedLifecycleRemainExact() {
        val directory = Files.createTempDirectory("synthetic-staging-lifecycle-").toFile()
        try {
            val staged = StagedEntries.create(directory)
            staged.append(entry(0, "{}"))
            assertEquals(1, directory.listFiles()!!.size)
            staged.close(); staged.close()
            assertTrue(directory.listFiles()!!.isEmpty())
            assertThrows(IllegalStateException::class.java) { staged[0] }
            assertThrows(IllegalStateException::class.java) { staged.append(entry(1, "{}")) }
        } finally { directory.deleteRecursively() }
    }
}
