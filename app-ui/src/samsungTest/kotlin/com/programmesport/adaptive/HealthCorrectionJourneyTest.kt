package com.programmesport.adaptive

import android.graphics.Bitmap
import java.io.File
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthCorrectionJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun capture(name:String) {
        val file=File("build/screenshots/samsung-run50-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { (if(compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty())compose.onNode(isDialog()) else compose.onRoot()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }

    @Test fun activityChoiceCanBeConfirmedAt130PercentAndSurvivesReopen() {
        val db=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(a,b)).id,true)
            db.data.correct(CorrectionFixtures.merge(a,b))
            compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
                SamsungHealthEntry(dataOverride=db.data,transportOverride=SyntheticSamsungTransport()) {}
            } } }
            compose.waitUntil(20000) { compose.onAllNodesWithTag("samsung-episode-RUN").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("samsung-episode-RUN").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-corrections-open").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-corrections-open").performScrollTo().performClick()
            compose.onNodeWithText("Choisir SYNTHETIC.2 · 8 km").performScrollTo().performClick()
            compose.onNodeWithTag("health-correction-confirm").performScrollTo().assertIsDisplayed()
            capture("correction-confirm-130")
            compose.onNodeWithTag("health-correction-confirm").performClick()
            // L'écriture se termine par une tâche du fil principal : awaitOrDump la fait avancer, waitUntil ne le fait pas sous Robolectric.
            compose.awaitOrDump("la correction enregistrée",20000) { db.data.corrections().history.size==2 }
            compose.awaitOrDump("le message de correction",20000) { compose.onAllNodesWithText("Correction enregistrée",substring=true).fetchSemanticsNodes().isNotEmpty() }
            db.reopen()
            val metric=runBlocking { CorrectionFixtures.view(db.data).canonicalMetrics.single { it.metric=="distance" } }
            assertEquals(MetricConfidence.PERSONAL_CHOICE,metric.confidence)
            assertEquals("8000",metric.canonical!!.evidence.normalizedValue!!.toPlainString())
        } finally { db.helper.close() }
    }
}
