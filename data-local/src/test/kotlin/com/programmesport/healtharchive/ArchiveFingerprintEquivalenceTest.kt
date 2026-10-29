package com.programmesport.healtharchive

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import kotlin.random.Random

class ArchiveFingerprintEquivalenceTest {
    private val json=Json {encodeDefaults=true;ignoreUnknownKeys=false;isLenient=false}
    // Frozen pre-optimization canonicalization, independent of the streaming writer.
    private fun reference(raw:RawHealthRecord):String {
        fun canonical(v:JsonElement):JsonElement=when(v) {
            is JsonObject->JsonObject(v.toSortedMap().mapValues {canonical(it.value)})
            is JsonArray->JsonArray(v.map(::canonical))
            else->v
        }
        val source=raw.copy(importedAt="1970-01-01T00:00:00Z",sourceChangedAt=null)
        val fields=json.encodeToJsonElement(source).jsonObject.filterKeys {it!="sourceChangedAt"}
        return MessageDigest.getInstance("SHA-256").digest(canonical(JsonObject(fields)).toString().toByteArray()).joinToString("") {"%02x".format(it)}
    }
    private fun raw(fields:JsonObject)=RawHealthRecord(RecordKey("health_connect","HeartRateRecord","SYNTHETIC-fingerprint"),
        MeasureTime("2026-10-29T09:00:00.123456789Z"),Provenance("synthetic",sdkVersion="SYNTHETIC"),"2026-10-29T12:00:00Z",fields)
    @Test fun streamingFingerprintIsByteIdenticalForOrderingEscapesDecimalsAndUnicode() {
        val random=Random(20261029)
        val strings=listOf("", "é漢字😀", "quote\"\\\n\t", "\uD800", "\uDC00", "a.b[0]", "\u0000")
        fun element(depth:Int):JsonElement=when(random.nextInt(if(depth>3)3 else 5)) {
            0->JsonNull
            1->JsonPrimitive(strings.random(random))
            2->JsonUnquotedLiteral(listOf("-0.00","1e3","0.123456789012345678901234567890","9007199254740993").random(random))
            3->JsonArray(List(random.nextInt(6)) {element(depth+1)})
            else->JsonObject((0 until random.nextInt(6)).shuffled(random).associate {"key$it${strings.random(random)}" to element(depth+1)})
        }
        repeat(500) {
            val record=raw(buildJsonObject {put("z",element(0));put("a",element(0))})
            assertEquals(reference(record),ArchiveCodec.sourceFingerprint(record))
            assertEquals(reference(record),ArchiveCodec.sourceFingerprint(record.copy(importedAt="2026-11-01T00:00:00Z",sourceChangedAt="2026-10-30T00:00:00Z")))
        }
    }
    @Test fun canonicalStreamingKeepsValidationBounds() {
        var fields:JsonElement=JsonPrimitive(1)
        repeat(14) {fields=JsonObject(mapOf("nested" to fields))}
        try {ArchiveCodec.sourceFingerprint(raw(fields as JsonObject));fail("Depth must remain bounded")}catch(_:IllegalArgumentException){}
    }
}
