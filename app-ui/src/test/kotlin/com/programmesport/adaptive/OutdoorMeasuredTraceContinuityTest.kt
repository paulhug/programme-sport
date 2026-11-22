package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.outing.*
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real UI read binding/runtime/journal with synthetic fixes. No provider/service or renderer is constructed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorMeasuredTraceContinuityTest {
    @get:Rule val compose=createComposeRule()
    private class Journal:OutingPersistence {
        private val frames=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {frames.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=frames[id]?.toList().orEmpty()
        override fun ids()=frames.keys.toList()
        override fun delete(id:String)=false
    }
    private var now=Instant.parse("2026-11-13T10:00:00Z")
    private val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}
    private fun start():String=compose.repositoryFixture {
        runtime.start(OutdoorKind.RUN,"Synthetic trace",null,null,true,true)
        runtime.state.value.metadata!!.id
    }
    private fun fix(latitude:Double,accuracy:Double=5.0) {compose.repositoryFixture {
        now=now.plusSeconds(10);runtime.accept(latitude,6.0,now,accuracy,null)
    }}
    private fun await(label:String,condition:()->Boolean)=compose.awaitOrDump(label,20_000,condition)

    @Test fun refusedFixUpdatesExclusionsWithoutAnAcceptedPointAndKeepsTheExactRawJournalAndDistance() {
        val id=start();fix(45.0);fix(45.0001)
        var seen:MeasuredTrace.Reading?=null
        compose.setContent {
            val view by runtime.state.collectAsStateWithLifecycle()
            val reading=rememberOutdoorMeasuredTrace(runtime,id,view)
            SideEffect {seen=reading}
            Text(reading?.noticeFr ?: "Reading current source")
        }
        await("first measured line"){seen?.status==MeasuredTrace.Status.DRAWN}
        val distance=seen!!.drawnLengthM
        fix(46.0,500.0)
        assertEquals(2,runtime.state.value.samples)
        assertEquals(1,runtime.state.value.rejected)
        await("excluded raw sample becomes visible"){seen?.excluded==1}
        assertEquals(distance,seen!!.drawnLengthM)
        assertEquals(id,seen!!.outingId)
        assertEquals(3,compose.repositoryFixture {runtime.store.readJournal(id).size})
        assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        compose.repositoryFixture {runtime.finish()}
    }

    @Test fun viewingHistoricalTraceDoesNotReloadItOnLiveGpsAndAnActualResumeRefreshesTheSource() {
        val historical=start();fix(45.0);fix(45.0001);compose.repositoryFixture {runtime.finish()}
        val active=start()
        val owner=object:LifecycleOwner {
            val registry=LifecycleRegistry(this)
            override val lifecycle:Lifecycle get()=registry
        }
        owner.registry.currentState=Lifecycle.State.RESUMED
        val reads=AtomicInteger();var seen:MeasuredTrace.Reading?=null
        compose.setContent {CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            val view by runtime.state.collectAsStateWithLifecycle()
            val reading=rememberOutdoorMeasuredTrace(runtime,historical,view) {id->reads.incrementAndGet();runtime.measuredReading(id)}
            SideEffect {seen=reading};Text(reading?.outingId ?: "Reading")
        }}
        await("historical trace source"){seen?.outingId==historical}
        val before=reads.get()
        fix(45.01);fix(45.0101)
        compose.waitForIdle()
        assertEquals(before,reads.get())
        assertEquals(historical,seen!!.outingId)
        compose.runOnIdle {
            // Pause/resume may coalesce before a Compose frame; the explicit revision must survive it.
            owner.registry.currentState=Lifecycle.State.STARTED
            owner.registry.currentState=Lifecycle.State.RESUMED
        }
        await("visible resume rereads current history"){reads.get()>before && seen?.outingId==historical}
        assertEquals(active,runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        assertEquals(2,runtime.state.value.samples)
        compose.repositoryFixture {runtime.finish()}
    }

    @Test fun anOldCancelledReadCannotReplaceTheExplicitHistoricalSourceAfterTheHostChanges() {
        val historical=start();fix(45.0);fix(45.0001);compose.repositoryFixture {runtime.finish()}
        val active=start();fix(45.01)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        var requested by mutableStateOf(active)
        var seen:MeasuredTrace.Reading?=null
        compose.setContent {
            val view by runtime.state.collectAsStateWithLifecycle()
            val reading=rememberOutdoorMeasuredTrace(runtime,requested,view) {id->
                if(id==active)withContext(NonCancellable) {entered.complete(Unit);release.await()}
                runtime.measuredReading(id)
            }
            SideEffect {seen=reading};Text(reading?.outingId ?: "Reading")
        }
        try {
            await("old source read entered"){entered.isCompleted}
            compose.runOnIdle {requested=historical}
            await("new source shown"){seen?.outingId==historical}
            compose.runOnIdle {release.complete(Unit)}
            compose.waitForIdle()
            assertEquals(historical,seen!!.outingId)
            assertNotEquals(MeasuredTrace.Status.UNREADABLE,seen!!.status)
            assertEquals(active,runtime.state.value.metadata!!.id)
            assertEquals(1,runtime.state.value.samples)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
        } finally {release.complete(Unit);compose.repositoryFixture {runtime.finish()}}
    }
}
