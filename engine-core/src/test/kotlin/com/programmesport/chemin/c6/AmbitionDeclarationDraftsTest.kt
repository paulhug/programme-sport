package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import org.junit.Assert.*
import org.junit.Test

class AmbitionDeclarationDraftsTest {
    private val pack = ContentPack.load()
    private fun rejected(block: () -> Unit) {
        try { block(); fail("La déclaration aurait dû être refusée") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun declaredFieldsRemainLiteralWithoutGoalTestOrPrescription() {
        val fields = mutableMapOf("sequence" to "bike→run")
        val config = AmbitionDeclarationDrafts.configure("Mon enchaînement", D35CanonicalDeclarations.BRICK, fields, pack)
        fields["sequence"] = "run→bike"
        assertEquals("bike→run", config.choices.single().conditions["sequence"])
        assertEquals("Mon enchaînement", config.phrase)
        assertNull(config.choices.single().protocolId)
        assertNull(config.choices.single().declarationRef)
        assertEquals(config, Codec.json.decodeFromString<AmbitionConfiguration>(Codec.json.encodeToString(AmbitionConfiguration.serializer(), config)))
    }

    @Test fun closedGrammarRejectsMissingExtraUnknownOrMeasurementFields() {
        rejected { AmbitionDeclarationDrafts.configure("Profil", D35CanonicalDeclarations.BRICK, emptyMap(), pack) }
        rejected { AmbitionDeclarationDrafts.configure("Profil", D35CanonicalDeclarations.BRICK,
            mapOf("sequence" to "bike→run", "duration" to "60"), pack) }
        rejected { AmbitionDeclarationDrafts.configure("Profil", D35CanonicalDeclarations.BRICK, mapOf("sequence" to "run→swim"), pack) }
        rejected { AmbitionDeclarationDrafts.configure("Profil", D35CanonicalDeclarations.LEARNING, emptyMap(), pack) }
        rejected { AmbitionDeclarationDrafts.configure("Profil", "invented", emptyMap(), pack) }
    }

    @Test fun staleReferenceAndProtocolCannotBecomeSourceDeclarations() {
        val config = AmbitionDeclarationDrafts.configure("Mon enchaînement", D35CanonicalDeclarations.BRICK,
            mapOf("sequence" to "bike→run"), pack)
        rejected { AmbitionDeclarationDrafts.validate(config.copy(packFingerprint = "0".repeat(64)), pack) }
        val choice = config.choices.single()
        rejected { AmbitionDeclarationDrafts.validate(config.copy(choices = listOf(choice.copy(protocolId = "test", protocolVersion = "1"))), pack) }
        rejected { AmbitionDeclarationDrafts.validate(config.copy(choices = listOf(choice.copy(conditions = emptyMap(),
            declarationRef = AmbitionDeclarationReference("AMBITION_CONFIGURATION", "source", "revision", 1, "other")))), pack) }
        rejected { AmbitionDeclarationDrafts.validate(config.copy(choices = listOf(choice.copy(conditions = choice.conditions + ("sequence" to null)))), pack) }
    }
}
