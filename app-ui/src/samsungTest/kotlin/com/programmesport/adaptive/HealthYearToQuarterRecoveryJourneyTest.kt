package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.health.HealthSync
import com.programmesport.healtharchive.*
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** S25 symptom SHAPE only: no device diagnosis. Actual UI/VM/Room/controller/archive with
 * bounded synthetic provider responses and granted/limited history ports. SDK CI only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthYearToQuarterRecoveryJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val bad=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
    private val secret="SYNTHETIC_PRIVATE_CURSOR_NOTE_61849"
    private inner class Fixture(val limitedHistory:Boolean=false) {
        val db=SyntheticHealthDatabase();val data=db.data
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app);val vmStore=ViewModelStore().apply {put("SYNTHETIC-model",vm)}
        var visible by mutableStateOf(true)
        val zone=ZoneId.systemDefault();val now=Instant.now();val today=now.atZone(zone).toLocalDate()
        val fails=AtomicBoolean(!limitedHistory);val holdDistance=AtomicBoolean(false)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val worker=AtomicReference<Job>()
        val raw=ConcurrentHashMap<String,Int>();val daily=ConcurrentHashMap<String,Int>();val changes=ConcurrentHashMap<String,Int>()
        val types=AndroidHealthConnectArchiveTransport.types.keys.toSet()
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=type in types
            override suspend fun reserve(type:String)="$secret-$type"
            override suspend fun requireHistoryAccess(from:Instant) {
                check(!limitedHistory || from>=now.minus(Duration.ofDays(30))) {"HEALTH_HISTORY_PERMISSION_REQUIRED"}
            }
            override suspend fun requirePublicationAccess(types:Set<String>,from:Instant)=requireHistoryAccess(from)
            private fun fault(type:String) {
                if(fails.get() && type in bad)throw HealthImportFailure(HealthImportFault(
                    HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_RESPONSE,
                    HealthFailureReason.ASSOCIATION_MISMATCH,exceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT))
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                worker.set(currentCoroutineContext()[Job]);raw.merge(type,1,Int::plus)
                requireHistoryAccess(from);fault(type)
                if(type=="DistanceRecord" && holdDistance.compareAndSet(true,false)) {
                    entered.complete(Unit)
                    // A late SDK response is intentionally non-cooperative. Publication must reject it.
                    withContext(NonCancellable) {release.await()}
                }
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true,token=null),emptyList())
            }
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                changes.merge(type,1,Int::plus)
                return HealthConnectSourceChanges(emptyList(),"$secret-next-$type",false,false)
            }
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                worker.set(currentCoroutineContext()[Job])
                requireHistoryAccess(from.atStartOfDay(zone).toInstant());fault(type)
                require(ChronoUnit.DAYS.between(from,until) in 1..28);daily.merge(type,1,Int::plus)
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                    val value=if(day==today.minusDays(1))when(type) {"StepsRecord"->0.0;"DistanceRecord"->null;else->7.0} else 7.0
                    HealthConnectDailyTotal(type,day.toString(),zone.id,value,
                        when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},now.toString())
                }.toList()
            }
        }
        fun state()=requireNotNull(HealthConnectDurableImport.latestManual(data))
        fun rows()=data.healthConnectDailyTotals(today.plusDays(1).minusYears(1),today.plusDays(1),zone)
        fun values()=rows().associate {Triple(it.type,it.day,it.zone) to it.value}
        fun startScreen() {
            compose.setContent {MaterialTheme {
                val state by vm.state.collectAsState();val epoch by vm.dataEpoch.collectAsState()
                if(visible && state.loaded)key(epoch) {HealthConnectDataEntry(data,transport) {visible=false}}
            }}
            await("Importer is available on the actual screen") {
                compose.onAllNodes(hasText("Importer mes données Santé") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
        }
        fun close() {
            release.complete(Unit)
            compose.runOnIdle {visible=false;vmStore.clear()}
            runBlocking {
                HealthConnectDurableImport.cancelManual(data)
                withTimeout(10_000) {worker.get()?.join()}
            }
            db.helper.close()
        }
    }
    private fun await(why:String,ready:()->Boolean)=compose.awaitOrDump(why,90_000,ready)
    private fun click(text:String,substring:Boolean=false) {
        await("Enabled action: $text") {compose.onAllNodes(hasText(text,substring=substring) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        // Period chips are inside a horizontal row: scroll that row into the vertical
        // viewport first; scrolling only its child cannot reveal a row below diagnostics.
        if (text in setOf("1 an", "3 mois")) compose.onNodeWithText(text).onParent().performScrollTo()
        compose.onNodeWithText(text,substring=substring).performScrollTo().assertIsDisplayed().performClick()
    }
    private fun diagnostics() {
        await("Canonical technical diagnostics visible") {compose.onAllNodesWithTag("hc-closed-technical-diagnostics").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("hc-closed-technical-diagnostics").performScrollTo().performClick()
    }

    @Test fun oneYearAllFamiliesFailureThenQuarterChoiceAndCancelledResumePreserveExactDailyTotals() {
        val f=Fixture()
        try {
            f.startScreen();assertEquals(31,f.types.size)
            val journal=compose.repositoryFixture {f.vm.repo.current()}
            val actualGatewayCalls=TestHealthGateway.calls.get()
            click("1 an");click("Importer mes données Santé")
            await("Three canonical families failed without hiding successful families") {f.stateOrNull()?.phase==HealthManualImportPhase.FAILED}
            val failed=f.state();val year=requireNotNull(failed.choice);val id=requireNotNull(failed.runId)
            assertEquals(f.types,year.types.toSet());assertEquals(bad,failed.failedTypes)
            assertEquals(f.today.plusDays(1).minusYears(1).toString(),year.from)
            val admittedBefore=(f.data.run(id)!!.request["hcCommittedFamilies"] as JsonObject).keys
            val goodRawBefore=f.raw.toMap();val goodChangesBefore=f.changes.toMap()
            assertEquals(f.types-bad,admittedBefore)
            diagnostics()
            for(type in bad) {
                val label=com.programmesport.healtharchive.presentation.SamsungPresentation.healthConnectFamilies.getValue(type)
                assertTrue("Canonical failed family is named: $type",compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty())
            }
            compose.onAllNodesWithText("Raison : ASSOCIATION_MISMATCH").onFirst().performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText("Exception : java.lang.IllegalArgumentException").onFirst().assertExists()
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            click("3 mois")
            compose.onNodeWithText("3 mois").assertIsSelected()
            compose.onNodeWithTag("hc-manual-different-selection").assertExists()
            compose.onNodeWithTag("hc-data-status").assertTextContains("Bilan de la sélection précédente",substring=true)
            assertEquals(id,f.state().runId);assertEquals(year,f.state().choice);assertEquals(1,f.data.runs().size)
            compose.onNodeWithText("Importer mes données Santé").assertIsNotEnabled()

            f.fails.set(false);f.holdDistance.set(true)
            click("Reprendre la synchronisation",substring=true)
            await("Resumed year read reached controlled raw response") {f.entered.isCompleted}
            val totalsBeforeCancel=f.values();val dailyBeforeCancel=f.daily.toMap()
            assertEquals(ChronoUnit.DAYS.between(LocalDate.parse(year.from),LocalDate.parse(year.until)).toInt()*4,totalsBeforeCancel.size)
            click("Arrêter la synchronisation")
            await("Cancellation retires the durable owner before the SDK returns") {f.state().phase==HealthManualImportPhase.CANCELLED}
            f.release.complete(Unit)
            await("Current resume is offered after old worker cleanup") {
                compose.onAllNodes(hasText("Reprendre la synchronisation",substring=true) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(totalsBeforeCancel,f.values())
            click("Reprendre la synchronisation",substring=true)
            await("Same year run confirms its remaining families once") {f.state().phase==HealthManualImportPhase.SUCCEEDED}
            assertEquals(id,f.state().runId);assertEquals(1,f.data.runs().size)
            assertEquals(HealthImportStatus.CONFIRMED,f.data.run(id)!!.status)
            assertEquals(f.types,(f.data.run(id)!!.request["hcCommittedFamilies"] as JsonObject).keys)
            for(type in f.types-bad) {
                assertEquals("A confirmed raw family is not reimported: $type",goodRawBefore[type],f.raw[type])
                assertEquals("A confirmed changes receipt is not validated twice: $type",goodChangesBefore[type],f.changes[type])
            }
            assertEquals(dailyBeforeCancel,f.daily.toMap());assertEquals(totalsBeforeCancel,f.values())
            assertEquals(0.0,f.rows().single {it.type=="StepsRecord" && it.day==f.today.minusDays(1).toString()}.value!!,0.0)
            assertNull(f.rows().single {it.type=="DistanceRecord" && it.day==f.today.minusDays(1).toString()}.value)

            click("Importer / choisir la période");click("Importer mes données Santé")
            await("Only the explicit new import admits the quarter selection") {
                f.state().runId!=id && f.state().phase==HealthManualImportPhase.SUCCEEDED
            }
            assertEquals(f.today.plusDays(1).minusMonths(3).toString(),f.state().choice!!.from)
            assertEquals(2,f.data.runs().size);assertTrue(f.data.runs().all {it.status==HealthImportStatus.CONFIRMED})
            assertEquals(totalsBeforeCancel,f.values())
            assertEquals(f.rows().size,f.rows().map {Triple(it.type,it.day,it.zone)}.distinct().size)
            assertNull(f.data.setting("hc_auto_choice"));assertNull(f.data.setting("hc_auto_last"))
            assertEquals(journal,compose.repositoryFixture {f.vm.repo.current()})
            assertEquals(actualGatewayCalls,TestHealthGateway.calls.get())
        } finally {f.close()}
    }
    @Test fun oneYearWithoutExtendedHistoryKeepsOnlyVerifiedRecentDaysAndExposesItsCanonicalRefusal() {
        val f=Fixture(limitedHistory=true)
        try {
            f.startScreen();val journal=compose.repositoryFixture {f.vm.repo.current()}
            val actualGatewayCalls=TestHealthGateway.calls.get()
            click("1 an");click("Importer mes données Santé")
            await("History limitation is an explicit partial outcome") {f.stateOrNull()?.phase==HealthManualImportPhase.FAILED}
            val state=f.state();val floor=HealthSync.historyPermissionFloor(f.now,f.zone)
            assertTrue(state.dailyFaults.values.all {it.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED})
            assertEquals(4,state.dailyFaults.size)
            assertEquals(ChronoUnit.DAYS.between(floor,f.today.plusDays(1)).toInt()*4,f.rows().size)
            assertTrue(f.rows().all {LocalDate.parse(it.day)>=floor})
            compose.onNodeWithTag("hc-data-status").assertTextContains("Lecture partielle",substring=true)
            diagnostics()
            compose.onAllNodesWithText("Code : HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED").onFirst().performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText(secret,substring=true).assertCountEquals(0)
            val known=f.values();click("3 mois")
            compose.onNodeWithText("3 mois").assertIsSelected()
            compose.onNodeWithTag("hc-manual-different-selection").assertExists()
            assertEquals(known,f.values());assertEquals(1,f.data.runs().size)
            assertEquals(journal,compose.repositoryFixture {f.vm.repo.current()})
            assertNull(f.data.setting("hc_auto_choice"))
            assertEquals(actualGatewayCalls,TestHealthGateway.calls.get())
        } finally {f.close()}
    }
    private fun Fixture.stateOrNull()=HealthConnectDurableImport.latestManual(data)
}
