package com.programmesport.adaptive

import android.graphics.Bitmap
import java.io.File
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.healtharchive.*
import java.time.ZoneOffset
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthEpisodeInspectionTest {
    @get:Rule val compose=createComposeRule()
    private fun capture(name:String) {
        val file=File("build/screenshots/samsung-run50-$name.png");file.parentFile!!.mkdirs()
        file.outputStream().use { (if(compose.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty())compose.onNode(isDialog()) else compose.onRoot()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }

    private fun episode():HealthEpisode {
        val sport=CorrectionFixtures.activity(1,5000).copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(1001).toString()))
        val raw=EpisodeFixtures.record(2,fields=buildJsonObject { putJsonArray("SERIES_DATA") { repeat(1001) { i->add(buildJsonObject {
            put("timestamp",EpisodeFixtures.t.plusSeconds(i.toLong()).plusNanos(123456789).toString())
            put("heartRate",buildJsonObject { put("value","${100+i/1000}.${(i%1000).toString().padStart(3,'0')}");put("unit","bpm") })
        }) } } })
        return HealthEpisodes.build(listOf(VersionedHealthRecord("sport",sport),VersionedHealthRecord("series",raw))).single { it.kind==HealthEpisodeKind.RUN }
    }
    @Test fun tappingDecimatedChartInspectsOriginalNanosecondPointAndOpensItsSource() {
        val e=episode();var opened:String?=null
        assertEquals(1001,HealthEpisodes.series(e).single().points.size)
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
            SamsungEpisodeDetail(e,{opened=it}) {}
        } } }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("samsung-metric-chart-0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("samsung-metric-chart-0").performScrollTo().performTouchInput { click(Offset(width*500f/1001f,height/2f)) }
        compose.onNodeWithTag("health-exact-point-0").performScrollTo().assertTextContains("08:20.123456789",substring=true).assertTextContains("100,5 bpm",substring=true)
        capture("exact-point-130")
        compose.onNodeWithText("Source du point inspecté").performScrollTo().performClick()
        assertEquals("series",opened)
        assertEquals(1001,HealthEpisodes.series(e).single().points.size)
    }
    @Test fun exactTablePaginatesAndSortsWithoutAlteringArchivedOrder() {
        val series=HealthEpisodes.series(episode()).single();val before=series.points.map { it.id }
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)) {
            Page("SYNTHETIC","Inspection") { HealthMetricTable(series,ZoneOffset.UTC) {} }
        } } }
        compose.onNodeWithText("Tableau exact · 1001 observations").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Page 1 / 41").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("25 observations suivantes").performScrollTo().performClick()
        compose.onNodeWithText("Page 2 / 41").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Valeur ").performScrollTo().performClick()
        compose.onNodeWithText("Valeur ↑").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("101 bpm").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("101 bpm").performScrollTo().assertIsDisplayed()
        capture("sorted-table-130")
        assertEquals(before,series.points.map { it.id })
    }
}
