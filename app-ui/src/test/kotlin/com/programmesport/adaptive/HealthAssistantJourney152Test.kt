package com.programmesport.adaptive

import androidx.room.Room
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthAssistantJourney152Test {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.systemDefault()
    private val from=LocalDate.of(2024,1,1)
    private val through=LocalDate.of(2025,12,31)
    private fun database()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun raw(id:String,day:LocalDate,value:Int,device:String="SYNTHETIC-A")=RawHealthRecord(
        RecordKey("health_connect","WeightRecord",id),MeasureTime(day.atTime(10,0).atZone(zone).toInstant().toString()),
        Provenance("test.synthetic",deviceId=device,sdkVersion="SYNTHETIC"),"2026-10-26T00:00:00Z",
        buildJsonObject { put("weight",buildJsonObject {put("value",value);put("unit","kg")}) })
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        val cursor=ArchiveCursor("synthetic",run.id,null)
        data.append(run.id,"synthetic",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),records,requestContext=spec))
        data.confirm(run.id,true)
    }
    private fun scope(c:AssistantHealthMetricContext)=AssistantHealthScope(AssistantHealthNeed.METRIC,
        Instant.ofEpochMilli(c.from),Instant.ofEpochMilli(c.until),zone,true,metric=c)
    private fun capture(name:String) {
        val dir=File("build/outputs/health-assistant-152").apply {mkdirs()}
        File(dir,"$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun twoYearsKeepHolesSeparateSourcesLateCorrectionsAndRevokedConsent()=runBlocking {
        val db=database()
        try {
            val data=HealthDataStore(db.writableDatabase)
            val first=raw("first",from,70)
            val last=raw("last",through,72)
            put(data,listOf(first,last,raw("other",from,180,"SYNTHETIC-B")))
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(first))
            val start=System.nanoTime()
            val before=readHealthHistory2027(data,key,from,through,HistoryResolution.MONTH,zone) as HistoryRead.Ready
            val elapsed=(System.nanoTime()-start)/1_000_000
            assertEquals(2,before.buckets.filter {it.series==key}.sumOf {it.count}.toInt())
            val selected=healthHistoryAssistantSelection(key,from,through,zone).healthMetric!!
            // A correction after selection must be observed by the real Assistant adapter.
            val point=EpisodeMetricPoint("synthetic",first.key,"fields.weight","weight",Instant.parse(first.time.start),Instant.parse(first.time.start),
                requireNotNull(com.programmesport.healtharchive.presentation.TrustedHealthDisplay.quantity(first,"fields.weight",first.fields.getValue("weight").jsonObject)))
            data.correct(HealthCorrection.exclude(point))
            val corrected=raw("late",LocalDate.of(2025,6,1),71)
            put(data,listOf(corrected))
            val beforeTransferStart=System.nanoTime()
            val beforeTransfer=readHealthHistory2027(data,key,from,through,HistoryResolution.MONTH,zone) as HistoryRead.Ready
            val beforeTransferMs=(System.nanoTime()-beforeTransferStart)/1_000_000
            var allowed=true
            var opens=0
            val adapter=AssistantHealthArchive(permitted={allowed},open={opens++;data})
            val answer=adapter.read(scope(selected))
            val journal=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
            try {
                val repo=Repository(journal)
                repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
                val reply=interpretAssistant(repo,Snapshot(repo.current(),true),ContentPack.load(),null,
                    "Explique cette période.","SYNTHETIC-152",health=adapter,
                    selectedContext=AssistantContextSelection("health_metric",healthMetric=selected))
                assertEquals(answer.briefText,reply.turn.answer)
                assertTrue(reply.turn.engineFacts.containsAll(answer.facts))
                assertEquals(selected,repo.conversation("SYNTHETIC-152").single().selectedContext!!.healthMetric)
                assertEquals(AssistantEngine.DETERMINISTIC,reply.turn.engineReport.engine)
            } finally {journal.close()}
            assertTrue(answer.text,answer.text.contains("2 observations"))
            assertTrue(answer.text.contains("71 kg"));assertFalse(answer.text.contains("180 kg"));assertFalse(answer.text.contains("70 kg"))
            assertTrue(answer.briefText!!,answer.briefText!!.contains("2 jours observés sur 731"))
            assertTrue(answer.facts.any {"Moyenne" in it && "71,5 kg" in it})
            val empty=adapter.read(scope(selected.copy(from=from.plusDays(5).atStartOfDay(zone).toInstant().toEpochMilli(),until=from.plusDays(6).atStartOfDay(zone).toInstant().toEpochMilli())))
            assertTrue(empty.text.contains("Aucune observation"));assertFalse(empty.text.contains("0 kg"))
            allowed=false
            val count=opens
            assertTrue(adapter.read(scope(selected)).text.contains("désactivé"));assertEquals(count,opens)
            val revoked=AssistantHealthArchive(permitted={allowed},open={allowed=false;data})
            allowed=true
            assertTrue(revoked.read(scope(selected)).text.contains("désactivé"))
            val afterStart=System.nanoTime()
            val after=readHealthHistory2027(data,key,from,through,HistoryResolution.MONTH,zone) as HistoryRead.Ready
            assertEquals(2,after.buckets.filter {it.series==key}.sumOf {it.count}.toInt())
            assertEquals(beforeTransfer,after)
            File("build/outputs/health-assistant-152").mkdirs()
            File("build/outputs/health-assistant-152/read-times.txt").writeText("SYNTHETIC 731 days, two devices; initial read ${elapsed}ms; same corrected archive before Assistant ${beforeTransferMs}ms, after Assistant ${(System.nanoTime()-afterStart)/1_000_000}ms; identical buckets. Host only, no phone or branch speedup claim.\n")
        } finally {db.close()}
    }
    @Test fun historyTransfersItsSourceAndPeriodAndReturnsToTheSameCursor() {
        val db=database()
        try {
            val data=HealthDataStore(db.writableDatabase)
            val first=raw("first",from,70)
            val other=raw("other",from,180,"SYNTHETIC-B")
            put(data,listOf(first,raw("last",through,72),other))
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(first))
            val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
            var selection by mutableStateOf<AssistantContextSelection?>(null)
            var state by mutableStateOf(Snapshot(listOf(Entry("SYNTHETIC-settings","SYNTHETIC-settings","settings",1,1,"UTC",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))),true))
            compose.setContent { MaterialTheme {
                val holder=rememberSaveableStateHolder()
                if(selection==null) holder.SaveableStateProvider("health") {
                    HealthHistoryHost2027(data,key,from to through,zone,through,0,{_,_->},{},onAssistant={_,s->selection=s})
                } else holder.SaveableStateProvider("assistant") {
                    AssistantScreen(vm,state,{selection=null},"Explique cette période.",selection,1)
                }
            } }
            compose.waitUntil(20000) {compose.onAllNodesWithTag("health-history-chart").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-source-${HealthMetricExplorer.sourceKey(other)}").performScrollTo().performClick()
            compose.onNodeWithTag("health-history-res-year").performScrollTo().performClick()
            compose.waitUntil(20000) {compose.onAllNodesWithTag("health-history-chart").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-chart").performTouchInput {click(percentOffset(.25f,.5f))}
            compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
            compose.onNodeWithTag("health-history-res-month").assertIsSelected()
            // A resolution change/return starts an asynchronous archive read. The resolution
            // chip is immediate; source chips are published only with the completed reading.
            compose.awaitOrDump("source Santé rechargée",20_000) {
                compose.onAllNodesWithTag("health-history-source-${HealthMetricExplorer.sourceKey(other)}").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-history-source-${HealthMetricExplorer.sourceKey(other)}").assertIsSelected()
                .assertTextContains("appareil : SYNTHETIC-B",substring=true)
            compose.onNodeWithTag("health-history-explain").performScrollTo()
            capture("01-history")
            compose.onNodeWithTag("health-history-explain").performClick()
            compose.runOnIdle {
                assertEquals(HealthMetricExplorer.sourceKey(other),selection!!.healthMetric!!.sourceKey)
                assertEquals(from.atStartOfDay(zone).toInstant().toEpochMilli(),selection!!.healthMetric!!.from)
                assertEquals(LocalDate.of(2025,1,1).atStartOfDay(zone).toInstant().toEpochMilli(),selection!!.healthMetric!!.until)
            }
            compose.onNodeWithTag("assistant-selected-context").assertExists()
            capture("02-assistant-selection")
            val previous=vm.assistantTurns.value
            compose.onNodeWithTag("assistant-send").performClick()
            compose.waitUntil(20000) {compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.assistantPending.value==null && vm.assistantTurns.value>previous}
            val turn=runBlocking {vm.repo.conversation(vm.assistantConversation.value)}.last()
            assertTrue(turn.answer,turn.answer.contains("désactivé"))
            assertFalse(turn.answer.contains("70 kg"));assertFalse(turn.answer.contains("180 kg"))
            capture("03-consent-denied")
            // Run the same persisted turn pipeline with the synthetic archive port. No fake model answer.
            val permitted=runBlocking {
                vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
                val permitted=Snapshot(vm.repo.current(),true)
                val approved=interpretAssistant(vm.repo,permitted,ContentPack.load(),null,"Explique cette période.",vm.assistantConversation.value,
                    health=AssistantHealthArchive {data},selectedContext=selection)
                permitted to approved.turn.answer
            }
            compose.runOnIdle {state=permitted.first;vm.assistantTurns.value++}
            compose.waitUntil(20000) {compose.onAllNodesWithText(permitted.second).fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodesWithText("Voir pourquoi").onLast().performScrollTo()
            capture("04-authorized-explanation")
            compose.onAllNodesWithText("Voir pourquoi").onLast().performClick()
            compose.onNodeWithText("Pourquoi cette réponse").assertExists()
            capture("05-evidence")
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss)).onFirst()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss) {it()}
            compose.onNodeWithTag("assistant-return-health").performClick()
            compose.waitUntil(20000) {compose.onAllNodesWithTag("health-history-chart").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-res-month").assertIsSelected()
            // A resolution change/return starts an asynchronous archive read. The resolution
            // chip is immediate; source chips are published only with the completed reading.
            compose.awaitOrDump("source Santé rechargée",20_000) {
                compose.onAllNodesWithTag("health-history-source-${HealthMetricExplorer.sourceKey(other)}").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-history-source-${HealthMetricExplorer.sourceKey(other)}").assertIsSelected()
                .assertTextContains("appareil : SYNTHETIC-B",substring=true)
            compose.onNodeWithTag("health-history-explain").performScrollTo()
            capture("06-return")
        } finally {db.close()}
    }
}
