package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Every independently requested existing command reaches admission with its original spelling. */
class AssistantCompoundCommandBoundariesTest {
    @Test fun cancellationAfterRestIsNotCollapsedIntoOneRequest() {
        val text="Prévois du repos aujourd’hui et annule cette séance"
        assertEquals(listOf("Prévois du repos aujourd’hui","annule cette séance"),AssistantRequestModes.clauses(text).map {it.text})
    }
    @Test fun accentedExistingCommandsKeepTheirExactSourceText() {
        for(tail in listOf("déplace cette séance demain","réduis cette séance à 20 minutes","prépare ma semaine","réactive ce programme","décale cet objectif au 20/03/2027")) {
            val parts=AssistantRequestModes.clauses("Mets Grip en pause et $tail")
            assertEquals(tail,2,parts.size);assertEquals(tail,parts[1].text)
            assertTrue(parts.all {it.kind==AssistantRequestModes.Kind.INSTRUCTION})
        }
    }
    @Test fun supportedAliasesAlsoKeepTheirOwnAdmissionBoundary() {
        for(tail in listOf("remplace cet exercice par squat","prolonge cet objectif au 20/03/2027","pause cet objectif","affiche cette séance","montre ce parcours","allège la séance"))
            assertEquals(tail,listOf("Mets Grip en pause",tail),AssistantRequestModes.clauses("Mets Grip en pause et $tail").map {it.text})
    }
    @Test fun newlyRecognizedCommandsStillRespectTheirOwnNegation() {
        val clauses=AssistantRequestModes.clauses("Prévois du repos aujourd’hui et n’annule pas cette séance")
        assertEquals(2,clauses.size);assertEquals(AssistantRequestModes.Kind.NEGATED,clauses[1].kind)
        assertEquals("Prévois du repos aujourd’hui",AssistantRequestModes.instructions("Prévois du repos aujourd’hui et n’annule pas cette séance"))
    }
    @Test fun aQuestionDoesNotSwallowAnExplicitIndependentExistingCommand() {
        val clauses=AssistantRequestModes.clauses("Explique le programme et annule cette séance")
        assertEquals(listOf(AssistantRequestModes.Kind.QUESTION,AssistantRequestModes.Kind.INSTRUCTION),clauses.map {it.kind})
        assertEquals("annule cette séance",AssistantRequestModes.instructions("Explique le programme et annule cette séance"))
    }
    @Test fun conditionsRemainConditionsAcrossTheNewBoundaries() {
        val clauses=AssistantRequestModes.clauses("Si je confirme, prévois du repos puis annule cette séance")
        assertTrue(clauses.all {it.kind==AssistantRequestModes.Kind.CONDITIONAL})
        assertNull(AssistantRequestModes.instructions("Si je confirme, prévois du repos puis annule cette séance"))
    }
    @Test fun quotedNamesAndNounAxesNeverBecomeExtraActions() {
        val text="Renomme ce programme «Force et annule cette séance» et déplace cette séance demain"
        assertEquals(listOf("Renomme ce programme «Force et annule cette séance»","déplace cette séance demain"),AssistantRequestModes.clauses(text).map {it.text})
        val ambition="Prépare mon programme force et endurance, tractions et pompes"
        assertEquals(listOf(ambition),AssistantRequestModes.clauses(ambition).map {it.text})
    }
    @Test fun decomposedFrenchAccentsDoNotChangeTheOriginalOffsets() {
        val tail="de\u0301place cette séance demain"
        assertEquals(listOf("Mets Grip en pause",tail),AssistantRequestModes.clauses("Mets Grip en pause et $tail").map {it.text})
    }
}
