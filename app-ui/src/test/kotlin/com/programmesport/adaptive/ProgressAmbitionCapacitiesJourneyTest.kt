package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.HeldPathCodec
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours « Mes ambitions et mes capacités » dans Progrès (issue #299) : deux ambitions réelles
 * détenues (chemin C6 capturé), lecture factuelle avec preuves comparables et non comparables,
 * correction et retrait reflétés, changement de période, relecture après retour sans perdre la
 * sélection, source consultable par l'historique existant. Données synthétiques uniquement.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressAmbitionCapacitiesJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("UTC")
    private val at = System.currentTimeMillis()
    private val day = 86_400_000L
    private val ambitions = listOf(
        AmbitionUnderstanding.understand("Je veux courir 10 km en moins de 50 minutes."),
        AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."),
    )

    private fun testEntry(result: TestResult) =
        Entry("event-${result.id}", result.id, "test", result.at, result.at, "UTC", Codec.json.encodeToString(result))

    private fun hang(key: String, value: Double, daysAgo: Long, grip: String = "pronation", version: String? = null): TestResult {
        val p = pack.tests.single { it.id == "hang_max" }
        return TestResult(key, p.id, value, at - daysAgo * day, true, true, context = "standardized",
            version = version ?: p.version, attempt = key, conditions = BenchmarkConditions(grip, warmupDose = 1), seconds = value)
    }

    private fun run10k(key: String, seconds: Double, daysAgo: Long): TestResult {
        val p = pack.tests.single { it.id == "run_10k" }
        return TestResult(key, p.id, seconds, at - daysAgo * day, true, true, context = "standardized", version = p.version,
            attempt = key, conditions = BenchmarkConditions("route", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = seconds, distanceM = p.guided!!.distanceM)
    }

    private fun adoptedGoals(): List<Goal> = runBlocking {
        val baseline = listOf(run10k("r0", 3600.0, 40), hang("h0", 40.0, 40))
        val facts = AmbitionAdoption.facts(pack, baseline.map(::testEntry), at)
        val hangProtocol = pack.tests.single { it.id == "hang_max" }
        val selections = mapOf("a1/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
            scopeId = PathMethods.HANG_SCOPE, metric = hangProtocol.metric,
            conditions = mapOf("protocol" to hangProtocol.id, "protocol_version" to hangProtocol.version,
                "load" to "bodyweight", "grip" to "pronation")))
        val project = CheminProjector.project(ambitions, facts, selections)
        val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Adoption volontaire du chemin relu.")
        val held = HeldPathCodec.capture(project, facts.journal, pack, at, decision)
        project.ambitions.mapIndexed { index, _ -> AmbitionAdoption.goal(project, index, at).copy(heldPath = held) }
    }

    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()

    private fun shown(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun show(goals: List<Goal>, tests: () -> List<TestResult>, historyCalled: () -> Unit = {}) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            ProgressAmbitionCapacities2027(goals, tests(), emptyList(), pack, historyCalled, now = at, zone = zone)
        }
    }

    @Test fun twoAmbitionsReadFactuallyWithoutCrossAttributionAndPeriodsFilter() {
        val goals = adoptedGoals()
        val tests = listOf(
            hang("h1", 44.0, 10), hang("h2", 46.0, 8, version = "other-1"), hang("h3", 48.0, 6, grip = "supination"),
            run10k("r1", 3300.0, 5), run10k("r0", 3600.0, 40),
        )
        var history = false
        show(goals, { tests }, { history = true })
        // La première ambition (run) ouvre : sa capacité exigée lue, son dernier fait comparable daté.
        compose.waitUntil(15_000) { runCatching { text("progress-ambition-summary").contains("capacité") }.getOrDefault(false) }
        assertTrue(shown("3300"))
        // Le dead hang n'a aucune preuve du run : changer d'ambition ne montre pas les preuves de course.
        val gripId = goals.first { it.name.contains("dead hang") }.id.take(16)
        compose.onNodeWithTag("progress-ambition-$gripId").performScrollTo().performClick()
        compose.waitUntil(15_000) { runCatching { shown("44") }.getOrDefault(false) }
        assertTrue(shown("muscle.grip_endurance"))
        assertTrue(shown("version other-1"))
        assertTrue(shown("supination"))
        // 4 semaines : le fait de 40 jours (r0) sort de la période — sa date disparaît, sans invention.
        val oldRunDate = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRANCE)
            .format(java.time.Instant.ofEpochMilli(at - 40 * day).atZone(zone))
        compose.onAllNodesWithText("4 semaines", useUnmergedTree = true).onFirst().performClick()
        compose.waitUntil(15_000) { runCatching { !shown(oldRunDate) }.getOrDefault(false) }
        // Retour à l'ambition de course : la sélection survit à la navigation.
        val runId = goals.first { it.name.contains("10 km") }.id.take(16)
        compose.onNodeWithTag("progress-ambition-$runId").performScrollTo().performClick()
        compose.waitUntil(15_000) { runCatching { shown("3300") }.getOrDefault(false) }
        compose.onNodeWithTag("progress-ambitions-history").performScrollTo().performClick()
        assertTrue(history)
    }

    @Test fun correctionAndWithdrawalUpdateTheReadWithoutGhostProgress() {
        val goals = adoptedGoals()
        val gripGoals = listOf(goals.first { it.name.contains("dead hang") })
        var tests by mutableStateOf(listOf(hang("h1", 44.0, 10), hang("h0", 40.0, 40)))
        show(gripGoals, { tests })
        compose.waitUntil(15_000) { runCatching { shown("44") }.getOrDefault(false) }
        // Correction : la tentative h1 passe à 43 s — la valeur à jour remplace l'ancienne.
        compose.runOnIdle { tests = listOf(hang("h1", 43.0, 10), hang("h0", 40.0, 40)) }
        compose.waitUntil(15_000) { runCatching { shown("43") }.getOrDefault(false) }
        // Retrait : plus aucun fait — la capacité redevient inconnue, jamais estimée.
        compose.runOnIdle { tests = emptyList() }
        compose.waitUntil(15_000) { runCatching { shown("jamais estimée par défaut") }.getOrDefault(false) }
    }

    @Test fun emptyStateIsHonestWithoutInventedEntries() {
        show(emptyList(), { emptyList() })
        compose.waitUntil(15_000) { runCatching { text("progress-ambitions-empty").contains("Aucune ambition") }.getOrDefault(false) }
        // Sans ambition détenue, aucune analyse n'est inventée.
        assertTrue(compose.onAllNodesWithTag("progress-ambition-title", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }
}
