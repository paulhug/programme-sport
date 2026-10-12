package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ObservationProgressJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()

    private fun observations() =
        listOf(
            Observation(
                "a",
                "weight",
                80.0,
                "kg",
                now - 4 * 86400000L,
                "UTC",
                Source(Origin.MANUAL, "Balance", at = now),
            ),
            Observation(
                "b",
                "weight",
                82.0,
                "kg",
                now - 2 * 86400000L,
                "UTC",
                Source(Origin.IMPORTED, "Samsung Health", at = now),
            ),
            Observation(
                "c",
                "weight",
                84.0,
                "kg",
                now - 86400000L,
                "UTC",
                Source(Origin.MANUAL, "Balance", at = now),
            ),
            Observation(
                "d",
                "weight",
                200.0,
                "lb",
                now - 1000,
                "UTC",
                Source(Origin.IMPORTED, "Autre unité", at = now),
            ),
        )

    private fun click(text: String) =
        compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()

    private fun choose(current: String, next: String) {
        click(current)
        compose.onNode(hasText(next) and hasClickAction()).performClick()
    }

    private fun capture(name: String) {
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun sixChartsKeepTheSameStatsAndLetTheUserInspectRawValues() {
        compose.setContent {
            MaterialTheme {
                Surface {
                    Page("Progression · données de test") {
                        ObservationProgressPanel(observations(), now = now, zone = "UTC")
                    }
                }
            }
        }
        compose.onNodeWithTag("measure-last").assertTextEquals("Dernière mesure · 84 kg")
        compose.onNodeWithTag("measure-mean").assert(hasAnyDescendant(hasText("82 kg")))
        for (style in listOf("line", "bars", "dots", "range", "distribution", "pie")) {
            compose.onNodeWithTag("measure-style-$style").performScrollTo().performClick()
            compose.onNodeWithTag("measure-chart").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("measure-selected").performScrollTo()
            capture("35-progression-$style")
            compose.onNodeWithTag("measure-mean").assert(hasAnyDescendant(hasText("82 kg")))
            compose.onNodeWithTag("measure-min").assert(hasAnyDescendant(hasText("80 kg")))
            compose.onNodeWithTag("measure-max").assert(hasAnyDescendant(hasText("84 kg")))
        }
        compose.onNodeWithTag("measure-style-line").performScrollTo().performClick()
        compose.onNodeWithTag("measure-chart").performScrollTo().performTouchInput {
            click(topLeft + androidx.compose.ui.geometry.Offset(14f, 50f))
        }
        compose.onNodeWithTag("measure-selected").assertTextContains("80 kg", substring = true)
        click("Consulter les valeurs brutes (3)")
        compose.onNodeWithText("84,0 kg").assertExists()
        compose.onNodeWithText("82,0 kg").assertExists()
        compose.onNodeWithText("200,0 lb").assertDoesNotExist()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithTag("measure-style-line").assertIsSelected()
    }

    @Test
    fun pieLegendCountsMeasurementsInsteadOfSummingMassesAndSelectionSurvivesRecreation() {
        val tester = StateRestorationTester(compose)
        val values =
            observations().take(3) +
                observations().first().copy(id = "same-value-new-measure", at = now - 1000)
        tester.setContent {
            MaterialTheme {
                Surface {
                    Page("Progression · données de test") {
                        ObservationProgressPanel(values, now = now, zone = "UTC")
                    }
                }
            }
        }
        compose.onNodeWithTag("measure-style-pie").performScrollTo().performClick()
        compose
            .onNodeWithTag("measure-pie-part-0")
            .assertTextContains("2 mesure(s) · 50 %", substring = true)
        compose.onNodeWithTag("measure-pie-part-2").performScrollTo().performClick()
        compose
            .onNodeWithTag("measure-selected")
            .assertTextContains("1 mesure(s) · 25 %", substring = true)
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("measure-style-pie").assertIsSelected()
        compose.onNodeWithTag("measure-pie-part-2").assertTextContains("✓", substring = true)
        compose.onNodeWithTag("measure-chart").performScrollTo().performTouchInput {
            click(center + androidx.compose.ui.geometry.Offset(width * .2f, 0f))
        }
        compose
            .onNodeWithTag("measure-selected")
            .assertTextContains("2 mesure(s) · 50 %", substring = true)
        compose.onNodeWithTag("measure-options").performScrollTo().performClick()
        choose("Toutes les sources", "Samsung Health")
        compose
            .onNodeWithTag("measure-pie-part-0")
            .assertTextContains("1 mesure(s) · 100 %", substring = true)
        compose.onNodeWithTag("measure-pie-part-1").assertDoesNotExist()
    }

    @Test
    fun sourceGroupingAndChartChoiceSurviveRecreationAndAnEmptyFilterDoesNotInventZero() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            MaterialTheme {
                Surface {
                    Page("Progression · données de test") {
                        ObservationProgressPanel(observations(), now = now, zone = "UTC")
                    }
                }
            }
        }
        compose.onNodeWithTag("measure-options").performScrollTo().performClick()
        choose("Toutes les sources", "Samsung Health")
        choose("Par jour", "Par semaine")
        compose.onNodeWithTag("measure-style-bars").performScrollTo().performClick()
        compose.onNodeWithTag("measure-last").assertTextEquals("Dernière mesure · 82 kg")
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("measure-style-bars").assertIsSelected()
        compose.onNode(hasText("Samsung Health") and hasClickAction()).assertExists()
        compose.onNode(hasText("Par semaine") and hasClickAction()).assertExists()
        choose("Toutes les provenances", "Estimations")
        compose.onNodeWithTag("measure-chart").assertDoesNotExist()
        compose
            .onNodeWithText(
                "Aucune mesure sur cette période avec ces filtres. Une absence de donnée ne vaut pas zéro."
            )
            .assertExists()
    }

    @Test
    fun percentSeriesShowsPercentagePointsSeparatelyFromRelativeChange() {
        val values =
            listOf(20.0, 18.0).mapIndexed { i, v ->
                Observation(
                    "p$i",
                    "fat_pct",
                    v,
                    "%",
                    now - (2 - i) * 86400000L,
                    "UTC",
                    Source(Origin.ESTIMATED, "BIA", at = now),
                )
            }
        compose.setContent {
            MaterialTheme {
                Surface {
                    Page("Progression · données de test") {
                        ObservationProgressPanel(values, now = now, zone = "UTC")
                    }
                }
            }
        }
        choose("Poids", "Masse grasse estimée · taux")
        compose
            .onNodeWithTag("measure-change")
            .assertTextEquals("Variation : -2 points de pourcentage")
        compose.onNodeWithTag("measure-relative").assertTextEquals("Variation relative : -10 %")
    }

    @Test
    fun aNewPercentageMeasurementStaysAnEstimateWithItsOwnUnit() {
        var saved: Observation? = null
        compose.setContent { MaterialTheme { ObservationForm(null, emptyList(), {}, { saved = it }) } }
        choose("Poids", "Masse grasse estimée · taux")
        val field = compose.onNodeWithText("Valeur en %")
        field.performTextInput("101")
        click("Enregistrer la mesure")
        assertNull(saved)
        compose.onNodeWithText("Valeur ou date invalide").assertExists()
        field.performTextReplacement("18,5")
        click("Enregistrer la mesure")
        assertEquals("fat_pct", saved!!.metric)
        assertEquals("%", saved!!.unit)
        assertEquals(18.5, saved!!.value, 0.0)
        assertEquals(Origin.ESTIMATED, saved!!.source.origin)
    }

    @Test
    fun previousPeriodAndHabitualRangeKeepSourcesSeparateAt360DpAndLargeText() {
        val from=Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("UTC")).toLocalDate()
            .minusDays(89).atStartOfDay(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        fun fact(id:String,value:Double,at:Long,source:String)=Observation(id,"weight",value,"kg",at,"UTC",Source(Origin.MANUAL,source,at=at))
        val values=(0..7).map {fact("previous-$it",70.0+it*2,from-1-it*1000L,"Balance personnelle") } + listOf(
            fact("current",84.0,now,"Balance personnelle"),
            fact("other-source",120.0,now,"Autre appareil"),
        )
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.3f)) {
                MaterialTheme { Surface(Modifier.width(360.dp)) {
                    Page("Progression · données de test") { ObservationProgressPanel(values,now=now,zone="UTC") }
                } }
            }
        }
        // Alphabetical source order: the unrelated current-only device remains unknown before.
        compose.onNodeWithTag("measure-previous-mean-0").performScrollTo()
            .assertTextEquals("Moyenne précédente : inconnue")
        compose.onNodeWithTag("measure-habitual-unavailable-0").assertExists()
        compose.onNodeWithTag("measure-current-mean-1").performScrollTo()
            .assertTextEquals("Moyenne de cette période : 84 kg")
        compose.onNodeWithTag("measure-previous-mean-1").assertTextEquals("Moyenne précédente : 77 kg")
        compose.onNodeWithTag("measure-period-delta-1").assertTextEquals("Écart des moyennes : +7 kg")
        compose.onNodeWithTag("measure-habitual-range-1").performScrollTo()
            .assertTextEquals("73,5 à 80,5 kg").assertIsDisplayed()
        capture("v2-observations-reference-360-130")
        choose("90 jours","Tout l’historique")
        compose.onNodeWithTag("measure-habitual-range-1").assertDoesNotExist()
        compose.onNodeWithText("Comparer les 28 derniers jours").performScrollTo().assertExists()
    }

}
