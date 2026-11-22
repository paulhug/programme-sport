@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.programmesport

import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault

/** Voluntary comparison choices only: never a measurement, prescription, project or approval. */
@Serializable
data class AmbitionConfiguration(
    val phrase: String,
    val packVersion: String,
    val packFingerprint: String,
    val choices: List<AmbitionProtocolChoice>,
    val version: Int = 1,
) {
    fun validShape(): Boolean = version == 1 && phrase.isNotBlank() && phrase.length <= 4000 &&
        packVersion.isNotBlank() && packVersion.length <= 100 && packFingerprint.matches(Regex("[a-f0-9]{64}")) &&
        choices.size <= 256 && choices.map { it.requirementId }.distinct().size == choices.size && choices.all {
            it.requirementId.isNotBlank() && it.requirementId.length <= 256 &&
                (it.protocolId == null && it.protocolVersion == null ||
                    it.protocolId?.let { id -> id.isNotBlank() && id.length <= 100 } == true &&
                    it.protocolVersion?.let { v -> v.isNotBlank() && v.length <= 100 } == true) &&
                (it.declarationRef == null || it.protocolId == null && it.protocolVersion == null &&
                    it.conditions.isEmpty() && it.declarationRef.validShape()) &&
                it.conditions.size <= 16 && it.conditions.all { (key, value) ->
                    key.matches(Regex("[a-z_]{1,64}")) && value?.let { v ->
                        v.isNotBlank() && v.length <= 200 && v.none { c -> c.code < 32 }
                    } != false
                }
        }
}

/** null protocol/condition means explicitly unknown, not the catalogue's first/default value. */
@Serializable
data class AmbitionProtocolChoice(
    val requirementId: String,
    val protocolId: String? = null,
    val protocolVersion: String? = null,
    val conditions: Map<String, String?> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val declarationRef: AmbitionDeclarationReference? = null,
)


/** Durable identity only. The runtime must resolve the exact current canonical source; no copied doses or conditions. */
@Serializable
data class AmbitionDeclarationReference(
    val kind: String,
    val id: String,
    val revision: String,
    val version: Int,
    val sourceRequirementId: String? = null,
) {
    fun validShape(): Boolean = version == 1 && id.isNotBlank() && id.length <= 256 &&
        revision.isNotBlank() && revision.length <= 256 && when (kind) {
            "AMBITION_CONFIGURATION" -> sourceRequirementId?.let { it.isNotBlank() && it.length <= 256 } == true
            "AQUATIC_LESSON" -> sourceRequirementId == null
            else -> false
        }
}
