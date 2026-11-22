package com.programmesport.adaptive

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.annotation.SQLiteMode

class BenchmarkHealthConcurrencyApplication:TestSportApplication() {
    val gate=PendingBenchmarkHealthGateway()
    override fun createBenchmarkHealthGateway():BenchmarkHealthGateway=gate
}

/** Only the asynchronous source boundary is controlled; AppModel, reducer and Room remain real. */
class PendingBenchmarkHealthGateway:BenchmarkHealthGateway {
    val entered=CompletableDeferred<BenchmarkRun>()
    val reply=CompletableDeferred<BenchmarkHealthReading>()
    val calls=AtomicInteger(0)
    override suspend fun read(run:BenchmarkRun):BenchmarkHealthReading {
        calls.incrementAndGet()
        if(run.result!=null)return BenchmarkHealthMeasures.assess(run,emptyList(),emptyList())
        entered.complete(run)
        return reply.await()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=BenchmarkHealthConcurrencyApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class BenchmarkHealthConfirmationConcurrencyTest {
    @get:Rule val restoreOwner=RestoreBackupOwnerRule()
    private val epoch=1_800_000_000_000L
    private fun clock(offset:Long)=BenchmarkClock(epoch+offset,10_000+offset,"SYNTHETIC-boot")
    private fun await(label:String,condition:()->Boolean) {
        val deadline=System.nanoTime()+10_000_000_000L
        while(!condition() && System.nanoTime()<deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(label,condition())
    }
    private class Fixture(val vm:AppModel,val store:ViewModelStore,val gate:PendingBenchmarkHealthGateway,val review:BenchmarkRun,val proposal:BenchmarkHealthProposal,val database:LocalDatabase):AutoCloseable {
        override fun close() {try {store.clear()} finally {database.close()}}
    }
    private fun fixture():Fixture {
        val app=ApplicationProvider.getApplicationContext<BenchmarkHealthConcurrencyApplication>()
        val repo=app.repo
        restoreOwner.attach(app.fixtureJournalDatabase)
        val review=runBlocking(Dispatchers.IO) {
            val protocol=ContentPack.load().tests.single {it.id=="cooper_720"}
            val course=BenchmarkCourse("track",true,true,360,420)
            val initial=BenchmarkRun("concurrent-hc",protocol,BenchmarkConditions("SYNTHETIC piste",warmupDose=1,course=course),
                epoch,BenchmarkPlanning.warmup(protocol,1,course),"reference",warmupClock=clock(0))
            repo.startBenchmark(initial,repo.current().map {it.id}.toSet())
            initial.warmup.forEachIndexed {index,step->
                apply(repo,BenchmarkAction("warmup-$index",initial.id,BenchmarkActionKind.WARMUP_DONE,clock((index+1)*70_000L),
                    BenchmarkWarmupFact(step.id,epoch+(index+1)*70_000L,step.reps,step.seconds,true,step.distanceM)))
            }
            apply(repo,BenchmarkAction("begin",initial.id,BenchmarkActionKind.BEGIN,clock(960_000)))
            apply(repo,BenchmarkAction("stop",initial.id,BenchmarkActionKind.STOP,clock(1_680_000)))
            Snapshot(repo.current(),true).benchmarks.single()
        }
        assertTrue(BenchmarkReducer.valid(review))
        val window=checkNotNull(BenchmarkHealthMeasures.window(review))
        val proposal=checkNotNull(BenchmarkHealthMeasures.assess(review,
            listOf(BenchmarkHealthSession("source-session","com.synthetic.samsung",window.from,window.until,true)),
            listOf(BenchmarkHealthDistance("source-distance","com.synthetic.samsung",window.from,window.until,2500.0))).proposal)
        val vm=AppModel(app)
        val store=ViewModelStore().also {it.put("test-model",vm)}
        await("Real AppModel journal loaded") {vm.state.value.loaded}
        vm.message.value=null
        return Fixture(vm,store,app.gate,review,proposal,app.fixtureJournalDatabase)
    }
    private suspend fun apply(repo:Repository,action:BenchmarkAction)=repo.actBenchmark(action,repo.current().map {it.id}.toSet())
    private suspend fun saveThenCorrect(repo:Repository,id:String) {
        apply(repo,BenchmarkAction("manual-save",id,BenchmarkActionKind.SAVE,clock(1_690_000),
            value=2400.0,seconds=720.0,rpe=5.0,respected=true))
        apply(repo,BenchmarkAction("manual-correct",id,BenchmarkActionKind.CORRECT,clock(1_700_000),
            value=2450.0,seconds=720.0,rpe=5.0,respected=true,correctionReason="Correction manuelle confirmée"))
    }
    private fun denyMessage(vm:AppModel)=vm.message.value?.startsWith("Les mesures ou leur autorisation ont changé.")==true
    private fun assertManualUnchanged(repo:Repository,expected:List<Entry>)=runBlocking(Dispatchers.IO) {
        assertEquals(expected,repo.backup().entries)
        val current=Snapshot(repo.current(),true)
        assertEquals(2450.0,current.benchmarks.single().result!!.value,0.0)
        assertEquals(2450.0,current.tests.single().value,0.0)
        assertEquals(listOf("Correction manuelle confirmée"),current.benchmarks.single().corrections)
        assertEquals(1,current.activities.size)
        assertEquals(1,repo.current().count {it.kind=="benchmark"})
        assertEquals(1,repo.current().count {it.kind=="test"})
    }

    @Test fun revokedAccessWhileAppModelRevalidatesCannotScheduleAnySave() {
        fixture().use {f->
            val before=runBlocking(Dispatchers.IO) {f.vm.repo.backup().entries}
            val accepted=AtomicInteger(0)
            f.vm.confirmBenchmarkHealth(f.review.id,f.proposal) {
                accepted.incrementAndGet()
                f.vm.benchmarkAction(f.review.id,BenchmarkActionKind.SAVE,value=2500.0,seconds=720.0)
            }
            await("AppModel reached suspended health read") {f.gate.entered.isCompleted}
            assertFalse(f.vm.busy.value)
            assertEquals(before,runBlocking(Dispatchers.IO) {f.vm.repo.backup().entries})
            f.gate.reply.complete(BenchmarkHealthReading(BenchmarkHealthState.ACCESS_REQUIRED,"SYNTHETIC grant revoked"))
            await("AppModel rejected revoked-source proposal") {denyMessage(f.vm)}
            assertEquals(0,accepted.get())
            assertEquals(before,runBlocking(Dispatchers.IO) {f.vm.repo.backup().entries})
            assertNull(runBlocking(Dispatchers.IO) {Snapshot(f.vm.repo.current(),true).benchmarks.single().result})
        }
    }

    @Test fun manualSaveAndCorrectionDuringReadAlsoProtectAnAlreadySavedResult() {
        fixture().use {f->
            val accepted=AtomicInteger(0)
            val saveOld={accepted.incrementAndGet();f.vm.benchmarkAction(f.review.id,BenchmarkActionKind.SAVE,value=2500.0,seconds=720.0)}
            f.vm.confirmBenchmarkHealth(f.review.id,f.proposal,saveOld)
            await("AppModel reached suspended read") {f.gate.entered.isCompleted}
            val corrected=runBlocking(Dispatchers.IO) {
                saveThenCorrect(f.vm.repo,f.review.id)
                f.vm.repo.backup().entries
            }
            f.gate.reply.complete(BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"SYNTHETIC measures",f.proposal))
            await("Concurrent canonical correction invalidates prior attempt") {denyMessage(f.vm)}
            assertEquals(0,accepted.get())
            assertManualUnchanged(f.vm.repo,corrected)
            // The real gateway's finished-run contract is PRESERVED/null, not a forged stale proposal.
            f.vm.message.value=null
            f.vm.confirmBenchmarkHealth(f.review.id,f.proposal,saveOld)
            await("Already saved result refused") {f.gate.calls.get()==2 && denyMessage(f.vm)}
            assertEquals(0,accepted.get())
            assertManualUnchanged(f.vm.repo,corrected)
        }
    }

    @Test fun manualCommitAfterRevalidationBeforeActualAppModelSaveCannotBeOverwritten() {
        fixture().use {f->
            val accepted=AtomicInteger(0)
            val corrected=AtomicReference<List<Entry>?>()
            val boundaryFailure=AtomicReference<Throwable?>()
            f.vm.confirmBenchmarkHealth(f.review.id,f.proposal) {
                accepted.incrementAndGet()
                try {
                    // Order a genuine competing journal commit in the current==attempt -> SAVE gap.
                    // The next call executes the real AppModel's fresh snapshot/reducer/CAS path.
                    corrected.set(runBlocking(Dispatchers.IO) {
                        saveThenCorrect(f.vm.repo,f.review.id)
                        f.vm.repo.backup().entries
                    })
                    check(!f.vm.busy.value)
                    f.vm.message.value=null
                    f.vm.benchmarkAction(f.review.id,BenchmarkActionKind.SAVE,value=2500.0,seconds=720.0)
                } catch(error:Throwable) {boundaryFailure.set(error)}
            }
            await("AppModel reached suspended read") {f.gate.entered.isCompleted}
            f.gate.reply.complete(BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"SYNTHETIC measures",f.proposal))
            await("Actual AppModel SAVE finished or boundary failed") {
                boundaryFailure.get()!=null || (accepted.get()==1 && corrected.get()!=null && !f.vm.busy.value && f.vm.message.value!=null)
            }
            assertNull(boundaryFailure.get())
            assertEquals(1,accepted.get())
            assertEquals("L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer.",f.vm.message.value)
            assertManualUnchanged(f.vm.repo,checkNotNull(corrected.get()))
        }
    }
}
