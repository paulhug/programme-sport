package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.Activity
import com.programmesport.Origin
import com.programmesport.Source
import com.programmesport.experience.progress.ProgressInputs
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.experience.progress.ProgressRhythm
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Régularité dessinée (Progrès 2027), activités SYNTHÉTIQUES : le dernier jour actif s'ouvre lu ; on
 * passe d'un jour actif à l'autre par boutons ou TalkBack ; un jour vide dit « aucune activité
 * enregistrée », jamais « repos ».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressRhythm2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = LocalDateTime.parse("2026-10-11T18:00:00").atZone(zone).toInstant()
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private fun act(id: String, sport: String, whenAt: String, km: Double? = null, seconds: Long? = null) =
        Activity(id, sport, at(whenAt), "Europe/Paris", duration = seconds, distanceM = km?.let { it * 1000 }, sources = listOf(Source(Origin.MANUAL, "Démonstration", at = at(whenAt))))
    private val scene = ProgressRhythm.of(ProgressInputs(listOf(
        act("a", "run", "2026-09-22T07:00:00", 5.0, 1560), act("b", "strength", "2026-10-01T18:30:00", seconds = 2760),
        act("c", "run", "2026-10-07T07:05:00", 8.0, 2700), act("d", "mobility", "2026-10-07T21:00:00", seconds = 900),
    ), emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap(), ProgressPeriod.WEEKS4, now, zone))!!

    private fun show() = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { ProgressRhythm2027(scene) }
        }
    }
    private fun dayText() = compose.onNodeWithTag("progress-rhythm-day").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(" | ")

    @Test fun theLastActiveDayOpensReadAndActiveDaysFollowEachOther() {
        show()
        assertTrue(dayText(), dayText().startsWith("Mercredi 7 octobre") && dayText().contains("Course · 8 km · 45 min") && dayText().contains("Mobilité · 15 min"))
        compose.onNodeWithTag("progress-rhythm-previous").performClick()
        assertTrue(dayText(), dayText().startsWith("Jeudi 1 octobre") && dayText().contains("Renforcement · 46 min"))
        compose.onNodeWithTag("progress-rhythm-previous").performClick()
        assertTrue(dayText(), dayText().startsWith("Mardi 22 septembre"))
        compose.onNodeWithTag("progress-rhythm-summary").assertTextContains("3 jours actifs sur 28", substring = true)
        val grid = compose.onNodeWithTag("progress-rhythm-grid")
        grid.assertContentDescriptionContains("Un jour sans activité enregistrée reste vide", substring = true)
        val actions = grid.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Jour actif suivant", "Jour actif précédent"), actions.map { it.label })
        compose.runOnIdle { actions.first { it.label == "Jour actif suivant" }.action() }
        compose.waitForIdle()
        assertTrue(dayText(), dayText().startsWith("Jeudi 1 octobre"))
    }

    @Test fun anEmptyDaySaysNothingWasRecordedNeverRest() {
        show()
        // Toucher la case du dimanche 11 octobre (aujourd'hui, rien d'enregistré) : dernière colonne, dernière ligne.
        compose.onNodeWithTag("progress-rhythm-grid").performTouchInput { click(androidx.compose.ui.geometry.Offset(right - 2f, bottom - 2f)) }
        compose.waitForIdle()
        assertTrue(dayText(), dayText().startsWith("Dimanche 11 octobre") && dayText().contains("Aucune activité enregistrée ce jour-là."))
        assertTrue(dayText(), !dayText().contains("repos", ignoreCase = true))
    }
}
