package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class AssistantInputOwnershipTest {
    private fun owner() = AssistantInputOwnership.Owner("thread-a", 1, 1, 0, Long.MIN_VALUE,
        null, 0, Any(), true)

    @Test fun anOldTranscriptCannotFillAnotherConversationOrInvalidateItsNewEditor() {
        val gate = AssistantInputOwnership()
        val a = owner()
        val old = gate.acquire(a)
        val b = a.copy(conversation = "thread-b", presentationEpoch = 2)
        val next = gate.acquire(b)
        assertFalse(gate.current(old, b, true))
        assertFalse(gate.current(old, a, false))
        assertTrue(gate.current(next, b, true))
    }

    @Test fun rootContextChangeRevokesTheOldEditorBeforeRecompositionAndCannotBeUndoneByReturningToItsText() {
        val gate = AssistantInputOwnership()
        val a = owner()
        val old = gate.acquire(a)
        assertFalse(gate.current(old, a.copy(contextRequest = 1), true))
        assertFalse(gate.current(old, a, true))
        val b = a.copy(contextRequest = 1, handledRequest = 1, context = "SYNTHETIC-context")
        val current = gate.acquire(b)
        assertTrue(gate.current(current, b, true))
    }

    @Test fun requestIdentityIsIndependentOfTheSameWordsAndOldStopCannotRetireTheNewOwner() {
        val gate = AssistantInputOwnership()
        val a = owner()
        val old = gate.acquire(a)
        val b = a.copy(request = Any())
        val next = gate.acquire(b)
        assertFalse(gate.current(old, b, true))
        assertTrue(gate.current(next, b, true))
        assertTrue(gate.current(next, b, true)) // rapid voluntary commits in the same editor remain usable.
    }

    @Test fun pauseLockNavigationAndDisposalNeverReviveAnOldInputConnection() {
        val gate = AssistantInputOwnership()
        val a = owner()
        val old = gate.acquire(a)
        assertFalse(gate.current(old, a, false))
        assertFalse(gate.current(old, a, true))
        val b = a.copy(lifecycleEpoch = 1)
        val resumed = gate.acquire(b)
        assertTrue(gate.current(resumed, b, true))
        assertFalse(gate.current(resumed, b.copy(surfaceActive = false), true))
        val reopened = gate.acquire(b)
        gate.close()
        assertFalse(gate.current(reopened, b, true))
        assertTrue(runCatching { gate.acquire(b) }.isFailure)
    }

    @Test fun erasureRestoreAndConsentEpochsRetireOldCallbacksWithoutPuttingSensitiveContextInDiagnostics() {
        val gate = AssistantInputOwnership()
        val a = owner().copy(context = "SYNTHETIC-private-health-context")
        val old = gate.acquire(a)
        assertFalse(gate.current(old, a.copy(dataEpoch = 2), true))
        val restored = gate.acquire(a.copy(dataEpoch = 2))
        assertFalse(gate.current(restored, a.copy(dataEpoch = 2, presentationEpoch = 2), true))
        val freshOwner = a.copy(dataEpoch = 2, presentationEpoch = 2)
        val fresh = gate.acquire(freshOwner)
        assertFalse(gate.current(fresh, freshOwner.copy(policyEpoch = 1), true))
        assertFalse(a.toString().contains("private-health"))
        assertFalse(old.toString().contains("private-health"))
    }
}
