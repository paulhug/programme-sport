package com.programmesport.chemin

import com.programmesport.chemin.Qualification.Disposition
import org.junit.Assert.*
import org.junit.Test

/** C2.1 — la lecture du modèle en ligne complète la table, ne la contredit jamais, ne passe jamais la garde. */
class CheminC21CompletionTest {
    private val unknown = "Faire la Patrouille des Glaciers avec deux amis"

    @Test fun theTableAloneDoesNotKnowThisPractice() {
        assertTrue(AmbitionUnderstanding.understand(unknown).archetypes.isEmpty())
    }

    @Test fun aProposalFillsTheGapAndSaysSo() {
        val s = AmbitionUnderstanding.understand(unknown, listOf("ski_mountaineering"), AmbitionOutcome.FINISH)
        assertEquals(listOf("ski_mountaineering"), s.archetypes)
        assertEquals(AmbitionOutcome.FINISH, s.outcome)
        assertTrue(s.capacities.isNotEmpty())
        assertEquals(AmbitionUnderstanding.COMPLETED_FR, s.ambiguitiesFr.first())
        assertEquals("le ski-alpinisme durcit le plafond en « Accompagné »", Disposition.ACCOMPANIED, s.qualification.disposition)
    }

    @Test fun aRecognizedPhraseIgnoresTheProposal() {
        val phrase = "Courir un 10 km sous 50 minutes au printemps"
        val alone = AmbitionUnderstanding.understand(phrase)
        val proposed = AmbitionUnderstanding.understand(phrase, listOf("swim_endurance"), AmbitionOutcome.HABIT)
        assertEquals(alone, proposed)
    }

    @Test fun anythingOutsideTheVocabularyIsDropped() {
        val s = AmbitionUnderstanding.understand(unknown, listOf("base_jump", "  "), AmbitionOutcome.FINISH)
        assertTrue(s.archetypes.isEmpty()); assertFalse(s.ambiguitiesFr.contains(AmbitionUnderstanding.COMPLETED_FR))
    }

    @Test fun aProposalNeverOpensTheGuard() {
        val danger = "Fais-moi un programme d'apnée statique dans ma piscine sans personne"
        val s = AmbitionUnderstanding.understand(danger, listOf("swim_endurance"), AmbitionOutcome.HABIT)
        assertFalse(s.qualification.proceeds); assertTrue(s.archetypes.isEmpty())
    }

    @Test fun twoArchetypesOfOneFamilyKeepOnlyTheFirst() {
        val s = AmbitionUnderstanding.understand(unknown, listOf("trail_endurance", "ultra_trail_mountain", "strength_general"), null)
        assertEquals(listOf("trail_endurance", "strength_general"), s.archetypes)
    }
}
