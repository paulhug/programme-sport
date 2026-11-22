package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.error.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungDiagnosticJourneyTest {
    @get:Rule val compose=createComposeRule()
    private lateinit var db:SyntheticHealthDatabase
    @Before fun setup() { db=SyntheticHealthDatabase() }
    @After fun close() { db.helper.close() }
    private fun waitFor(text:String)=compose.waitUntil(20000) { compose.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty() }
    private fun capture(name:String) {
        val file=File("build/screenshots/samsung-run50-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun open() {
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
                SamsungHealthEntry(dataOverride=db.data,transportOverride=SyntheticSamsungTransport()) {}
            }
        } }
        waitFor("Tes données sont organisées")
    }
    @Test fun zeroPageFailureShowsExactTaskAndStageWithNoFalseConfirmation() {
        val t=SyntheticSamsungTransport();t.records={ throw HealthDataException(ErrorCode.ERR_INVALID_INPUT,"SYNTHETIC PRIVATE PAYLOAD") }
        val run=runBlocking { val i=SamsungDataImport(db.data,t);i.collect(i.begin(EpisodeFixtures.choice().copy(families=listOf("RECORD:EXERCISE"))).id) }
        assertTrue(run.partial);assertEquals(0,run.pages)
        open();waitFor("Lecture à reprendre")
        compose.onNodeWithText("1 octobre 2026",substring=true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("SAMSUNG_REQUEST_ERROR",substring=true).assertCountEquals(0)
        compose.onAllNodesWithTag("health-pending-diagnostic").assertCountEquals(0)
        compose.onAllNodesWithText("0 éléments · 0 pages conservées").assertCountEquals(0)
        capture("360x640-first-page-count")
        compose.onAllNodesWithText("Étape : lecture Samsung Health").assertCountEquals(0)
        val task=run.tasks.single()
        val diagnostic=requireNotNull(task.diagnostic)
        val fault=requireNotNull(diagnostic.fault)
        assertEquals(task.id,run.firstTaskId)
        assertEquals("RECORD:EXERCISE",task.spec.getValue("kind").jsonPrimitive.content)
        assertEquals(HealthImportCode.SAMSUNG_REQUEST_ERROR,fault.code)
        assertEquals(HealthFailureReason.SDK_INVALID_INPUT,fault.reason)
        assertEquals(HealthImportStage.SDK_READ,fault.stage)
        assertEquals(ErrorCode.ERR_INVALID_INPUT,fault.sdkCode)
        capture("360x640-first-page-stage")
        compose.onNodeWithText("Séances sportives").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2 octobre 2026",substring=true).assertExists()
        assertEquals("2026-10-01",run.request.getValue("from").jsonPrimitive.content)
        assertEquals("2026-10-02",run.request.getValue("until").jsonPrimitive.content)
        compose.onAllNodesWithText("SYNTHETIC PRIVATE PAYLOAD",substring=true).assertCountEquals(0)
        compose.onAllNodesWithText("Importer et conserver").assertCountEquals(0)
        compose.onAllNodesWithText("Conserver cet import partiel").assertCountEquals(0)
        compose.onNodeWithText("Reprendre la synchronisation").performScrollTo().assertIsEnabled()
        capture("360x640-first-page-actions")
    }
}
