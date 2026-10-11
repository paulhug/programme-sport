package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthDashboardValue
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Synthetic source facts only. Compose/Skia CPU, no TalkBack service or Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp-mdpi",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StatesAndHealthCharts2027Test {
    @get:Rule val compose=createComposeRule()

    @Test fun retryReexecutesAFailedLocalCalculationWithoutShowingItsException() {
        var calls=0
        compose.setContent {
            var attempt by remember { mutableIntStateOf(0) }
            val result=computed(attempt) {
                calls++
                if(attempt==0) error("SYNTHETIC_PRIVATE_EXCEPTION")
                "Faits synthétiques relus"
            }
            MaterialTheme {
                when {
                    result.value!=null -> Text(result.value!!)
                    result.error!=null -> Unavailable2027(UNAVAILABLE_FR,{attempt++},tag="fixture-unavailable")
                    else -> Reading2027("Lecture des faits synthétiques…")
                }
            }
        }
        compose.awaitOrDump("refus lisible") { compose.onAllNodesWithTag("fixture-unavailable-retry").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("SYNTHETIC_PRIVATE_EXCEPTION",substring=true).assertCountEquals(0)
        compose.onNodeWithTag("fixture-unavailable-retry").performClick()
        compose.awaitOrDump("calcul réellement relancé") { compose.onAllNodesWithText("Faits synthétiques relus").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle { assertEquals(2,calls) }
    }

    @Test fun largerFontGrowsTheHealthChartAndKeepsTheSameSourcePointSelectable() {
        val at=Instant.parse("2026-10-10T10:00:00Z")
        val key=SeriesKey("resting_heart_rate","bpm","synthetic-source")
        val values=listOf(61,72,65).mapIndexed { i,v -> HealthDashboardValue("resting_heart_rate","Cardio","FC de repos synthétique",
            BigDecimal(v),"bpm",at.plusSeconds(i*3600L),"synthetic-$i","Source synthétique","fields.resting_heart_rate","synthetic-source") }
        val scene=SeriesComposer(ZoneId.of("UTC")).compose(key,values,TimeWindow(at.minusSeconds(3600),at.plusSeconds(4*3600)),at.plusSeconds(5*3600))
        var scale by mutableFloatStateOf(1f)
        var picked: SeriesPoint?=null
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                MaterialTheme { HealthSeriesChart(scene,MaterialTheme.colorScheme.primary,null,{picked=it},tag="fixture-chart") }
            }
        }
        val before=compose.onNodeWithTag("fixture-chart").fetchSemanticsNode().boundsInRoot.height
        val facts=compose.onNodeWithTag("fixture-chart").fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        compose.runOnIdle { scale=2f }
        val chart=compose.onNodeWithTag("fixture-chart")
        assertTrue(chart.fetchSemanticsNode().boundsInRoot.height>before)
        assertEquals(facts,chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
        val actions=chart.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { assertTrue(actions.first().action()) }
        assertNotNull(picked)
        assertTrue(scene.points.any { it.obs.id==picked!!.obs.id && it.obs.value==picked!!.obs.value })
        assertEquals("Source synthétique",picked!!.obs.sourceFr)
    }
}
