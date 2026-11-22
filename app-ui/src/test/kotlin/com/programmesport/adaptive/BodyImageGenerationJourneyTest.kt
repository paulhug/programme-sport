package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Software callback ownership only; this is never a hardware timing visa. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class BodyImageGenerationJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun anOldDrawFunctionCannotReportIntoAnEqualButDistinctSourceOrANewComposition() {
        val first=SelfWorld(now=1_800_000_000_000L,zone=ZoneId.of("UTC"))
        var source by mutableStateOf(first,referentialEqualityPolicy())
        var epoch by mutableIntStateOf(0)
        val draw=AtomicReference<(Long,Long)->Unit>()
        val frames=CopyOnWriteArrayList<Pair<SelfWorld,BodyImageFrame>>()
        compose.setContent {CompositionLocalProvider(LocalBodyImageSoftwareWitness provides true) {key(epoch) {
            val captured=source
            val callback=rememberBodyImageCommit(BodySourceOwner(captured),true,true,false) {frames+=captured to it}
            SideEffect {draw.set(callback)}
        }}}
        compose.waitForIdle()
        val retired=draw.get();val next=first.copy()
        assertEquals(first,next);assertNotSame(first,next)
        compose.runOnIdle {source=next}
        compose.runOnIdle {retired(1_000,1_007)}
        compose.waitForIdle();assertTrue(frames.isEmpty())
        compose.runOnIdle {draw.get()(2_000,2_007)}
        compose.awaitOrDump("current source software commit") {frames.size==1}
        assertSame(next,frames.single().first)
        assertEquals(7L,frames.single().second.drawFinishedNs-frames.single().second.drawStartedNs)
        assertFalse(frames.single().second.hardwareCommitted)
        val retiredEpoch=draw.get()
        compose.runOnIdle {epoch++}
        compose.runOnIdle {retiredEpoch(3_000,3_007)}
        compose.waitForIdle();assertEquals(1,frames.size)
        compose.runOnIdle {draw.get()(4_000,4_007)}
        compose.awaitOrDump("fresh composition software commit") {frames.size==2}
    }
}
