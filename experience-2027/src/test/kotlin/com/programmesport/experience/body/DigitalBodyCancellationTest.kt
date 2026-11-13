package com.programmesport.experience.body

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.copilot.SelfWorld
import java.time.*
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test

/** Real production scene scans; bounded synthetic lazy lists count source visits, not time/RAM. */
class DigitalBodyCancellationTest {
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val anatomy=AnatomyV2.default.exercises
    private val exercise=anatomy.exerciseIds.sorted().first {anatomy[it]!!.muscles.isNotEmpty()}
    private val row=SetResult("SYNTHETIC-set","SYNTHETIC-step",exercise,Block.MAIN,1,now,
        Load(LoadKind.BAR_TOTAL,40.0,tare=20.0),reps=8)
    private val plan=Plan("SYNTHETIC-plan","SYNTHETIC session","strength",emptyList())
    private val pain=Pain("SYNTHETIC-pain",anatomy[exercise]!!.muscles.keys.first().value,"gauche",2,now,"SYNTHETIC",emptySet())
    private val window=BodyWindow.ending(BodySpan.WEEK,LocalDate.of(2026,11,13),null)
    private class Counted<T>(override val size:Int,private val value:T):AbstractList<T>() {
        val visits=AtomicInteger()
        override fun get(index:Int):T {require(index in 0 until size);visits.incrementAndGet();return value}
    }
    private fun world(rows:List<SetResult> = emptyList(),pains:List<Pain> = emptyList())=SelfWorld(
        sessions=listOf(Session("SYNTHETIC-session",plan,now,null,actual=rows,finished=now)),
        pains=pains,anatomy=anatomy,now=now,zone=ZoneOffset.UTC)
    private fun cancelled(block:()->Unit) {
        try {block();fail("A retired calculation must not return a scene")}
        catch(_:CancellationException) { }
    }

    @Test fun largeSetScansStopDuringEveryJournalLayerInsteadOfFinishingTheOldSource() {
        for(layer in listOf(BodyLayer.LOAD,BodyLayer.MOBILITY,BodyLayer.LOADS)) {
            val rows=Counted(525_600,row);val checks=AtomicInteger()
            cancelled {DigitalBody.scene(world(rows),layer,window,true) {
                if(checks.incrementAndGet()==17)throw CancellationException("SYNTHETIC-owner-retired")
            }}
            assertEquals(17,checks.get());assertTrue("Source visits bounded for $layer",rows.visits.get() in 1..32)
        }
    }
    @Test fun painScanAlsoStopsBeforeReadingTheWholeRetiredSource() {
        val pains=Counted(100_000,pain);val checks=AtomicInteger()
        cancelled {DigitalBody.scene(world(pains=pains),BodyLayer.PAIN,window,false) {
            if(checks.incrementAndGet()==17)throw CancellationException("SYNTHETIC-owner-retired")
        }}
        assertEquals(17,checks.get());assertTrue(pains.visits.get() in 1..32)
    }
    @Test fun cancellationBeforeReadingAlsoRejectsTheMissingAtlasFallback() {
        var checks=0
        cancelled {DigitalBody.scene(SelfWorld(now=now,zone=ZoneOffset.UTC),BodyLayer.LOAD,window,false) {
            checks++;throw CancellationException("SYNTHETIC-retired-before-read")
        }}
        assertEquals(1,checks)
    }
    @Test fun cooperativeAndLegacyApisReturnExactlyTheSameSceneForEveryLayer() {
        val w=world(listOf(row,row.copy(id="SYNTHETIC-previous",at=now-8*86_400_000L),
            row.copy(id="SYNTHETIC-unloaded",load=Load(LoadKind.BODYWEIGHT))),listOf(pain))
        for(layer in BodyLayer.entries.filterNot {it==BodyLayer.DEMANDS}) {
            var checks=0
            assertEquals(DigitalBody.scene(w,layer,window,true),DigitalBody.scene(w,layer,window,true) {checks++})
            assertTrue(checks>1)
        }
    }
    @Test fun aRetiredConcurrentOwnerStopsWhileAFreshSourceRemainsReadable() {
        val rows=Counted(525_600,row);val retired=AtomicBoolean(false)
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val outcome=AtomicReference<Throwable?>();val published=AtomicBoolean(false)
        val worker=Thread {
            try {
                DigitalBody.scene(world(rows),BodyLayer.LOAD,window,true) {
                    if(rows.visits.get()==8) {entered.countDown();check(release.await(10,TimeUnit.SECONDS))}
                    if(retired.get())throw CancellationException("SYNTHETIC-source-retired")
                }
                published.set(true)
            } catch(error:Throwable) {outcome.set(error)}
        }
        worker.start()
        try {
            assertTrue(entered.await(10,TimeUnit.SECONDS));retired.set(true)
            val fresh=DigitalBody.scene(world(),BodyLayer.LOAD,window,false) {}
            assertTrue(fresh.readings.isEmpty());release.countDown();worker.join(10_000)
            assertFalse(worker.isAlive);assertTrue(outcome.get() is CancellationException)
            assertFalse(published.get());assertEquals(8,rows.visits.get())
        } finally {retired.set(true);release.countDown();worker.join(10_000)}
    }
    @Test fun cancellationIsCheckedAgainBeforeReturningACompleteScene() {
        val empty=world();var seen=0
        DigitalBody.scene(empty,BodyLayer.LOAD,window,false) {seen++}
        var checks=0
        cancelled {DigitalBody.scene(empty,BodyLayer.LOAD,window,false) {
            if(++checks==seen)throw CancellationException("SYNTHETIC-final-publication-retired")
        }}
        assertEquals(seen,checks)
    }
}
