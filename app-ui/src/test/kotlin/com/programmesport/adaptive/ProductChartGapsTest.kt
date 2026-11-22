package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Une absence de mesure n'est jamais tracée comme une pente : le graphe le dit (TimeGaps). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProductChartGapsTest {
    @get:Rule val compose = createComposeRule()
    private val day = 24 * 3600 * 1000L

    private fun daily(vararg days: Int) = days.map { d -> ProductChartPoint("d$d", "jour $d", 50.0 + d, "${50 + d} bpm", d * day) }

    @Test fun aSeriesWithMissingDaysSaysSoAndKeepsEveryObservationInspectable() {
        compose.setContent { MaterialTheme { Column { ProductChart(daily(0, 1, 2, 6, 7), "bpm", tag = "gap-chart") } } }
        compose.onNodeWithTag("gap-chart-gaps").assertExists().assertTextContains("1 lacune", substring = true)
        compose.onNodeWithTag("gap-chart").assert(hasContentDescription("lacune", substring = true))
        compose.onNodeWithTag("gap-chart-table").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("56 bpm").assertExists()
    }

    @Test fun aRegularSeriesHasNoGapCaption() {
        compose.setContent { MaterialTheme { Column { ProductChart(daily(0, 1, 2, 3, 4), "bpm", tag = "regular-chart") } } }
        compose.onAllNodesWithTag("regular-chart-gaps").assertCountEquals(0)
    }
}
