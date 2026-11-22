package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC provider responses, real durable ticket, archive, process reopen and visible HC button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthConnectFailedUpgradeResumeJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val bad=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
    private val good=setOf("WeightRecord","TotalCaloriesBurnedRecord")
    private val zone=ZoneId.systemDefault()
    private val day=LocalDate.now(zone).minusDays(1)
    private val choice=HealthConnectImportChoice(day.toString(),day.plusDays(1).toString(),zone.id,(bad+good).sorted())
    private data class Work(val token:String,val step:Int,val due:Instant)
    private class Counts {
        val raw=java.util.concurrent.ConcurrentHashMap<String,Int>()
        val daily=java.util.concurrent.ConcurrentHashMap<String,Int>()
        val changes=java.util.concurrent.ConcurrentHashMap<String,Int>()
    }
    @Test fun explicitResumeOfTheThreeFailedFamiliesKeepsGoodRawAndDailyResultsAndNeverEnablesAutomaticConsent() {
        val db=SyntheticHealthDatabase();val counts=Counts();var fail=true
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-cursor-$type"
            private fun failure(type:String) {
                if(fail && type in bad)throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                    HealthImportStage.SDK_READ,HealthFailureReason.SDK_CONNECTION,HealthTaskResult.SOURCE_ERROR))
            }
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                counts.daily.merge(type,1,Int::plus);failure(type)
                val value=when(type) {"StepsRecord"->3840.0;"DistanceRecord"->7200.0;"ActiveCaloriesBurnedRecord"->91.0;else->1500.0}
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {
                    HealthConnectDailyTotal(type,it.toString(),zone.id,value,when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},Instant.now().toString())
                }.toList()
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                counts.raw.merge(type,1,Int::plus);failure(type)
                val field=when(type) {"StepsRecord"->"count";"DistanceRecord"->"distance";"WeightRecord"->"weight";else->"energy"}
                val unit=when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";"WeightRecord"->"kg";else->"kcal"}
                val raw=RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-$type"),
                    MeasureTime(from.plusSeconds(60).toString(),if(type=="WeightRecord")null else from.plusSeconds(120).toString()),
                    Provenance("synthetic.upgrade",sdkVersion="SYNTHETIC"),Instant.now().toString(),
                    buildJsonObject {putJsonObject(field) {put("value",70);put("unit",unit)}})
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true,token=null),listOf(raw))
            }
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                counts.changes.merge(type,1,Int::plus)
                return HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            }
        }
        try {
            val queue=ArrayDeque<Work>()
            var workerNow=Instant.now()
            val machine=HealthConnectDurableImport(db.data,transport,{HealthManualAccess.AVAILABLE},
                {token,step,wait->queue.addLast(Work(token,step,workerNow.plusMillis(wait)));Unit},now={workerNow})
            runBlocking {
                machine.startManual(choice)
                var passes=0
                while(queue.isNotEmpty()) {check(passes++<10);val work=queue.removeFirst();workerNow=maxOf(workerNow,work.due);machine.execute(work.token,work.step)}
            }
            assertEquals(HealthManualImportPhase.FAILED,HealthConnectDurableImport.latestManual(db.data)!!.phase)
            assertEquals(bad,HealthConnectDurableImport.latestManual(db.data)!!.failedTypes)
            val ticket=Json.parseToJsonElement(db.data.setting("hc_manual_import_job")!!).jsonObject
            val runId=ticket.getValue("runId").jsonPrimitive.content
            val beforeRun=db.data.run(runId)!!
            val goodRecords=db.data.current(day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant()).records.map {it.raw}.toSet()
            val goodTotals=db.data.healthConnectDailyTotals(day,day.plusDays(1),zone).filter {it.type in good}
            val rawBefore=counts.raw.toMap();val dailyBefore=counts.daily.toMap();val changesBefore=counts.changes.toMap()
            val consentBefore=db.data.setting("hc_auto_choice")
            val autoBefore=db.data.setting("hc_auto_last")
            assertEquals(2,goodRecords.size);assertEquals(1,goodTotals.size)
            db.reopen();val restored=db.data;fail=false
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=restored,transportOverride=transport) {}}}
            compose.awaitOrDump("The actual failed import offers an explicit resume action",20_000) {
                compose.onAllNodes(hasText("Reprendre la synchronisation",substring=true) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(rawBefore,counts.raw.toMap());assertEquals(dailyBefore,counts.daily.toMap())
            compose.onNodeWithText("Reprendre la synchronisation",substring=true).performScrollTo().performClick()
            compose.awaitOrDump("The explicit retry finishes the three failed families",30_000) {
                HealthConnectDurableImport.latestManual(restored)?.phase==HealthManualImportPhase.SUCCEEDED
            }
            for(type in bad) {
                assertTrue(type,(counts.raw[type] ?: 0)>(rawBefore[type] ?: 0))
                assertTrue(type,(counts.daily[type] ?: 0)>(dailyBefore[type] ?: 0))
            }
            for(type in good) {
                assertEquals("Do not reread a committed raw family: $type",rawBefore[type],counts.raw[type])
                assertEquals("Do not reread its admitted daily total: $type",dailyBefore[type],counts.daily[type])
                assertEquals("Do not reread its committed changes token: $type",changesBefore[type],counts.changes[type])
            }
            val after=restored.run(runId)!!
            assertTrue(after.pages>=beforeRun.pages)
            assertEquals(runId,Json.parseToJsonElement(restored.setting("hc_manual_import_job")!!).jsonObject.getValue("runId").jsonPrimitive.content)
            assertTrue(restored.current(day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant()).records.map {it.raw}.containsAll(goodRecords))
            assertEquals(goodTotals,restored.healthConnectDailyTotals(day,day.plusDays(1),zone).filter {it.type in good})
            assertEquals(consentBefore,restored.setting("hc_auto_choice"));assertEquals(autoBefore,restored.setting("hc_auto_last"))
        } finally {db.helper.close()}
    }
}
