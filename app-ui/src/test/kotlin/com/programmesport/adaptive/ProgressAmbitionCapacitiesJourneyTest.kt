package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
        Entry("SYNTHETIC-progress-${result.id}-${AssistantGateway.digest(Codec.json.encodeToString(result).toByteArray()).take(12)}",
            result.id, "test", result.at, result.at, "UTC", Codec.json.encodeToString(result))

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

    private fun show(goals: List<Goal>, tests: () -> List<TestResult>, sourceOpened: (com.programmesport.experience.ambition.ProofSource) -> Unit = {}) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            val entries = tests().map(::testEntry) + goals.map { goal ->
                Entry("SYNTHETIC-goal-${goal.id}", goal.id, "goal", goal.created, goal.modified, "UTC", Codec.json.encodeToString(goal))
            }
            val currentEntries by rememberUpdatedState(entries)
            val revisions = remember { MutableStateFlow(entries.map { "${it.kind}:${it.entity}:${it.id}" }) }
            SideEffect { revisions.value = entries.map { "${it.kind}:${it.entity}:${it.id}" } }
            ProgressAmbitionCapacities2027(goals, pack, zone = zone, onInspectSource = sourceOpened,
                readAmbitionFacts = { AmbitionAdoption.facts(pack, currentEntries, at) }, ambitionHeadRevisions = revisions,
                readAmbitionRevision = { AmbitionAdoption.revision(currentEntries) })
        }
    }

    @Test fun twoAmbitionsReadFactuallyWithoutCrossAttributionAndPeriodsFilter() {
        val goals = adoptedGoals()
        val tests = listOf(
            hang("h1", 44.0, 10), hang("h2", 46.0, 8, version = "other-1"), hang("h3", 48.0, 6, grip = "supination"),
            run10k("r1", 3300.0, 5), run10k("r0", 3600.0, 40),
        )
        var source: com.programmesport.experience.ambition.ProofSource? = null
        show(goals, { tests }, { source = it })
        // La première ambition (run) ouvre : sa capacité exigée lue, son dernier fait comparable daté.
        compose.waitUntil(15_000) { runCatching { text("progress-ambition-summary").contains("mesurées") }.getOrDefault(false) }
        assertTrue(shown("3300"))
        // Le dead hang n'a aucune preuve du run : changer d'ambition ne montre pas les preuves de course.
        val gripId = goals.first { it.name.contains("dead hang") }.id.take(16)
        compose.onNodeWithTag("progress-ambition-$gripId").performScrollTo().performClick()
        compose.waitUntil(15_000) { runCatching { shown("44") }.getOrDefault(false) }
        assertTrue(shown("Endurance de préhension"))
        assertFalse(shown("muscle.grip_endurance"))
        assertFalse(shown("other-1"))
        assertTrue(shown("Faite dans d’autres conditions."))
        // 4 semaines : le fait de 40 jours (r0) sort de la période — sa date disparaît, sans invention.
        val oldRunDate = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRANCE)
            .format(java.time.Instant.ofEpochMilli(at - 40 * day).atZone(zone))
        compose.onAllNodesWithText("4 semaines", useUnmergedTree = true).onFirst().performClick()
        compose.waitUntil(15_000) { runCatching { !shown(oldRunDate) }.getOrDefault(false) }
        // Retour à l'ambition de course : la sélection survit à la navigation.
        val runId = goals.first { it.name.contains("10 km") }.id.take(16)
        compose.onNodeWithTag("progress-ambition-$runId").performScrollTo().performClick()
        compose.waitUntil(15_000) { runCatching { shown("3300") }.getOrDefault(false) }
        compose.onNodeWithTag("progress-fact-source-test-r1").performScrollTo().performClick()
        assertEquals("r1", source?.id)
        assertEquals(testEntry(tests.single { it.id == "r1" }).id, source?.revision)
        assertEquals("test", source?.kind)
        assertEquals(tests.single { it.id == "r1" }.at, source?.at)
        // Opening a fact leaves the same period and ambition on screen.
        assertEquals(goals.first { it.name.contains("10 km") }.name, text("progress-ambition-title"))
        assertFalse(shown(oldRunDate))
        compose.onNodeWithTag("progress-ambitions-history").assertDoesNotExist()
    }

    @Test fun correctionAndWithdrawalUpdateTheReadWithoutGhostProgress() {
        val goals = adoptedGoals()
        val gripGoals = listOf(goals.first { it.name.contains("dead hang") })
        var tests by mutableStateOf(listOf(hang("h1", 44.0, 10), hang("h0", 40.0, 40)))
        var inspected: com.programmesport.experience.ambition.ProofSource? = null
        show(gripGoals, { tests }, { inspected = it })
        compose.waitUntil(15_000) { runCatching { shown("44") }.getOrDefault(false) }
        compose.onNodeWithTag("progress-chart").performScrollTo().performTouchInput { click(Offset(0f, centerY)) }
        compose.waitUntil(15_000) { runCatching { text("progress-requirement-readout").contains("40") }.getOrDefault(false) }
        compose.onNodeWithTag("progress-chart-source-test-h0").performScrollTo().performClick()
        assertEquals("h0", inspected?.id)
        assertEquals(testEntry(tests.single { it.id == "h0" }).id, inspected?.revision)
        // Correction : la tentative h1 passe à 43 s — la valeur à jour remplace l'ancienne.
        compose.runOnIdle { tests = listOf(hang("h1", 43.0, 10), hang("h0", 40.0, 40)) }
        compose.waitUntil(15_000) { runCatching { shown("43") }.getOrDefault(false) }
        // A different canonical point replaces the selected one at the same list size.
        compose.runOnIdle { tests = listOf(hang("h1", 43.0, 10), hang("h2", 42.0, 3)) }
        compose.waitUntil(15_000) { runCatching { text("progress-requirement-readout").contains("42") }.getOrDefault(false) }
        compose.onNodeWithTag("progress-chart-source-test-h0").assertDoesNotExist()
        compose.onNodeWithTag("progress-chart-source-test-h2").assertExists()
        // Retrait : plus aucun fait — la capacité redevient inconnue, jamais estimée.
        compose.runOnIdle { tests = emptyList() }
        compose.waitUntil(15_000) { runCatching { shown("Pas encore de mesure comparable.") }.getOrDefault(false) }
    }

    @Test fun theRealProgressEntryOpensTheExactCanonicalSourceAndReturnsToTheSameAmbitionAndPeriod() = runBlocking {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val result = hang("source-real", 44.0, 10)
            repo.put("test", result.id, Codec.json.encodeToString(result), result.at)
            val testHeads = repo.currentKinds(setOf("test"))
            val goal = adoptedGoals().single { it.name.contains("dead hang") }
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.created)
            val before = repo.backup().entries
            val snapshot = Snapshot(repo.dashboard.first(), loaded = true)
            val revisions = repo.objectSearchRevisions(Journal.kinds - setOf("assistant_turn", "conversation_meta"))
            compose.setContent {
                val scope = rememberCoroutineScope()
                val inspector = remember { ProofSourceController(scope, ProofSourceReader(db), pack) }
                val inspection by inspector.state.collectAsState()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    ProgressScreen(snapshot, pack, {}, {}, {}, {}, {}, onInspectSource = inspector::open,
                        readAmbitionFacts = { repo.ambitionFacts(pack) }, ambitionHeadRevisions = revisions,
                        readAmbitionRevision = repo::ambitionRevision)
                    inspection?.let { ProofSource2027(it, inspector::close, inspector::openCurrentVersion) }
                }
            }
            compose.waitUntil(15_000) { shown("Mes ambitions et mes capacités") }
            compose.onNodeWithText("Mes ambitions et mes capacités").performScrollTo().performClick()
            compose.waitUntil(15_000) {
                runCatching { text("progress-ambition-title") == goal.name &&
                    compose.onAllNodesWithTag("progress-fact-source-test-source-real").fetchSemanticsNodes().isNotEmpty()
                }.getOrDefault(false)
            }
            compose.onAllNodesWithText("4 semaines", useUnmergedTree = true).onFirst().performClick()
            try {
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithTag("progress-fact-source-test-source-real").fetchSemanticsNodes().isNotEmpty()
                }
            } catch (failure: Throwable) {
                val actualFacts = repo.ambitionFacts(pack)
                println("SYNTHETIC_PROGRESS_TIME fixture=$at observed=${result.at} repo=${actualFacts.at}")
                println(compose.onRoot(useUnmergedTree = true).printToString().take(20_000))
                throw failure
            }
            compose.onNodeWithTag("progress-fact-source-test-source-real").performScrollTo().performClick()
            compose.waitUntil(15_000) { runCatching { text("proof-source-status").contains("Version citée · actuelle") }.getOrDefault(false) }
            assertTrue(shown(pack.tests.single { it.id == "hang_max" }.name))
            compose.onNode(hasTestTag("proof-source-field") and hasText("44 ${pack.tests.single { it.id == "hang_max" }.unit}"),
                useUnmergedTree = true).assertExists()
            compose.onNodeWithTag("proof-source-return").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("proof-source-status").assertDoesNotExist()
            assertEquals(goal.name, text("progress-ambition-title"))
            compose.onNodeWithText("4 semaines").assertIsSelected()
            assertEquals(testHeads, repo.currentKinds(setOf("test")))
            assertEquals(before, repo.backup().entries)
        } finally { db.close() }
    }

    @Test fun emptyStateIsHonestWithoutInventedEntries() {
        show(emptyList(), { emptyList() })
        compose.waitUntil(15_000) { runCatching { text("progress-ambitions-empty").contains("Aucune ambition") }.getOrDefault(false) }
        // Sans ambition détenue, aucune analyse n'est inventée.
        assertTrue(compose.onAllNodesWithTag("progress-ambition-title", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }
}
