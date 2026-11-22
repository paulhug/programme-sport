package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import android.database.Cursor
import com.programmesport.healtharchive.HealthDataStore
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.experience.health.SeriesKey
import com.programmesport.healtharchive.HealthMetricExplorer
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Four synthetic measures, real archive, period navigation, source dialog and restoration. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthHistorySelectionRefreshJourneyTest {
    @get:Rule val compose=createComposeRule()

    private fun selectColumn(x:Float) {
        compose.awaitOrDump("current period chart ready",30000) {
            compose.onAllNodesWithTag("health-history-chart").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("health-history-chart").performScrollTo()
            .performTouchInput {click(percentOffset(x,.5f))}
        compose.mainClock.advanceTimeBy(400)
    }
    private fun detail(text:String)=compose.onNode(hasAnyAncestor(hasTestTag("health-history-detail")) and hasText(text,substring=true))

    @Test fun reopeningHealthKeepsKnownHomeAndGraphWhileArchiveRefreshIsBlocked() {
        HealthFactDatabase().use { fixture ->
            val today=LocalDate.of(2026,10,19)
            val now=today.atTime(12,0).toInstant(ZoneOffset.UTC)
            val received=(0..365).map { day ->
                HealthFactFixture.record(id="SYNTHETIC-known-$day",a=today.minusDays(day.toLong()).atTime(8,0).toInstant(ZoneOffset.UTC),
                    b=null,type="WeightRecord",v=70+day%3)
            }
            val events=(0..29).flatMap { day ->
                val wake=today.minusDays(day.toLong()).atTime(7,0).toInstant(ZoneOffset.UTC)
                val start=wake.minusSeconds(8*3600)
                val sport=wake.minusSeconds(15*3600)
                listOf(
                    HealthFactFixture.record(id="SYNTHETIC-known-night-$day",a=start,b=wake,type="SleepSessionRecord",fields=buildJsonObject {
                        putJsonArray("stages") {add(buildJsonObject {put("stage",4);put("startTime",start.toString());put("endTime",wake.toString())})}
                    }),
                    HealthFactFixture.record(id="SYNTHETIC-known-activity-$day",a=sport,b=sport.plusSeconds(2700),type="ExerciseSessionRecord",fields=buildJsonObject {
                        put("exerciseType",8);put("title","SYNTHETIC-known-run")
                    }),
                )
            }
            HealthFactFixture.put(fixture.data,received+events)
            val visible=mutableStateOf(true)
            val store=mutableStateOf(fixture.data)
            compose.setContent {MaterialTheme {
                if(visible.value)Health2027({}, {}, {_,_->},dataOverride=store.value,clock={now})
            }}
            fun homeReady()=compose.awaitOrDump("dernière mesure connue de l'accueil",30000) {
                compose.onAllNodesWithTag("health-line-weight").fetchSemanticsNodes().isNotEmpty()
            }
            fun visibleTexts(tag:String)=compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),useUnmergedTree=true).fetchSemanticsNodes()
                .flatMap {it.config[SemanticsProperties.Text]}.map {it.text}
            fun sleepGraphReady()=compose.awaitOrDump("courbe des nuits déjà connues",30000) {
                compose.onAllNodesWithTag("health-sleep-trend").fetchSemanticsNodes().isNotEmpty()
            }
            homeReady()
            val knownNight=visibleTexts("health-object-SLEEP").also {assertTrue(it.isNotEmpty())}
            val knownActivity=visibleTexts("health-object-ACTIVITY").also {assertTrue(it.isNotEmpty())}
            compose.onNodeWithTag("health-family-SLEEP").performScrollTo().performClick()
            sleepGraphReady()
            val knownSleepGraph=compose.onNodeWithTag("health-sleep-trend").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].single()
            compose.onNodeWithTag("health-back").performScrollTo().performClick()
            homeReady()
            val knownWeight=compose.onNodeWithTag("health-line-weight").fetchSemanticsNode()
                .config[SemanticsProperties.Text].joinToString {it.text}
            compose.onNodeWithTag("health-family-BODY").assertExists()
            compose.onNodeWithTag("health-line-weight").performScrollTo().performClick()
            compose.awaitOrDump("graphe réel avant fermeture",30000) {
                compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty()
            }
            val knownGraph=compose.onNodeWithTag("health-metric-chart").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].single()
            compose.onNodeWithTag("health-back").performScrollTo().performClick()
            homeReady()
            compose.runOnIdle {visible.value=false}
            compose.waitForIdle()
            // Reopen the actual fixture database and a new Store. Neither SanteReads nor
            // HealthReadCache's owner-scoped RAM can supply this second composition.
            fixture.helper.close()
            val reopened=fixture.helper.writableDatabase
            val release=CountDownLatch(1)
            val guarded=object:SupportSQLiteDatabase by reopened {
                override fun query(query:SupportSQLiteQuery):Cursor {
                    if("browse_records" in query.sql || "FROM chunks" in query.sql) {
                        check(release.await(40,TimeUnit.SECONDS)) {"Synthetic refresh barrier was not released"}
                    }
                    return reopened.query(query)
                }
            }
            try {
                compose.runOnIdle {store.value=HealthDataStore(guarded);visible.value=true}
                homeReady()
                compose.onNodeWithTag("health-line-weight").assertTextEquals(knownWeight)
                compose.onNodeWithTag("health-family-BODY").assertExists()
                assertEquals("Known nights and their dates must survive reopening",knownNight,visibleTexts("health-object-SLEEP"))
                assertEquals("Known activities must survive reopening",knownActivity,visibleTexts("health-object-ACTIVITY"))
                compose.onAllNodesWithTag("health-loading").assertCountEquals(0)
                compose.onNodeWithTag("health-family-SLEEP").performScrollTo().performClick()
                sleepGraphReady()
                compose.onNodeWithTag("health-sleep-trend").assertContentDescriptionEquals(knownSleepGraph)
                compose.onNodeWithTag("health-back").performScrollTo().performClick()
                homeReady()
                compose.onNodeWithTag("health-line-weight").performScrollTo().performClick()
                compose.awaitOrDump("graphe connu avant la fin du rafraîchissement",30000) {
                    compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("health-metric-chart").assertContentDescriptionEquals(knownGraph)
                compose.onAllNodesWithTag("health-loading").assertCountEquals(0)
                assertEquals("Known data must be usable while physical archive reads remain blocked",1L,release.count)
                // A confirmed clear is not an ordinary refresh: no retained read may
                // resurrect its health values, nights or activities on the next screen.
                release.countDown()
                compose.repositoryFixture {store.value.clear(true)}
                compose.onNodeWithTag("health-back").performScrollTo().performClick()
                compose.awaitOrDump("archive vidée sans ancienne vue conservée",30000) {
                    compose.onAllNodesWithText("Pas encore de données Santé").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onAllNodesWithTag("health-line-weight").assertCountEquals(0)
                compose.onAllNodesWithTag("health-object-SLEEP").assertCountEquals(0)
                compose.onAllNodesWithTag("health-object-ACTIVITY").assertCountEquals(0)
                compose.onAllNodesWithTag("health-metric-chart").assertCountEquals(0)
            } finally {
                release.countDown()
                compose.runOnIdle {visible.value=false}
                compose.waitForIdle()
            }
        }
    }

    @Test fun anOlderImportKeepsTheSelectedYearThenItsDayOriginalAndReturn() {
        HealthFactDatabase().use { db ->
            fun weight(id:String,at:String,value:Int)=HealthFactFixture.record(id=id,
                a=Instant.parse(at),b=null,type="WeightRecord",v=value)
            val chosen=weight("SYNTHETIC-selected","2024-05-16T08:00:00Z",70)
            HealthFactFixture.put(db.data,listOf(weight("SYNTHETIC-first","2022-01-01T08:00:00Z",72),
                chosen,weight("SYNTHETIC-last","2026-12-30T08:00:00Z",71)))
            val chosenAt=Instant.parse(chosen.time.start)
            val original=db.data.current(chosenAt,chosenAt.plusSeconds(1)).records.single()
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(chosen))
            var now=Instant.parse("2026-12-31T12:00:00Z")
            lateinit var lifecycle:LifecycleRegistry
            val restoration=StateRestorationTester(compose)
            restoration.setContent {
                val owner=LocalLifecycleOwner.current
                SideEffect {lifecycle=owner.lifecycle as LifecycleRegistry}
                MaterialTheme {Health2027({}, {}, {_,_->},dataOverride=db.data,
                    initialMetricKey=HealthReading2027.keyText(key),clock={now})}
            }
            compose.awaitOrDump("initial metric ready",30000) {compose.onAllNodesWithTag("health-find-min").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-metric-history").performScrollTo().performClick()
            compose.awaitOrDump("five calendar years",30000) {
                compose.onAllNodesWithText("Mesures sur 3 années des 5",substring=true).fetchSemanticsNodes().isNotEmpty()
            }
            selectColumn(.3f) // 2023 is absent, never a zero or an original record.
            detail("2023 : aucune mesure de cette source").assertExists()
            compose.onNodeWithTag("health-history-open").assertDoesNotExist()
            selectColumn(.5f) // 2024, index 2 in the initial five columns.
            detail("2024 :").assertExists()

            compose.runOnIdle {lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)}
            compose.repositoryFixture {HealthFactFixture.put(db.data,listOf(weight("SYNTHETIC-older","2019-01-01T08:00:00Z",73)))}
            compose.runOnIdle {
                now=now.plusSeconds(121)
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            compose.awaitOrDump("older import extends the actual archive",30000) {
                compose.onAllNodesWithText("Mesures sur 4 années des 8",substring=true).fetchSemanticsNodes().isNotEmpty()
            }
            // Reusing the old index would now select empty 2021 instead of 2024.
            detail("2024 :").assertExists()
            restoration.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("selected year after restoration",30000) {
                compose.onAllNodes(hasAnyAncestor(hasTestTag("health-history-detail")) and hasText("2024 :",substring=true)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
            compose.awaitOrDump("year opened by months",30000) {compose.onAllNodesWithTag("health-history-res-month").fetchSemanticsNodes().any {it.config[androidx.compose.ui.semantics.SemanticsProperties.Selected]}}
            selectColumn(.375f) // May.
            detail("Mai 2024 :").assertExists()
            compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
            compose.awaitOrDump("month opened by days",30000) {compose.onAllNodesWithTag("health-history-res-day").fetchSemanticsNodes().any {it.config[androidx.compose.ui.semantics.SemanticsProperties.Selected]}}
            selectColumn(.5f) // May 16, among 31 days.
            detail("16 mai 2024 :").assertExists()
            compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
            compose.awaitOrDump("selected day in actual metric screen",30000) {compose.onAllNodesWithTag("health-find-min").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("health-find-min").performScrollTo().performClick()
            compose.onNodeWithTag("health-point-evidence").performScrollTo().performClick()
            compose.awaitOrDump("original source",30000) {compose.onAllNodesWithText("Données techniques brutes").fetchSemanticsNodes().isNotEmpty()}
            restoration.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("original source restored",30000) {compose.onAllNodesWithText("Données techniques brutes").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithTag("health-back").assertTextContains("Historique",substring=true).performScrollTo().performClick()
            compose.awaitOrDump("original selected day in history",30000) {
                compose.onAllNodes(hasAnyAncestor(hasTestTag("health-history-detail")) and hasText("16 mai 2024 :",substring=true)).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(original,db.data.source(original.revision))
            assertEquals(2,db.data.runs().size)
        }
    }
}
