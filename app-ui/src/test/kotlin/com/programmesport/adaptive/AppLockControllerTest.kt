package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class AppLockControllerTest {
    private var time = 1000L
    private var saved = false

    private fun controller(enabled: Boolean = false, saveOk: Boolean = true) =
        AppLockController(
            enabled,
            {
                saved = it
                saveOk
            },
            { time },
        )

    @Test
    fun DefaultIsOffAndOnlyNativeSuccessCanEnableIt() {
        val c = controller()
        c.visible()
        assertFalse(c.state.value.enabled)
        val id = c.begin(LockAction.ENABLE)!!
        assertFalse(c.state.value.enabled)
        assertNull(c.begin(LockAction.ENABLE))
        c.success(id + 1)
        assertFalse(saved)
        c.success(id)
        assertTrue(saved)
        assertFalse(c.state.value.locked)
        c.hidden()
        assertTrue(c.state.value.locked)
        c.visible()
        assertTrue(c.state.value.locked)
    }

    @Test
    fun CancellingOrFailingNeverUnlocksAndOldCallbacksAreIgnored() {
        val c = controller(true)
        c.visible()
        val id = c.begin(LockAction.UNLOCK)!!
        c.cancel()
        c.success(id)
        assertTrue(c.state.value.locked)
        val second = c.begin(LockAction.UNLOCK)!!
        c.error(second, "cancelled")
        c.success(second)
        assertTrue(c.state.value.locked)
        assertFalse(c.state.value.busy)
    }

    @Test
    fun CredentialScreenCanReturnProofButBackgroundNeverShowsContent() {
        val c = controller(true)
        c.visible()
        val id = c.begin(LockAction.UNLOCK)!!
        c.hidden()
        c.success(id)
        assertTrue(c.state.value.locked)
        time += 100
        c.visible()
        assertFalse(c.state.value.locked)
        c.hidden()
        c.visible()
        assertTrue(c.state.value.locked)
    }

    @Test
    fun DelayedProofAndExpiredChallengeDoNotUnlock() {
        val c = controller(true)
        c.visible()
        val id = c.begin(LockAction.UNLOCK)!!
        c.hidden()
        c.success(id)
        time += 6000
        c.visible()
        assertTrue(c.state.value.locked)
        val next = c.begin(LockAction.UNLOCK)!!
        time += 121000
        c.success(next)
        assertTrue(c.state.value.locked)
        c.hidden()
        c.visible()
        assertFalse(c.state.value.busy)
    }

    @Test
    fun DisableRequiresAnotherAuthenticationAndSaveFailureKeepsTheLock() {
        val c = controller(true, false)
        c.visible()
        assertNull(c.begin(LockAction.DISABLE))
        c.success(c.begin(LockAction.UNLOCK)!!)
        val disable = c.begin(LockAction.DISABLE)!!
        assertTrue(c.state.value.enabled)
        c.success(disable)
        assertTrue(c.state.value.enabled)
        assertTrue(c.state.value.locked)
        assertNotNull(c.state.value.message)
    }
}
