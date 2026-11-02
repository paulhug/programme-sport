package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class CandidateCapacityQuestionsTest {
    private val f = C3Fixtures

    @Test fun comparisonConditionsUseHumanNamesWhileOriginalMissingCodesRemainInTheTrace() {
        val selection = f.selection().copy(conditions = mapOf("equipment" to "fixture", "unknown_internal_field" to "fixture"))
        val report = f.read(f.journal(tests = listOf(f.test())), listOf(selection))
        val question = report.questions.single()
        assertEquals("Dans quelles conditions as-tu fait cette mesure (matériel, conditions de la mesure) ?", question.promptFr)
        assertEquals(listOf("MISSING_CONDITION:equipment", "MISSING_CONDITION:unknown_internal_field"), question.missingInformation)
        assertEquals(CapacityQuestionRule.CLARIFY_COMPARISON, question.rule)
        assertEquals(CapacityQuestionStatus.USEFUL, question.status)
        assertTrue(question.examinedEvidenceIds.isNotEmpty())
        assertFalse(question.promptFr.contains("MISSING_"))
        assertFalse(question.promptFr.contains("unknown_internal_field"))
        assertNull(report.states.single().value)
    }

    @Test fun conflictsUseApprovedWordsWithoutLosingCanonicalCorrectionOrEvidence() {
        val report = f.read(f.journal(tests = listOf(f.test("a"), f.test("b", 1700.0))))
        val question = report.questions.single()
        assertEquals("Deux mesures du même jour ne disent pas la même chose. Laquelle corriger dans ton journal ?", question.promptFr)
        assertEquals("Je ne choisis pas à ta place entre deux valeurs. Corrige-en une et je relis.", question.whyFr)
        assertEquals(listOf("CANONICAL_CORRECTION"), question.missingInformation)
        assertEquals(CapacityQuestionRule.RESOLVE_CONFLICT, question.rule)
        assertEquals(0, question.priority)
        assertEquals(2, question.examinedEvidenceIds.size)
        assertTrue("CONTRADICTORY_EVIDENCE" in report.states.single().absentReasons)
        assertNull(report.states.single().value)
    }

    @Test fun deferredQuestionsKeepInternalDiagnosticTextAndRemainOutsideUsefulQuestions() {
        val report = f.read()
        assertTrue(report.questions.isEmpty())
        val deferred = report.deferredQuestions.single()
        assertEquals(CapacityQuestionStatus.DEFERRED, deferred.status)
        assertTrue(deferred.promptFr.startsWith("Information différée"))
        assertTrue(deferred.possibleConsequenceFr.startsWith("DEFERRED"))
        assertEquals(CapacityQuestionRule.PATH_REQUIRES_C4, deferred.rule)
        assertFalse(report.writes)
    }
}
