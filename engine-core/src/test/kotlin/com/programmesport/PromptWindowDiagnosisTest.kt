package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Le verdict qui manquait. Le test brut de la 0.37 envoyait une invite nue, réussissait, et
 * concluait « le modèle fonctionne » ; l'Assistant envoyait les mêmes instructions que la
 * production — plus de deux mille jetons dans une fenêtre de 1536 — et échouait. Les deux
 * rapports se ressemblaient, et aucune mesure ne nommait la différence.
 */
class PromptWindowDiagnosisTest {

    private fun metrics(
        systemCharacters: Int,
        promptCharacters: Int,
        budget: InferenceBudget,
        terminationReason: String = "TIMEOUT",
    ) = RawInferenceMetrics(
        prompt = "peu importe",
        modelId = "gemma4-e4b",
        modelTitle = "Gemma 4 E4B",
        engineWasAlreadyWarm = false,
        loadDurationMs = 12_000,
        generationDurationMs = 0,
        totalDurationMs = 60_000,
        timeoutBudgetMs = 60_000,
        timedOut = terminationReason == "TIMEOUT",
        terminationReason = terminationReason,
        systemCharacters = systemCharacters,
        promptCharacters = promptCharacters,
        contextWindowTokens = budget.maxNumTokens,
        outputBudgetTokens = budget.maxOutputToken,
    )

    /** La configuration réelle de la 0.37, reconstituée : elle ne pouvait pas fonctionner. */
    @Test fun `the configuration that shipped in 0_37 is named for what it was`() {
        val shipped = InferenceBudget("equilibre", "Équilibré", "", 1536, 768, 60_000)
        val verdict = InferenceDiagnosis.classify(metrics(6_745, 40, shipped))
        assertEquals(InferenceSuspect.PROMPT_EXCEEDS_WINDOW, verdict.suspect)
        assertEquals(DiagnosisConfidence.ESTABLISHED.label, verdict.confidenceLabel)
        assertTrue(verdict.evidence.any { it.contains("Il manque") })
        assertTrue("Le verdict doit disculper le modèle", verdict.recommendation.contains("Ce n'est pas le modèle"))
    }

    /** La même invite nue passait : c'est pourquoi le test brut réussissait. */
    @Test fun `a bare prompt fits the same window, which is why the smoke test passed`() {
        val shipped = InferenceBudget("equilibre", "Équilibré", "", 1536, 768, 60_000)
        val verdict = InferenceDiagnosis.classify(
            metrics(0, RawInferencePrompts.GREETING.length, shipped, terminationReason = "COMPLETED"),
        )
        assertNotEquals(InferenceSuspect.PROMPT_EXCEEDS_WINDOW, verdict.suspect)
    }

    @Test fun `the profiles shipped this cycle hold the real extraction instructions`() {
        val instructions = ContentPack.assistantInstructions().length
        InferenceBudgets.all.forEach { budget ->
            val verdict = InferenceDiagnosis.classify(
                metrics(instructions, 500, budget, terminationReason = "COMPLETED"),
            )
            assertNotEquals(
                "Le profil ${budget.id} ne peut pas contenir les instructions d'extraction",
                InferenceSuspect.PROMPT_EXCEEDS_WINDOW,
                verdict.suspect,
            )
        }
    }

    @Test fun `without the window declared the verdict falls back to the other rules`() {
        // Un rapport produit par une version antérieure n'a pas ces champs : il ne doit pas
        // être requalifié à tort.
        val verdict = InferenceDiagnosis.classify(
            RawInferenceMetrics(
                prompt = "x", modelId = "m", modelTitle = "M", engineWasAlreadyWarm = false,
                loadDurationMs = 0, generationDurationMs = 0, totalDurationMs = 1,
                timeoutBudgetMs = 90_000, timedOut = false, terminationReason = "COMPLETED",
                rawResponse = "Bonjour !", responseCharacters = 9, estimatedTokens = 3,
                estimatedTokensPerSecond = 11.0,
            ),
        )
        assertNotEquals(InferenceSuspect.PROMPT_EXCEEDS_WINDOW, verdict.suspect)
    }

    @Test fun `the report states the missing tokens rather than only a timeout`() {
        val shipped = InferenceBudget("equilibre", "Équilibré", "", 1536, 768, 60_000)
        val report = RawInferenceReport.format(metrics(6_745, 40, shipped))
        assertTrue(report.contains("L'ENTRÉE NE TIENT PAS"))
        assertTrue(report.contains("Fenêtre du profil : 1536 jetons"))
    }

    @Test fun `the three kinds of send are distinguishable in the report`() {
        RawInferencePrompts.Kind.entries.forEach {
            assertEquals(it, RawInferencePrompts.Kind.byId(it.id))
            assertTrue(it.explanation.length > 60)
        }
        assertEquals(RawInferencePrompts.Kind.BARE, RawInferencePrompts.Kind.byId("inconnu"))
        assertEquals(RawInferencePrompts.Kind.BARE, RawInferencePrompts.Kind.byId(null))
    }
}
