package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.progress.*
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours Progrès 2027 sur le **vrai moteur** de scènes ([ProgressUniverse]) : données de
 * DÉMONSTRATION (courses et séances synthétiques, aucune donnée personnelle).
 *
 * Ce qui est prouvé : la période change les faits affichés ; une ligne ouvre ses faits ; le graphe
 * est un instrument (toucher, action TalkBack « point précédent ») dont la lecture exacte suit ;
 * un point non comparable reste visible et le dit ; une période sans mesure est dite, jamais reliée ;
 * une activité à relire est exclue du volume et l'écran le dit ; sans données, aucun zéro inventé.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Progress2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-01T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val source = listOf(Source(Origin.MANUAL, "Démonstration", at = now))
    private val exercises = mapOf("bench" to Exercise("bench", "Développé couché", "Bench press", emptyList(), "strength", emptySet(),
        emptyMap(), emptyMap(), emptySet(), Technique("Installation", "Exécution contrôlée de démonstration.", "", "", "", "", "")))

    private fun run(id: String, daysAgo: Int, km: Double, seconds: Long, review: ReviewState = ReviewState.VERIFIED) =
        Activity(id, "run", now - daysAgo * day, "Europe/Paris", duration = seconds, distanceM = km * 1000, sources = source, reviewState = review)
    private fun bench(id: String, daysAgo: Int, reps: List<Int>, kg: Double, context: String = "normal"): Activity {
        val at = now - daysAgo * day
        return Activity(id, "strength", at, "Europe/Paris", duration = 2400, sources = source,
            sets = reps.mapIndexed { i, r -> SetResult("$id-$i", "m1", "bench", Block.MAIN, i + 1, at + i, Load(LoadKind.BAR_TOTAL, kg, "bar20", 20.0),
                reps = r, techniqueOk = true, context = context) })
    }

    private val history = listOf(
        run("r1", 120, 5.0, 1750), run("r2", 20, 5.0, 1620), run("r3", 12, 10.0, 3300), run("r4", 2, 5.0, 1560),
        bench("b1", 30, listOf(8, 8, 7), 60.0), bench("b2", 10, listOf(9, 8, 8), 60.0), bench("b3", 3, listOf(10, 9), 60.0, context = "light"),
    )
    private val sections = mutableListOf<String>()

    private fun show(activities: List<Activity>) = compose.setContent {
        var period by remember { mutableStateOf(ProgressPeriod.MONTHS3) }
        var open by remember { mutableStateOf<String?>(null) }
        val input = ProgressInputs(activities, emptyList(), emptyList(), emptyList(), emptyMap(), exercises, period, Instant.ofEpochMilli(now), zone)
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            val key = open
            if (key == null) Progress2027(ProgressUniverse.home(input), { period = it }, { open = it }, history = {}, section = { sections += it },
                newGoal = {}, tests = {})
            else ProgressDetail2027(if (key == "run") ProgressUniverse.runDetail(input) else ProgressUniverse.exerciseDetail(input, key.removePrefix("exercise:"))) { open = null }
        }
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun thePeriodChangesTheFactsAndNothingIsInvented() {
        show(history)
        // 3 mois : r1 (il y a 120 jours) est hors période ; 6 activités.
        assertTrue(shown("6 activités réalisées"))
        tap("progress-period-WEEKS4")
        assertTrue("4 semaines : r2…b3 sans b1 (30 jours)", shown("5 activités réalisées"))
        tap("progress-period-ALL")
        assertTrue(shown("7 activités réalisées"))
        // Lignes et sections : la course compare à la même distance, les analyses détaillées restent atteignables.
        assertTrue(text("progress-latest-activity-time").isNotBlank())
        tap("endurance-progress")
        tap("quality-progress")
        assertEquals(listOf("endurance", "quality"), sections)
    }

    @Test fun theChartIsAnInstrumentAndSaysWhatIsNotComparable() {
        show(history)
        // Ouverture par l'action de la ligne (le toucher d'une ligne est prouvé par le parcours « contexte différent ») :
        // sur le banc desktop (CMP 1.5.12), le pointeur de survol laissé par un toucher d'ouverture capte le toucher
        // suivant et l'enverrait à la ligne de faits placée dessous ; Android n'a pas ce survol synthétique.
        compose.onNodeWithTag("progress-line-run").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        // La lecture exacte part du dernier point (r4, 5 km).
        assertTrue(text("progress-readout").contains("5:12 /km"))
        val chart = compose.onNodeWithTag("progress-chart")
        val description = chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description, description.startsWith("4 points") && description.contains("1 non comparable") && description.contains("1 période sans mesure"))
        // TalkBack : point précédent = r3, la course de 10 km, creuse et dite non comparable.
        val previous = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Point précédent" }
        compose.runOnIdle { previous.action() }
        assertTrue(text("progress-readout"), text("progress-readout").contains("5:30 /km") && text("progress-readout").contains("distance différente"))
        assertTrue("La liste dit la même chose que le graphe", shown("non comparable"))
        // Toucher le bord gauche du graphe lit le premier point (r1), après 100 jours sans mesure dits.
        chart.performTouchInput { click(centerLeft.copy(x = 50.dp.toPx())) }
        assertTrue(text("progress-readout"), text("progress-readout").contains("5:50 /km"))
        assertTrue(shown("Axe inversé"))
        tap("progress-detail-back")
        compose.onNodeWithTag("progress-line-run").assertExists()
    }

    @Test fun aSessionInADifferentContextStaysVisibleButIsNotCompared() {
        show(history)
        tap("progress-line-exercise:bench")
        assertTrue(shown("Meilleure série par séance"))
        assertTrue("Séance allégée visible, marquée", shown("non comparable"))
    }

    @Test fun anActivityToReviewIsExcludedFromTheVolumeAndTheScreenSaysSo() {
        show(history + run("r5", 1, 5.0, 99_999, ReviewState.TO_REVIEW))
        compose.onNodeWithTag("progress-volume-review").assertTextContains("1 activité à relire · durées exclues du volume.")
    }

    @Test fun withoutDataTheStoryStartsHereWithoutZeros() {
        show(emptyList())
        assertTrue(shown("Votre histoire commence ici."))
        assertTrue(shown("Aucune valeur comparable pour l'instant"))
        assertFalse("Aucun graphe sans valeur", compose.onAllNodesWithTag("progress-chart").fetchSemanticsNodes().isNotEmpty())
    }
}
