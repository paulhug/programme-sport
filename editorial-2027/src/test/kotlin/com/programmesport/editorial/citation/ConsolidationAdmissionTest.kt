package com.programmesport.editorial.citation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Règles d'affichage de l'audit `395d849`, distinctes du tirage `5f205d2`
 * qui n'est pas encore audité et qui reste plus strict (A/B et usage privé
 * ou domaine public confirmé).
 */
class ConsolidationAdmissionTest {
    private fun record(
        id: String = "cons-fixture",
        text: String = "Texte lu",
        grade: String? = "A",
        personal: String? = "PRIVATE_USE_REVIEWED",
        verification: String? = "opened_text_match",
        author: String? = "Auteur",
        character: String? = null,
        status: String? = "pending_audit",
    ) = ConsolidatedRecord(id, text, grade, personal, verification, author, character, status)

    @Test
    fun blockedCardStaysOutOfThePersonalCatalogue() {
        val admission = admit(
            record(personal = "SOURCE_OR_RIGHTS_BLOCKED", grade = "E", status = "contested"),
            openContestation = true,
        )
        assertTrue(admission.blocked)
        assertFalse(admission.inPersonalCatalogue)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun gradeAReadWithAnAuthorIsPresentedAsVerified() {
        val admission = admit(record(character = "Liz Lemon", author = null), openContestation = false)
        assertTrue(admission.inPersonalCatalogue)
        assertTrue(admission.presentedAsVerified)
        assertFalse(admission.unauthenticated)
    }

    @Test
    fun gradeAWithoutAReadFragmentIsNotVerified() {
        val admission = admit(record(verification = null), openContestation = false)
        assertTrue(admission.inPersonalCatalogue)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun gradeBIsUsableAndNotBadgedVerified() {
        val admission = admit(record(grade = "B"), openContestation = false)
        assertTrue(admission.inPersonalCatalogue)
        assertFalse(admission.presentedAsVerified)
        assertFalse(admission.unauthenticated)
    }

    @Test
    fun qualifiedHooperCardStaysUnauthenticated() {
        val admission = admit(
            record(
                id = "cons-grok_bot-w2-1e37b9ba36c95ff564ed8193",
                grade = "D",
                personal = "RIGHTS_UNCERTAIN",
                author = null,
                character = "Hooper",
            ),
            openContestation = false,
        )
        assertTrue(admission.inPersonalCatalogue)
        assertTrue(admission.unauthenticated)
        assertTrue(admission.rightsUncertain)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun qualifiedWireSpeakerIsNotBadgedVerified() {
        val admission = admit(
            record(
                id = "cons-grok_classique-w2-c846f226776774621c612757",
                grade = "B",
                personal = "PRIVATE_USE_REVIEWED",
                author = null,
                character = "Man On Stoop",
            ),
            openContestation = false,
        )
        assertTrue(admission.inPersonalCatalogue)
        assertFalse(admission.presentedAsVerified)
        assertFalse(admission.unauthenticated)
    }

    @Test
    fun gradesDAndEStayVisibleButUnauthenticated() {
        for (grade in listOf("D", "E")) {
            val admission = admit(
                record(grade = grade, personal = "PRIVATE_USE_REVIEWED"),
                openContestation = false,
            )
            assertTrue(grade, admission.inPersonalCatalogue)
            assertTrue(grade, admission.unauthenticated)
            assertFalse(grade, admission.presentedAsVerified)
        }
    }

    @Test
    fun anOpenContestationIsNeverPresentedAsVerified() {
        val admission = admit(record(grade = "B", personal = "RIGHTS_UNCERTAIN"), openContestation = true)
        assertTrue(admission.inPersonalCatalogue)
        assertTrue(admission.rightsUncertain)
        assertTrue(admission.unauthenticated)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun uncertainRightsStayIdentifiable() {
        val admission = admit(record(personal = "RIGHTS_UNCERTAIN", grade = "C"), openContestation = false)
        assertTrue(admission.inPersonalCatalogue)
        assertTrue(admission.rightsUncertain)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun blankWitnessIsNotShown() {
        val admission = admit(record(text = "  "), openContestation = false)
        assertFalse(admission.inPersonalCatalogue)
        assertFalse(admission.presentedAsVerified)
    }

    @Test
    fun exportMapKeepsStatusFields() {
        val record = ConsolidatedRecord.fromExport(
            mapOf(
                "id" to "cons-claude-30-rock-hippie",
                "text_witness" to "Ne suis jamais un hippie dans un deuxième lieu.",
                "documentary_grade" to "B",
                "personal_use_status" to "PRIVATE_USE_REVIEWED",
                "verification" to "opened_text_match",
                "author" to null,
                "character" to "Liz Lemon",
                "consolidation_status" to "pending_audit",
            ),
        )
        assertEquals("Liz Lemon", record.character)
        assertFalse(admit(record, openContestation = false).presentedAsVerified)
    }

    @Test
    fun drawEligibilityStaysStricterThanCatalogueAdmission() {
        val usableC = record(grade = "C")
        assertTrue(admit(usableC, openContestation = false).inPersonalCatalogue)
        assertFalse(
            isEligible(
                Citation(
                    id = usableC.id,
                    text = usableC.textWitness,
                    grade = usableC.documentaryGrade,
                    personalUseStatus = usableC.personalUseStatus,
                ),
            ),
        )
    }
}
