package com.programmesport.healtharchive

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.security.MessageDigest

/** Bounded decoder for untrusted imports; unknown fields inside raw fields remain preserved. */
object ArchiveCodec {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = false; isLenient = false }
    fun revisionId(record:RawHealthRecord,fingerprint:String=sourceFingerprint(record)):String =
        sha256((json.encodeToString(RecordKey.serializer(),record.key)+"|"+fingerprint+"|"+record.sourceChangedAt.orEmpty()).toByteArray())
    fun encode(batch: ArchiveBatch): ByteArray {
        ArchiveLimits.batch(batch)
        // Validate object depth/node count before serialization (including unknown raw metrics).
        batch.upserts.forEach { validateTree(it.fields) }
        return json.encodeToString(batch).toByteArray(Charsets.UTF_8).also {
            preflight(it) // A persisted page must satisfy the same total bounds as replay.
        }
    }
    private fun preflight(bytes: ByteArray) {
        require(bytes.size <= ArchiveLimits.MAX_PAGE_BYTES) { "HEALTH_PAGE_TOO_LARGE" }
        // Check nesting before invoking a recursive JSON parser.
        var depth = 0; var quoted = false; var escaped = false; var nodes = 0
        for (b in bytes) {
            val c = b.toInt().toChar()
            if (quoted) {
                if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
            } else when (c) {
                '"' -> quoted = true
                '{', '[' -> { depth++; nodes++; require(depth <= ArchiveLimits.MAX_JSON_DEPTH + 8) }
                '}', ']' -> { depth--; require(depth >= 0) }
                ',' -> { nodes++; require(nodes <= ArchiveLimits.MAX_NODES + 10000) { "HEALTH_PAGE_NODE_LIMIT" } }
            }
        }
        require(depth == 0 && !quoted)
    }
    fun decode(bytes: ByteArray): ArchiveBatch {
        preflight(bytes)
        // Strict UTF-8: replacement characters could alter provenance without notice.
        val text = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        return json.decodeFromString<ArchiveBatch>(text).also { batch ->
            ArchiveLimits.batch(batch); batch.upserts.forEach { validateTree(it.fields) }
        }
    }
    private fun validateTree(value: JsonElement) {
        var nodes = 0
        fun visit(v: JsonElement, depth: Int) {
            require(depth <= ArchiveLimits.MAX_JSON_DEPTH && ++nodes <= ArchiveLimits.MAX_NODES)
            when(v) {
                is JsonObject -> v.forEach { (key, child) -> require(key.length <= 200); visit(child, depth + 1) }
                is JsonArray -> v.forEach { visit(it, depth + 1) }
                is JsonPrimitive -> require(v.content.length <= 65536)
            }
        }
        visit(value, 0)
    }
    /** Canonical key ordering. Import time is deliberately not source revision identity. */
    fun sourceFingerprint(record: RawHealthRecord): String {
        ArchiveLimits.record(record)
        validateTree(record.fields)
        // Stream the same canonical JSON tokens into SHA-256. Avoid a second complete
        // tree and a complete canonical String/UTF-8 copy of every source series.
        val source=record.copy(importedAt=InstantSentinel,sourceChangedAt=null)
        val fields=json.encodeToJsonElement(source).jsonObject.filterKeys {it!="sourceChangedAt"}
        val digest=MessageDigest.getInstance("SHA-256")
        val sink=object:java.io.OutputStream() {
            override fun write(value:Int) {}
            override fun write(bytes:ByteArray,offset:Int,length:Int) {}
        }
        java.io.BufferedWriter(java.io.OutputStreamWriter(java.security.DigestOutputStream(sink,digest),Charsets.UTF_8)).use {writer->
            fun canonical(value:JsonElement) {
                when(value) {
                    is JsonObject -> {
                        writer.write("{")
                        value.keys.sorted().forEachIndexed {i,key->
                            if(i>0)writer.write(",")
                            writer.write(canonicalKey(key));writer.write(":")
                            canonical(value.getValue(key))
                        }
                        writer.write("}")
                    }
                    is JsonArray -> {
                        writer.write("[")
                        value.forEachIndexed {i,v->if(i>0)writer.write(",");canonical(v)}
                        writer.write("]")
                    }
                    else -> writer.write(value.toString())
                }
            }
            canonical(JsonObject(fields))
        }
        val bytes=digest.digest()
        return CharArray(bytes.size*2) {i->"0123456789abcdef"[if(i%2==0)(bytes[i/2].toInt() ushr 4) and 15 else bytes[i/2].toInt() and 15]}.concatToString()
    }
    // Metadata literals only, never memoized source keys or values.
    private fun canonicalKey(key:String)=when(key) {
        "value" -> "\"value\""; "unit" -> "\"unit\""; "time" -> "\"time\""
        "timestamp" -> "\"timestamp\""; "beatsPerMinute" -> "\"beatsPerMinute\""
        else -> JsonPrimitive(key).toString()
    }
    private const val InstantSentinel = "1970-01-01T00:00:00Z"
    internal fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return CharArray(digest.size * 2) { i ->
            "0123456789abcdef"[if (i % 2 == 0) (digest[i / 2].toInt() ushr 4) and 15 else digest[i / 2].toInt() and 15]
        }.concatToString()
    }
}
