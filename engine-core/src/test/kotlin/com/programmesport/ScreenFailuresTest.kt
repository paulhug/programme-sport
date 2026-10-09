package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ScreenFailuresTest {

    @Test fun `an out of memory error is never absorbed`() {
        // Prétendre continuer après une OutOfMemoryError fausserait le diagnostic mémoire —
        // le sujet même sur lequel ce projet a déjà perdu trois cycles.
        assertTrue(ScreenFailures.fatal(OutOfMemoryError()))
        assertTrue(ScreenFailures.fatal(StackOverflowError()))
    }

    @Test fun `an error that is not a virtual machine error is presented, not propagated`() {
        // NoClassDefFoundError est une Error, pas une Exception : un `catch (e: Exception)` la
        // laisse passer. C'est exactement ce qu'un fournisseur de santé absent produit.
        assertFalse(ScreenFailures.fatal(NoClassDefFoundError("HealthConnectClient")))
        assertFalse(ScreenFailures.fatal(IllegalArgumentException("Données invalides")))
        assertFalse(ScreenFailures.fatal(SecurityException()))
    }

    @Test fun `the sentence says what failed and what was not changed`() {
        val sentence = ScreenFailures.sentence("la vérification", IllegalStateException("x"))
        assertTrue(sentence.contains("la vérification"))
        assertTrue(sentence.contains("Rien n'a été modifié"))
    }

    @Test fun `the sentence carries the type but never the message`() {
        // Un message d'exception peut porter une valeur du journal ; la phrase affichée ne doit
        // pas devenir une fuite de données de santé.
        val secret = IllegalArgumentException("poids 78,4 kg le 2026-09-14")
        val sentence = ScreenFailures.sentence("l'import", secret)
        assertTrue(sentence.contains("IllegalArgumentException"))
        assertFalse(sentence.contains("78,4"))
    }

    @Test fun `the developer trace is bounded and keeps only project frames`() {
        val error = runCatching { deep(0) }.exceptionOrNull()!!
        val trace = ScreenFailures.trace(error)
        assertTrue(trace.lines().size <= ScreenFailures.MAX_TRACE_FRAMES + 2)
        assertTrue(trace.contains("ScreenFailuresTest"))
    }

    @Test fun `a cause is named without unrolling a second trace`() {
        val error = IllegalStateException("surface", SecurityException("racine"))
        assertTrue(ScreenFailures.trace(error).contains("causée par SecurityException"))
    }

    @Test fun `developer trace never copies private exception payloads or causes`() {
        val privatePayload = "SYNTHETIC santé 78,4 kg GPS 48.86,2.35 /private/person/example"
        val error = IllegalStateException(privatePayload, SecurityException(privatePayload))
        val trace = ScreenFailures.trace(error)
        assertFalse(trace.contains(privatePayload))
        assertFalse(trace.contains("78,4"))
        assertTrue(trace.contains("IllegalStateException"))
        assertTrue(trace.contains("SecurityException"))
    }

    private fun deep(depth: Int): Nothing =
        if (depth > 20) error("assez profond") else deep(depth + 1)
}
