package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import java.io.File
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthProductJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun q(value:Number,unit:String)=buildJsonObject { put("value",value);put("unit",unit) }
    private fun capture(name:String) {
        val f=File("build/screenshots/run52-$name-SYNTHETIC.png");f.parentFile!!.mkdirs()
        f.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun sleepThreeMonthsAndGlobalMarchBikeSearchKeepSourceDatesAndSourceBytes() {
        val database=SyntheticHealthDatabase();val data=database.data
        val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
        val sleeps=listOf(1L,31L,65L).mapIndexed { i,offset->
            val at=today.minusDays(offset).atStartOfDay(zone).toInstant()
            EpisodeFixtures.record(i,"SleepType",buildJsonObject { put("DURATION",q(390+i*30,"min")) })
                .copy(time=MeasureTime(at.toString(),at.plusSeconds(28800).toString()))
        }
        val bike=EpisodeFixtures.record(100,"ExerciseType",buildJsonObject { put("EXERCISE_TYPE","BIKING") })
            .copy(time=MeasureTime("2024-03-12T10:00:00Z","2024-03-12T11:00:00Z"))
        val run=EpisodeFixtures.put(data,sleeps+ bike);data.confirm(run.id,true)
        var sources=false
        try {
            compose.setContent { MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) { HealthHomeScreen({sources=true},{},{ _, _ -> },data) } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Durée de sommeil fournie").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("period-QUARTER").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("3 observations",substring=true).fetchSemanticsNodes().isNotEmpty() }
            capture("health-overview")
            compose.onNodeWithText("Durée de sommeil fournie").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            // Latest source duration and the observed minimum genuinely share the same value.
            compose.onAllNodesWithText("6 h 30 min").assertCountEquals(2)
            compose.onNodeWithText("Minimum observé").assertExists()
            compose.onNodeWithTag("health-metric-chart").performScrollTo().performTouchInput { click(center) }
            compose.onNodeWithText("Source du point inspecté").performScrollTo().assertExists()
            capture("sleep-detail")
            compose.onNodeWithText("Retour à Santé").performScrollTo().performClick()
            compose.onNodeWithTag("health-global-search").performScrollTo().performTextReplacement("vélo mars 2024")
            val activityDate=hasText("12 mars 2024",substring=true) and hasAnyAncestor(hasClickAction())
            compose.awaitOrDump("vélo de mars 2024 retrouvé",20000) { compose.onAllNodes(activityDate,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(activityDate,useUnmergedTree=true).assertExists()
            compose.onNode(hasText("Vélo") and hasText("12 mars 2024",substring=true) and hasClickAction()).assertExists()
            compose.onAllNodesWithText("Durée de sommeil fournie").assertCountEquals(0)
            capture("global-history-search")
            compose.onNodeWithText("Sources et imports").performScrollTo().performClick();assertTrue(sources)
            val original=data.current(Instant.parse("2024-03-01T00:00:00Z"),Instant.parse("2024-04-01T00:00:00Z")).records.single().raw
            assertEquals(bike,original)
        } finally { database.helper.close() }
    }
}
