package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SYNTHETIC transport, real importer/transactions/receipts; no IPC or physical-device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthManualDurableImportTest {
    private data class Work(val token:String,val step:Int,val due:Instant)
    private class Fixture:AutoCloseable {
        val db=SyntheticHealthDatabase()
        var clock=Instant.parse("2026-10-02T12:00:00Z")
        val queue=mutableListOf<Work>()
        val reads=mutableMapOf<String,Int>()
        val seenPages=mutableListOf<Pair<String,Long>>()
        val reserves=mutableMapOf<String,Int>()
        var failures=0
        var reserveFailures=0
        var pages=1
        var access=HealthManualAccess.AVAILABLE
        var permitted=setOf("WeightRecord","DistanceRecord","RestingHeartRateRecord")
        var inspect:suspend(String,ArchiveCursor)->Unit={_,_->}
        var crashSuccessor=false
        var schedulerIoFailure=false
        var timeoutMillis=420_000L
        val choice=HealthConnectImportChoice("2026-10-01","2026-10-02","UTC",listOf("WeightRecord","DistanceRecord"))
        fun record(type:String,from:Instant,page:Long):RawHealthRecord {
            val (name,unit)=when(type) {
                "WeightRecord"->"weight" to "kg"
                "RestingHeartRateRecord"->"beatsPerMinute" to "bpm"
                else->"distance" to "m"
            }
            val a=from.plusSeconds(60+page*120)
            return RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-$type-${from.epochSecond}-$page"),
                MeasureTime(a.toString(),if(type=="RestingHeartRateRecord")null else a.plusSeconds(30).toString()),
                Provenance("synthetic.provider",sdkVersion="SYNTHETIC"),clock.toString(),
                buildJsonObject {putJsonObject(name) {put("value",70);put("unit",unit)}})
        }
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String)=type in permitted
            override suspend fun reserve(type:String):String {
                reserves[type]=(reserves[type] ?: 0)+1
                if(type=="DistanceRecord" && reserveFailures-->0)throw java.io.IOException("SYNTHETIC reservation failure")
                return "SYNTHETIC-reserved-$type"
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                reads[type]=(reads[type] ?: 0)+1
                seenPages+=cursor.stream to cursor.page
                inspect(type,cursor)
                if(type=="DistanceRecord" && failures-->0)throw java.io.IOException("SYNTHETIC source failure")
                val complete=cursor.page+1>=pages
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=complete,
                    token=if(complete)null else "SYNTHETIC-page-${cursor.page+1}"),listOf(record(type,from,cursor.page)))
            }
            override suspend fun changes(type:String,token:String)=
                HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
        }
        fun machine()=HealthConnectDurableImport(db.data,transport,{access},{token,step,delay->
            if(schedulerIoFailure && step>0) {schedulerIoFailure=false;throw java.io.IOException("SYNTHETIC scheduler unavailable")}
            if(crashSuccessor && step>0) {crashSuccessor=false;throw CancellationException("SYNTHETIC process stopped before enqueue")}
            queue+=Work(token,step,clock.plusMillis(delay))
        },{clock},timeoutMillis)
        suspend fun next():Work {
            val work=queue.removeAt(0)
            if(clock<work.due)clock=work.due
            machine().execute(work.token,work.step)
            return work
        }
        suspend fun drain() {var n=0;while(queue.isNotEmpty()) {check(n++<20);next()}}
        fun phase()=HealthConnectDurableImport.latestManual(db.data)!!.phase
        fun records()=db.data.current(Instant.parse("2026-10-01T00:00:00Z"),Instant.parse("2026-10-03T00:00:00Z")).records
        override fun close()=db.helper.close()
    }

    @Test fun retiredWorkerOwnershipReturnsBeforeAnySdkClientIsCreated()=runBlocking {
        Fixture().use {f->
            val token=f.machine().startManual(f.choice)
            var clients=0
            assertEquals("SYNTHETIC-client",manualWorkerAdmission(f.db.data,token) {clients++;"SYNTHETIC-client"})
            assertEquals(1,clients)
            HealthConnectDurableImport.failWork(f.db.data,token,99)
            assertEquals(HealthManualImportPhase.RUNNING,f.phase())
            f.machine().cancelManual()
            assertNull(manualWorkerAdmission(f.db.data,token) {clients++;"must not create SDK"})
            f.db.data.clear(true)
            assertNull(manualWorkerAdmission(f.db.data,token) {clients++;"must not recreate archive"})
            assertNull(manualWorkerAdmission<Int>(null,token) {clients++;0})
            assertEquals(1,clients)
            assertEquals(androidx.work.ListenableWorker.Result.success(),healthManualWorkerResult(0) {
                manualWorkerAdmission<Int>(null,token) {error("Retired worker never reaches SDK")}
            })
        }
    }

    @Test fun infrastructureRetriesAreTransientAndBoundedWhileDenialsCancellationAndFatalErrorsKeepTheirMeaning()=runBlocking {
        val marker="SYNTHETIC_PRIVATE_INITIALIZATION_MESSAGE"
        org.robolectric.shadows.ShadowLog.clear()
        assertEquals(androidx.work.ListenableWorker.Result.retry(),healthManualWorkerResult(0) {throw java.io.IOException(marker)})
        assertEquals(androidx.work.ListenableWorker.Result.retry(),healthManualWorkerResult(1) {throw HealthManualSchedulingFailure()})
        assertEquals(androidx.work.ListenableWorker.Result.failure(),healthManualWorkerResult(2) {throw java.io.IOException(marker)})
        for(error in listOf(SecurityException(marker),IllegalArgumentException(marker),java.io.FileNotFoundException(marker)))
            assertEquals(androidx.work.ListenableWorker.Result.failure(),healthManualWorkerResult(0) {throw error})
        assertThrows(CancellationException::class.java) {runBlocking {
            healthManualWorkerResult(0) {throw CancellationException(marker)}
        }}
        val fatal=OutOfMemoryError(marker)
        assertSame(fatal,assertThrows(OutOfMemoryError::class.java) {runBlocking {
            healthManualWorkerResult(0) {throw fatal}
        }})
        val logs=org.robolectric.shadows.ShadowLog.getLogsForTag("HealthConnectImport")
        assertTrue(logs.isNotEmpty())
        assertTrue(logs.all {!it.msg.contains(marker) && it.throwable==null})
    }

    @Test fun onlyTheFailedFamilyGetsExactlyTwoDelayedRetriesAndTheGoodFamilyIsImmediatelyDurable()=runBlocking {
        Fixture().use {f->
            f.failures=3
            val before=f.db.data.setting("hc_auto_choice")
            val token=f.machine().startManual(f.choice)
            val first=f.next()
            assertEquals(token,first.token)
            assertEquals(HealthManualImportPhase.RETRYING,f.phase())
            assertEquals(listOf("WeightRecord"),f.records().map {it.raw.key.type})
            assertEquals(30_000L,f.queue.single().due.toEpochMilli()-f.clock.toEpochMilli())
            f.db.reopen();f.next()
            assertEquals(60_000L,f.queue.single().due.toEpochMilli()-f.clock.toEpochMilli())
            f.next()
            assertEquals(HealthManualImportPhase.FAILED,f.phase())
            assertEquals(3,f.reads["DistanceRecord"])
            assertEquals(1,f.reads["WeightRecord"])
            assertTrue(f.queue.isEmpty())
            assertEquals(before,f.db.data.setting("hc_auto_choice"))
            assertEquals(1,f.records().size)
        }
    }

    @Test fun transientTokenReservationRetriesItsFamilyWithoutReadingCommittedFamiliesAgain()=runBlocking {
        Fixture().use {f->
            f.reserveFailures=1
            f.machine().startManual(f.choice);f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(2,f.reserves["DistanceRecord"])
            assertEquals(1,f.reads["DistanceRecord"])
            assertEquals(1,f.reads["WeightRecord"])
            assertEquals(2,f.records().size)
        }
    }

    @Test fun interruptedSuccessorPublicationIsRecoveredFromTheOldWorkEntryWithoutRepeatingSdkReads()=runBlocking {
        Fixture().use {f->
            f.failures=1;f.crashSuccessor=true
            val token=f.machine().startManual(f.choice)
            try {f.next();fail("Synthetic process interruption must propagate")}
            catch(_:CancellationException) {}
            val calls=f.reads.toMap()
            f.db.reopen()
            f.machine().execute(token,0)
            assertEquals(calls,f.reads)
            assertEquals(1,f.queue.single().step)
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(1,f.reads["WeightRecord"])
            assertEquals(2,f.records().size)
        }
    }

    @Test fun schedulerIoFailurePreservesTheSuccessorForWorkManagerRecoveryWithoutAnotherSourceAttempt()=runBlocking {
        Fixture().use {f->
            f.failures=1;f.schedulerIoFailure=true
            val token=f.machine().startManual(f.choice)
            try {f.next();fail("Scheduler failure must reach the worker retry boundary")}
            catch(error:Exception) {assertFalse(error is CancellationException)}
            assertEquals(HealthManualImportPhase.RETRYING,f.phase())
            val reads=f.reads.toMap()
            f.db.reopen();f.machine().execute(token,0)
            assertEquals(reads,f.reads)
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(1,f.reads["WeightRecord"])
            assertEquals(2,f.reads["DistanceRecord"])
        }
    }

    @Test fun familyAdmissionRejectsWrongTypesIncompleteFamiliesAndLateCancellationWithoutPublishing()=runBlocking {
        Fixture().use {f->
            f.failures=1
            val importer=HealthConnectDataImport(f.db.data,f.transport)
            val run=importer.begin(f.choice)
            val partial=importer.collect(run.id)
            f.machine().startManual(f.choice)
            val ticket=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))
            assertTrue(f.records().isEmpty())
            assertThrows(IllegalStateException::class.java) {
                f.db.data.confirmHealthConnectFamily(run.id,"DistanceRecord",ticket)
            }
            assertThrows(IllegalStateException::class.java) {
                f.db.data.confirmHealthConnectFamily(run.id,"HeightRecord",ticket)
            }
            val weightPages=partial.tasks.filter {it.spec["type"]?.jsonPrimitive?.content=="WeightRecord"}
                .sumOf {requireNotNull(it.cursor).page}.toInt()
            var checks=0
            assertThrows(CancellationException::class.java) {
                f.db.data.confirmHealthConnectFamily(run.id,"WeightRecord",ticket) {
                    if(++checks==weightPages+2)throw CancellationException("SYNTHETIC late cancellation")
                }
            }
            assertTrue(f.records().isEmpty())
            assertNull(f.db.data.healthConnectCheckpoint("WeightRecord"))
            assertNull(f.db.data.run(run.id)!!.request["hcCommittedFamilies"])
            val receipt=f.db.data.confirmHealthConnectFamily(run.id,"WeightRecord",ticket)
            assertEquals(1,receipt.newRecords)
            val again=f.db.data.confirmHealthConnectFamily(run.id,"WeightRecord",ticket)
            assertEquals(receipt,again)
            assertEquals(1,f.db.data.run(run.id)!!.report!!.newRecords)
            assertThrows(IllegalStateException::class.java) {
                f.db.data.confirmHealthConnectFamily(run.id,"DistanceRecord",ticket)
            }
            assertEquals(1,f.records().size)
            f.machine().cancelManual()
            assertThrows(IllegalStateException::class.java) {
                f.db.data.confirmHealthConnectFamily(run.id,"WeightRecord",ticket)
            }
            assertEquals(1,f.records().size)
            val other=f.db.data.begin(buildJsonObject {
                put("from","2026-10-01");put("until","2026-10-02");put("zone","UTC")
                putJsonArray("families") {add("SYNTHETIC")}
            },listOf(HealthImportTask("SYNTHETIC-samsung",buildJsonObject {put("kind","RECORD:WeightType")})),
                source=HealthImportSource.SAMSUNG_DIRECT)
            val stopped=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))
            val wrong=JsonObject(Json.parseToJsonElement(stopped).jsonObject+
                mapOf("runId" to JsonPrimitive(other.id),"phase" to JsonPrimitive("RUNNING"))).toString()
            assertTrue(f.db.data.compareManualImportTicket(stopped,wrong))
            assertThrows(IllegalStateException::class.java) {
                f.db.data.confirmHealthConnectFamily(other.id,"WeightRecord",wrong)
            }
            assertEquals(1,f.records().size)
        }
    }

    @Test fun lackOfBackgroundPermissionWaitsWithoutOptInThenReopensAndResumes()=runBlocking {
        Fixture().use {f->
            f.access=HealthManualAccess.FOREGROUND_ONLY
            f.machine().startManual(f.choice);f.next()
            assertEquals(HealthManualImportPhase.WAITING_FOREGROUND,f.phase())
            assertTrue(f.reads.isEmpty());assertTrue(f.queue.isEmpty())
            f.db.reopen();f.access=HealthManualAccess.AVAILABLE
            f.machine().resumeManual();f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertNull(f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun cancellingDuringTheSdkResponseCannotCommitOrResurrectItsTicketAndExplicitRestartKeepsGoodPages()=runBlocking {
        Fixture().use {f->
            // Alphabetic order reads Distance first, then Weight. Retain Distance; stop Weight.
            f.inspect={type,_->if(type=="WeightRecord")f.machine().cancelManual()}
            f.machine().startManual(f.choice);f.next()
            assertEquals(HealthManualImportPhase.CANCELLED,f.phase())
            assertEquals(listOf("DistanceRecord"),f.records().map {it.raw.key.type})
            val distanceCalls=f.reads["DistanceRecord"]
            f.inspect={_,_->};f.db.reopen()
            f.machine().startManual(f.choice);f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(distanceCalls,f.reads["DistanceRecord"])
            assertEquals(2,f.records().size)
        }
    }

    @Test fun archiveErasureDuringAProviderResponseCannotRecreateItsTicketOrAnySource()=runBlocking {
        Fixture().use {f->
            f.inspect={_,_->f.db.data.clear(true)}
            f.machine().startManual(f.choice);f.next()
            assertNull(HealthConnectDurableImport.latestManual(f.db.data))
            assertTrue(f.records().isEmpty())
            assertTrue(f.queue.isEmpty())
        }
    }

    @Test fun aRefusedFamilyIsNeverReadOrRetriedWhileAnAuthorizedTransientFailureStillGetsItsRetries()=runBlocking {
        Fixture().use {f->
            f.failures=1
            f.machine().startManual(f.choice.copy(types=f.choice.types+"HeightRecord"));f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.phase())
            assertEquals(0,f.reads["HeightRecord"] ?: 0)
            assertEquals(1,f.reads["WeightRecord"])
            assertEquals(2,f.reads["DistanceRecord"])
            assertEquals(setOf("HeightRecord"),HealthConnectDurableImport.latestManual(f.db.data)!!.failedTypes)
            assertEquals(2,f.records().size)
        }
    }

    @Test fun aYearImportYieldsBeforeTheWorkerDeadlineAndReopensAtItsExactSavedPage()=runBlocking {
        Fixture().use {f->
            f.pages=3;f.timeoutMillis=2000
            var interrupted=false
            f.inspect={_,cursor->if(cursor.page==1L && !interrupted) {interrupted=true;delay(5000)}}
            f.machine().startManual(f.choice.copy(from="2025-10-02",types=listOf("RestingHeartRateRecord")))
            f.next()
            assertTrue("The provider reached a later page before the bounded slice yielded",interrupted)
            assertEquals(HealthManualImportPhase.RUNNING,f.phase())
            val initialStream=f.seenPages.first().first
            assertEquals(1,f.seenPages.count {it==(initialStream to 0L)})
            f.db.reopen();f.timeoutMillis=420_000;f.inspect={_,_->};f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(1,f.seenPages.count {it==(initialStream to 0L)})
            assertEquals(2,f.seenPages.count {it==(initialStream to 1L)})
            assertEquals(1,f.reserves["RestingHeartRateRecord"])
        }
    }

    @Test fun aLongPaginatedRestingHeartRateFamilyKeepsEveryRecordAcrossEveryPage()=runBlocking {
        Fixture().use {f->
            f.pages=3
            f.machine().startManual(f.choice.copy(types=listOf("RestingHeartRateRecord")));f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(3,f.reads["RestingHeartRateRecord"])
            assertEquals(3,f.records().count {it.raw.key.type=="RestingHeartRateRecord"})
            assertTrue(f.records().all {it.raw.fields.containsKey("beatsPerMinute")})
        }
    }

    /** Rebuild the PRE-optimization 28-day descriptor envelope, not begin()'s new fast path. */
    private fun legacyEightYearRun(data:HealthDataStore):Pair<HealthConnectImportChoice,HealthImportRun> {
        val choice=HealthConnectImportChoice("2018-11-08","2026-11-09","UTC",
            AndroidHealthConnectArchiveTransport.types.keys.sorted())
        val (from,until)=choice.bounds()
        val tasks=choice.types.flatMap {type->
            HistoryWindows.split(from,until,null,28).mapIndexed {i,(a,b)->
                HealthImportTask("hc.$type.$i",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","snapshot")
                    put("from",a.toString());put("until",b.toString())
                })
            }.toList()+HealthImportTask("hc.$type.changes",buildJsonObject {
                put("channel","health_connect");put("type",type);put("mode","changes")
                put("token","SYNTHETIC-reserved-$type")
            })
        }
        val request=buildJsonObject {
            put("hcChoice",choice.json())
            putJsonObject("hcExpected") {choice.types.forEach {put(it,JsonNull)}}
            put("historyGapAcknowledged",false)
        }
        return choice to data.begin(request,tasks,source=HealthImportSource.HEALTH_CONNECT)
    }
    private suspend fun adoptLegacyUntilFirstSnapshot(data:HealthDataStore,choice:HealthConnectImportChoice):HealthImportRun {
        var calls=0
        var captured:HealthImportRun?=null
        val queued=mutableListOf<Pair<String,Int>>()
        val transport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String):String=error("The old reserved changes task must be retained")
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges=error("First snapshot must be reached first")
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                calls++
                captured=data.pendingRuns().single()
                throw CancellationException("SYNTHETIC stop at the first SDK snapshot")
            }
        }
        val machine=HealthConnectDurableImport(data,transport,{HealthManualAccess.AVAILABLE},
            {token,step,_->queued+=token to step})
        machine.startManual(choice)
        val work=queued.single()
        try {machine.execute(work.first,work.second);fail("The synthetic SDK interruption must propagate")}
        catch(_:CancellationException) {}
        assertEquals(1,calls)
        return requireNotNull(captured)
    }

    @Test fun anOldEightYearFortyFamilyRunCoalescesOnlyItsUnreadSnapshotDescriptorsBeforeTheFirstSdkCall()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val (choice,old)=legacyEightYearRun(db.data)
            assertTrue("Fixture must retain the actual old thousands-of-tasks layout",old.tasks.size>3000)
            db.reopen()
            val adopted=adoptLegacyUntilFirstSnapshot(db.data,choice)
            assertEquals(old.id,adopted.id)
            assertEquals(old.request,adopted.request)
            assertEquals(0,adopted.pages)
            assertEquals(0,adopted.records)
            assertTrue("Unstarted low-volume snapshots must still be coalesced before provider IPC",adopted.tasks.size<old.tasks.size)
            assertEquals(old.tasks.filter {it.spec["mode"]?.jsonPrimitive?.content=="changes"},
                adopted.tasks.filter {it.spec["mode"]?.jsonPrimitive?.content=="changes"})
            for(type in choice.types) {
                val snapshots=adopted.tasks.filter {it.spec["type"]?.jsonPrimitive?.content==type && it.spec["mode"]?.jsonPrimitive?.content=="snapshot"}
                assertEquals(choice.bounds().first.toString(),snapshots.first().spec["from"]?.jsonPrimitive?.content)
                assertEquals(choice.bounds().second.toString(),snapshots.last().spec["until"]?.jsonPrimitive?.content)
                if(type in setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")) {
                    assertTrue(snapshots.all {java.time.Duration.between(
                        Instant.parse(it.spec.getValue("from").jsonPrimitive.content),
                        Instant.parse(it.spec.getValue("until").jsonPrimitive.content))<=java.time.Duration.ofDays(28)})
                    snapshots.zipWithNext().forEach {(left,right)->assertEquals(left.spec["until"],right.spec["from"])}
                } else assertEquals(1,snapshots.size)
            }
            assertTrue(db.data.current(choice.bounds().first,choice.bounds().second).records.isEmpty())
        } finally {db.helper.close()}
    }

    @Test fun anAdoptedOldEightYearRunStillFitsTheExistingMetadataLimitAfterEveryTaskCompletes()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val (choice,old)=legacyEightYearRun(db.data)
            val adopted=adoptLegacyUntilFirstSnapshot(db.data,choice)
            val complete=adopted.copy(status=HealthImportStatus.REVIEW,pages=adopted.tasks.size,
                tasks=adopted.tasks.map {task->
                    val type=task.spec.getValue("type").jsonPrimitive.content
                    val snapshot=task.spec.getValue("mode").jsonPrimitive.content=="snapshot"
                    val stream=if(snapshot)AndroidHealthConnectArchiveTransport.snapshotStream(type,
                        Instant.parse(task.spec.getValue("from").jsonPrimitive.content),
                        Instant.parse(task.spec.getValue("until").jsonPrimitive.content)) else "hc.changes.$type"
                    task.copy(cursor=ArchiveCursor(stream,old.id,if(snapshot)null else "SYNTHETIC-next-$type",page=1,complete=true),
                        result=HealthTaskResult.EMPTY,records=0,deletions=0)
                })
            val save=HealthDataStore::class.java.getDeclaredMethod("save",HealthImportRun::class.java).apply {isAccessible=true}
            val sql=db.helper.writableDatabase
            sql.beginTransaction()
            try {
                try {save.invoke(db.data,complete)}
                catch(error:java.lang.reflect.InvocationTargetException) {throw error.targetException}
            } finally {sql.endTransaction()}
            assertEquals(0,db.data.run(old.id)!!.pages)
            assertTrue(db.data.current(choice.bounds().first,choice.bounds().second).records.isEmpty())
        } finally {db.helper.close()}
    }

    private fun legacyOwner(data:HealthDataStore,id:String):String=buildJsonObject {
        put("token","a".repeat(32));put("runId",id);put("phase","RUNNING")
    }.toString().also {data.setting(HealthConnectDurableImport.SETTING,it)}

    @Test fun compactingLegacyDescriptorsPreservesPagesActiveCursorsFailedTasksAndAnAlreadyAdmittedFamily() {
        Fixture().use {f->
            val (choice,original)=legacyEightYearRun(f.db.data)
            fun append(task:HealthImportTask,complete:Boolean,records:List<RawHealthRecord> = emptyList()) {
                val type=task.spec.getValue("type").jsonPrimitive.content
                val snapshot=task.spec.getValue("mode").jsonPrimitive.content=="snapshot"
                val stream=if(snapshot)AndroidHealthConnectArchiveTransport.snapshotStream(type,
                    Instant.parse(task.spec.getValue("from").jsonPrimitive.content),
                    Instant.parse(task.spec.getValue("until").jsonPrimitive.content)) else "hc.changes.$type"
                val before=ArchiveCursor(stream,original.id,null)
                val after=before.copy(page=1,complete=complete,token=if(snapshot) {
                    if(complete)null else "SYNTHETIC-active-page"
                } else "SYNTHETIC-admitted-checkpoint")
                f.db.data.append(original.id,task.id,ArchiveBatch(before,after,records,mode=if(snapshot)ImportMode.SNAPSHOT else ImportMode.ORDERED_CHANGES,requestContext=task.spec))
            }
            val firstType=choice.types.first()
            val first=original.tasks.filter {it.spec["type"]?.jsonPrimitive?.content==firstType && it.spec["mode"]?.jsonPrimitive?.content=="snapshot"}
            append(first[0],true)
            append(first[1],false)
            val failed=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                HealthImportStage.SDK_READ,HealthFailureReason.SDK_CONNECTION,HealthTaskResult.SOURCE_ERROR)
            f.db.data.failTask(original.id,HealthTaskDiagnostic(first[2].id,1,HealthImportStage.SDK_READ,fault=failed))
            val weightTasks=original.tasks.filter {it.spec["type"]?.jsonPrimitive?.content=="WeightRecord"}
            val record=f.record("WeightRecord",choice.bounds().first,0)
            weightTasks.forEachIndexed {i,task->append(task,true,if(i==0)listOf(record) else emptyList())}
            val owner=legacyOwner(f.db.data,original.id)
            f.db.data.confirmHealthConnectFamily(original.id,"WeightRecord",owner)
            val before=f.db.data.run(original.id)!!
            val pages=(0 until before.pages).map {f.db.data.pendingPage(original.id,it)}
            val protected=before.tasks.filter {it.id in first.take(3).map {t->t.id} ||
                it.spec["type"]?.jsonPrimitive?.content=="WeightRecord" || it.spec["mode"]?.jsonPrimitive?.content=="changes"}
            val checkpoint=f.db.data.healthConnectCheckpoint("WeightRecord")
            val reduced=f.db.data.compactUnstartedHealthConnectSnapshots(original.id,owner)
            assertTrue(reduced.tasks.size<before.tasks.size)
            assertEquals(before.request,reduced.request)
            assertEquals(before.report,reduced.report)
            assertEquals(before.pages,reduced.pages)
            assertEquals(before.records,reduced.records)
            assertEquals(before.status,reduced.status)
            for(task in protected)assertEquals(task,reduced.tasks.single {it.id==task.id})
            assertEquals(pages,(0 until reduced.pages).map {f.db.data.pendingPage(original.id,it)})
            assertEquals(checkpoint,f.db.data.healthConnectCheckpoint("WeightRecord"))
            assertEquals(listOf(record.key),f.db.data.current(choice.bounds().first,choice.bounds().second).records.map {it.raw.key})
            assertEquals(reduced,f.db.data.compactUnstartedHealthConnectSnapshots(original.id,owner))
        }
    }

    @Test fun aRetiredTicketAndAForeignImportCannotCompactAnyTaskOrTouchSourcePages() {
        val db=SyntheticHealthDatabase()
        try {
            val (_,run)=legacyEightYearRun(db.data)
            val owner=legacyOwner(db.data,run.id)
            db.data.setting(HealthConnectDurableImport.SETTING,owner.replace("RUNNING","CANCELLED"))
            assertThrows(IllegalStateException::class.java) {db.data.compactUnstartedHealthConnectSnapshots(run.id,owner)}
            assertEquals(run,db.data.run(run.id))
            db.data.clear(true)
            val spec=buildJsonObject {put("kind","RECORD:WEIGHT");put("from","2026-10-01T00:00:00Z");put("until","2026-10-02T00:00:00Z")}
            val request=buildJsonObject {put("from","2026-10-01");put("until","2026-10-02");put("zone","UTC");putJsonArray("families") {add("WEIGHT")}}
            val foreign=db.data.begin(request,listOf(HealthImportTask("samsung-unread",spec)),source=HealthImportSource.SAMSUNG_DIRECT)
            val foreignOwner=legacyOwner(db.data,foreign.id)
            assertThrows(IllegalStateException::class.java) {db.data.compactUnstartedHealthConnectSnapshots(foreign.id,foreignOwner)}
            assertEquals(foreign,db.data.run(foreign.id))
            assertEquals(foreignOwner,db.data.setting(HealthConnectDurableImport.SETTING))
            assertTrue(db.data.current(Instant.parse("2026-10-01T00:00:00Z"),Instant.parse("2026-10-03T00:00:00Z")).records.isEmpty())
        } finally {db.helper.close()}
    }

    @Test fun aNormalYearAndAnAlreadyConfirmedReplayKeepTheirExactDescriptorsAndReceipt()=runBlocking {
        Fixture().use {f->
            val yearChoice=f.choice.copy(from="2025-10-02",types=listOf("WeightRecord"))
            val year=HealthConnectDataImport(f.db.data,f.transport).begin(yearChoice)
            assertTrue(year.tasks.size>2)
            val yearOwner=legacyOwner(f.db.data,year.id)
            assertEquals(year,f.db.data.compactUnstartedHealthConnectSnapshots(year.id,yearOwner))
            f.db.data.clear(true)
            val longChoice=f.choice.copy(from="2018-11-08",until="2026-11-09",types=listOf("WeightRecord"))
            f.machine().startManual(longChoice);f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            val ticket=Json.parseToJsonElement(f.db.data.setting(HealthConnectDurableImport.SETTING)!!).jsonObject
            val id=ticket.getValue("runId").jsonPrimitive.content
            val complete=f.db.data.run(id)!!
            assertEquals(HealthImportStatus.CONFIRMED,complete.status)
            val before=f.db.data.current(longChoice.bounds().first,longChoice.bounds().second)
            val replayOwner=legacyOwner(f.db.data,id)
            assertEquals(complete,f.db.data.compactUnstartedHealthConnectSnapshots(id,replayOwner))
            assertEquals(before,f.db.data.current(longChoice.bounds().first,longChoice.bounds().second))
        }
    }
    @Test fun aFailedAlreadyPagedLongVolumeQueryKeepsItsBoundsAndTokenWhileUnreadPeersBecomeShort()=runBlocking {
        Fixture().use {f->
            val choice=HealthConnectImportChoice("2018-11-08","2026-11-09","UTC",
                listOf("DistanceRecord","StepsRecord","ActiveCaloriesBurnedRecord"))
            val (from,until)=choice.bounds()
            val tasks=choice.types.flatMap {type->
                listOf(HealthImportTask("hc.$type.0",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","snapshot")
                    put("from",from.toString());put("until",until.toString())
                }),HealthImportTask("hc.$type.changes",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","changes")
                    put("token","SYNTHETIC-reserved-$type")
                }))
            }
            val request=buildJsonObject {
                put("hcChoice",choice.json());putJsonObject("hcExpected") {choice.types.forEach {put(it,JsonNull)}}
            }
            val initial=f.db.data.begin(request,tasks,source=HealthImportSource.HEALTH_CONNECT)
            val task=tasks.first {it.spec["type"]?.jsonPrimitive?.content=="DistanceRecord"}
            val first=ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream("DistanceRecord",from,until),initial.id,null)
            val saved=first.copy(page=1,token="SYNTHETIC-retained-long-query-page")
            val record0=f.record("DistanceRecord",from,0)
            f.db.data.append(initial.id,task.id,ArchiveBatch(first,saved,listOf(record0),requestContext=task.spec))
            val fault=HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                HealthImportStage.SDK_READ,HealthFailureReason.SDK_CONNECTION,HealthTaskResult.SOURCE_ERROR)
            f.db.data.failTask(initial.id,HealthTaskDiagnostic(task.id,2,HealthImportStage.SDK_READ,fault=fault))
            val originalPage=f.db.data.pendingPage(initial.id,0)
            val originalTask=f.db.data.run(initial.id)!!.tasks.single {it.id==task.id}
            assertTrue(originalTask.failed);assertEquals(saved,originalTask.cursor)
            f.db.reopen()
            val calls=mutableMapOf<String,MutableList<Pair<Instant,Instant>>>()
            val cursors=mutableListOf<ArchiveCursor>()
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String)=type in choice.types
                override suspend fun reserve(type:String):String=error("Legacy reserved changes token must not be replaced")
                override suspend fun snapshot(type:String,a:Instant,b:Instant,cursor:ArchiveCursor):ArchiveBatch {
                    calls.getOrPut(type) {mutableListOf()}.add(a to b)
                    val records=if(type=="DistanceRecord") {
                        // A paged legacy request is an explicit compatibility exception:
                        // changing its bounds would invalidate the already issued token.
                        assertEquals(from,a);assertEquals(until,b);assertEquals(saved,cursor)
                        assertTrue(java.time.Duration.between(a,b)>java.time.Duration.ofDays(28))
                        assertEquals(originalTask.spec,f.db.data.run(initial.id)!!.tasks.single {it.id==task.id}.spec)
                        cursors+=cursor
                        listOf(f.record(type,from,1))
                    } else {
                        assertTrue(java.time.Duration.between(a,b)<=java.time.Duration.ofDays(28))
                        emptyList()
                    }
                    return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=null,complete=true),records)
                }
                override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                    assertEquals("SYNTHETIC-reserved-$type",token)
                    return HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
                }
            }
            val queued=mutableListOf<Pair<String,Int>>()
            val machine=HealthConnectDurableImport(f.db.data,transport,{_->HealthManualAccess.AVAILABLE},
                {token,step,_->queued+=token to step})
            machine.startManual(choice)
            val work=queued.single();machine.execute(work.first,work.second)
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            assertEquals(listOf(saved),cursors)
            assertEquals(choice.types.toSet(),calls.keys)
            for(type in choice.types.filterNot {it=="DistanceRecord"}) {
                val windows=calls.getValue(type)
                assertEquals(from,windows.first().first);assertEquals(until,windows.last().second)
                windows.zipWithNext().forEach {(left,right)->assertEquals(left.second,right.first)}
            }
            assertEquals(originalPage,f.db.data.pendingPage(initial.id,0))
            assertEquals(setOf(record0.key,f.record("DistanceRecord",from,1).key),
                f.db.data.current(from,until).records.map {it.raw.key}.toSet())
            choice.types.forEach {assertEquals("SYNTHETIC-next-$it",f.db.data.healthConnectCheckpoint(it))}
            assertNull(f.db.data.setting("hc_auto_choice"));assertNull(f.db.data.setting("hc_auto_last"))
        }
    }

    @Test fun cancelledYearImportRejectsAnIncompatibleNewSelectionBeforePublishingAnotherRunningTicket()=runBlocking {
        Fixture().use {f->
            val year=f.choice.copy(from="2025-10-02",types=listOf("RestingHeartRateRecord"))
            f.pages=3
            f.inspect={_,cursor->if(cursor.page==1L)f.machine().cancelManual()}
            f.machine().startManual(year);f.next()
            assertEquals(HealthManualImportPhase.CANCELLED,f.phase())
            val ticket=f.db.data.setting(HealthConnectDurableImport.SETTING)
            val oldRun=f.db.data.pendingRuns().single()
            val page=f.db.data.pendingPage(oldRun.id,0)
            f.db.reopen()
            for(other in listOf(year.copy(from="2026-10-01"),year.copy(types=listOf("WeightRecord")))) {
                try {f.machine().startManual(other);fail("An incompatible pending source must be resolved first")}
                catch(error:IllegalStateException) {assertEquals("HEALTH_IMPORT_ALREADY_PENDING",error.message)}
                assertEquals(ticket,f.db.data.setting(HealthConnectDurableImport.SETTING))
                assertEquals(oldRun,f.db.data.run(oldRun.id))
                assertEquals(page,f.db.data.pendingPage(oldRun.id,0))
                assertTrue(f.queue.isEmpty())
            }
            // Explicitly resuming the original civil period keeps the exact saved cursor.
            f.inspect={_,_->}
            f.machine().startManual(year);f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(1,f.seenPages.count {it==(page.before.stream to 0L)})
            assertEquals(page,f.db.data.pendingPage(oldRun.id,0))
            assertEquals(oldRun.tasks.count {it.spec["mode"]?.jsonPrimitive?.content=="snapshot"}*3,
                f.db.data.current(year.bounds().first,year.bounds().second).records.size)
            assertNull(f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun confirmationAfterAFailedFamilyResumesDoesNotRequireTheAlreadyCommittedFamilyGrantAgain()=runBlocking {
        Fixture().use {f->
            f.failures=3
            f.machine().startManual(f.choice);f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.phase())
            val partial=f.db.data.pendingRuns().single()
            assertEquals(setOf("WeightRecord"),(partial.request.getValue("hcCommittedFamilies") as JsonObject).keys)
            val weightCheckpoint=f.db.data.healthConnectCheckpoint("WeightRecord")
            val weightReads=f.reads["WeightRecord"]
            val checks=mutableListOf<Set<String>>()
            val transport=object:HealthConnectArchiveTransport by f.transport {
                override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
                    checks+=types
                    check(types.all {it in f.permitted}) {"HEALTH_PERMISSION_REVOKED"}
                }
            }
            f.db.reopen()
            f.permitted=setOf("DistanceRecord") // Weight is already published, and is now revoked.
            val importer=HealthConnectDataImport(f.db.data,transport)
            val complete=importer.collect(partial.id,retryTypes=setOf("DistanceRecord"))
            assertEquals(HealthImportStatus.REVIEW,complete.status)
            val receipt=importer.confirm(partial.id)
            assertEquals(HealthImportStatus.CONFIRMED,f.db.data.run(partial.id)!!.status)
            assertEquals(2,receipt.newRecords)
            assertEquals(weightCheckpoint,f.db.data.healthConnectCheckpoint("WeightRecord"))
            assertEquals(weightReads,f.reads["WeightRecord"])
            assertTrue(checks.isNotEmpty());assertTrue(checks.all {it==setOf("DistanceRecord")})
            assertEquals(2,f.records().size)
            assertEquals(1,f.db.data.history(f.records().single {it.raw.key.type=="WeightRecord"}.raw.key).size)
            val checked=checks.size
            val revision=f.db.data.changes.value
            f.permitted=emptySet()
            assertEquals(receipt,importer.confirm(partial.id))
            assertEquals(receipt,importer.confirm(partial.id))
            assertEquals(checked,checks.size)
            assertEquals(revision,f.db.data.changes.value)
            assertEquals(2,f.records().size)
        }
    }

    @Test fun alreadyCommittedPartialReceiptRemainsReadableLocallyWithoutRepublishingOrCheckingRevokedGrants()=runBlocking {
        Fixture().use {f->
            f.failures=3
            f.machine().startManual(f.choice);f.drain()
            val partial=f.db.data.pendingRuns().single()
            val known=requireNotNull(partial.report)
            val before=f.db.data.run(partial.id)
            val checkpoint=f.db.data.healthConnectCheckpoint("WeightRecord")
            var queries=0
            val transport=object:HealthConnectArchiveTransport by f.transport {
                override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
                    queries++;error("No new family is being published")
                }
            }
            f.permitted=emptySet()
            assertEquals(known,HealthConnectDataImport(f.db.data,transport).confirm(partial.id))
            assertEquals(0,queries)
            assertEquals(before,f.db.data.run(partial.id))
            assertEquals(checkpoint,f.db.data.healthConnectCheckpoint("WeightRecord"))
            assertEquals(listOf("WeightRecord"),f.records().map {it.raw.key.type})
        }
    }

    @Test fun cancellationAfterSavingTheRunOrAfterBindingItsTicketRollsBackBothWrites()=runBlocking {
        for(stage in listOf("saved","bound"))Fixture().use {f->
            f.machine().startManual(f.choice)
            val before=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))
            var reached=false
            val error=runCatching {
                HealthConnectDataImport(f.db.data,f.transport).begin(requireNotNull(HealthConnectDurableImport.latestManual(f.db.data)!!.choice),deferReservation=true,
                    expectedManualTicket=before,checkActive={
                        val pending=f.db.data.pendingRuns()
                        val owner=Json.parseToJsonElement(requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))).jsonObject
                        val bound=owner["runId"]?.let {it !is JsonNull}==true
                        if(pending.isNotEmpty() && (if(stage=="saved")!bound else bound)) {
                            reached=true
                            throw CancellationException("SYNTHETIC interruption after $stage")
                        }
                    })
            }.exceptionOrNull()
            assertTrue("The interruption must happen inside the transaction after $stage",reached)
            assertTrue(error.toString(),error is CancellationException)
            assertEquals(before,f.db.data.setting(HealthConnectDurableImport.SETTING))
            assertTrue(f.db.data.pendingRuns().isEmpty());assertTrue(f.db.data.runs().isEmpty())
            assertTrue(f.reads.isEmpty());assertTrue(f.reserves.isEmpty());assertTrue(f.records().isEmpty())
            f.db.reopen()
            assertEquals(before,f.db.data.setting(HealthConnectDurableImport.SETTING))
            assertTrue(f.db.data.pendingRuns().isEmpty())
        }
    }

    @Test fun cancellationImmediatelyAfterCreationCommitKeepsTheRunBoundAndOldWorkerCannotResumeIt()=runBlocking {
        Fixture().use {f->
            val token=f.machine().startManual(f.choice)
            val expected=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))
            val created=HealthConnectDataImport(f.db.data,f.transport).begin(requireNotNull(HealthConnectDurableImport.latestManual(f.db.data)!!.choice),deferReservation=true,expectedManualTicket=expected)
            assertEquals(created.id,HealthConnectDurableImport.latestManual(f.db.data)!!.runId)
            f.machine().cancelManual()
            assertEquals(HealthManualImportPhase.CANCELLED,f.phase())
            assertEquals(created.id,HealthConnectDurableImport.latestManual(f.db.data)!!.runId)
            val cancelled=f.db.data.setting(HealthConnectDurableImport.SETTING)
            f.db.reopen()
            // This is the stale worker's continuation after begin returned, before its old
            // second CAS used to run. It must not reserve a token or start any source read.
            f.machine().execute(token,0)
            assertEquals(cancelled,f.db.data.setting(HealthConnectDurableImport.SETTING))
            assertEquals(listOf(created.id),f.db.data.pendingRuns().map {it.id})
            assertTrue(f.reads.isEmpty());assertTrue(f.reserves.isEmpty());assertTrue(f.records().isEmpty())
            val restarted=f.machine().startManual(f.choice)
            assertNotEquals(token,restarted)
            assertEquals(created.id,HealthConnectDurableImport.latestManual(f.db.data)!!.runId)
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.phase())
            assertEquals(created.id,HealthConnectDurableImport.latestManual(f.db.data)!!.runId)
            assertEquals(1,f.reads["WeightRecord"]);assertEquals(1,f.reads["DistanceRecord"])
            assertEquals(1,f.reserves["WeightRecord"]);assertEquals(1,f.reserves["DistanceRecord"])
            assertEquals(2,f.records().size)
            assertEquals(1,f.db.data.runs().size)
        }
    }

    @Test fun anInitialTicketCancelledOrReplacedBeforeCreationCannotCreateAnyPendingRun()=runBlocking {
        Fixture().use {f->
            f.machine().startManual(f.choice)
            val old=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING))
            f.machine().cancelManual()
            for(replace in listOf(false,true)) {
                if(replace)f.machine().startManual(f.choice)
                val current=f.db.data.setting(HealthConnectDurableImport.SETTING)
                val error=runCatching {
                    HealthConnectDataImport(f.db.data,f.transport).begin(f.choice,deferReservation=true,expectedManualTicket=old)
                }.exceptionOrNull()
                assertTrue(error.toString(),error is IllegalStateException)
                assertEquals("HEALTH_MANUAL_IMPORT_RETIRED",error?.message)
                assertEquals(current,f.db.data.setting(HealthConnectDurableImport.SETTING))
                assertTrue(f.db.data.pendingRuns().isEmpty());assertTrue(f.reads.isEmpty());assertTrue(f.reserves.isEmpty())
            }
        }
    }

    @Test fun cancellationObservedAtTheCreationCommitStopsTheActualWorkerBeforeAnyProviderCall()=runBlocking {
        Fixture().use {f->
            val token=f.machine().startManual(f.choice)
            // The archive publishes its revision only after commit. An unconfined observer
            // retires that exact durable owner before the creating worker resumes on its dispatcher.
            val stop=launch(Dispatchers.Unconfined,start=CoroutineStart.UNDISPATCHED) {
                f.db.data.changes.first {HealthConnectDurableImport.latestManual(f.db.data)?.runId!=null}
                f.machine().cancelManual()
            }
            try {
                f.next()
                withTimeout(5000) {stop.join()}
                val state=requireNotNull(HealthConnectDurableImport.latestManual(f.db.data))
                assertEquals(HealthManualImportPhase.CANCELLED,state.phase)
                val id=requireNotNull(state.runId)
                assertEquals(listOf(id),f.db.data.pendingRuns().map {it.id})
                assertTrue(f.reads.isEmpty());assertTrue(f.reserves.isEmpty());assertTrue(f.records().isEmpty())
                val cancelled=f.db.data.setting(HealthConnectDurableImport.SETTING)
                f.machine().execute(token,0)
                assertEquals(cancelled,f.db.data.setting(HealthConnectDurableImport.SETTING))
                assertTrue(f.reads.isEmpty());assertTrue(f.reserves.isEmpty())
            } finally {stop.cancelAndJoin()}
        }
    }

}
