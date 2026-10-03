package com.programmesport.adaptive

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import java.io.File
import java.time.*
import kotlinx.serialization.json.*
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
    @get:Rule val compose=createComposeRule()
    private val t=EpisodeFixtures.t.plusSeconds(43200)
    private fun q(v:Int,u:String)=buildJsonObject { put("value",v);put("unit",u) }
    private fun source(id:String,type:String,app:String,fields:JsonObject)=EpisodeFixtures.record(1,type,fields).copy(
        key=RecordKey("health_connect",type,id),time=MeasureTime(t.toString(),t.plusSeconds(1800).toString()),provenance=Provenance(app,deviceType=12,sdkVersion="SYNTHETIC"))
    private class Fake(val records:List<RawHealthRecord>):HealthConnectArchiveTransport {
        var snapshots=0
        override suspend fun allowed(type:String)=true
        override suspend fun reserve(type:String)="SYNTHETIC-TOKEN-$type"
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
            snapshots++
            return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),records.filter { it.key.type==type && Instant.parse(it.time.start)>=from && Instant.parse(it.time.start)<until })
        }
        override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),token,false,false)
    }
    private fun waitFor(label:String)=compose.waitUntil(20000) { compose.onAllNodesWithText(label,substring=true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(label:String)=compose.onNodeWithText(label).performScrollTo().performClick()
    private fun screenshot(name:String) {
        val file=File("build/screenshots/health-multi-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun journey(label:String) {
        val db=SyntheticHealthDatabase();val data=db.data
        val samsung=source("WATCH","ExerciseType","TEST-SAMSUNG",buildJsonObject {
            put("EXERCISE_TYPE","TREADMILL");putJsonArray("SESSIONS") { add(buildJsonObject { put("distance",q(4820,"m"));put("meanHeartRate",q(150,"bpm")) }) }
        }).copy(key=RecordKey("samsung_direct","ExerciseType","WATCH"),provenance=Provenance("TEST-SAMSUNG",sdkVersion="SYNTHETIC"))
        data.confirm(EpisodeFixtures.put(data,listOf(samsung)).id,true)
        val machine=source("MACHINE","ExerciseSessionRecord","TEST-TECHNOGYM",buildJsonObject { put("exerciseType",57) })
        val distance=source("DISTANCE","DistanceRecord","TEST-TECHNOGYM",buildJsonObject { put("distance",q(5000,"m")) })
        val fake=Fake(listOf(machine,distance));var life:Lifecycle?=null;var activity:Activity?=null
        try {
            compose.setContent { MaterialTheme { activity=LocalContext.current.healthActivity();life=LocalLifecycleOwner.current.lifecycle;HealthConnectDataEntry(data,fake) {} } }
            waitFor("Samsung et Health Connect partagent")
            compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-09-02")
            compose.onNodeWithText("Jusqu’au (exclu, AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-10-02")
            click("Lire toute la période")
            waitFor("Toutes les pages ont été lues")
            assertEquals(8,fake.snapshots) // 4 families × 2 windows; zero user page handling.
            click("Diagnostic · pages de cet import");waitFor("Détail de l’import Health Connect")
            compose.onNodeWithText("Page technique 1 /",substring=true).assertExists()
            click("Page source suivante");waitFor("Page technique 2 /")
            compose.onNodeWithText("Fermer").performClick()
            click("Importer et conserver Health Connect");waitFor("Import conservé")
            compose.onNodeWithTag("hc-episode-RUN").performScrollTo().performClick()
            waitFor("Distance : 5 km")
            compose.onNodeWithText("Distance : 5 km").performScrollTo().assertIsDisplayed()
            click("Comparer les valeurs des sources")
            compose.onNodeWithText("TEST-SAMSUNG · 4,82 km").performScrollTo().assertIsDisplayed()
            screenshot(label)
            compose.runOnIdle {
                assertTrue(activity!!.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
                (life as LifecycleRegistry).apply { handleLifecycleEvent(Lifecycle.Event.ON_PAUSE);handleLifecycleEvent(Lifecycle.Event.ON_STOP);handleLifecycleEvent(Lifecycle.Event.ON_START);handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
            }
            compose.onNodeWithText("TEST-SAMSUNG · 4,82 km").assertIsDisplayed()
            click("Sources et audit · 3 records");click("Ouvrir le record source 1");waitFor("Données techniques brutes")
            compose.onNodeWithText("Fermer").performClick();waitFor("Sources et audit · 3 records")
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
        } finally { db.helper.close() }
    }
    @Test fun galaxyThirtyDaysImportMergeCompareAndReturn()=journey("411x891")
    @Test @Config(qualifiers="fr-rFR-w360dp-h640dp") fun smallPhoneControlsStayReachable()=journey("360x640")
    @Test @Config(qualifiers="fr-rFR-w411dp-h891dp") fun largeFontStillAllowsSourceComparison() {
        val configuration=org.robolectric.RuntimeEnvironment.getApplication().resources.configuration
        configuration.fontScale=1.3f
        org.robolectric.RuntimeEnvironment.getApplication().resources.updateConfiguration(configuration,null)
        journey("411x891-font130")
    }
}
