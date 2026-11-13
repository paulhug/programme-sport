package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Real engines; a controlled non-cooperative kernel proves late generations cannot publish. */
class TrajectorySimulationControllerTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-02T08:00:00Z").toEpochMilli()
    private fun snapshot(revision:Int=1,zone:String="Europe/Paris",activities:Int=0):SportJournalSnapshot {
        val settings=Settings(timeZoneId=zone,coachMaxMinutes=60,easyPace=390)
        val entries=buildList {
            add(Entry("settings-$revision","preferences","settings",now,now,zone,Codec.json.encodeToString(settings)))
            repeat(activities) {i->
                val a=Activity("synthetic-$i","run",now-(i+1L)*60_000,zone,1800,
                    sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=now-(i+1L)*60_000)))
                add(Entry("act-$i","synthetic-$i","activity",a.at,now,zone,Codec.json.encodeToString(a)))
            }
        }
        return SportJournalSnapshot.fromCurrent(pack,entries)
    }
    private suspend fun await(check:()->Boolean)=withTimeout(15_000) {while(!check())delay(10)}
    private fun fixture(test:suspend Fixture.()->Unit)=runBlocking {
        val ui=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val scope=CoroutineScope(SupervisorJob()+ui)
        val f=Fixture(ui,scope)
        try {f.test()} finally {f.releases.forEach {it.complete(Unit)};scope.cancel();ui.close()}
    }
    private inner class Fixture(val ui:CoroutineDispatcher,val scope:CoroutineScope) {
        val releases=mutableListOf<CompletableDeferred<Unit>>()
        val facts=AtomicReference(snapshot())
        val updates=MutableStateFlow(facts.get())
        val time=AtomicLong(now)
        suspend fun controller(stream:Flow<SportJournalSnapshot> = updates,calc:suspend (SportJournalSnapshot,List<TrajectoryHypothesis>,Int,Long)->SimulationReport={s,h,d,n->TrajectoryBinding.simulate(pack,s,n,h,d)}) = withContext(ui) {
            TrajectorySimulationController(scope,pack,{facts.get()},stream,time::get,calc)
        }
        suspend fun act(block:()->Unit)=withContext(ui) {block()}
    }
    @Test fun directEngineEqualitySharedSelectionAndCacheHaveNoAdditionalKernelCalls()=fixture {
        val calls=AtomicInteger()
        val c=controller {s,h,d,n->calls.incrementAndGet();TrajectoryBinding.simulate(pack,s,n,h,d)}
        val hypotheses=listOf(UnchangedHypothesis("same","Sans changement"),SessionBudgetHypothesis("short","30 min",30),WithoutEquipmentHypothesis("none","Sans matériel"))
        val before=facts.get().entries.toList()
        act {c.submit(hypotheses,400)}
        await {c.state.value.reading!=null}
        val reading=c.state.value.reading!!
        assertEquals(SimulationRequest(TrajectoryBinding.facts(facts.get()),hypotheses,now,400),reading.request)
        assertEquals(TrajectorySimulator.simulate(pack,SimulationRequest(TrajectoryBinding.facts(facts.get()),hypotheses,now,400)),reading.report)
        repeat(20) {act {c.choose(if(it%2==0)"short" else "none")}}
        assertEquals(1,calls.get());assertEquals("none",c.state.value.selectedId)
        act {c.submit(hypotheses,400)};await {!c.state.value.loading}
        assertSame(reading,c.state.value.reading);assertEquals(1,calls.get())
        assertEquals(before,facts.get().entries)
        assertEquals(3,reading.comparisons.size)
    }
    @Test fun aFactChangedDuringANonCooperativeCalculationCannotPublishItsOldResult()=fixture {
        val began=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>().also {releases+=it};val ended=CompletableDeferred<Unit>()
        val c=controller {s,h,d,n->withContext(NonCancellable) {
            began.complete(Unit);release.await()
            TrajectoryBinding.simulate(pack,s,n,h,d).also {ended.complete(Unit)}
        }}
        act {c.submit(listOf(UnchangedHypothesis()),400)};withTimeout(15_000){began.await()}
        val fresh=snapshot(2);facts.set(fresh);updates.value=fresh
        await {!c.state.value.loading && c.state.value.reading==null}
        release.complete(Unit);withTimeout(15_000){ended.await()};delay(100)
        assertNull(c.state.value.reading);assertNull(c.result.value)
        assertTrue(c.hypotheses.value.isEmpty())
        assertTrue(c.state.value.message!!.contains("journal"))
    }
    @Test fun repeatedRequestsCoalesceAndDifferentRequestsSerializeInsteadOfRunningTwoKernels()=fixture {
        val calls=AtomicInteger();val active=AtomicInteger();val peak=AtomicInteger()
        val began=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>().also {releases+=it}
        val c=controller {s,h,d,n->withContext(NonCancellable) {
            val k=calls.incrementAndGet();peak.updateAndGet {maxOf(it,active.incrementAndGet())}
            if(k==1){began.complete(Unit);release.await()}
            try {TrajectoryBinding.simulate(pack,s,n,h,d)}finally {active.decrementAndGet()}
        }}
        val first=listOf(SessionBudgetHypothesis("a","A",30));val second=listOf(SessionBudgetHypothesis("b","B",45))
        act {c.submit(first,400);c.submit(first,400)};withTimeout(15_000){began.await()}
        act {c.submit(second,400)};release.complete(Unit)
        await {c.state.value.reading?.report?.arms?.singleOrNull()?.hypothesisId=="b"}
        assertEquals(2,calls.get());assertEquals(1,peak.get())
    }
    @Test fun anExpiredReadingIsHiddenEvenBeforeTheUiClockRefreshAndCanBeExplicitlyRefreshed()=fixture {
        val c=controller()
        act {c.submit(listOf(UnchangedHypothesis()),400)};await {c.state.value.reading!=null}
        time.addAndGet(2*86400000L)
        assertNull(c.current(facts.get(),now))
        act {c.refresh()};await {c.state.value.reading?.report?.now==time.get()}
        assertNotNull(c.current(facts.get(),time.get()))
    }
    @Test fun aNewJournalOrZoneDropsTheReportCachedArmsAndPersonalHypotheses()=fixture {
        val c=controller()
        act {c.submit(listOf(SessionBudgetHypothesis("private","SYNTHETIC intent",30)),400)};await {c.state.value.reading!=null}
        val fresh=snapshot(2,"America/New_York");facts.set(fresh);updates.value=fresh
        await {c.state.value.reading==null}
        assertNull(c.result.value);assertTrue(c.hypotheses.value.isEmpty())
        assertNull(c.current(fresh,now))
    }
    @Test fun aLateFirstSnapshotStillInvalidatesAnAlreadyPublishedReading()=fixture {
        val delayed=MutableSharedFlow<SportJournalSnapshot>(extraBufferCapacity=1)
        val c=controller(delayed)
        act {c.submit(listOf(UnchangedHypothesis()),400)};await {c.state.value.reading!=null}
        val fresh=snapshot(2);facts.set(fresh);delayed.emit(fresh)
        await {c.state.value.reading==null}
        assertNull(c.result.value);assertTrue(c.hypotheses.value.isEmpty())
    }
    @Test fun anOversizedInputIsRefusedInFullBeforeCallingAnEngine()=fixture {
        val calls=AtomicInteger();facts.set(snapshot(activities=10_001));updates.value=facts.get()
        val c=controller {s,h,d,n->calls.incrementAndGet();TrajectoryBinding.simulate(pack,s,n,h,d)}
        act {c.submit(listOf(UnchangedHypothesis()),400)}
        await {!c.state.value.loading && c.state.value.message!=null}
        assertEquals(0,calls.get());assertNull(c.result.value)
        assertTrue(c.state.value.message!!.contains("10 000"))
    }
}
