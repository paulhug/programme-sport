package com.programmesport.adaptive

import android.app.Application
import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="fr-rFR-w411dp-h1000dp")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthConnectCivilZoneJourneyTest {
    private var database:HealthFactDatabase?=null
    private lateinit var previousZone:TimeZone
    @get:Rule(order=0) val resources=object:ExternalResource() {
        override fun before() {previousZone=TimeZone.getDefault();TimeZone.setDefault(TimeZone.getTimeZone("UTC"))}
        override fun after() {database?.close();TimeZone.setDefault(previousZone)}
    }
    @get:Rule(order=1) val compose=createComposeRule()
    private fun seed():Pair<HealthFactDatabase,Instant> {
        val db=HealthFactDatabase().also {database=it}
        val at=LocalDate.now(ZoneOffset.UTC).minusDays(1).atTime(0,30).toInstant(ZoneOffset.UTC)
        HealthFactFixture.put(db.data,listOf(HealthFactFixture.record(id="SYNTHETIC-device-zone",a=at,b=at.plusSeconds(1800),
            type="ExerciseSessionRecord",fields=buildJsonObject {put("exerciseType",56)})))
        return db to at
    }
    private fun date(at:Instant,zone:String)=at.atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm",Locale.FRENCH))

    @Test fun deviceZoneChangeRefreshesMountedArchiveAndKeepsConfirmedImportChoiceExact() {
        val (db,at)=seed()
        val choice=HealthConnectImportChoice("2026-03-01","2026-04-01","Europe/Paris",listOf("WeightRecord"))
        db.data.setting("hc_auto_choice",choice.json().toString())
        val original=db.data.setting("hc_auto_choice")
        val imports=db.data.runs()
        compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=db.data,browseOnly=true) {}}}
        compose.awaitOrDump("initial archive device day",30_000) {
            compose.onAllNodesWithTag("hc-episode-RUN").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("hc-episode-RUN").assertTextContains(date(at,"UTC"),substring=true)
        compose.runOnIdle {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
            ApplicationProvider.getApplicationContext<Application>().sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        }
        compose.awaitOrDump("mounted archive relabelled for new device day",15_000) {
            compose.onAllNodesWithText(date(at,"Pacific/Honolulu"),substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("hc-view-window").assertTextContains("Pacific/Honolulu",substring=true)
        assertEquals(original,db.data.setting("hc_auto_choice"))
        assertEquals(imports,db.data.runs())
    }

    @Test fun resumedArchiveReReadsNewlyPublishedRecordsWithoutStartingAnotherImport() {
        val (db,at)=seed()
        lateinit var lifecycle:LifecycleRegistry
        compose.setContent {
            val owner=LocalLifecycleOwner.current
            SideEffect {lifecycle=owner.lifecycle as LifecycleRegistry}
            MaterialTheme {HealthConnectDataEntry(dataOverride=db.data,browseOnly=true) {}}
        }
        compose.awaitOrDump("initial archive",30_000) {compose.onAllNodesWithTag("hc-episode-RUN").fetchSemanticsNodes().size==1}
        compose.runOnIdle {lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE);lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)}
        HealthFactFixture.put(db.data,listOf(HealthFactFixture.record(id="SYNTHETIC-published-while-away",a=at.plusSeconds(7200),b=at.plusSeconds(9000),
            type="ExerciseSessionRecord",fields=buildJsonObject {put("exerciseType",56)})))
        val imports=db.data.runs()
        compose.runOnIdle {lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START);lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)}
        compose.awaitOrDump("new publication visible on resume",15_000) {compose.onAllNodesWithTag("hc-episode-RUN").fetchSemanticsNodes().size==2}
        assertEquals(imports,db.data.runs())
    }
}
