package com.programmesport.adaptive

import android.database.Cursor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import com.programmesport.healtharchive.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real archive and screen navigation; only the requested SQLite source read is made unavailable. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,qualifiers="fr-rFR-w411dp-h1000dp")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthSourceRevisionFailureJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun click(text:String) {
        compose.awaitOrDump("action available: $text") {shown(text)}
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
    private fun shown(text:String)=compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    @Test fun anUnreadableChosenRevisionCannotKeepShowingThePreviouslyOpenedRecord() {
        HealthFactDatabase().use { db->
            val unavailable=AtomicBoolean(false)
            val failedReads=AtomicInteger()
            val storage=object:SupportSQLiteDatabase by db.db {
                override fun query(query:SupportSQLiteQuery):Cursor {
                    if(unavailable.get() && query.sql=="SELECT pageId,item FROM revisions WHERE id=?") {
                        failedReads.incrementAndGet()
                        throw java.io.IOException("SYNTHETIC_SOURCE_UNAVAILABLE")
                    }
                    return db.db.query(query)
                }
            }
            val data=HealthDataStore(storage)
            val seeded=HealthFactFixture.record(type="ExerciseSessionRecord",producer="SYNTHETIC-app",
                fields=buildJsonObject {put("exerciseType",57)})
            val old=seeded.copy(provenance=seeded.provenance.copy(model="SYNTHETIC-old"))
            HealthFactFixture.put(data,listOf(old))
            HealthFactFixture.put(data,listOf(old.copy(provenance=old.provenance.copy(
                model="SYNTHETIC-current",clientRecordVersion=2,
                modifiedAt=HealthFactFixture.t.plusSeconds(2).toString()))))
            val versions=data.historyRevisions(old.key)
            assertEquals(2,versions.size)
            val before=data.runs()
            compose.setContent {MaterialTheme {HealthConnectDataEntry(dataOverride=data,browseOnly=true) {}}}
            compose.awaitOrDump("local archive opened") {shown("Samsung et Health Connect partagent les mêmes épisodes, avec toutes les sources conservées.")}
            compose.onNodeWithTag("health-browse-date").performScrollTo().performTextReplacement("2026-10-09")
            click("1 j")
            compose.awaitOrDump("current episode available") {compose.onAllNodesWithTag("hc-episode-RUN").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("hc-episode-RUN").performScrollTo().performClick()
            click("Sources et audit · 1 records")
            click("Ouvrir le record source 1")
            compose.awaitOrDump("current source opened") {shown("Modèle : SYNTHETIC-current")}
            click("Historique des révisions source")
            val previous="Révision 2 · ${versions[1].take(12)}"
            compose.awaitOrDump("revision choices shown") {shown(previous)}
            unavailable.set(true)
            click(previous)
            compose.awaitOrDump("chosen source failure surfaced") {failedReads.get()>0 && shown("Source locale indisponible, sans remplacement supposé.")}
            compose.onNodeWithText("Modèle : SYNTHETIC-current").assertDoesNotExist()
            // The prior valid source remains stored, and a fresh explicit choice can recover.
            unavailable.set(false)
            assertEquals(versions,data.historyRevisions(old.key))
            assertEquals(before,data.runs())
            click("Ouvrir le record source 1")
            compose.awaitOrDump("current source can reopen") {shown("Modèle : SYNTHETIC-current")}
            click("Historique des révisions source")
            click("Révision 1 · ${versions[0].take(12)}")
            compose.awaitOrDump("choosing the already open revision keeps its valid record") {shown("Modèle : SYNTHETIC-current")}
            click("Historique des révisions source")
            click(previous)
            compose.awaitOrDump("historical source opens on explicit retry") {shown("Modèle : SYNTHETIC-old")}
            assertEquals(before,data.runs())
        }
    }
}
