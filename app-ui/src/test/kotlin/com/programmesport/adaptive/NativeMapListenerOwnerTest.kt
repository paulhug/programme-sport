package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapListenerOwnerTest {
    @Test fun allListenersAreRemovedEvenWhenOneSdkRemovalFailsAndNoNewListenerCanReattach() {
        val owner = NativeMapListenerOwner()
        val calls = mutableListOf<String>()
        val failure = IllegalStateException("SYNTHETIC_CAMERA_REMOVAL")
        owner.register({calls += "add camera"},{calls += "remove camera";throw failure})
        owner.register({calls += "add click"},{calls += "remove click"})
        assertSame(failure,runCatching {owner.retire()}.exceptionOrNull())
        owner.retire()
        owner.register({error("retired owner reattached")},{error("retired owner retained new removal")})
        assertEquals(listOf("add camera","add click","remove camera","remove click"),calls)
    }

    @Test fun partiallyRegisteredListenerIsRemovedWithoutRetainingItsCallbackOrSkippingOthers() {
        val owner = NativeMapListenerOwner()
        val calls = mutableListOf<String>()
        val failure = IllegalStateException("SYNTHETIC_ADD")
        owner.register({calls += "add frame"},{calls += "remove frame"})
        assertSame(failure,runCatching {
            owner.register({calls += "partial add";throw failure},{calls += "partial remove"})
        }.exceptionOrNull())
        owner.retire()
        assertEquals(listOf("add frame","partial add","partial remove","remove frame"),calls)
    }
}
