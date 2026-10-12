package com.programmesport.healtharchive

import java.security.MessageDigest
import kotlinx.serialization.json.*

/** Stable declared measurement method, never a ranking of suppliers or an event identity.
 * Excludes record/revision/import IDs: replay and late arrival cannot split a baseline.
 * Missing device metadata remains unknown; equal keys do not prove the same physical sensor. */
object MeasurementComparability {
    const val VERSION="declared-measurement-method-1"
    fun attributes(source: RecordKey, provenance: Provenance, mapper: String, rule: String): List<String?> =
        listOf(VERSION,source.provider,source.type,provenance.application,
            provenance.deviceId,provenance.manufacturer,provenance.model,
            provenance.deviceType?.toString(),provenance.recordingMethod?.toString(),
            provenance.sdkVersion,mapper,rule)
    fun key(source: RecordKey, provenance: Provenance, mapper: String, rule: String): String {
        val fields=attributes(source,provenance,mapper,rule)
        val encoded=JsonArray(fields.map { it?.let(::JsonPrimitive) ?: JsonNull }).toString()
        return MessageDigest.getInstance("SHA-256").digest(encoded.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
