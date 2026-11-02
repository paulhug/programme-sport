package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class AmbitionDeclarationReferenceTest {
    private val json = Json { encodeDefaults = true }
    private fun config(choice: AmbitionProtocolChoice) = AmbitionConfiguration("Déclaration volontaire", "pack-v1", "a".repeat(64), listOf(choice))

    @Test fun oldChoicesKeepTheirExactWireShapeAndANewReferenceRoundTripsWithoutCopiedConditions() {
        val old = AmbitionProtocolChoice("a0/skill.hybrid_transitions")
        val encodedOld = json.encodeToString(old)
        assertFalse(json.parseToJsonElement(encodedOld).jsonObject.containsKey("declarationRef"))
        assertEquals(old, json.decodeFromString<AmbitionProtocolChoice>(encodedOld))
        val ref = AmbitionDeclarationReference("AMBITION_CONFIGURATION", "source-goal", "canonical-revision", 1, "source-choice")
        val choice = old.copy(declarationRef = ref)
        assertTrue(config(choice).validShape())
        assertEquals(choice, json.decodeFromString<AmbitionProtocolChoice>(json.encodeToString(choice)))
        assertNull(choice.protocolId); assertTrue(choice.conditions.isEmpty())
        assertNotEquals(old.requirementId, ref.sourceRequirementId)
    }

    @Test fun unknownKindsVersionsMissingSourceChoiceAndMixedMeasurementFieldsFailClosed() {
        val ref = AmbitionDeclarationReference("AMBITION_CONFIGURATION", "source", "revision", 1, "source-choice")
        val base = AmbitionProtocolChoice("target-choice", declarationRef = ref)
        val invalid = listOf(ref.copy(kind = "UNTRUSTED"), ref.copy(version = 2), ref.copy(id = ""),
            ref.copy(revision = ""), ref.copy(sourceRequirementId = null), ref.copy(kind = "AQUATIC_LESSON"))
        invalid.forEach { assertFalse(config(base.copy(declarationRef = it)).validShape()) }
        assertFalse(config(base.copy(protocolId = "run_10k", protocolVersion = "v1")).validShape())
        assertFalse(config(base.copy(conditions = mapOf("sequence" to "bike→run"))).validShape())
        assertTrue(config(base.copy(declarationRef = ref.copy(kind = "AQUATIC_LESSON", sourceRequirementId = null))).validShape())
    }
}
