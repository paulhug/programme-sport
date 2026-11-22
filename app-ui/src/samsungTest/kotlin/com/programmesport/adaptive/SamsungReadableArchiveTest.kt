package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.SamsungPresentation
import com.samsung.android.sdk.health.data.request.DataType
import java.io.File
import java.nio.file.Files
import java.util.TimeZone
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Synthetic local encrypted archive, 17 fixture records. No Samsung service, private data or LLM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamsungReadableArchiveTest {
    @get:Rule val compose=createComposeRule()
    private fun archive(more: Boolean = false): Pair<ReviewedHealthPages, List<RawHealthRecord>> {
        val key=KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val archive=ReviewedHealthPages(Files.createTempDirectory("SYNTHETIC-readable-").toFile()) { key }
        val records=(1..17).map { i -> RawHealthRecord(RecordKey("samsung_direct","ExerciseType","TEST-$i"),
            MeasureTime("2025-09-27T10:43:59.268Z", "2025-09-27T10:54:10.908Z",7200,7200),
            Provenance("com.sec.android.app.shealth",deviceId="SYNTHETIC-DEVICE",sdkVersion="TEST-SDK"),"2025-10-01T00:00:00Z",
            Json.parseToJsonElement("""{"routePolicy":"EXCLUDED","EXERCISE_TYPE":"BIKING","CUSTOM_TITLE":null,"SESSIONS":[{"startTime":"2025-09-27T10:43:59.268Z","duration":{"iso8601":"PT10M11.64S","unit":"duration"},"calories":{"value":66.75,"unit":"kcal"},"meanHeartRate":{"value":100,"unit":"bpm"},"maxHeartRate":{"value":105,"unit":"bpm"},"distance":null,"routeStatus":"EXCLUDED_BY_POLICY"}]}""").jsonObject) }
        val id="a".repeat(32); val before=ArchiveCursor("test",id,null)
        archive.confirm(id,ArchiveBatch(before,before.copy(page=1,complete=!more,token=if(more)"TEST-NEXT" else null),records,requestContext=SamsungReadPlan("RECORD:EXERCISE","2025-09-27","2025-10-04","Europe/Paris").json()),true)
        return archive to records
    }
    private fun capture(name:String) {
        val f=File("build/screenshots/samsung-readable-$name.png"); f.parentFile!!.mkdirs()
        f.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun journey(name:String) {
        val (archive, records)=archive(); val before=records.map(SamsungPresentation::technicalJson)
        val tz=TimeZone.getDefault();TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
        try {
            compose.setContent { MaterialTheme { SamsungHealthDiagnosticEntry(archive) {} } }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Voir les 17 éléments").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Voir les 17 éléments").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Archive · 17 éléments").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("samsung-record-0").performScrollTo().assertIsDisplayed()
            capture("$name-list")
            // Every one of the 17 entries is reachable; the last opens its own exact record.
            (0..16).forEach { compose.onNodeWithTag("samsung-record-$it").performScrollTo().assertIsDisplayed() }
            compose.onNodeWithTag("samsung-record-16").performClick()
            compose.onNodeWithText("Vélo",useUnmergedTree=true).assertExists()
            compose.onNodeWithText("Élément 17 / 17").assertExists()
            compose.onNodeWithText("Donnée précédente").performScrollTo().performClick()
            compose.onNodeWithText("Élément 16 / 17").assertExists()
            compose.onNodeWithText("Donnée suivante").performScrollTo().performClick()
            compose.onNodeWithText("Élément 17 / 17").assertExists()
            compose.onNodeWithText("Début : 27/09/2025 12:43:59.268 · Europe/Paris (UTC+02:00)").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Durée : 10 min 11,64 s").performScrollTo().assertIsDisplayed()
            capture("$name-detail")
            compose.onNodeWithText("Énergie dépensée : 66,75 kcal").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("FC maximale : 105 bpm").performScrollTo().assertIsDisplayed()
            compose.onAllNodesWithText("distance\":null",substring=true).assertCountEquals(0)
            compose.onAllNodesWithText("Distance : 0",substring=true).assertCountEquals(0)
            compose.onNodeWithText("Vérifier · Durée").performScrollTo().performClick()
            compose.onNodeWithText("Valeur normalisée : 611.640000000 s").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Source : samsung_direct / ExerciseType / TEST-17").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Revenir aux mesures").performScrollTo().performClick()
            compose.onNodeWithText("Données techniques brutes").performScrollTo().performClick()
            compose.awaitOrDump("la préparation asynchrone du JSON source") {
                compose.onAllNodesWithTag("samsung-raw-json").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("samsung-raw-json").assertExists()
            val raw=compose.onNodeWithTag("samsung-raw-json").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            assertEquals(before.last(),raw)
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithText("Archive · 17 éléments").assertExists()
            assertEquals(before,(archive.page("a".repeat(32),0)!!.upserts.map(SamsungPresentation::technicalJson)))
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithText("Archives confirmées (1)").assertExists()
        } finally { TimeZone.setDefault(tz) }
    }
    @Test fun galaxySizedReadableArchive()=journey("411x891")
    @Test @Config(qualifiers="fr-rFR-w360dp-h640dp",sdk=[34]) fun smallPhoneLargeFontReadableArchive() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        try { journey("360x640-font130") } finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }
    @Test fun secondEncryptedSourcePageCanBeOpenedWithoutSamsungService() {
        val (archive,records)=archive(more=true)
        val first=archive.page("a".repeat(32),0)!!
        val last=records.last().copy(key=records.last().key.copy(externalId="TEST-PAGE-2"))
        archive.confirm("a".repeat(32),ArchiveBatch(first.after,first.after.copy(page=2,complete=true,token=null),listOf(last),requestContext=first.requestContext),true)
        compose.setContent { MaterialTheme { SamsungHealthDiagnosticEntry(archive) {} } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Voir les 18 éléments").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Voir les 18 éléments").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Page source suivante").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Page source suivante").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Page source 2 / 2.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasTestTag("samsung-record-1")).assertCountEquals(0)
        compose.onNodeWithTag("samsung-record-0").performScrollTo().performClick()
        compose.onNodeWithText("Données techniques brutes").performScrollTo().performClick()
        compose.awaitOrDump("la préparation asynchrone du JSON source") {
            compose.onAllNodesWithTag("samsung-raw-json").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("samsung-raw-json").assertTextContains("TEST-PAGE-2",substring=true)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Page source précédente").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Page source 1 / 2.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("samsung-record-16").performScrollTo().assertIsDisplayed()
    }
    @Test fun fullTechnicalJsonAndFineSeriesRemainBrowsableBeyondOldTruncation() {
        val source=archive().second.first()
        val logs=JsonArray((1..240).map { i -> buildJsonObject {
            put("timestamp","2025-09-27T10:43:59.268Z")
            put("heartRate",buildJsonObject { put("unit","bpm");put("value",i) })
        } })
        val record=source.copy(fields=buildJsonObject { put("SERIES_DATA",logs); put("lastFutureField","TEST-END-OF-RAW") })
        val expected=SamsungPresentation.technicalJson(record);assertTrue(expected.length>16000)
        compose.setContent { MaterialTheme { SamsungRecordDetail(record) {} } }
        compose.onNodeWithText("Série temporelle · 240 éléments — ouvrir").performScrollTo().performClick()
        compose.onNodeWithText("Élément 1 — ouvrir").performScrollTo().performClick()
        compose.onNodeWithText("Fréquence cardiaque : 1 bpm").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Retour au niveau précédent").performScrollTo().performClick()
        compose.onNodeWithText("Page suivante").performScrollTo().performClick()
        compose.onNodeWithText("Élément 21 — ouvrir").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Données techniques brutes").performScrollTo().performClick()
        compose.awaitOrDump("la préparation asynchrone du JSON source") {
            compose.onAllNodesWithTag("samsung-raw-json").fetchSemanticsNodes().isNotEmpty()
        }
        val actual=StringBuilder()
        repeat((expected.length+3999)/4000) { index ->
            actual.append(compose.onNodeWithTag("samsung-raw-json").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text)
            if((index+1)*4000<expected.length) compose.onNodeWithText("Page suivante").performScrollTo().performClick()
        }
        assertEquals(expected,actual.toString()); assertTrue(actual.contains("TEST-END-OF-RAW"))
    }
    @Test fun healthConnectFinePointAuditKeepsItsOwnInstantAndRawOffset() {
        val source=archive().second.first()
        val record=source.copy(key=RecordKey("health_connect","HeartRateRecord","SYNTHETIC-HC"),fields=buildJsonObject {
            putJsonArray("samples") { add(buildJsonObject {
                put("time","2025-09-27T10:44:59.268Z")
                put("beatsPerMinute",buildJsonObject { put("unit","bpm");put("value",123) })
            }) }
        })
        compose.setContent { MaterialTheme { SamsungRecordDetail(record) {} } }
        compose.onNodeWithText("Mesures horodatées · 1 éléments — ouvrir").performScrollTo().performClick()
        compose.onNodeWithText("Élément 1 — ouvrir").performScrollTo().performClick()
        compose.onNodeWithText("Vérifier · Fréquence cardiaque").performScrollTo().performClick()
        compose.onNodeWithText("Horodatage source exact : 2025-09-27T10:44:59.268Z").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Décalage fourni au début du record : +02:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Valeur normalisée : 123 bpm").performScrollTo().assertIsDisplayed()
    }
    @Test fun everyOfficialSdkSportHasAnExplicitFrenchLabel() {
        assertEquals(DataType.ExerciseType.PredefinedExerciseType.entries.map { it.name }.toSet(),SamsungPresentation.sports.keys)
    }
}
