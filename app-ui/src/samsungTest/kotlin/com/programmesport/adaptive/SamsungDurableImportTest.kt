package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.error.ErrorCode
import com.samsung.android.sdk.health.data.error.HealthDataException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungDurableImportTest {
    @Test fun aRequestedPeriodBeyondTenYearsKeepsEveryDayInSdkSizedWindows() {
        val start = LocalDate.parse("2014-01-01")
        val end = LocalDate.parse("2026-11-09")
        // The real public request currently rejects this valid user period before any SDK call.
        val choice = SamsungImportChoice(start.toString(), end.toString(), "Europe/Paris", listOf("RECORD:HEART_RATE"))
        val tasks = choice.tasks()
        assertTrue(tasks.isNotEmpty())
        var next = start
        for (task in tasks) {
            val from = LocalDate.parse(task.spec.getValue("from").jsonPrimitive.content)
            val until = LocalDate.parse(task.spec.getValue("until").jsonPrimitive.content)
            assertEquals("No gap, no overlap and no omitted year", next, from)
            assertTrue(ChronoUnit.DAYS.between(from, until) in 1..28)
            next = until
        }
        assertEquals(end, next)
        assertFalse(choice.automatic)
        assertFalse(choice.route)
    }
    private data class Work(val token:String,val step:Int,val due:Instant)
    private class Fixture:AutoCloseable {
        val db=SyntheticHealthDatabase()
        var clock=Instant.parse("2026-11-09T12:00:00Z")
        val queue=mutableListOf<Work>()
        val reads=mutableListOf<Pair<String,Long>>()
        var choice=EpisodeFixtures.choice().copy(families=listOf("RECORD:EXERCISE","RECORD:HEART_RATE"))
        val transport=SyntheticSamsungTransport()
        var failFamily:String?=null
        var failures=0
        var pages=1
        var schedulerFailure=false
        var beforePage:suspend(HealthImportTask,ArchiveCursor)->Unit={_,_->}
        val factory:(HealthDataStore,SamsungReadTransport)->SamsungDataImport={data,source->
            SamsungDataImport(data,source) {task,_->
                val family=data.samsungTaskFamily(task)
                val required=if(task.parent==null)SamsungReadPlan.decode(task.spec).permissions()
                    else SamsungReadPlan("RECORD:SLEEP",choice.from,LocalDate.parse(choice.from).plusDays(1).toString(),choice.zone).permissions()+
                        SamsungReadPlan("RECORD:"+task.spec.getValue("child").jsonPrimitive.content,choice.from,LocalDate.parse(choice.from).plusDays(1).toString(),choice.zone).permissions()
                object:ArchiveGateway {
                    override suspend fun canRead(stream:String)=source.granted(required).containsAll(required)
                    override suspend fun page(cursor:ArchiveCursor):ArchiveBatch {
                        reads+=family to cursor.page
                        beforePage(task,cursor)
                        if(family==failFamily && failures-->0)throw HealthDataException(ErrorCode.ERR_CONNECTION_FAIL,"SYNTHETIC_PRIVATE_SOURCE")
                        val first=Instant.parse(task.spec.getValue("from").jsonPrimitive.content+"T00:00:00Z")
                        val type=when {
                            task.parent!=null -> "BloodOxygenType"
                            family=="RECORD:SLEEP" -> "SleepType"
                            family.startsWith("TOTAL:") -> "ProviderAggregate"
                            family=="RECORD:EXERCISE" -> "ExerciseType"
                            else -> "HeartRateType"
                        }
                        val key="SYNTHETIC-${task.id}-${cursor.page}"
                        val raw=EpisodeFixtures.record(cursor.page.toInt(),type).copy(key=RecordKey("samsung_direct",type,key),
                            time=MeasureTime(first.plusSeconds(60+cursor.page).toString()))
                        val complete=task.parent!=null || cursor.page+1>=pages
                        return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=if(complete)null else "SYNTHETIC-next",complete=complete),listOf(raw))
                    }
                } to "SYNTHETIC-${task.id}"
            }
        }
        fun machine()=SamsungDurableImport(db.data,transport,{token,step,delay->
            if(schedulerFailure && step>0)throw java.io.IOException("SYNTHETIC scheduler unavailable")
            queue+=Work(token,step,clock.plusMillis(delay))
        },factory,{clock})
        suspend fun next() {
            val work=queue.removeAt(0)
            if(clock<work.due)clock=work.due
            machine().execute(work.token,work.step)
        }
        suspend fun drain() {var left=200;while(queue.isNotEmpty()) {check(left-->0);next()}}
        fun diagnostic():String {
            val ticket=SamsungManualImports.ticket(db.data)
            val tasks=db.data.runs().flatMap {it.tasks}.joinToString {task->
                val fault=task.diagnostic?.fault
                "${task.spec["kind"]?.jsonPrimitive?.content}:${task.result}:${fault?.stage}:${fault?.reason}:${fault?.code}:${fault?.sdkCode}"
            }
            return "SYNTHETIC phase=${ticket?.get("phase")} step=${ticket?.get("step")} selected=${ticket?.get("selected")} reserved=${ticket?.get("reserved")} tasks=$tasks"
        }
        fun records()=db.data.current(Instant.parse(choice.from+"T00:00:00Z"),Instant.parse(choice.until+"T00:00:00Z")).records
        override fun close() {db.helper.close()}
    }

    @Test fun shortAndAnnualImportsCommitEveryWindowAfterReopenWithoutAnyConfirmation()=runBlocking {
        for(days in listOf(1L,7L,90L,365L))Fixture().use {f->
            f.choice=f.choice.copy(from="2025-01-01",until=LocalDate.parse("2025-01-01").plusDays(days).toString(),families=listOf("RECORD:HEART_RATE"))
            f.db.data.setting("auto_choice","SYNTHETIC-existing-auto")
            f.db.data.setting("hc_auto_choice","SYNTHETIC-existing-HC")
            f.machine().startManual(f.choice)
            f.next()
            if(days>28)assertEquals(SamsungManualImportPhase.RUNNING, SamsungManualImports.latest(f.db.data)!!.phase)
            f.db.reopen()
            f.drain()
            assertEquals(f.diagnostic(),SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(((days+27)/28).toInt(),f.records().size)
            assertTrue(f.db.data.runs().filter {HealthImportIdentity.source(it)==HealthImportSource.SAMSUNG_DIRECT}.all {
                it.status==HealthImportStatus.CONFIRMED && it.tasks.size==1 &&
                    ChronoUnit.DAYS.between(LocalDate.parse(it.request.getValue("from").jsonPrimitive.content),LocalDate.parse(it.request.getValue("until").jsonPrimitive.content))<=28
            })
            assertEquals("SYNTHETIC-existing-auto",f.db.data.setting("auto_choice"))
            assertEquals("SYNTHETIC-existing-HC",f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun twoDelayedFamilyRetriesKeepTheGoodFamilyAndExplicitResumeReadsOnlyTheFailedOne()=runBlocking {
        Fixture().use {f->
            f.failFamily="RECORD:HEART_RATE";f.failures=99
            f.machine().startManual(f.choice)
            f.next()
            assertEquals(1,f.records().size)
            assertEquals(f.diagnostic(),SamsungManualImportPhase.RETRYING, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(30_000L,java.time.Duration.between(f.clock,f.queue.single().due).toMillis())
            f.db.reopen();f.next()
            assertEquals(60_000L,java.time.Duration.between(f.clock,f.queue.single().due).toMillis())
            f.next()
            assertEquals(SamsungManualImportPhase.FAILED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(1,f.reads.count {it.first=="RECORD:EXERCISE"})
            assertEquals(3,f.reads.count {it.first=="RECORD:HEART_RATE"})
            val runId=f.db.data.pendingImports(HealthImportSource.SAMSUNG_DIRECT).single().id
            f.machine().resumeManual()
            assertTrue("Lifecycle return never restarts a terminal failure",f.queue.isEmpty())
            f.failures=0
            f.machine().resumeManual(retryTerminal=true);f.drain()
            assertEquals(f.diagnostic(),SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(2,f.records().size)
            assertEquals(1,f.reads.count {it.first=="RECORD:EXERCISE"})
            assertEquals(4,f.reads.count {it.first=="RECORD:HEART_RATE"})
            assertEquals(HealthImportStatus.CONFIRMED,f.db.data.run(runId)!!.status)
        }
    }

    @Test fun cancelDuringAProviderReplyPreservesAdmittedDataAndExplicitResumeKeepsTheExactCursor()=runBlocking {
        Fixture().use {f->
            var cancelled=false
            f.beforePage={task,_->if(task.spec["kind"]?.jsonPrimitive?.content=="RECORD:HEART_RATE" && !cancelled) {
                cancelled=true;f.machine().cancelManual()
            }}
            val token=f.machine().startManual(f.choice)
            f.next()
            assertEquals(SamsungManualImportPhase.CANCELLED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(1,f.records().size)
            val held=f.db.data.runs().single()
            assertEquals(1,held.pages)
            assertTrue(held.tasks.isNotEmpty())
            f.machine().execute(token,0)
            assertEquals(2,f.reads.size)
            f.machine().resumeManual();assertTrue(f.queue.isEmpty())
            f.machine().resumeManual(retryTerminal=true);f.drain()
            assertEquals(f.diagnostic(),SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(2,f.records().size)
            assertEquals(1,f.reads.count {it.first=="RECORD:EXERCISE"})
        }
    }

    @Test fun sourcePermissionLostAfterTheReplyCannotAppendOrAdmitThatFamily()=runBlocking {
        Fixture().use {f->
            f.beforePage={task,_->if(task.spec["kind"]?.jsonPrimitive?.content=="RECORD:HEART_RATE")f.transport.permission={emptySet()}}
            f.machine().startManual(f.choice);f.drain()
            assertEquals(SamsungManualImportPhase.FAILED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(1,f.records().size)
            assertEquals(1,f.reads.count {it.first=="RECORD:HEART_RATE"})
            val run=f.db.data.pendingImports(HealthImportSource.SAMSUNG_DIRECT).single().run!!
            assertEquals(1,run.pages)
            assertEquals(setOf("RECORD:EXERCISE"),run.request.getValue("samsungCommittedFamilies").jsonObject.keys)
        }
    }

    @Test fun lateDiscoveredSleepChildrenFinishBeforeTheirParentFamilyCanBeAdmitted()=runBlocking {
        Fixture().use {f->
            f.choice=f.choice.copy(families=listOf("RECORD:SLEEP","RECORD:BLOOD_OXYGEN"));f.pages=2
            var children=0
            f.beforePage={task,_->if(task.parent!=null) {
                children++
                assertTrue("No parent sleep record is admitted while another child is unread",f.records().none {it.raw.key.type=="SleepType"})
            }}
            f.machine().startManual(f.choice);f.drain()
            assertEquals(2,children)
            assertEquals(f.diagnostic(),SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(2,f.records().count {it.raw.key.type=="SleepType"})
            f.db.helper.writableDatabase.query("SELECT COUNT(*) FROM links").use {assertTrue(it.moveToFirst());assertEquals(2,it.getInt(0))}
        }
    }

    @Test fun recordAndTotalFamiliesUseDistinctReceiptsAndRetrySelection()=runBlocking {
        Fixture().use {f->
            f.choice=f.choice.copy(families=listOf("RECORD:HEART_RATE","TOTAL:HEART_RATE_MIN"))
            f.failFamily="TOTAL:HEART_RATE_MIN";f.failures=1
            f.machine().startManual(f.choice);f.next()
            assertEquals(1,f.records().size)
            f.drain()
            assertEquals(f.diagnostic(),SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(1,f.reads.count {it.first=="RECORD:HEART_RATE"})
            assertEquals(2,f.reads.count {it.first=="TOTAL:HEART_RATE_MIN"})
            assertEquals(2,f.records().size)
        }
    }

    @Test fun anInvalidForeignOrUnknownTicketNeverClaimsLegacyRuns()=runBlocking {
        Fixture().use {f->
            f.machine().startManual(f.choice)
            val good=f.db.data.setting(SamsungManualImports.SETTING)!!
            for(raw in listOf(good.replace("SAMSUNG_DIRECT","HEALTH_CONNECT"),good.replace("RUNNING","UNKNOWN"),good.replace("RECORD:HEART_RATE","RECORD:BOGUS"),good.replace("RECORD:EXERCISE","TOTAL:BOGUS"),
                JsonObject(Json.parseToJsonElement(good).jsonObject+("reserved" to JsonPrimitive("BOGUS"))).toString(),
                JsonObject(Json.parseToJsonElement(good).jsonObject+("unknownField" to JsonPrimitive("SYNTHETIC"))).toString(),good.replace("\"version\":1","\"version\":2"))) {
                f.db.data.setting(SamsungManualImports.SETTING,raw)
                assertNull(SamsungManualImports.latest(f.db.data))
                assertFalse(SamsungManualImports.ownsRun(f.db.data,"SYNTHETIC-legacy"))
            }
            assertTrue(f.reads.isEmpty())
        }
    }

    @Test fun exhaustingASuccessorSchedulingFailureFailsTheCurrentStepUnderTheSameToken()=runBlocking {
        Fixture().use {f->
            f.choice=f.choice.copy(until="2026-12-01",families=listOf("RECORD:HEART_RATE"))
            val token=f.machine().startManual(f.choice)
            val old=f.queue.removeAt(0)
            f.schedulerFailure=true
            val result=samsungManualWorkerResult(2,token,old.step,
                operation={f.machine().execute(token,old.step)},
                fail={owner,step->SamsungDurableImport.failWork(f.db.data,owner,step)})
            assertEquals(androidx.work.ListenableWorker.Result.failure(),result)
            assertEquals(SamsungManualImportPhase.FAILED, SamsungManualImports.latest(f.db.data)!!.phase)
            assertEquals(1,f.records().size)
            assertEquals(1,Json.parseToJsonElement(f.db.data.setting(SamsungManualImports.SETTING)!!).jsonObject.getValue("step").jsonPrimitive.int)
        }
    }

    @Test fun anExhaustedOldSchedulerNeverFailsAReplacementToken()=runBlocking {
        Fixture().use {f->
            val token=f.machine().startManual(f.choice)
            val replacement="b".repeat(32)
            val result=samsungManualWorkerResult(2,token,0,
                operation={throw HealthManualSchedulingFailure()},fail={owner,step->
                    val old=f.db.data.setting(SamsungManualImports.SETTING)!!
                    val changed=JsonObject(Json.parseToJsonElement(old).jsonObject+("token" to JsonPrimitive(replacement)))
                    assertTrue(f.db.data.compareSamsungManualTicket(old,changed.toString()))
                    SamsungDurableImport.failWork(f.db.data,owner,step)
                })
            assertEquals(androidx.work.ListenableWorker.Result.failure(),result)
            assertTrue(SamsungManualImports.acceptsWork(f.db.data,replacement))
            assertEquals(SamsungManualImportPhase.RUNNING, SamsungManualImports.latest(f.db.data)!!.phase)
        }
    }

}
