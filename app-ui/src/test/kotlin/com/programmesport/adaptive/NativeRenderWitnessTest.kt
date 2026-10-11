package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeRenderWitnessTest {
    private val zero=NativeTileCounts(0,0,0,0,0,0)
    @Test fun optInCountsOnlyEventsDuringTheLocalDiagnosticAndErasesOnClose() {
        val witness=NativeRenderWitness();witness.attach();witness.requested(1);witness.ready(1)
        witness.frame(true,10);assertNull(witness.snapshot(20,zero))
        witness.begin(NativeTileCounts(20,5,0,0,0,1000))
        witness.frame(false,1_000_000);witness.frame(true,2_000_000);witness.failure()
        val r=witness.snapshot(5_000_000,NativeTileCounts(21,6,1,0,0,1500))!!
        assertTrue(r.attached && r.styleReady);assertEquals(2L,r.frames);assertEquals(1L,r.fullFrames)
        assertEquals(1L,r.failures);assertEquals(3L,r.lastFrameAgeMs);assertEquals(500L,r.tiles.bytes)
        assertEquals(1L,r.tiles.revalidated) // HTTP 304 remains distinct from complete frame
        witness.end();witness.frame(true,6_000_000);assertNull(witness.snapshot(7_000_000,zero))
        witness.begin(zero);assertEquals(0L,witness.snapshot(8_000_000,zero)!!.frames)
    }
    @Test fun oldStyleAndDisposedRendererCannotLookReadyOrProduceFreshFrames() {
        val witness=NativeRenderWitness();witness.attach();witness.begin(zero)
        witness.requested(1);witness.requested(2);witness.ready(1)
        assertFalse(witness.snapshot(0,zero)!!.styleReady)
        witness.ready(2);assertTrue(witness.snapshot(0,zero)!!.styleReady)
        witness.frame(true,10_000_000);assertNull(witness.snapshot(9_000_000,zero)!!.lastFrameAgeMs)
        witness.detach();witness.ready(2);witness.frame(true,20_000_000)
        val dead=witness.snapshot(30_000_000,zero)!!
        assertFalse(dead.attached || dead.styleReady);assertEquals(1L,dead.frames);assertNull(dead.lastFrameAgeMs)
    }
}
