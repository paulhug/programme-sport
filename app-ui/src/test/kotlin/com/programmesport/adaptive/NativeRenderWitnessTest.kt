package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeRenderWitnessTest {
    private val zero=NativeTileCounts(0,0,0,0,0,0)
    @Test fun optInCountsOnlyEventsDuringTheLocalDiagnosticAndErasesOnClose() {
        val witness=NativeRenderWitness {0};witness.attach();witness.requested(1);witness.ready(1)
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
        val witness=NativeRenderWitness {0};witness.attach();witness.begin(zero)
        witness.requested(1);witness.requested(2);witness.ready(1)
        assertFalse(witness.snapshot(0,zero)!!.styleReady)
        witness.ready(2);assertTrue(witness.snapshot(0,zero)!!.styleReady)
        witness.frame(true,10_000_000);assertNull(witness.snapshot(9_000_000,zero)!!.lastFrameAgeMs)
        witness.detach();witness.ready(2);witness.frame(true,20_000_000)
        val dead=witness.snapshot(30_000_000,zero)!!
        assertFalse(dead.attached || dead.styleReady);assertEquals(1L,dead.frames);assertNull(dead.lastFrameAgeMs)
    }
    @Test fun monotonicMilestonesSeparateStyleTilesAndPostStyleFrames() {
        var now=100_000_000L
        val witness=NativeRenderWitness {now};witness.begin(zero);witness.attach();witness.requested(1)
        now+=5_000_000;witness.frame(true)
        assertNull(witness.snapshot(now,zero)!!.firstFullFrameMs)
        now+=2_000_000;witness.tile(NativeTileOperation.RequestedFromCache)
        now+=3_000_000;witness.ready(1)
        now+=4_000_000;witness.tile(NativeTileOperation.LoadFromCache)
        now+=1_000_000;witness.frame(false)
        now+=5_000_000;witness.frame(true)
        now+=1_000_000;witness.ready(1)
        val result=witness.snapshot(now,zero)!!
        assertEquals(21L,result.observedMs);assertEquals(10L,result.styleReadyMs)
        assertEquals(14L,result.firstTileLoadedMs);assertEquals(15L,result.firstFrameMs)
        assertEquals(20L,result.firstFullFrameMs);assertEquals(10L,result.styleToFirstFullFrameMs)
        assertEquals(3L,result.frames);assertEquals(2L,result.fullFrames)
        assertEquals(NativeFrameIntervals(2,15_000_000,5_000_000,10_000_000),result.intervals)
        assertEquals(1L,result.tileEvents[NativeTileOperation.LoadFromCache])
        assertEquals(zero,result.tiles) // A local SDK load is not an HTTP response.
    }
    @Test fun alreadyReadyAtBeginDoesNotInventLoadingMilestones() {
        var now=0L
        val witness=NativeRenderWitness {now};witness.attach();witness.requested(1);witness.ready(1)
        witness.begin(zero);now=1_000_000;witness.frame(true);witness.tile(NativeTileOperation.LoadFromCache)
        val result=witness.snapshot(now,zero)!!
        assertTrue(result.styleReady);assertEquals(1L,result.fullFrames)
        assertNull(result.styleReadyMs);assertNull(result.firstFullFrameMs);assertNull(result.firstTileLoadedMs)
    }
    @Test fun newGenerationCannotReuseOldStyleOrCompleteFrameMilestones() {
        var now=0L
        val witness=NativeRenderWitness {now};witness.begin(zero);witness.attach();witness.requested(1)
        now=1_000_000;witness.ready(1);witness.frame(true)
        now=2_000_000;witness.requested(2);witness.ready(1);witness.frame(true)
        val pending=witness.snapshot(now,zero)!!
        assertFalse(pending.styleReady);assertNull(pending.styleReadyMs);assertNull(pending.firstFullFrameMs)
        now=3_000_000;witness.ready(2);now=4_000_000;witness.frame(true)
        assertEquals(4L,witness.snapshot(now,zero)!!.firstFullFrameMs)
    }
    @Test fun backwardTimesAndDetachedEventsCannotCreateDurationsOrCounts() {
        var now=10_000_000L
        val witness=NativeRenderWitness {now};witness.begin(zero);witness.attach();witness.requested(1)
        now=9_000_000;witness.ready(1);witness.frame(true);witness.tile(NativeTileOperation.Error)
        assertNull(witness.snapshot(now,zero)!!.observedMs)
        now=12_000_000;witness.ready(1);witness.frame(false)
        witness.frame(true,11_000_000)
        witness.detach();witness.tile(NativeTileOperation.LoadFromNetwork);witness.failure()
        val result=witness.snapshot(now,zero)!!
        assertEquals(1L,result.frames);assertEquals(0L,result.fullFrames);assertEquals(0L,result.failures)
        assertTrue(result.tileEvents.values.all {it==0L});assertEquals(0L,result.intervals.count)
    }
    @Test fun beginAndEndPurgeAllAggregatesAndDisabledEventsAreIgnored() {
        var now=0L
        val witness=NativeRenderWitness {now};witness.attach();witness.begin(zero);witness.requested(1)
        witness.ready(1);witness.frame(false);now=1_000_000;witness.frame(true)
        NativeTileOperation.entries.forEach(witness::tile)
        assertTrue(witness.snapshot(now,zero)!!.tileEvents.values.all {it==1L})
        witness.failure();witness.end()
        witness.frame(true);witness.tile(NativeTileOperation.Error);witness.failure()
        assertNull(witness.snapshot(now,zero))
        witness.begin(zero)
        val fresh=witness.snapshot(now,zero)!!
        assertEquals(0L,fresh.observedMs);assertEquals(0L,fresh.frames);assertEquals(0L,fresh.failures)
        assertEquals(NativeFrameIntervals(),fresh.intervals);assertTrue(fresh.tileEvents.values.all {it==0L})
        assertNull(fresh.styleReadyMs);assertNull(fresh.firstFrameMs);assertNull(fresh.firstFullFrameMs)
        assertNull(fresh.firstTileLoadedMs);assertNull(fresh.styleToFirstFullFrameMs)
    }
    @Test fun intervalStorageIsConstantSizeAndTotalsSaturateWithoutOverflow() {
        var intervals=NativeFrameIntervals()
        repeat(100_000) {intervals=intervals.add(it.toLong())}
        assertEquals(100_000L,intervals.count);assertEquals(0L,intervals.minNanos)
        assertEquals(99_999L,intervals.maxNanos);assertFalse(intervals.saturated)
        val saturated=NativeFrameIntervals(Long.MAX_VALUE,Long.MAX_VALUE,0,Long.MAX_VALUE).add(1)
        assertEquals(Long.MAX_VALUE,saturated.count);assertEquals(Long.MAX_VALUE,saturated.totalNanos)
        assertTrue(saturated.saturated);assertEquals(saturated,saturated.add(-1))
        assertEquals(Long.MAX_VALUE,nativeRenderAdd(Long.MAX_VALUE,1))
    }
}
