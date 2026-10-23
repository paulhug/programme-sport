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
        fun canonical(v: JsonElement): JsonElement = when (v) {
            is JsonObject -> JsonObject(v.toSortedMap().mapValues { canonical(it.value) })
            is JsonArray -> JsonArray(v.map(::canonical))
            else -> v
        }
        // A source change notification is audit context, not a changed measurement value.
        val source = record.copy(importedAt = InstantSentinel, sourceChangedAt = null)
        val fields = json.encodeToJsonElement(source).jsonObject.filterKeys { it != "sourceChangedAt" }
        return sha256(canonical(JsonObject(fields)).toString().toByteArray())
    }
    private const val InstantSentinel = "1970-01-01T00:00:00Z"
    internal fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return CharArray(digest.size * 2) { i ->
            "0123456789abcdef"[if (i % 2 == 0) (digest[i / 2].toInt() ushr 4) and 15 else digest[i / 2].toInt() and 15]
        }.concatToString()
    }
}
