package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real durable failure and actual HC entry: raw success cannot hide daily provider diagnostics. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthConnectDailyFaultDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    private data class Work(val token:String,val step:Int,val due:Instant)
    @Test fun threeDailyOnlyFaultsAreReadableOnTheFailedImportScreenWithoutProviderMessagesOrAnotherRead() {
        val db=SyntheticHealthDatabase();val data=db.data
        val faults=linkedMapOf(
            "StepsRecord" to HealthImportFault(HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
                HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION,exceptionClass=HealthExceptionClass.SECURITY),
            "DistanceRecord" to HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ,
                HealthFailureReason.SDK_DATABASE,HealthTaskResult.SOURCE_ERROR,exceptionClass=HealthExceptionClass.HEALTH_CONNECT),
            "ActiveCaloriesBurnedRecord" to HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.MAPPING,
                HealthFailureReason.INVALID_ARGUMENT,HealthTaskResult.SOURCE_ERROR,exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT))
        var calls=0
        val secret="SYNTHETIC_PRIVATE_PROVIDER_TOKEN_DO_NOT_RENDER"
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)=secret
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                calls++
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=null,complete=true),emptyList())
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),secret,false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                calls++;throw HealthImportFailure(faults.getValue(type))
            }
        }
        try {
            val zone=ZoneId.systemDefault();val day=LocalDate.now(zone).minusDays(1)
            val choice=HealthConnectImportChoice(day.toString(),day.plusDays(1).toString(),zone.id,faults.keys.toList())
            var clock=Instant.now();val queue=ArrayDeque<Work>()
            val machine=HealthConnectDurableImport(data,transport,{HealthManualAccess.AVAILABLE},
                {token,step,delay->queue.addLast(Work(token,step,clock.plusMillis(delay)));Unit},now={clock})
            runBlocking {
                machine.startManual(choice)
                var n=0
                while(queue.isNotEmpty()) {check(n++<10);val work=queue.removeFirst();clock=maxOf(clock,work.due);machine.execute(work.token,work.step)}
            }
            assertEquals(HealthManualImportPhase.FAILED,HealthConnectDurableImport.latestManual(data)!!.phase)
            assertEquals(faults.keys,HealthConnectDurableImport.latestManual(data)!!.failedTypes)
            assertTrue("These are daily-only failures; no raw task can explain them",data.runs().single().tasks.none {it.diagnostic?.fault!=null})
            val beforeCalls=calls;val beforeRuns=data.runs()
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=data,transportOverride=transport) {}}}
            compose.awaitOrDump("The failed HC screen exposes its existing technical-detail action",20_000) {
                compose.onAllNodesWithTag("health-import-diagnostic").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-import-diagnostic").performScrollTo().performClick()
            for(stage in listOf("PERMISSION","SDK_READ","MAPPING"))compose.onNodeWithText("Étape : $stage").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Code : HEALTH_CONNECT_PERMISSION_REQUIRED").performScrollTo().assertIsDisplayed()
            for(reason in listOf("PERMISSION_ABSENT","SDK_DATABASE","INVALID_ARGUMENT"))
                compose.onNodeWithText("Raison : $reason").performScrollTo().assertIsDisplayed()
            for(name in listOf("java.lang.SecurityException","android.health.connect.HealthConnectException","java.lang.IllegalArgumentException"))
                compose.onNodeWithText("Exception : $name").performScrollTo().assertIsDisplayed()
            val text=compose.onAllNodes(SemanticsMatcher("all text") {it.config.getOrNull(SemanticsProperties.Text)!=null}).fetchSemanticsNodes()
                .flatMap {it.config.getOrNull(SemanticsProperties.Text).orEmpty()}.joinToString {it.text}
            assertFalse(text.contains(secret));assertEquals(beforeCalls,calls);assertEquals(beforeRuns,data.runs())
            assertNull(data.setting("hc_auto_choice"))
        } finally {db.helper.close()}
    }
    @Test fun explicitImportAfterDailyOnlyFailureReusesTheConfirmedRawRunAndEveryPublishedDay() {
        val db=SyntheticHealthDatabase();val data=db.data
        val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
        val bad=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        val choice=HealthConnectImportChoice(today.minusDays(29).toString(),today.plusDays(1).toString(),zone.id,
            AndroidHealthConnectArchiveTransport.types.keys.toList())
        var failOlder=true
        val rawCalls=java.util.concurrent.atomic.AtomicInteger()
        val dailyCalls=java.util.concurrent.ConcurrentHashMap<String,Int>()
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-confirmed-raw-$type"
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                rawCalls.incrementAndGet()
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=null,complete=true),emptyList())
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                dailyCalls.merge("$type|$from|$until",1,Int::plus)
                if(failOlder && type in bad && from<today)throw HealthImportFailure(HealthImportFault(
                    HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.MAPPING,HealthFailureReason.INVALID_ARGUMENT,
                    HealthTaskResult.SOURCE_ERROR,exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT))
                val value=when(type) {"StepsRecord"->3840.0;"DistanceRecord"->7200.0;"ActiveCaloriesBurnedRecord"->91.0;else->1500.0}
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                    HealthConnectDailyTotal(type,day.toString(),zone.id,value,when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},Instant.now().toString())
                }.toList()
            }
        }
        try {
            var clock=Instant.now();val queue=ArrayDeque<Work>()
            val machine=HealthConnectDurableImport(data,transport,{HealthManualAccess.AVAILABLE},
                {token,step,delay->queue.addLast(Work(token,step,clock.plusMillis(delay)));Unit},now={clock})
            runBlocking {
                machine.startManual(choice)
                var n=0
                while(queue.isNotEmpty()) {check(n++<10);val work=queue.removeFirst();clock=maxOf(clock,work.due);machine.execute(work.token,work.step)}
            }
            assertEquals(HealthManualImportPhase.FAILED,HealthConnectDurableImport.latestManual(data)!!.phase)
            assertEquals(bad,HealthConnectDurableImport.latestManual(data)!!.failedTypes)
            val confirmed=data.runs().single()
            assertEquals(HealthImportStatus.CONFIRMED,confirmed.status)
            assertTrue(data.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty())
            val rawBefore=rawCalls.get();val dailyBefore=dailyCalls.toMap()
            val published=data.healthConnectDailyTotals(LocalDate.parse(choice.from),LocalDate.parse(choice.until),zone)
            assertEquals(33,published.size) // Three known current days plus thirty energy totals.
            db.reopen();val restored=db.data;failOlder=false
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=restored,transportOverride=transport) {}}}
            compose.awaitOrDump("The actual failed screen has an enabled explicit import action",20_000) {
                compose.onAllNodes(hasText("Importer mes données Santé") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("health-import-diagnostic").fetchSemanticsNodes().isNotEmpty()
            }
            // There is no pending run, so the current screen offers no resume-specific action.
            compose.onNodeWithText("Reprendre la synchronisation").assertDoesNotExist()
            assertEquals(rawBefore,rawCalls.get());assertEquals(dailyBefore,dailyCalls.toMap())
            compose.onNodeWithText("Importer mes données Santé").performScrollTo().performClick()
            compose.awaitOrDump("The explicit retry completes only missing daily windows",30_000) {
                HealthConnectDurableImport.latestManual(restored)?.phase==HealthManualImportPhase.SUCCEEDED
            }
            assertEquals("The confirmed raw run is the same archive, not a new import",listOf(confirmed),restored.runs())
            assertEquals("Confirmed raw families must never be reread to repair daily-only failures",rawBefore,rawCalls.get())
            for(type in bad)assertEquals(dailyBefore["$type|$today|${today.plusDays(1)}"],dailyCalls["$type|$today|${today.plusDays(1)}"])
            for((window,count) in dailyBefore.filterKeys {it.startsWith("TotalCaloriesBurnedRecord|")})assertEquals(count,dailyCalls[window])
            val after=restored.healthConnectDailyTotals(LocalDate.parse(choice.from),LocalDate.parse(choice.until),zone)
            assertTrue("Every previously admitted daily row keeps its original read timestamp",after.containsAll(published))
            assertEquals(120,after.size)
            assertNull(restored.setting("hc_auto_choice"));assertNull(restored.setting("hc_auto_last"))
        } finally {db.helper.close()}
    }

}
