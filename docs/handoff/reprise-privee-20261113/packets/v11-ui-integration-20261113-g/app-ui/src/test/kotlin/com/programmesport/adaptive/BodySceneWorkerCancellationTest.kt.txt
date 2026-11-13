package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exact production worker and real coroutine owners; synthetic data, SDK CI only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class BodySceneWorkerCancellationTest {
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val anatomy=AnatomyV2.default.exercises
    private val exercise=anatomy.exerciseIds.sorted().first {anatomy[it]!!.muscles.isNotEmpty()}
    private val row=SetResult("SYNTHETIC-set","SYNTHETIC-step",exercise,Block.MAIN,1,now,Load(LoadKind.BAR_TOTAL,40.0,tare=20.0),reps=8)
    private val plan=Plan("SYNTHETIC-plan","SYNTHETIC session","strength",emptyList())
    private val window=BodyWindow.ending(BodySpan.WEEK,LocalDate.of(2026,11,13),null)
    private inner class Source:AbstractList<SetResult>() {
        override val size=525_600
        val reads=AtomicInteger();val entered=CountDownLatch(1);val release=CountDownLatch(1)
        override fun get(index:Int):SetResult {
            require(index in 0 until size)
            if(reads.incrementAndGet()==8) {entered.countDown();check(release.await(15,TimeUnit.SECONDS))}
            return row
        }
        fun world()=SelfWorld(sessions=listOf(Session("SYNTHETIC-session",plan,now,null,actual=this,finished=now)),
            anatomy=anatomy,now=now,zone=ZoneOffset.UTC)
    }
    private suspend fun waitFor(source:Source)=withTimeout(10_000) {while(source.entered.count!=0L)delay(5)}
    private suspend fun rejected(work:Deferred<*>) {
        try {work.await();fail("Retired worker returned a scene")}
        catch(_:CancellationException) { }
    }

    @Test fun cancellingTheActualWorkerStopsAllSetLayersAtTheNextOwnerCheck()=runBlocking<Unit> {
        for(layer in listOf(BodyLayer.LOAD,BodyLayer.MOBILITY,BodyLayer.LOADS)) {
            val source=Source()
            val work=async(Dispatchers.Default) {readBodyScene(source.world(),layer,window,true)}
            try {
                waitFor(source);work.cancel();source.release.countDown();rejected(work);work.join()
                assertEquals("The old full source was not scanned: $layer",8,source.reads.get())
            } finally {work.cancel();source.release.countDown();work.join()}
        }
    }
    @Test fun retiringTheScreenParentStopsItsWorkWithoutCancellingTheNextScreensSource()=runBlocking<Unit> {
        val source=Source();val parent=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val work=parent.async {readBodyScene(source.world(),BodyLayer.LOAD,window,true)}
        try {
            waitFor(source);parent.cancel()
            val fresh=withContext(Dispatchers.Default) {readBodyScene(SelfWorld(anatomy=anatomy,now=now,zone=ZoneOffset.UTC),BodyLayer.LOAD,window,false)}
            assertTrue(fresh.readings.isEmpty());source.release.countDown();rejected(work);work.join()
            assertEquals(8,source.reads.get())
        } finally {parent.cancel();source.release.countDown();work.join()}
    }
    @Test fun sourceReplacementCannotPublishTheOldSceneAndCurrentOwnerCanComplete()=runBlocking<Unit> {
        val source=Source();val published=AtomicInteger()
        val old=async(Dispatchers.Default) {
            readBodyScene(source.world(),BodyLayer.LOADS,window,true).also {published.incrementAndGet()}
        }
        try {
            waitFor(source);old.cancel();source.release.countDown();rejected(old);old.join()
            assertEquals(0,published.get());assertEquals(8,source.reads.get())
            val current=async(Dispatchers.Default) {
                readBodyScene(SelfWorld(anatomy=anatomy,now=now,zone=ZoneOffset.UTC),BodyLayer.LOADS,window,false)
                    .also {published.incrementAndGet()}
            }.await()
            assertTrue(current.readings.isEmpty());assertEquals(1,published.get())
        } finally {old.cancel();source.release.countDown();old.join()}
    }
    @Test fun alreadyCancelledAdmissionCannotReadAnySourceRow()=runBlocking<Unit> {
        val source=Source();val retired=Job().also {it.cancel()}
        try {
            try {withContext(retired+Dispatchers.Default) {readBodyScene(source.world(),BodyLayer.LOAD,window,false)};fail("Cancelled admission")}
            catch(_:CancellationException) { }
            assertEquals(0,source.reads.get())
        } finally {source.release.countDown()}
    }
}
