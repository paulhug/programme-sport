package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import java.lang.reflect.Proxy
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthHistoryCatchUpJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-10-19T10:00:00Z")
    private val first=LocalDate.parse("2026-08-01")
    private val last=LocalDate.parse("2026-10-19")
    private fun seed(data:HealthDataStore):SeriesKey {
        val raw=HealthFactFixture.record(type="WeightRecord",v=70)
        val spec=buildJsonObject {put("channel","health_connect");put("type","WeightRecord");put("mode","snapshot")
            put("from","2026-10-01T00:00:00Z");put("until","2026-10-10T00:00:00Z")}
        val request=buildJsonObject {putJsonObject("hcChoice") {put("from","2026-10-01");put("until","2026-10-10");put("zone",zone.id);putJsonArray("types") {add("WeightRecord")}}}
        val run=data.begin(request,listOf(HealthImportTask("fixture",spec)),now=now,source=HealthImportSource.HEALTH_CONNECT)
        val cursor=ArchiveCursor("synthetic-ui-scope",run.id,null)
        data.append(run.id,"fixture",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec))
        data.confirm(run.id,true)
        data.setting("hc_auto_choice",buildJsonObject {put("from",first.toString());put("until",last.plusDays(1).toString())
            put("zone",zone.id);put("automatic",true);putJsonArray("types") {add("WeightRecord")}}.toString())
        compose.repositoryFixture {data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,first,zone,null,null,true,null,false,
            "Europe/Paris|WeightRecord",BackfillPhase.HISTORY,now)}
        return SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(raw))
    }
    @Test fun manualPreparationNeverReplaysTheOldAutomaticChoiceOrActiveTicket() {
        HealthFactDatabase().use { db ->
            val today=LocalDate.now()
            val oldChoice=HealthConnectImportChoice(today.minusDays(20).toString(),today.plusDays(1).toString(),
                ZoneId.systemDefault().id,listOf("WeightRecord"),automatic=true).json().toString()
            val oldTicket=HealthArchiveTicket("manual-isolation-token","manual-isolation-generation",oldChoice,
                today.minusDays(20).toString(),today.plusDays(1).toString())
            val encodedTicket=Json.encodeToString(HealthArchiveTicket.serializer(),oldTicket)
            db.data.setting("hc_auto_choice",oldChoice)
            db.data.setting("auto_choice","synthetic-samsung-selection-unchanged")
            db.data.setting(HealthArchiveBackfill.SETTING,encodedTicket)
            val oldRuns=db.data.runs()
            val providerCalls=AtomicInteger()
            val snapshots=Collections.synchronizedList(mutableListOf<Triple<String,Instant,Instant>>())
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String):Boolean {providerCalls.incrementAndGet();return true}
                override suspend fun reserve(type:String):String {providerCalls.incrementAndGet();return "synthetic-manual-token-$type"}
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                    providerCalls.incrementAndGet();snapshots+=Triple(type,from,until)
                    return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
                }
                override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                    providerCalls.incrementAndGet();return HealthConnectSourceChanges(emptyList(),"synthetic-next",false,false)
                }
            }
            val unused=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,_->
                error("Unexpected provider call: ${method.name}")
            } as HealthConnectClient
            val client=object:HealthConnectClient by unused {
                override val permissionController=object:PermissionController {
                    override suspend fun getGrantedPermissions():Set<String> {
                        return setOf(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                    }
                    override suspend fun revokeAllPermissions()=error("No permission revocation")
                }
            }
            val restoration=StateRestorationTester(compose)
            restoration.setContent {MaterialTheme {
                HealthConnectDataEntry(dataOverride=db.data,transportOverride=transport,clientOverride=client) {}
            }}
            fun ready()=compose.awaitOrDump("préparation manuelle prête",30000) {
                compose.onAllNodes(hasText("Importer mes données Santé") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            ready()
            restoration.emulateSavedInstanceStateRestore()
            ready()
            compose.runOnIdle {
                assertEquals("Opening/restoring a manual form must not contact Health Connect",0,providerCalls.get())
                assertEquals(oldRuns,db.data.runs())
                assertEquals(oldChoice,db.data.setting("hc_auto_choice"))
                assertEquals("synthetic-samsung-selection-unchanged",db.data.setting("auto_choice"))
                assertEquals(encodedTicket,db.data.setting(HealthArchiveBackfill.SETTING))
                assertTrue(HealthArchiveBackfill.ticket(db.data)!!.active)
            }
            compose.onNodeWithText("Réglages avancés").performScrollTo().performClick()
            compose.onNodeWithText("Choisir les mesures").performScrollTo().performClick()
            val wanted=setOf("DistanceRecord","ActiveCaloriesBurnedRecord")
            AndroidHealthConnectArchiveTransport.types.keys.filter {it !in wanted}.forEach { type ->
                compose.onNode(hasText(hcLabel(type)) and isToggleable()).performScrollTo().performClick()
            }
            compose.onNode(hasText("Du (AAAA-MM-JJ)") and hasSetTextAction()).performScrollTo().performTextReplacement(today.minusDays(2).toString())
            compose.onNode(hasText("Jusqu’au (exclu, AAAA-MM-JJ)") and hasSetTextAction()).performScrollTo().performTextReplacement(today.toString())
            compose.onNodeWithText("Importer mes données Santé").performScrollTo().performClick()
            // Owner decision 15/11 (P5 abandoned): a manual import publishes its complete families itself.
            compose.awaitOrDump("deux familles manuelles lues puis publiées",30000) {
                snapshots.size==2 && db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty() && db.data.runs().any { pending ->
                    pending.status==HealthImportStatus.CONFIRMED &&
                        pending.tasks.mapNotNull {it.spec["type"]?.jsonPrimitive?.contentOrNull}.toSet()==wanted &&
                        wanted.all { type -> pending.tasks.filter {it.spec["type"]?.jsonPrimitive?.contentOrNull==type}
                            .let { family -> family.isNotEmpty() && family.all {it.cursor?.complete==true && !it.failed} } }
                }
            }
            compose.runOnIdle {
                assertEquals(wanted,snapshots.map {it.first}.toSet())
                val expectedFrom=today.minusDays(2).atStartOfDay(ZoneId.systemDefault()).toInstant()
                val expectedUntil=today.atStartOfDay(ZoneId.systemDefault()).toInstant()
                assertTrue(snapshots.all {it.second==expectedFrom && it.third==expectedUntil})
                val created=db.data.runs().filter {it.id !in oldRuns.map {old->old.id}}
                assertEquals(1,created.size)
                val selected=HealthConnectImportChoice.decode(created.single().request)
                assertFalse(selected.automatic)
                assertEquals(wanted,selected.types.toSet())
                assertEquals(HealthImportStatus.CONFIRMED,created.single().status)
                assertEquals(oldChoice,db.data.setting("hc_auto_choice"))
                assertEquals(encodedTicket,db.data.setting(HealthArchiveBackfill.SETTING))
                assertEquals("synthetic-samsung-selection-unchanged",db.data.setting("auto_choice"))
                assertTrue(db.data.current(expectedFrom,expectedUntil).records.isEmpty())
            }
        }
    }
    @Test fun realArchiveShowsUnreadPeriodsAndOpensTheActualChannelWithoutLaunchingAnImport() {
        HealthFactDatabase().use { db ->
            val key=seed(db.data)
            var transportCalls=0
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String):Boolean {transportCalls++;error("Aucune lecture n'est autorisée par une navigation")}
                override suspend fun reserve(type:String):String {transportCalls++;error("Aucun suivi implicite")}
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {transportCalls++;error("Aucun import implicite")}
                override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {transportCalls++;error("Aucune lecture implicite")}
            }
            val opened=mutableListOf<BackfillChannel>()
            val before=db.data.runs()
            val restoration=StateRestorationTester(compose)
            restoration.setContent {
                var sources by rememberSaveable {mutableStateOf(false)}
                val holder=rememberSaveableStateHolder()
                MaterialTheme {
                    if(sources) HealthConnectDataEntry(dataOverride=db.data,transportOverride=transport,historyCatchUpOnly=true) {sources=false}
                    else holder.SaveableStateProvider("history") {
                        HealthHistoryHost2027(db.data,key,first to last,zone,last,0,{_,_->},{},onCatchUp={
                            opened+=it;sources=true
                        },clock={now})
                    }
                }
            }
            compose.awaitOrDump("plages non relues de la vraie archive",30000) {compose.onAllNodesWithTag("health-history-unread").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-unread").performScrollTo()
            compose.onNode(hasAnyAncestor(hasTestTag("health-history-unread")) and hasText("1 août",substring=true))
                .assertTextContains("Health Connect",substring=true).assertTextContains("pas encore relu",substring=true)
            // Une colonne sans mesure doit être sélectionnée pour son action ; le bloc du pied garde aussi l'état.
            compose.onNodeWithTag("health-history-chart").performScrollTo().performTouchInput {click(androidx.compose.ui.geometry.Offset(width * .10f,height / 2f))}
            compose.awaitOrDump("action de rattrapage de la période") {compose.onAllNodesWithTag("health-history-catch-up").fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodesWithTag("health-history-catch-up").onFirst().performScrollTo().performClick()
            compose.awaitOrDump("écran de sources Health Connect") {compose.onAllNodesWithTag("health-backfill-status").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(listOf(BackfillChannel.HEALTH_CONNECT),opened)
            assertEquals(0,transportCalls)
            assertEquals(before,db.data.runs())
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("Retour").performScrollTo().performClick()
            compose.awaitOrDump("retour au contexte de l'historique") {compose.onAllNodesWithTag("health-history-unread").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(0,transportCalls)
            assertEquals(before,db.data.runs())
            assertEquals(1,db.data.current(first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant()).records.size)
        }
    }
    @Test fun anInterruptedReadingDoesNotCreateAnActivityOrPromoteTheMissingRangeToZero() {
        HealthFactDatabase().use {db ->
            val key=seed(db.data);val before=db.data.runs()
            val restoration=StateRestorationTester(compose)
            restoration.setContent {MaterialTheme {HealthHistoryHost2027(db.data,key,first to last,zone,last,0,{_,_->},{},clock={now})}}
            compose.awaitOrDump("archive lue sans valeur fictive",30000) {compose.onAllNodesWithTag("health-history-unread").fetchSemanticsNodes().isNotEmpty()}
            restoration.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("plages non relues conservées après réouverture",30000) {compose.onAllNodesWithTag("health-history-unread").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(before,db.data.runs())
            assertTrue(compose.onAllNodesWithText("0 kg").fetchSemanticsNodes().isEmpty())
            assertEquals(1,db.data.current(first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant()).records.size)
        }
    }
    @Test fun reopeningTheSameDayReturnsThroughItsOriginalRecordToTheSavedHistory() {
        HealthFactDatabase().use {db ->
            val key=seed(db.data)
            val before=db.data.runs()
            val restoration=StateRestorationTester(compose)
            restoration.setContent {MaterialTheme {
                Health2027({}, {}, {_,_->}, dataOverride=db.data,initialMetricKey=HealthReading2027.keyText(key),clock={now})
            }}
            compose.awaitOrDump("mesure de poids reçue",30000) {compose.onAllNodesWithTag("health-find-min").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-find-min").performScrollTo().performClick()
            compose.onNodeWithTag("health-period-DAY").performScrollTo().performClick()
            compose.onNodeWithTag("health-metric-history").performScrollTo().performClick()
            compose.awaitOrDump("jour reçu dans l'historique",30000) {compose.onAllNodesWithTag("health-history-open").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
            // Ce jour est déjà au sommet : HealthNav.open le déduplique, sans ajouter de profondeur.
            compose.awaitOrDump("journée ouverte depuis l'historique") {compose.onAllNodesWithTag("health-find-min").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-find-min").performScrollTo().performClick()
            compose.onNodeWithTag("health-point-evidence").performScrollTo().performClick()
            compose.awaitOrDump("enregistrement original") {compose.onAllNodesWithText("Données techniques brutes").fetchSemanticsNodes().isNotEmpty()}
            restoration.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("enregistrement restauré") {compose.onAllNodesWithText("Données techniques brutes").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithTag("health-period-DAY").assertIsSelected()
            compose.onNodeWithTag("health-history-chart").assertDoesNotExist()
            // Changer de période conserve le point de retour ; fermer l'original n'a pas sauté le jour.
            compose.onNodeWithTag("health-period-MONTH").performScrollTo().performClick()
            compose.onNodeWithTag("health-back").assertTextContains("Historique",substring=true).performScrollTo().performClick()
            compose.awaitOrDump("historique retrouvé après retour",30000) {compose.onAllNodesWithTag("health-history-chart").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-history-res-day").assertIsSelected()
            compose.onNodeWithTag("health-history-back").performScrollTo().performClick()
            compose.onNodeWithTag("health-period-DAY").assertIsSelected()
            assertEquals(before,db.data.runs())
        }
    }
}
