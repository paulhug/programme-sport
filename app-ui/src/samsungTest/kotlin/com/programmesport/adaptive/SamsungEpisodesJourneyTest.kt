package com.programmesport.adaptive

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.io.File
import java.time.*
import java.util.TimeZone
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native phone-sized rendering over explicitly SYNTHETIC SQL fixtures; no Samsung service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamsungEpisodesJourneyTest {
    // Archive reads resume from IO; v2 applies composition on the Android owner thread.
    @get:Rule val compose=createComposeRule()
    private fun q(v:Number,u:String)=buildJsonObject { put("value",v);put("unit",u) }
    private fun at(second:Long)=EpisodeFixtures.t.plusSeconds(second).toString()
    private fun sources():List<RawHealthRecord> {
        val sleep=EpisodeFixtures.record(900,"SleepType",buildJsonObject {
            put("DURATION",q(450,"min"));put("SLEEP_SCORE",q(81,"score Samsung"))
            putJsonArray("SESSIONS") { add(buildJsonObject { putJsonArray("stages") {
                listOf("LIGHT" to 7200L,"DEEP" to 14400L,"AWAKE" to 16200L,"REM" to 28800L).fold(0L) { start,(stage,end)->
                    add(buildJsonObject { put("startTime",at(start));put("endTime",at(end));put("stage",stage) });end
                }
            } }) }
        }).copy(time=MeasureTime(at(0),at(28800)))
        val exercise=EpisodeFixtures.record(901,"ExerciseType",buildJsonObject {
            put("EXERCISE_TYPE","RUNNING");putJsonArray("SESSIONS") { add(buildJsonObject {
                put("startTime",at(32400));put("endTime",at(36000));put("duration",buildJsonObject { put("unit","duration");put("iso8601","PT1H") })
                put("distance",q(10000,"m"));put("calories",q(610,"kcal"));put("meanHeartRate",q(150,"bpm"))
                putJsonArray("log") { repeat(60) { i->add(buildJsonObject { put("timestamp",at(32400+i*60L));put("heartRate",q(140+i%20,"bpm"));put("speed",q(3,"m/s"));put("cadence",q(170,"movement/min")) }) } }
            }) }
        }).copy(time=MeasureTime(at(32400),at(36000)))
        val nocturnal=EpisodeFixtures.record(902,"HeartRateType",buildJsonObject {
            putJsonArray("SERIES_DATA") { repeat(96) { i ->add(buildJsonObject { put("startTime",at(i*300L));put("endTime",at(i*300L+60));put("heartRate",q(55+i%10,"bpm")) }) } }
        }).copy(time=MeasureTime(at(0),at(28800)))
        return listOf(sleep,exercise,nocturnal)
    }
    private fun click(label:String) {
        // Initialization and the resume check run on IO. Presence alone does not mean
        // the action is available: a disabled click must not race that work.
        compose.awaitOrDump("l’action Samsung disponible : $label") {
            compose.onAllNodes(hasText(label) and isEnabled()).fetchSemanticsNodes().size==1
        }
        compose.onNodeWithText(label).performScrollTo().performClick()
    }
    private fun waitFor(label:String)=compose.waitUntil(20_000) { compose.onAllNodesWithText(label,substring=true).fetchSemanticsNodes().isNotEmpty() }
    private fun screenshot(name:String) {
        val f=File("build/screenshots/samsung-episodes-$name.png");f.parentFile!!.mkdirs()
        f.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun journey(name:String) {
        val db=SyntheticHealthDatabase();val d=db.data
        val run=EpisodeFixtures.put(d,sources());d.confirm(run.id,true)
        val before=d.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.map { it.raw }
        var activity:Activity?=null;var life:Lifecycle?=null
        val tz=TimeZone.getDefault();TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
        try {
            compose.setContent { MaterialTheme {
                activity=LocalContext.current.samsungActivity();life=LocalLifecycleOwner.current.lifecycle
                SamsungHealthEntry(dataOverride=d,transportOverride=SyntheticSamsungTransport()) {}
            } }
            waitFor("Tes données sont organisées")
            compose.onNodeWithTag("health-tab-data").assertIsSelected()
            compose.onAllNodesWithText("Détail des imports").assertCountEquals(0)
            click("Sources et imports")
            click("Importer / choisir la période")
            compose.onNodeWithText("Du (AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-10-01")
            compose.onNodeWithText("Jusqu’au (exclu, AAAA-MM-JJ)").performScrollTo().performTextReplacement("2026-10-02")
            click("Consulter les 28 jours depuis cette date");waitFor("2 épisodes")
            compose.onNodeWithTag("health-search").performTextInput("Course")
            compose.onNodeWithTag("samsung-episode-RUN").assertExists()
            compose.onAllNodesWithTag("samsung-episode-SLEEP").assertCountEquals(0)
            compose.onNodeWithTag("health-search").performTextClearance()
            compose.onNodeWithTag("samsung-episode-SLEEP").performScrollTo().performClick()
            waitFor("Ta nuit");compose.onNodeWithText("Ta nuit").assertExists()
            compose.onNodeWithText("Score Samsung : 81 points Samsung").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("samsung-sleep-timeline").performScrollTo().assertIsDisplayed();screenshot("$name-sleep")
            compose.onNodeWithText("Éveil : 30 min · 6,3 % du temps couvert").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("samsung-metric-chart-0").performScrollTo().assertIsDisplayed()
            compose.runOnIdle {
                assertTrue(activity!!.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
                val registry=life as LifecycleRegistry
                registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE);registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_START);registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            waitFor("Ta nuit");compose.onNodeWithText("Ta nuit").assertExists()
            compose.onNodeWithTag("samsung-metric-chart-0").assertIsDisplayed() // same dialog and scroll after app comparison
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithTag("samsung-episode-RUN").performScrollTo().performClick()
            waitFor("Distance : 10 km");compose.onNodeWithText("Distance : 10 km").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("samsung-metric-chart-0").performScrollTo().assertIsDisplayed();screenshot("$name-run")
            click("Enregistrements sources · 1");click("Ouvrir l’enregistrement 1")
            waitFor("Données techniques brutes");click("Données techniques brutes")
            compose.awaitOrDump("la préparation asynchrone du JSON source") {
                compose.onAllNodesWithTag("samsung-raw-json").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("samsung-raw-json").assertTextContains("TEST-901",substring=true)
            compose.onNodeWithText("Fermer").performClick()
            compose.onNode(hasText("Course à pied") and hasAnyAncestor(isDialog()),useUnmergedTree=true).assertExists()
            assertEquals(before,d.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.map { it.raw })
        } finally { TimeZone.setDefault(tz);db.helper.close() }
    }
    @Test fun galaxySleepActivityAuditAndBackgroundReturn()=journey("411x891")
    @Test @Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp") fun compactLargeFontJourney() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        try { journey("360x640-font130") } finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }
    @Test fun normalImportCommitsAllPagesWithoutAnyConfirmation() {
        val db=SyntheticHealthDatabase();val d=db.data;val transport=SyntheticSamsungTransport()
        var calls=0
        val factory:(HealthDataStore,SamsungReadTransport)->SamsungDataImport={data,t-> SamsungDataImport(data,t) { task,_ ->
            object: ArchiveGateway {
                override suspend fun canRead(stream:String)=true
                override suspend fun page(c:ArchiveCursor):ArchiveBatch {
                    calls++;val n=c.page.toInt()
                    val raw=EpisodeFixtures.record(n+1).copy(time=MeasureTime(Instant.now().minusSeconds(10).toString()))
                    return ArchiveBatch(c,c.copy(page=c.page+1,token=if(n==2)null else "TEST-${n+1}",complete=n==2),listOf(raw),requestContext=task.spec)
                }
            } to "test"
        } }
        compose.setContent { MaterialTheme { SamsungHealthEntry(dataOverride=d,transportOverride=transport,importerOverride=factory) {} } }
        waitFor("Tes données sont organisées");click("Importer / choisir la période")
        val selected=setOf("RECORD:EXERCISE","RECORD:HEART_RATE","RECORD:SLEEP")
        val all=SamsungRecordType.entries.map {"RECORD:${it.name}"}+SamsungAggregateKind.entries.map {"TOTAL:${it.name}"}
        click("Mesures à autoriser · ${all.size} familles")
        all.filterNot {it in selected}.forEach {id ->
            compose.onNodeWithTag("samsung-import-family-$id").performScrollTo().assertIsOn().performClick().assertIsOff()
        }
        selected.forEach {id->compose.onNodeWithTag("samsung-import-family-$id").performScrollTo().assertIsOn()}
        click("Mesures à autoriser · 3 familles")
        click("Lire toute la période")
        compose.awaitOrDump("the three-family import reaches its visible result",20_000) {
            calls==9 && (compose.onAllNodesWithText("Importer et conserver").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("À jour",substring=true).fetchSemanticsNodes().isNotEmpty())
        }
        // Three selected families × three pages; neither per-page nor final confirmation.
        assertEquals(9,calls)
        compose.onAllNodesWithText("Confirmer et conserver cette page").assertCountEquals(0)
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        compose.onAllNodesWithText("Conserver cet import partiel").assertCountEquals(0)
        compose.onAllNodesWithText("Voir le détail de l’import").assertCountEquals(0)
        waitFor("À jour")
        assertEquals(9,d.runs().single().pages)
        assertFalse(SamsungImportChoice.decode(d.runs().single().request).automatic)
        assertNull(d.setting("auto_choice"));assertNull(d.setting("auto_last"))
        assertEquals(3,d.current(EpisodeFixtures.t,Instant.now().plusSeconds(20)).records.size)
        assertEquals(HealthImportStatus.CONFIRMED,d.runs().single().status)
        // Automatic consent is its own existing control, never a side effect of reading.
        click("Sources et imports");click("Importer / choisir la période")
        compose.onNodeWithTag("samsung-auto-choice").performScrollTo().assertIsOff().performClick()
        compose.awaitOrDump("the explicit automatic consent is saved",20_000) {
            compose.onAllNodes(hasTestTag("samsung-auto-choice") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                d.setting("auto_choice")!=null
        }
        val automatic=SamsungImportChoice.decode(Json.parseToJsonElement(requireNotNull(d.setting("auto_choice"))).jsonObject)
        assertTrue(automatic.automatic);assertEquals(selected,automatic.families.toSet())
        assertEquals(9,calls)
        compose.onNodeWithTag("samsung-auto-choice").performScrollTo().assertIsDisplayed().assertIsOn().performClick()
        compose.awaitOrDump("the explicit automatic consent can be revoked",20_000) {
            compose.onAllNodes(hasTestTag("samsung-auto-choice") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                d.setting("auto_choice")==null
        }
        compose.onNodeWithTag("samsung-auto-choice").assertIsOff()
        assertNull(d.setting("auto_last"));assertEquals(9,calls)
        assertEquals(3,d.current(EpisodeFixtures.t,Instant.now().plusSeconds(20)).records.size)
        db.helper.close()
    }
}
