package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RawInferenceMetricsTest {
    @Test fun `token estimate rounds up and is never zero for non-empty text`() {
        assertEquals(0, RawInferenceReport.estimateTokens(0))
        assertEquals(1, RawInferenceReport.estimateTokens(1))
        assertEquals(1, RawInferenceReport.estimateTokens(4))
        assertEquals(2, RawInferenceReport.estimateTokens(5))
        assertEquals(25, RawInferenceReport.estimateTokens(100))
    }

    @Test fun `tokens per second is null when duration or tokens are not usable`() {
        assertNull(RawInferenceReport.estimateTokensPerSecond(0, 1000))
        assertNull(RawInferenceReport.estimateTokensPerSecond(10, 0))
        assertEquals(10.0, RawInferenceReport.estimateTokensPerSecond(10, 1000)!!, 0.001)
    }

    @Test fun `report is a plain-text account of every measured field, not a business decision`() {
        val metrics = RawInferenceMetrics(
            prompt = RawInferencePrompts.GREETING,
            modelId = "gemma4-e4b",
            modelTitle = "Gemma 4 E4B",
            engineWasAlreadyWarm = false,
            loadDurationMs = 4200,
            generationDurationMs = 1800,
            totalDurationMs = 6000,
            timeoutBudgetMs = 90_000,
            timedOut = false,
            terminationReason = "COMPLETED",
            rawResponse = "Bonjour ! Je vais bien, merci.",
            responseCharacters = 30,
            estimatedTokens = RawInferenceReport.estimateTokens(30),
            estimatedTokensPerSecond = RawInferenceReport.estimateTokensPerSecond(8, 1800),
            thermalStatusAtStart = "NONE",
            systemAvailableRamBeforeBytes = 2_000_000_000,
            systemAvailableRamAfterBytes = 1_800_000_000,
            processPssBeforeKb = 120_000,
            processPssAfterKb = 900_000,
            processPssPeakKb = 950_000,
        )
        val report = RawInferenceReport.format(metrics)
        assertTrue(report.contains(RawInferencePrompts.GREETING))
        assertTrue(report.contains("COMPLETED"))
        assertTrue(report.contains("Bonjour ! Je vais bien, merci."))
        assertTrue(report.contains("6000 ms"))
        assertTrue(report.contains("950 Mo"))
        // Never any deterministic-engine vocabulary: this is a raw model report, not a fallback receipt.
        assertTrue(!report.contains("Repli déterministe"))
    }

    @Test fun `a timeout is reported honestly, with no raw response fabricated`() {
        val metrics = RawInferenceMetrics(
            prompt = RawInferencePrompts.SPORT_REASONING,
            modelId = "gemma4-e4b",
            modelTitle = "Gemma 4 E4B",
            engineWasAlreadyWarm = true,
            loadDurationMs = 0,
            generationDurationMs = 90_000,
            totalDurationMs = 90_000,
            timeoutBudgetMs = 90_000,
            timedOut = true,
            terminationReason = "TIMEOUT",
            errorMessage = "Aucune réponse du modèle dans le délai imparti.",
        )
        val report = RawInferenceReport.format(metrics)
        assertTrue(report.contains("Délai dépassé : oui"))
        assertTrue(report.contains("(aucune réponse)"))
    }

    @Test fun `a transmitted report keeps the measurements and drops the prompt and the answer`() {
        val secret = "Mon poids est de 75 kg depuis mardi"
        val answer = "D'après ce que vous dites, 75 kg est stable."
        val metrics = RawInferenceMetrics(
            prompt = secret,
            modelId = "gemma4-e2b",
            modelTitle = "Gemma 4 E2B (recommandé)",
            engineWasAlreadyWarm = false,
            loadDurationMs = 12_000,
            generationDurationMs = 4_000,
            totalDurationMs = 16_000,
            timeoutBudgetMs = 90_000,
            timedOut = false,
            terminationReason = "COMPLETED",
            errorMessage = "échec après : $secret",
            rawResponse = answer,
            responseCharacters = answer.length,
            nativeLogTail = "prompt=$secret\nanswer=$answer",
            modelSizeBytes = 2_588_147_712L,
        )
        val report = RawInferenceReport.formatRedacted(metrics)
        assertTrue(report.contains("COMPLETED"))
        assertTrue(report.contains("2588 Mo"))
        assertTrue(report.contains("${secret.length} caractères (texte non inclus)"))
        assertTrue(report.contains("${answer.length} caractères (texte non inclus)"))
        assertTrue(!report.contains(secret))
        assertTrue(!report.contains(answer))
        assertTrue(!report.contains("75 kg"))

        val echoed = metrics.copy(
            terminationReason = "ERROR",
            errorClass = "java.lang.IllegalStateException",
            errorMessage = "échec après : $secret",
            rawResponse = null,
            responseCharacters = 0,
            nativeLogTail = "log: $secret",
        )
        val errorReport = RawInferenceReport.formatRedacted(echoed)
        assertTrue(errorReport.contains("Motif exact de terminaison : ERROR"))
        assertTrue(errorReport.contains("[invite non incluse]"))
        assertTrue(!errorReport.contains(secret))
        assertTrue(!errorReport.contains("75 kg"))
    }
}
