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
import java.io.File
import kotlinx.serialization.json.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthArchiveOverviewTest {
    @get:Rule val compose=createComposeRule()
    private fun recordHistory(db:SyntheticHealthDatabase,id:String,source:HealthImportSource) {
        val run=HealthImportRun(id,JsonObject(emptyMap()),listOf(HealthImportTask("SYNTHETIC",JsonObject(emptyMap()))),
            "2026-10-01T10:00:00Z",HealthImportStatus.CONFIRMED,source=source,report=HealthImportReport(0,0,0,0,0,0,0))
        db.helper.writableDatabase.execSQL("INSERT INTO imports(id,payload,status) VALUES(?,?,?)",arrayOf(id,Json.encodeToString(HealthImportRun.serializer(),run),run.status.name))
    }
    @Test fun oneHundredForeignRunsCannotHideTheOtherChannelsConfirmation() {
        val db=SyntheticHealthDatabase()
        try {
            recordHistory(db,"SYNTHETIC-samsung",HealthImportSource.SAMSUNG_DIRECT)
            repeat(105) { recordHistory(db,"SYNTHETIC-hc-$it",HealthImportSource.HEALTH_CONNECT) }
            val result=db.data.importMilestones()
            assertEquals("SYNTHETIC-samsung",result[HealthImportSource.SAMSUNG_DIRECT]!!.single().id)
            assertEquals("SYNTHETIC-hc-104",result[HealthImportSource.HEALTH_CONNECT]!!.single().id)
        } finally { db.helper.close() }
    }
    @Test fun commonCentreSeparatesPartialSamsungFromConfirmedHcAndRoutesTheAction() {
        val db=SyntheticHealthDatabase();var samsungOpened=false;var hcOpened=false
        try {
            recordHistory(db,"SYNTHETIC-hc",HealthImportSource.HEALTH_CONNECT)
            val run=db.data.begin(buildJsonObject { put("families",JsonArray(listOf(JsonPrimitive("EXERCISE"))));put("from","2026-01-01T00:00:00Z");put("until","2026-02-01T00:00:00Z");put("zone","UTC") },
                listOf(HealthImportTask("SYNTHETIC-task",buildJsonObject { put("kind","RECORD:EXERCISE") })),source=HealthImportSource.SAMSUNG_DIRECT)
            db.data.startTask(run.id,"SYNTHETIC-task")
            db.data.failTask(run.id,HealthTaskDiagnostic("SYNTHETIC-task",1,fault=HealthImportFault(HealthImportCode.SAMSUNG_SDK_READ_ERROR,HealthImportStage.SDK_READ)))
            compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
                Page("SYNTHETIC centre","Données locales") { HealthArchiveOverview({samsungOpened=true},{hcOpened=true},db.data) }
            } } }
            compose.waitUntil(15000) { compose.onAllNodesWithTag("health-archive-state-SAMSUNG_DIRECT").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-archive-state-SAMSUNG_DIRECT").performScrollTo().assertTextContains("Import partiel",substring=true)
            compose.onNodeWithText("Examiner / reprendre · Samsung direct").performScrollTo().performClick()
            assertTrue(samsungOpened);assertFalse(hcOpened)
            val file=File("build/screenshots/samsung-run50-common-centre-130.png");file.parentFile!!.mkdirs()
            file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
            compose.onNodeWithTag("health-archive-state-HEALTH_CONNECT").performScrollTo().assertTextContains("Données confirmées",substring=true)
            compose.onNodeWithText("Health Connect · archive multi-sources").performScrollTo().performClick()
            assertTrue(hcOpened)
        } finally { db.helper.close() }
    }
}
