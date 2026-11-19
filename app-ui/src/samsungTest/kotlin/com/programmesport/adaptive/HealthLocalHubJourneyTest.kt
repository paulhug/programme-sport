package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class HealthLocalHubJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun localHubDoesNotContactProviderEvenWithAutomaticImportConfigured() {
        val db=SyntheticHealthDatabase();val data=db.data;var calls=0
        val fake=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String):Boolean {calls++;error("No provider calls from local hub")}
            override suspend fun reserve(type:String):String {calls++;error("No provider calls from local hub")}
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {calls++;error("No provider calls from local hub")}
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {calls++;error("No provider calls from local hub")}
        }
        data.setting("hc_auto_choice",HealthConnectImportChoice("2026-03-01","2026-10-05","UTC",listOf("ExerciseSessionRecord"),true).json().toString())
        val restore=StateRestorationTester(compose)
        try {
            restore.setContent {MaterialTheme {HealthConnectDataEntry(data,fake,browseOnly=true,onSources={},onAssistant={}) {}}}
            compose.awaitOrDump("Archive locale ouverte") {compose.onAllNodesWithText("Samsung et Health Connect partagent",substring=true).fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodesWithText("Lire toute la période").assertCountEquals(0)
            compose.onNodeWithTag("health-browse-15-min").performScrollTo().performClick()
            compose.onNodeWithTag("health-browse-window").performScrollTo().assertTextContains("Fenêtre",substring=true)
            compose.onNodeWithText("Période suivante").performScrollTo().performClick()
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("health-browse-window").performScrollTo().assertTextContains("00:15",substring=true)
            assertEquals(0,calls)
        } finally {db.helper.close()}
    }
    @Test fun largeRawRecordHasAnExplicitLimitAndItsOriginalElementsRemainReachable() {
        val record=RawHealthRecord(RecordKey("SYNTHETIC","ExerciseType","large"),MeasureTime("2026-03-12T08:00:00Z"),
            Provenance(null,sdkVersion="test"),"2026-10-04T00:00:00Z",buildJsonObject {put("SYNTHETIC_ARRAY",JsonArray((0..50000).map {JsonPrimitive(it)}))})
        compose.setContent {MaterialTheme {SamsungRecordDetail(record) {}}}
        compose.onNodeWithText("Données techniques brutes").performScrollTo().performClick()
        compose.awaitOrDump("Limite de vue JSON explicite") {compose.onAllNodesWithTag("health-technical-limit").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Revenir à la fiche lisible").performScrollTo().performClick()
        compose.onNodeWithText("SYNTHETIC_ARRAY",substring=true).performScrollTo().performClick()
        compose.onNodeWithText("Élément 1 : 0",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Page suivante").performScrollTo().performClick()
        compose.onNodeWithText("Élément 21 : 20",substring=true).performScrollTo().assertIsDisplayed()
        assertEquals(50001,record.fields["SYNTHETIC_ARRAY"]!!.jsonArray.size)
    }
}
