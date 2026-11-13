package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.experience.health.*
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Historique long (WC-G46-HEALTH-02) sur des cases SYNTHÉTIQUES servies comme le ferait la synthèse
 * multirésolution de Work. Prouve : une année se lit puis s'ouvre sur ses mois ; le fil d'Ariane
 * remonte ; une source chasse l'autre sans mélange ; un refus de lecture propose de réessayer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthHistory2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 11)
    private fun b(src: String, from: LocalDate, through: LocalDate, count: Long, mean: Int) =
        HistoryBucket(SeriesKey("resting_heart_rate", "bpm", src), if (src == "samsung") "Samsung Health" else "Health Connect", from, through, count,
            BigDecimal(mean.toLong() * count), BigDecimal(mean - 6), BigDecimal(mean + 8), BigDecimal(mean), Instant.parse("${through}T07:00:00Z"))

    /** La « plateforme » : des cases à la résolution demandée, et un refus la première fois si demandé. */
    private fun serve(c: Crumb, refuseOnce: MutableList<Boolean>, dense: Set<HistoryResolution> = emptySet()): HistoryRead {
        if (c.resolution in dense) return HistoryRead.TooDense
        if (refuseOnce.isNotEmpty() && refuseOnce.removeAt(0)) return HistoryRead.Refused
        return HistoryRead.Ready(when (c.resolution) {
            HistoryResolution.YEAR -> listOf(2022, 2023, 2025, 2026).map { y -> b("samsung", LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), 300, 60 - (y - 2022)) } +
                b("hc", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 12, 50)
            HistoryResolution.MONTH -> (1..12).map { m -> val d = LocalDate.of(c.from.year, m, 1); b("samsung", d, d.plusMonths(1).minusDays(1), 25, 58) }
            HistoryResolution.DAY -> (1..c.through.dayOfMonth).map { d -> val x = c.from.withDayOfMonth(d); b("samsung", x, x, 1, 57) }
        })
    }

    private fun show(refuseOnce: MutableList<Boolean> = mutableListOf(), dense: Set<HistoryResolution> = emptySet(),
                     start: HistoryResolution? = null): MutableList<LocalDate> {
        val days = mutableListOf<LocalDate>()
        val all = Crumb("Tout l'historique", LocalDate.of(2022, 1, 1), today, HistoryResolution.YEAR)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                var at by remember { mutableStateOf(start?.let { all.copy(resolution = it) } ?: all) }
                var source by remember { mutableStateOf<String?>(null) }
                var focus by remember { mutableStateOf<Int?>(null) }
                var attempt by remember { mutableIntStateOf(0) }
                val read = remember(at, attempt) { serve(at, refuseOnce, dense) }
                val scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", at.from, at.through, at.resolution, read, source, today, zone), all)
                HealthHistory2027(scene, focus, { focus = it }, { r -> at = at.copy(resolution = r); focus = null }, { at = it; focus = null }, { source = it },
                    { at = it; focus = null }, { days += it }, { attempt++ }, {})
            }
        }
        return days
    }

    /** Un tap simple n'est confirmé qu'après le délai de double-tap (le double-tap ouvre) : l'horloge de test doit le dépasser. */
    private fun settleTap() = compose.mainClock.advanceTimeBy(400)

    /** Un texte affiché sous le nœud [tag] (les groupes ne fusionnent pas toutes leurs lignes). */
    private fun assertUnder(tag: String, text: String) = assertTrue("« $text » sous $tag",
        compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

    @Test fun aYearOpensOnItsMonthsAndTheBreadcrumbClimbsBack() {
        val days = show()
        compose.onNodeWithTag("health-history-chart").assertExists()
        compose.onNodeWithTag("health-history-coverage").assertTextContains("Mesures sur 4 années des 5 de la période", substring = true)
        // Lire 2024 : un vide dit, rien à ouvrir.
        compose.onNodeWithTag("health-history-chart").performTouchInput { click(percentOffset(.5f, .5f)) }; settleTap()
        assertUnder("health-history-detail", "2024 : aucune mesure de cette source")
        compose.onNodeWithTag("health-history-open").assertDoesNotExist()
        // Lire 2025 puis l'ouvrir : ses mois.
        compose.onNodeWithTag("health-history-chart").performTouchInput { click(percentOffset(.7f, .5f)) }; settleTap()
        compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
        assertUnder("health-history-crumbs", "2025")
        compose.onNodeWithTag("health-history-coverage").assertTextContains("Mesures sur 12 mois des 12", substring = true)
        // Un mois s'ouvre sur ses jours, un jour sur sa journée.
        compose.onNodeWithTag("health-history-chart").performTouchInput { click(percentOffset(.2f, .5f)) }; settleTap()
        compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
        compose.onNodeWithTag("health-history-res-day").assertIsSelected()
        compose.onNodeWithTag("health-history-chart").performTouchInput { click(percentOffset(.02f, .5f)) }; settleTap()
        compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
        assertEquals(listOf(LocalDate.of(2025, 3, 1)), days)
        compose.onNodeWithText("Tout l'historique").performScrollTo().performClick()
        compose.onNodeWithTag("health-history-res-year").assertIsSelected()
    }

    @Test fun sourcesNeverMixAndARefusalOffersRetry() {
        show(mutableListOf(true))
        assertUnder("health-history-status", "Lecture interrompue")
        compose.onNodeWithTag("health-history-retry").performClick()
        compose.onNodeWithTag("health-history-chart").assertExists()
        compose.onNodeWithTag("health-history-source-hc").performScrollTo().performClick()
        compose.onNodeWithTag("health-history-coverage").assertTextContains("Mesures sur 1 année des 5 de la période · 12 mesures", substring = true)
    }

    /**
     * Santé longitudinale : une période trop dense n'est jamais lue à moitié ; un geste mène à une lecture entière, la
     * puce suit l'échelle montrée, et la colonne lue dit son écart avec la précédente et si elle est incomplète.
     */
    @Test fun aTooDensePeriodLeadsInOneGestureToAWholeReadingAndTheChipFollows() {
        show(dense = setOf(HistoryResolution.MONTH), start = HistoryResolution.MONTH)
        assertUnder("health-history-status", "Trop de mesures sur cette période")
        compose.onNodeWithTag("health-history-res-month").assertIsSelected()
        compose.onAllNodesWithTag("health-history-retry").assertCountEquals(0)
        compose.onNodeWithTag("health-history-fallback").assertTextEquals("Voir par année").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("health-history-chart").assertExists()
        compose.onNodeWithTag("health-history-res-year").assertIsSelected()
        // La colonne lue par défaut est la dernière qui a des mesures : 2026, en cours, comparée à 2025.
        assertUnder("health-history-detail", "période incomplète : en cours")
        compose.onNodeWithTag("health-history-compare", useUnmergedTree = true).assertTextContains("Écart avec 2025", substring = true)
        compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
        compose.onNodeWithTag("health-history-legend").assertTextContains("Colonne pâle : période incomplète", substring = true)
    }

    /** 360 dp × 200 %, jours d'un mois : aucune graduation ne recouvre une autre, ni les étiquettes de temps. */
    @Test fun axisLabelsNeverOverlapAtLargeText() {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp)) {
                        val month = Crumb("octobre 2025", LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 31), HistoryResolution.DAY)
                        val read = serve(month, mutableListOf())
                        val scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", month.from, month.through, month.resolution, read, null, today, zone),
                            Crumb("Tout l'historique", LocalDate.of(2022, 1, 1), today, HistoryResolution.YEAR))
                        HealthHistory2027(scene, null, {}, {}, {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }
        val ticks = compose.onAllNodesWithTag("health-history-tick", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.top }
        assertTrue("au moins deux graduations lisibles", ticks.size >= 2)
        ticks.zipWithNext().forEach { (a, b) -> assertTrue("graduations superposées : $a / $b", a.bottom <= b.top + 0.5f) }
        val chart = compose.onNodeWithTag("health-history-chart").fetchSemanticsNode().boundsInRoot
        assertTrue("aucune graduation sous le graphique", ticks.all { it.bottom <= chart.bottom + 0.5f })
    }
}
