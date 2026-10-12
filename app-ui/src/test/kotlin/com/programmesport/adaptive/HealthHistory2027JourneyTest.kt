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
    private fun serve(c: Crumb, refuseOnce: MutableList<Boolean>): HistoryRead {
        if (refuseOnce.isNotEmpty() && refuseOnce.removeAt(0)) return HistoryRead.Refused
        return HistoryRead.Ready(when (c.resolution) {
            HistoryResolution.YEAR -> listOf(2022, 2023, 2025, 2026).map { y -> b("samsung", LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), 300, 60 - (y - 2022)) } +
                b("hc", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 12, 50)
            HistoryResolution.MONTH -> (1..12).map { m -> val d = LocalDate.of(c.from.year, m, 1); b("samsung", d, d.plusMonths(1).minusDays(1), 25, 58) }
            HistoryResolution.DAY -> (1..c.through.dayOfMonth).map { d -> val x = c.from.withDayOfMonth(d); b("samsung", x, x, 1, 57) }
        })
    }

    private fun show(refuseOnce: MutableList<Boolean> = mutableListOf()): MutableList<LocalDate> {
        val days = mutableListOf<LocalDate>()
        val all = Crumb("Tout l'historique", LocalDate.of(2022, 1, 1), today, HistoryResolution.YEAR)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                var at by remember { mutableStateOf(all) }
                var source by remember { mutableStateOf<String?>(null) }
                var focus by remember { mutableStateOf<Int?>(null) }
                var attempt by remember { mutableIntStateOf(0) }
                val read = remember(at, attempt) { serve(at, refuseOnce) }
                val scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", at.from, at.through, at.resolution, read, source, today, zone), all)
                HealthHistory2027(scene, focus, { focus = it }, { r -> at = at.copy(resolution = r); focus = null }, { at = it; focus = null }, { source = it },
                    { at = it; focus = null }, { days += it }, { attempt++ }, {})
            }
        }
        return days
    }

    /** Un texte affiché sous le nœud [tag] (les groupes ne fusionnent pas toutes leurs lignes). */
    private fun assertUnder(tag: String, text: String) {
        // Android tap recognition may finish after the frame clock is idle (double-tap window).
        compose.waitUntil(3_000) {
            compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun aYearOpensOnItsMonthsAndTheBreadcrumbClimbsBack() {
        val days = show()
        compose.onNodeWithTag("health-history-chart").assertExists()
        compose.onNodeWithTag("health-history-coverage").assertTextContains("Mesures sur 4 années des 5 de la période", substring = true)
        // Lire 2024 : un vide dit, rien à ouvrir.
        compose.onNodeWithTag("health-history-chart").performScrollTo().performTouchInput { click(percentOffset(.5f, .5f)) }
        // Single tap is committed after the native double-tap window, not at pointer-up.
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        assertUnder("health-history-detail", "2024 : aucune mesure de cette source")
        compose.onNodeWithTag("health-history-open").assertDoesNotExist()
        // Lire 2025 puis l'ouvrir : ses mois.
        compose.onNodeWithTag("health-history-chart").performScrollTo().performTouchInput { click(percentOffset(.7f, .5f)) }
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
        assertUnder("health-history-crumbs", "2025")
        compose.onNodeWithTag("health-history-coverage").assertTextContains("Mesures sur 12 mois des 12", substring = true)
        // Un mois s'ouvre sur ses jours, un jour sur sa journée.
        compose.onNodeWithTag("health-history-chart").performScrollTo().performTouchInput { click(percentOffset(.2f, .5f)) }
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        assertUnder("health-history-detail", "mars 2025")
        compose.onNodeWithTag("health-history-open").performScrollTo().performClick()
        compose.onNodeWithTag("health-history-res-day").assertIsSelected()
        compose.onNodeWithTag("health-history-chart").performScrollTo().performTouchInput { click(percentOffset(.02f, .5f)) }
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        assertUnder("health-history-detail", "1 mars 2025")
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
}
