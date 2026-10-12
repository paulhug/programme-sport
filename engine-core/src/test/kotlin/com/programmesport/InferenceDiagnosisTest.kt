package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The verdict rule is what decides "stop investing in this model", so it is pinned here with
 * realistic device figures rather than being re-argued from a screenshot at each recette.
 *
 * Several cases reproduce the Galaxy observations of the 0.36 recette literally — in particular
 * the one the 0.36 decision rule did not anticipate: the process dying before the model ever
 * gets to answer (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, §1).
 */
class InferenceDiagnosisTest {

    private fun metrics(
        terminationReason: String = "COMPLETED",
        loadDurationMs: Long = 4_000,
        generationDurationMs: Long = 3_000,
        totalDurationMs: Long = 7_000,
        timeoutBudgetMs: Long = 90_000,
        timedOut: Boolean = false,
        responseCharacters: Int = 120,
        estimatedTokensPerSecond: Double? = 10.0,
        errorClass: String? = null,
        errorMessage: String? = null,
        processDied: Boolean = false,
        processExits: List<InferenceProcessExit> = emptyList(),
        systemTotalRamBytes: Long = 8L * 1024 * 1024 * 1024,
        modelFormatRecognised: Boolean? = true,
        modelCacheHit: Boolean? = true,
    ) = RawInferenceMetrics(
        prompt = RawInferencePrompts.GREETING,
        modelId = "gemma4-e4b",
        modelTitle = "Gemma 4 E4B",
        engineWasAlreadyWarm = false,
        loadDurationMs = loadDurationMs,
        generationDurationMs = generationDurationMs,
        totalDurationMs = totalDurationMs,
        timeoutBudgetMs = timeoutBudgetMs,
        timedOut = timedOut,
        terminationReason = terminationReason,
        errorClass = errorClass,
        errorMessage = errorMessage,
        responseCharacters = responseCharacters,
        estimatedTokensPerSecond = estimatedTokensPerSecond,
        processDied = processDied,
        processExits = processExits,
        systemTotalRamBytes = systemTotalRamBytes,
        modelFormatRecognised = modelFormatRecognised,
        modelCacheHit = modelCacheHit,
    )

    private fun exit(
        reason: Int,
        status: Int = 0,
        rssKb: Long = 900_000,
        description: String = "",
    ) = InferenceProcessExit(
        timestamp = 1_700_000_000_000L,
        reason = reason,
        reasonLabel = InferenceProcessExit.label(reason),
        status = status,
        importanceLabel = "service",
        pssKb = rssKb,
        rssKb = rssKb,
        description = description,
    )

    // --- Ce que la recette 0.36 a réellement observé ---

    @Test fun `a process killed for memory while oversized indicts the model, not the pipeline`() {
        // 4,5 Go résidents sur un appareil de 8 Go : au-delà de la part admissible.
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "ERROR",
                processDied = true,
                processExits = listOf(exit(InferenceProcessExit.REASON_LOW_MEMORY, rssKb = 4_500_000)),
            )
        )
        assertEquals(InferenceSuspect.MODEL_TOO_LARGE.name, verdict.suspectName)
        assertEquals(DiagnosisConfidence.ESTABLISHED.label, verdict.confidenceLabel)
    }

    @Test fun `a process killed for memory while modest indicts process priority first`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "ERROR",
                processDied = true,
                processExits = listOf(exit(InferenceProcessExit.REASON_LOW_MEMORY, rssKb = 700_000)),
            )
        )
        assertEquals(InferenceSuspect.PROCESS_KILLED_BY_SYSTEM.name, verdict.suspectName)
        assertTrue(verdict.recommendation.contains("priorité"))
    }

    @Test fun `a SIGKILL is read as a memory kill, which is how the low-memory killer reaps`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "ERROR",
                processDied = true,
                processExits = listOf(
                    exit(InferenceProcessExit.REASON_SIGNALED, status = InferenceProcessExit.SIGKILL, rssKb = 600_000)
                ),
            )
        )
        assertEquals(InferenceSuspect.PROCESS_KILLED_BY_SYSTEM.name, verdict.suspectName)
    }

    @Test fun `a native crash is never reported as a memory problem`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "ERROR",
                processDied = true,
                processExits = listOf(exit(InferenceProcessExit.REASON_CRASH_NATIVE, description = "SIGSEGV")),
            )
        )
        assertEquals(InferenceSuspect.NATIVE_CRASH.name, verdict.suspectName)
        assertTrue(verdict.evidence.any { it.contains("SIGSEGV") })
    }

    @Test fun `a dead process with no reason yet says so instead of guessing`() {
        val verdict = InferenceDiagnosis.classify(metrics(terminationReason = "ERROR", processDied = true))
        assertEquals(InferenceSuspect.IPC_OR_LIFECYCLE.name, verdict.suspectName)
        assertEquals(DiagnosisConfidence.INSUFFICIENT.label, verdict.confidenceLabel)
    }

    // --- Fichier modèle ---

    @Test fun `a bad model file wins over every performance consideration`() {
        val verdict = InferenceDiagnosis.classify(metrics(terminationReason = "MODEL_FILE_ALTERED"))
        assertEquals(InferenceSuspect.MODEL_FILE_PROBLEM.name, verdict.suspectName)
    }

    @Test fun `an unrecognised file header is caught even when the run otherwise completed`() {
        val verdict = InferenceDiagnosis.classify(metrics(modelFormatRecognised = false))
        assertEquals(InferenceSuspect.MODEL_FILE_PROBLEM.name, verdict.suspectName)
    }

    // --- Erreurs du runtime ---

    @Test fun `a native allocation failure is named as such, not as a configuration problem`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(terminationReason = "ERROR", errorClass = "java.lang.OutOfMemoryError", errorMessage = "Failed to allocate")
        )
        assertEquals(InferenceSuspect.NATIVE_MEMORY_EXHAUSTION.name, verdict.suspectName)
    }

    @Test fun `an error naming the backend points at the backend`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(terminationReason = "ERROR", errorMessage = "Failed to initialise XNNPACK delegate")
        )
        assertEquals(InferenceSuspect.HARDWARE_BACKEND.name, verdict.suspectName)
    }

    @Test fun `an unexplained runtime error falls back to configuration, never to the model`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(terminationReason = "ERROR", errorClass = "java.lang.IllegalStateException", errorMessage = "engine closed")
        )
        assertEquals(InferenceSuspect.RUNTIME_CONFIGURATION.name, verdict.suspectName)
    }

    // --- Délais ---

    @Test fun `a timeout spent loading without a cache indicts the configuration first`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "TIMEOUT", timedOut = true, loadDurationMs = 80_000,
                generationDurationMs = 10_000, modelCacheHit = false,
            )
        )
        assertEquals(InferenceSuspect.RUNTIME_CONFIGURATION.name, verdict.suspectName)
        assertTrue(verdict.recommendation.contains("à chaud"))
    }

    @Test fun `a timeout spent loading despite a warm cache indicts the model size`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(
                terminationReason = "TIMEOUT", timedOut = true, loadDurationMs = 80_000,
                generationDurationMs = 10_000, modelCacheHit = true,
            )
        )
        assertEquals(InferenceSuspect.MODEL_TOO_LARGE.name, verdict.suspectName)
    }

    @Test fun `a timeout spent generating is slowness, not death`() {
        val verdict = InferenceDiagnosis.classify(
            metrics(terminationReason = "TIMEOUT", timedOut = true, loadDurationMs = 5_000, generationDurationMs = 85_000)
        )
        assertEquals(InferenceSuspect.GENUINELY_SLOW.name, verdict.suspectName)
    }

    // --- Succès ---

    @Test fun `a fast coherent answer moves the suspicion downstream, into our own pipeline`() {
        val verdict = InferenceDiagnosis.classify(metrics())
        assertEquals(InferenceSuspect.MODEL_HEALTHY.name, verdict.suspectName)
        assertTrue(verdict.recommendation.contains("en aval"))
    }

    @Test fun `an answer below the usable rate is reported as unusable, not as success`() {
        val verdict = InferenceDiagnosis.classify(metrics(estimatedTokensPerSecond = 0.4))
        assertEquals(InferenceSuspect.GENUINELY_SLOW.name, verdict.suspectName)
        assertEquals(DiagnosisConfidence.ESTABLISHED.label, verdict.confidenceLabel)
    }

    @Test fun `an empty answer is a configuration problem, not a healthy model`() {
        val verdict = InferenceDiagnosis.classify(metrics(responseCharacters = 0, estimatedTokensPerSecond = null))
        assertEquals(InferenceSuspect.RUNTIME_CONFIGURATION.name, verdict.suspectName)
    }

    // --- Rapport ---

    @Test fun `the report leads with the verdict and carries the post-mortem`() {
        val text = RawInferenceReport.format(
            metrics(
                terminationReason = "ERROR",
                processDied = true,
                processExits = listOf(exit(InferenceProcessExit.REASON_LOW_MEMORY, rssKb = 4_500_000)),
            )
        )
        assertTrue(text.startsWith("Test brut du modèle local"))
        assertTrue(text.contains("VERDICT : ${InferenceSuspect.MODEL_TOO_LARGE.label}"))
        assertTrue(text.contains("tué par le système, mémoire insuffisante"))
        assertTrue(text.contains("Autopsies rendues par Android"))
    }

    @Test fun `the report states plainly when no post-mortem was available`() {
        val text = RawInferenceReport.format(metrics())
        assertTrue(text.contains("Autopsies rendues par Android : aucune pour ce processus."))
    }

    @Test fun `an absent graph cache is spelled out as a cold start, not left implicit`() {
        val text = RawInferenceReport.format(metrics(modelCacheHit = false))
        assertTrue(text.contains("démarrage à froid complet"))
    }
}
