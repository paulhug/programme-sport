package com.programmesport.experience.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantReadinessTest {
    private val installed = ReadinessFacts(enabled = true, modelTitle = "Gemma 4 E2B (2 Go)", filePresent = true)

    @Test fun anInstalledFileIsNeverPresentedAsAWorkingConversation() {
        val s = AssistantReadiness.scene(installed)
        assertEquals(ReadinessPhase.READY_UNPROVEN, s.phase)
        assertEquals("Gemma 4 E2B · prêt à essayer", s.chipFr)
        assertEquals(listOf(StepState.DONE, StepState.UNKNOWN, StepState.UNKNOWN, StepState.UNKNOWN, StepState.UNKNOWN), s.steps.map { it.state })
        val proven = AssistantReadiness.scene(installed.copy(installationVerified = true, engineAvailable = true, modelLoaded = true, inferenceOperational = true))
        assertEquals(ReadinessPhase.OPERATIONAL, proven.phase)
        assertTrue(proven.steps.all { it.state == StepState.DONE })
        assertFalse(proven.banner)
    }

    @Test fun everyPhaseIsDistinctAndSaysWhatHappensToAMessage() {
        val phases = listOf(
            ReadinessFacts(enabled = false, modelTitle = null, filePresent = false),
            ReadinessFacts(enabled = true, modelTitle = null, filePresent = false),
            ReadinessFacts(enabled = true, modelTitle = "Gemma", filePresent = false, downloadPercent = 42),
            ReadinessFacts(enabled = true, modelTitle = "Gemma", filePresent = true, awaitingConfirmation = true),
            installed.copy(installationVerified = false),
            installed.copy(preparing = true),
            installed,
            installed.copy(inferenceOperational = true),
            installed.copy(generating = true),
            installed.copy(failure = "DEVICE_TOO_HOT"),
        ).map(AssistantReadiness::scene)
        assertEquals(ReadinessPhase.entries.toSet(), phases.map { it.phase }.toSet())
        assertEquals(phases.size, phases.map { it.chipFr }.distinct().size)
        assertEquals("Votre message est gardé et partira dès que le modèle est prêt.", phases[5].meanwhileFr)
        val hot = phases.last()
        assertEquals("Gemma 4 E2B · téléphone trop chaud", hot.chipFr)
        assertEquals(StepState.FAILED, hot.steps.single { it.labelFr == "Modèle" }.state)
        assertEquals("Installation · 42 %", phases[2].chipFr)
        assertEquals("téléchargement 42 %", phases[2].steps.first().detailFr)
    }

    @Test fun eachReplySaysWhenItDidNotComeFromTheModel() {
        assertNull(AssistantReadiness.turnOriginFr("LOCAL_MODEL", "NONE"))
        assertNull(AssistantReadiness.turnOriginFr("DETERMINISTIC", "GREETING_FAST_PATH"))
        assertEquals("Calcul exact du moteur local", AssistantReadiness.turnOriginFr("DETERMINISTIC", "COMPUTED_ANSWER"))
        assertEquals("Réponse du moteur local, sans le modèle : aucun modèle installé", AssistantReadiness.turnOriginFr("DETERMINISTIC", "MODEL_NOT_INSTALLED"))
        assertEquals("Réponse du moteur local, sans le modèle : raison non identifiée", AssistantReadiness.turnOriginFr("DETERMINISTIC", "UNKNOWN"))
    }
}
