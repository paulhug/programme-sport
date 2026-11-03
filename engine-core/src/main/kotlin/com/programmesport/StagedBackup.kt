package com.programmesport

import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** Private, disposable index. Payloads stay on disk, one event is decoded at a time. */
class StagedEntries private constructor(private val file: File) : AbstractList<Entry>(), Closeable {
    private val offsets = ArrayList<Long>()
    private val data = RandomAccessFile(file, "rw")
    private var closed = false
    val directory: File get() = file.parentFile!!
    override val size get() = offsets.size
    @Synchronized override fun get(index: Int): Entry {
        check(!closed)
        data.seek(offsets[index])
        val entry = Codec.json.decodeFromString<Entry>(readText())
        // Repeated metadata/validation passes must not JSON-unescape the large payload again.
        return entry.copy(payload = readText())
    }
    @Synchronized fun append(entry: Entry) {
        check(!closed)
        require(size < InputLimits.MAX_JOURNAL_ENTRIES) { "Journal trop volumineux pour cette version" }
        // This disposable private format has no compatibility contract outside this instance.
        // Keep offsets only in memory; both headers and payloads remain on disk.
        offsets.add(data.length())
        data.seek(data.length())
        writeText(Codec.json.encodeToString(entry.copy(payload = "")))
        writeText(entry.payload)
    }
    // Preserve all UTF-16 code units, including isolated surrogates admitted in escaped JSON.
    // Bulk char views avoid both charset replacement and one native write/read per character.
    private fun writeText(text: String) {
        val bytes = ByteArray(Math.multiplyExact(text.length, Char.SIZE_BYTES))
        ByteBuffer.wrap(bytes).asCharBuffer().put(text)
        data.writeInt(bytes.size); data.write(bytes)
    }
    private fun readText(): String {
        val length = data.readInt()
        require(length >= 0 && length % Char.SIZE_BYTES == 0) { "Index temporaire invalide" }
        val bytes = ByteArray(length).also { data.readFully(it) }
        return ByteBuffer.wrap(bytes).asCharBuffer().toString()
    }
    @Synchronized override fun close() {
        if (!closed) {
            closed = true
            var failure: Throwable? = null
            try { data.close() } catch (error: Throwable) { failure = error }
            try { check(file.delete() || !file.exists()) { "Nettoyage temporaire incomplet" } }
            catch (error: Throwable) {
                val original = failure
                if (original == null) failure = error else original.addSuppressed(error)
            }
            failure?.let { throw it }
        }
    }
    companion object {
        fun create(directory: File): StagedEntries {
            val file = EncryptedBackup.privateTemporary(directory)
            try { return StagedEntries(file) } catch (error: Throwable) { file.delete(); throw error }
        }
    }
}

/** Existing JSON Backup wire format, without a whole-document String or List<Entry>. */
object StreamingBackup {
    /** Exact UTF-8 byte length of the existing Backup JSON, without retaining the document. */
    fun serializedSize(backup: Backup, checkActive: () -> Unit = {}): Long {
        var count = 0L
        write(backup, object : OutputStream() {
            override fun write(value: Int) { count = Math.addExact(count, 1L) }
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                count = Math.addExact(count, length.toLong())
            }
        }, checkActive)
        return count
    }

    /** Existing JSON wire format. The caller owns the stream; only one event is encoded at a time. */
    fun write(backup: Backup, output: OutputStream, checkActive: () -> Unit = {}) {
        require(backup.schema in 1..Versions.DB) { "Version de sauvegarde incompatible" }
        require(backup.entries.size <= InputLimits.MAX_JOURNAL_ENTRIES) { "Journal trop volumineux pour cette version" }
        var written = 0L
        fun text(value: String, maximumBytes: Int = Int.MAX_VALUE) {
            checkActive()
            val bytes = value.toByteArray(Charsets.UTF_8)
            try {
                require(bytes.size <= maximumBytes) { "Événement de sauvegarde trop volumineux" }
                require(bytes.size.toLong() <= Int.MAX_VALUE.toLong() - written) { "Sauvegarde trop volumineuse pour ce format" }
                var offset = 0
                while (offset < bytes.size) {
                    checkActive()
                    val length = minOf(8192, bytes.size - offset)
                    output.write(bytes, offset, length)
                    offset += length
                    written += length
                }
            } finally { bytes.fill(0) }
        }
        text("{\"schema\":${backup.schema},\"at\":${backup.at},\"entries\":[")
        backup.entries.forEachIndexed { index, entry ->
            if (index != 0) text(",")
            text(Codec.json.encodeToString(entry), InputLimits.BACKUP_BYTES)
        }
        text("]}")
        checkActive()
    }

    fun inspect(input: InputStream, directory: File, checkActive: () -> Unit = {}): Backup {
        val entries = StagedEntries.create(directory)
        try {
            val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            // Android's InputStreamReader crosses ICU/JNI even for tiny read() calls.
            // Decode bounded blocks; JsonValues retains its per-character limits and cancellation checks.
            val reader = JsonValues(InputStreamReader(input, decoder).buffered(8192), checkActive)
            reader.expect('{')
            var schema: Int? = null
            var at: Long? = null
            val seen = HashSet<String>()
            if (!reader.take('}')) do {
                val key = Codec.json.decodeFromString<String>(reader.value())
                require(seen.add(key)) { "Champ de sauvegarde dupliqué" }
                reader.expect(':')
                when (key) {
                    "schema" -> schema = Codec.json.decodeFromString<Int>(reader.value())
                    "at" -> at = Codec.json.decodeFromString<Long>(reader.value())
                    "entries" -> {
                        reader.expect('[')
                        if (!reader.take(']')) {
                            do {
                                checkActive()
                                entries.append(Codec.json.decodeFromString<Entry>(reader.value()))
                            } while (reader.take(','))
                            reader.expect(']')
                        }
                    }
                    else -> throw IllegalArgumentException("Champ de sauvegarde inconnu")
                }
            } while (reader.take(','))
            // A closing brace consumed for the empty-object case is invalid anyway (required fields).
            reader.expect('}')
            reader.end()
            require("entries" in seen && schema != null && at != null) { "Sauvegarde incomplète" }
            require(schema in 1..Versions.DB) { "Version de sauvegarde incompatible" }
            checkActive()
            val backup = Backup(schema, at, entries)
            val errors = Journal.validate(entries, checkActive) + Journal.heldPathReferenceIssues(entries, checkActive) + BenchmarkReducer.journalIssues(entries)
            checkActive()
            require(errors.isEmpty()) { errors.joinToString(" ; ") }
            return backup
        } catch (error: Throwable) { entries.close(); throw error }
    }

    private class JsonValues(private val reader: java.io.Reader, private val active: () -> Unit) {
        private var next = reader.read().let { if (it == 0xFEFF) reader.read() else it }
        private var count = 0
        private fun advance() { if (++count % 4096 == 0) active(); next = reader.read() }
        private fun space() { while (next == 32 || next == 9 || next == 10 || next == 13) advance() }
        fun take(c: Char): Boolean { space(); if (next != c.code) return false; advance(); return true }
        fun expect(c: Char) { require(take(c)) { "Contenu JSON invalide" } }
        fun end() { space(); require(next == -1) { "Contenu JSON après la sauvegarde" } }
        fun value(): String {
            space()
            val text = StringBuilder()
            var depth = 0
            var quoted = false
            var escaped = false
            do {
                require(next >= 0) { "Contenu JSON incomplet" }
                val c = next.toChar()
                if (!quoted && depth == 0 && (c == ',' || c == ']' || c == '}' || c == ':' || c.isWhitespace())) break
                require(text.length < InputLimits.BACKUP_BYTES) { "Événement de sauvegarde trop volumineux" }
                text.append(c); advance()
                if (quoted) {
                    if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
                } else when (c) {
                    '"' -> quoted = true
                    '{', '[' -> { depth++; require(depth <= InputLimits.MAX_JSON_DEPTH) { "Contenu JSON trop imbriqué" } }
                    '}', ']' -> depth--
                }
                if (depth == 0 && !quoted && (c == '}' || c == ']' || c == '"')) break
            } while (next >= 0)
            require(text.isNotEmpty() && depth == 0 && !quoted) { "Contenu JSON invalide" }
            InputLimits.json(text.toString(), InputLimits.BACKUP_BYTES)
            return text.toString()
        }
    }
}

/** A projection stores only integer indices, retaining no decoded payloads. */
fun List<Entry>.indexedView(indices: List<Int>): List<Entry> = object : AbstractList<Entry>() {
    override val size get() = indices.size
    override fun get(index: Int) = this@indexedView[indices[index]]
}

/** URI providers need not be seekable: capture once, then own and dispose the private file. */
class BackupImportFile private constructor(private val file: File, val encrypted: Boolean) : Closeable {
    fun inspect(password: CharArray?, directory: File, checkActive: () -> Unit = {}): Backup {
        val plain = if (encrypted) file.inputStream().use {
            EncryptedBackup.decryptToFile(it, requireNotNull(password), directory, checkActive)
        } else null
        try {
            return (plain ?: file).inputStream().use { StreamingBackup.inspect(it, directory, checkActive) }
        } finally { plain?.delete() }
    }
    override fun close() { file.delete() }
    companion object {
        fun capture(input: InputStream, directory: File, checkActive: () -> Unit = {}): BackupImportFile {
            val file = EncryptedBackup.privateTemporary(directory)
            try {
                val buffer = ByteArray(8192)
                var length = 0L
                file.outputStream().use { output ->
                    while (true) {
                        checkActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        require(n > 0) { "Lecture du fichier interrompue" }
                        length += n
                        // Existing v1 length is signed Int; no whole-file allocation follows.
                        require(length <= Int.MAX_VALUE.toLong() + 61) { "Sauvegarde trop volumineuse pour ce format" }
                        output.write(buffer, 0, n)
                    }
                }
                checkActive()
                val prefix = file.inputStream().use { source ->
                    val bytes = ByteArray(8)
                    var read = 0
                    while (read < bytes.size) {
                        val n = source.read(bytes, read, bytes.size - read)
                        if (n < 0) break
                        read += n
                    }
                    bytes.copyOf(read)
                }
                return BackupImportFile(file, EncryptedBackup.isEncrypted(prefix))
            } catch (error: Throwable) { file.delete(); throw error }
        }
    }
}
