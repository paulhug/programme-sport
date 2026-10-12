package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test
class NativeMapStyleEpochTest {
    @Test fun lateCallbackFromIdenticalOldStyleCannotDeclareNewStyleLoaded() {
        val gate=NativeMapStyleEpoch();val old=gate.next();val latest=gate.next()
        assertFalse(gate.current(old));assertTrue(gate.current(latest))
    }
}
