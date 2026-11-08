package com.programmesport.adaptive

import android.os.Looper
import androidx.activity.ComponentActivity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.programmesport.healtharchive.*
import java.io.File
import java.time.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Phone rendering + real local transactions + SYNTHETIC provider; no HC IPC or physical Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthMultiSourceJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private fun assertUiThread()=assertSame("Composition must apply on the Android UI thread",Looper.getMainLooper().thread,Thread.currentThread())
    private val t=EpisodeFixtures.t.plusSeconds(43200)
    private fun q(v:Int,u:String)=buildJsonObject { put("value",v);put("unit",u) }
    private fun source(id:String,type:String,app:String,fields:JsonObject)=EpisodeFixtures.record(1,type,fields).copy(
        key=RecordKey("health_connect",type,id),time=MeasureTime(t.toString(),t.plusSeconds(1800).toString()),provenance=Provenance(app,deviceType=12,sdkVersion="SYNTHETIC"))
    private class Fake(val records:List<RawHealthRecord>):HealthConnectArchiveTransport {
        var snapshots=0
        var failedChangesType: String? = null
        override suspend fun allowed(type:String)=true
        override suspend fun reserve(type:String)="SYNTHETIC-TOKEN-$type"
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
            snapshots++
            return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),records.filter { it.key.type==type && Instant.parse(it.time.start)>=from && Instant.parse(it.time.start)<until })
        }
        override suspend fun changes(type:String,token:String): HealthConnectSourceChanges {
            if (type == failedChangesType) throw IllegalStateException("SYNTHETIC_CHANGES_FAILURE")
            return HealthConnectSourceChanges(emptyList(),token,false,false)
        }
    }
    private fun waitFor(label:String)=compose.awaitOrDump(label,20000) { compose.onAllNodesWithText(label,substring=true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(label:String)=compose.onNodeWithText(label).performScrollTo().performClick()
    private fun screenshot(name:String) {
        val file=File("build/screenshots/health-multi-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun aSimplePeriodImportReadsEveryFamilyButStillRequiresConfirmation() {
        val db = SyntheticHealthDatabase()
        val transport = Fake(emptyList())
        try {
            compose.setContent { MaterialTheme { HealthConnectDataEntry(db.data, transport) {} } }
            waitFor("Samsung et Health Connect partagent")
            listOf("7 jours", "30 jours", "3 mois", "1 an", "Tout").forEach {
                compose.onNodeWithText(it).assertExists()
            }
            compose.onNodeWithText("Du (AAAA-MM-JJ)").assertDoesNotExist()
            compose.onNodeWithText("Choisir les mesures ·", substring = true).assertDoesNotExist()
            compose.awaitOrDump("period controls ready",20000) {
                compose.onAllNodes(hasText("7 jours") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            click("7 jours")
            click("Importer mes données Santé")
            waitFor("Toutes les pages ont été lues")
            val pending = db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).single().run!!
            val choice = HealthConnectImportChoice.decode(pending.request)
            assertEquals(AndroidHealthConnectArchiveTransport.types.keys, choice.types.toSet())
            assertEquals(7, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(choice.from), LocalDate.parse(choice.until)).toInt())
            assertFalse(choice.automatic)
            assertEquals(HealthImportStatus.REVIEW, pending.status)
            assertNull(db.data.healthConnectCheckpoint("WeightRecord"))
            assertEquals(0, db.data.current(Instant.EPOCH, Instant.now().plusSeconds(86400)).records.size)
            compose.onNodeWithText("Poids : aucune donnée sur cette période").assertExists()
            assertNull(db.data.setting("hc_auto_choice"))
            assertNull(db.data.setting("hc_auto_last"))
        } finally {
            try { compose.activityRule.scenario.close() } finally { db.helper.close() }
        }
    }
    @Test fun aPrivatePageOfAnExcludedFamilyNeverClaimsItsSourcesWereConfirmed() {
        val db = SyntheticHealthDatabase()
        val weight = source("SYNTHETIC-WEIGHT", "WeightRecord", "SYNTHETIC-PROVIDER", buildJsonObject { put("weight", q(70, "kg")) })
            .copy(time = MeasureTime(t.toString()))
        val distance = source("SYNTHETIC-DISTANCE", "DistanceRecord", "SYNTHETIC-PROVIDER", buildJsonObject { put("distance", q(5000, "m")) })
        val transport = Fake(listOf(weight, distance)).apply { failedChangesType = "WeightRecord" }
        try {
            val day = t.atZone(ZoneOffset.UTC).toLocalDate()
            val importer = HealthConnectDataImport(db.data, transport)
            val reviewed = runBlocking {
                val initial = importer.begin(HealthConnectImportChoice(day.toString(), day.plusDays(1).toString(), "UTC", listOf("WeightRecord", "DistanceRecord")))
                val read=importer.collect(initial.id)
                assertTrue(read.partial)
                assertEquals(HealthTaskResult.SOURCE_ERROR,read.tasks.single {
                    it.spec["type"]?.jsonPrimitive?.content=="WeightRecord" && it.spec["mode"]?.jsonPrimitive?.content=="changes"
                }.effectiveResult)
                requireNotNull(db.data.run(initial.id))
            }
            assertEquals(HealthImportStatus.REVIEW, reviewed.status)
            compose.setContent { MaterialTheme { HealthConnectDataEntry(db.data, transport) {} } }
            waitFor("Samsung et Health Connect partagent")
            compose.awaitOrDump("partial import ready to retry",20000) {
                compose.onAllNodes(hasText("Réessayer les étapes incomplètes") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            click("Réessayer les étapes incomplètes")
            val honestStatus="Lecture incomplète. Vérifie le bilan avant de confirmer les familles lues."
            val previousStatus="Lecture partielle. Vérifie les familles indisponibles dans le bilan avant de confirmer les autres."
            compose.awaitOrDump("partial reread completed",20000) {
                compose.onAllNodes(hasText("Conserver cet import partiel") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                    (compose.onAllNodesWithText(honestStatus).fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText(previousStatus).fetchSemanticsNodes().isNotEmpty())
            }
            val retried=requireNotNull(db.data.run(reviewed.id))
            assertEquals(HealthImportStatus.REVIEW,retried.status)
            assertEquals(HealthTaskResult.SOURCE_ERROR,retried.tasks.single {
                it.spec["type"]?.jsonPrimitive?.content=="WeightRecord" && it.spec["mode"]?.jsonPrimitive?.content=="changes"
            }.effectiveResult)
            compose.onNodeWithTag("hc-data-status").assertTextContains(honestStatus)
            compose.onNodeWithText(previousStatus).assertDoesNotExist()
            assertTrue(db.data.current(t,t.plusSeconds(1801)).records.isEmpty())
            assertNull(db.data.healthConnectCheckpoint("WeightRecord"))
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertNull(db.data.setting("hc_auto_choice"))
            assertNull(db.data.setting("hc_auto_last"))
            click("Conserver cet import partiel")
            waitFor("Import conservé")
            val confirmed=requireNotNull(db.data.run(reviewed.id))
            assertEquals(1,requireNotNull(confirmed.report).newRecords)
            assertEquals(HealthImportStatus.CONFIRMED, confirmed.status)
            assertTrue(confirmed.partial)
            click("Voir le détail des imports")
            compose.onNodeWithText("Sources de l’import ·", substring = true).performScrollTo().performClick()
            waitFor("Détail de l’import Health Connect")
            compose.onNode(hasText("Famille non confirmée", substring = true) and hasAnyAncestor(isDialog())).assertIsDisplayed()
            compose.onNode(hasText("Sources confirmées.", substring = true) and hasAnyAncestor(isDialog())).assertDoesNotExist()
            click("Page source suivante")
            waitFor("Sources confirmées.")
            compose.onNode(hasText("Sources confirmées.", substring = true) and hasAnyAncestor(isDialog())).assertIsDisplayed()
            assertEquals(listOf(distance.key), db.data.current(t, t.plusSeconds(1801)).records.map { it.raw.key })
            assertEquals(weight, db.data.pendingPage(confirmed.id, 0).upserts.single())
        } finally {
            try { compose.activityRule.scenario.close() } finally { db.helper.close() }
        }
    }
    private fun journey(label:String,fontScale:Float=1f) {
        val db=SyntheticHealthDatabase();val data=db.data
        val samsung=source("WATCH","ExerciseType","TEST-SAMSUNG",buildJsonObject {
            put("EXERCISE_TYPE","TREADMILL");putJsonArray("SESSIONS") { add(buildJsonObject { put("distance",q(4820,"m"));put("meanHeartRate",q(150,"bpm")) }) }
        }).copy(key=RecordKey("samsung_direct","ExerciseType","WATCH"),provenance=Provenance("TEST-SAMSUNG",sdkVersion="SYNTHETIC"))
        data.confirm(EpisodeFixtures.put(data,listOf(samsung)).id,true)
        val machine=source("MACHINE","ExerciseSessionRecord","TEST-TECHNOGYM",buildJsonObject { put("exerciseType",57) })
        val distance=source("DISTANCE","DistanceRecord","TEST-TECHNOGYM",buildJsonObject { put("distance",q(5000,"m")) })
        val fake=Fake(listOf(machine,distance))
        try {
            compose.setContent {
                // Scale the actual Compose hierarchy without mutating shared Android Resources.
                val deviceDensity=LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(deviceDensity.density,fontScale)) {
                    val renderedFontScale=LocalDensity.current.fontScale
                    SideEffect { assertUiThread();assertEquals(fontScale,renderedFontScale,0f) }
                    MaterialTheme { HealthConnectDataEntry(data,fake) {} }
                }
            }
            waitFor("Samsung et Health Connect partagent")
            click("Réglages avancés")
            compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-09-02")
            compose.onNodeWithText("Jusqu’au (exclu, AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-10-02")
            // Select this fixture's four families through the real category controls.
            // The default complete catalog is covered separately by HealthConnectDataImportTest.
            val selected=setOf("ExerciseSessionRecord","DistanceRecord","HeartRateRecord","SleepSessionRecord")
            click("Choisir les mesures · ${AndroidHealthConnectArchiveTransport.types.size} familles")
            AndroidHealthConnectArchiveTransport.types.keys.filterNot { it in selected }.forEach { type ->
                compose.onNode(isToggleable() and hasText(hcLabel(type))).performScrollTo()
                    .assertIsOn().performClick().assertIsOff()
            }
            click("Choisir les mesures · 4 familles")
            click("Lire toute la période")
            waitFor("Toutes les pages ont été lues")
            assertEquals(8,fake.snapshots) // 4 families × 2 windows; zero user page handling.
            val lastMeasure=t.plusSeconds(1800).atZone(ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy",java.util.Locale.FRENCH))
            val distanceSummary="${hcLabel("DistanceRecord")} : 1 donnée lue jusqu’au $lastMeasure"
            waitFor(distanceSummary)
            compose.onNodeWithTag("hc-family-summary-DistanceRecord").assertTextEquals(distanceSummary)

            click("Voir le détail de l’import");waitFor("Détail de l’import Health Connect")
            compose.onNodeWithText("Page 1 /",substring=true).assertExists()
            click("Page source suivante");waitFor("Page 2 /")
            compose.onNodeWithText("Fermer").performClick()
            click("Importer et conserver Health Connect");waitFor("Import conservé")
            // Reading an old import does not move the person's separate browsing window.
            // Open the fixture's historical day through the real local date controls.
            compose.onNodeWithTag("health-browse-date").performScrollTo()
                .performTextReplacement(t.atZone(ZoneId.systemDefault()).toLocalDate().toString())
            click("1 j")
            compose.waitUntil(20000) { compose.onAllNodesWithTag("hc-episode-RUN").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("hc-episode-RUN").performScrollTo().performClick()
            waitFor("Distance : 5 km")
            compose.onNodeWithText("Distance : 5 km").performScrollTo().assertIsDisplayed()
            click("Comparer les valeurs des sources")
            compose.onNodeWithText("TEST-SAMSUNG · 4,82 km").performScrollTo().assertIsDisplayed()
            screenshot(label)
            compose.runOnIdle {
                assertUiThread()
                assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
            }
            // Drive the Activity, not only its registry; each transition completes before return.
            val scenario=compose.activityRule.scenario
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { assertEquals(Lifecycle.State.CREATED,it.lifecycle.currentState) }
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals(Lifecycle.State.RESUMED,compose.activity.lifecycle.currentState)
                assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
            }
            compose.onAllNodes(isDialog()).assertCountEquals(1)
            compose.onNodeWithText("TEST-SAMSUNG · 4,82 km").assertIsDisplayed()
            click("Enregistrements sources · 3");click("Ouvrir l’enregistrement 1");waitFor("Données techniques brutes")
            compose.onNodeWithText("Fermer").performClick();waitFor("Enregistrements sources · 3")
            // Android removes the previous Dialog window asynchronously. Assert one surviving
            // window before the next touch; a persistent overlay still fails this bounded wait.
            compose.waitUntil(10000) { compose.onAllNodesWithText("Fermer").fetchSemanticsNodes().size==1 }
            compose.onAllNodes(isDialog()).assertCountEquals(1)
            compose.onNodeWithText("Fermer").performClick();click("Importer / choisir la période")
            compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().assertTextContains("2026-09-02")
            click("Lire toute la période");waitFor("Toutes les pages ont été lues")
            click("Importer et conserver Health Connect");waitFor("Import conservé")
            assertEquals(3,data.current(t,t.plusSeconds(1801)).records.size)
            assertEquals(samsung,data.history(samsung.key).single().raw)
        } finally {
            // Dispose the Activity/composition while its synthetic store is still available.
            // ActivityScenario.close() remains visible to the rule's normal teardown.
            try { compose.activityRule.scenario.close() } finally { db.helper.close() }
        }
    }
    @Test fun galaxyThirtyDaysImportMergeCompareAndReturn()=journey("411x891")
    @Test @Config(qualifiers="fr-rFR-w360dp-h640dp") fun smallPhoneControlsStayReachable()=journey("360x640")
    @Test @Config(qualifiers="fr-rFR-w411dp-h891dp") fun largeFontStillAllowsSourceComparison() {
        journey("411x891-font130",fontScale=1.3f)
    }

    @Test fun workerCompletionThenLifecycleReturnDisposesOnTheUiThread() {
        val started=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        var disposed=false
        try {
            compose.setContent {
                var ready by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    ready=withContext(Dispatchers.Default) {
                        started.complete(Unit)
                        release.await()
                        true
                    }
                }
                SideEffect { assertUiThread() }
                DisposableEffect(Unit) {
                    assertUiThread()
                    onDispose { assertUiThread();disposed=true }
                }
                // Replace a subtree, exercising UiApplier.remove rather than only updating text.
                if(ready) androidx.compose.material3.Text("SYNTHETIC ready")
                else androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.Text("SYNTHETIC pending")
                    androidx.compose.material3.Text("SYNTHETIC staged child")
                }
            }
            compose.waitUntil(20000) { started.isCompleted }
            compose.onNodeWithText("SYNTHETIC pending").assertIsDisplayed()
            release.complete(Unit)
            compose.waitUntil(20000) { compose.onAllNodesWithText("SYNTHETIC ready").fetchSemanticsNodes().size==1 }
            compose.onNodeWithText("SYNTHETIC pending").assertDoesNotExist()
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitForIdle()
            compose.runOnIdle { assertEquals(Lifecycle.State.RESUMED,compose.activity.lifecycle.currentState) }
            compose.onNodeWithText("SYNTHETIC ready").assertIsDisplayed()
        } finally {
            release.complete(Unit)
            compose.activityRule.scenario.close()
        }
        assertTrue("Activity close must dispose its composition before returning",disposed)
    }
}
