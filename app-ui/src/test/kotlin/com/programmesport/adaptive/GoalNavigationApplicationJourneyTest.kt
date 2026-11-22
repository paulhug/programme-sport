package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real Main/search/repository routing. Synthetic journal only; no navigation callback or page substitute. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class GoalNavigationApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun search(query: String) = compose.onNode(hasText("Que cherches-tu ?") and hasSetTextAction())
        .performTextReplacement(query)
    private fun back() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun searchOpensCanonicalAmbitionAndClassicCoachPreservesQueryAndJournal() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("Main loaded before navigation fixture", 20_000) { vm.state.value.loaded && has("nav-training") }
        // Leave Today before seeding: its display receipts are genuine writes, not navigation mutations.
        compose.openProductDestination("programs")
        compose.awaitOrDump("ambition inventory before fixture", 20_000) { has("ambition-new") }
        compose.waitForIdle()
        val now = System.currentTimeMillis()
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
        val classic = Goal("SYNTHETIC-classic-navigation", "SYNTHETIC navigation classique", "run", "run_5k_seconds",
            1_500.0, "s", 1.0, now + 90 * 86_400_000L, GoalStatus.ACTIVE, now, now)
        val ambition = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            val protocol = vm.pack.tests.single { it.id == "run_10k" }
            val measured = TestResult("SYNTHETIC-navigation-10k", protocol.id, 3_600.0, now - 2 * 86_400_000L, true, true,
                context = "standardized", version = protocol.version, attempt = "SYNTHETIC-navigation-10k",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                    course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3_600.0,
                distanceM = 10_000.0, lowerIsBetter = true)
            vm.repo.put("test", measured.id, Codec.json.encodeToString(measured), measured.at)
            val easy = Activity("SYNTHETIC-navigation-easy", "run", now - 4 * 86_400_000L, "UTC", duration = 2_700,
                distanceM = 6_000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC navigation", at = now)))
            vm.repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val facts = AmbitionAdoption.facts(vm.pack, vm.repo.current(), now)
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), facts)
            val adopted = AmbitionAdoption.goal(project, 0, now)
            check(AmbitionAdoption.isAmbition(adopted) && !AmbitionAdoption.isAmbition(classic))
            vm.repo.put("goal", adopted.id, Codec.json.encodeToString(adopted), now)
            vm.repo.put("goal", classic.id, Codec.json.encodeToString(classic), now)
            adopted
        }
        compose.awaitOrDump("both canonical goal identities loaded", 20_000) {
            vm.state.value.goals.map { it.id }.toSet() == setOf(ambition.id, classic.id)
        }
        val journalBefore = compose.repositoryFixture { vm.repo.backup().entries }

        compose.onNodeWithTag("find-feature").performClick()
        compose.awaitOrDump("global search opened") { has("global-search") }
        val ambitionQuery = "moins de 50 minutes"
        search(ambitionQuery)
        assertFalse(vm.globalSearchContext.personal)
        compose.onNodeWithTag("global-search-hit-goal-${ambition.id}").assertDoesNotExist()
        compose.onNodeWithTag("global-search-personal").performClick()
        compose.awaitOrDump("ambition resolved from the real journal") { has("global-search-hit-goal-${ambition.id}") }
        compose.onNodeWithTag("global-search-hit-goal-${ambition.id}").performScrollTo().performClick()
        compose.awaitOrDump("canonical ambition instead of the legacy Coach", 20_000) {
            has("ambition-detail") && vm.ambitionPage.value?.goalId == ambition.id && vm.ambitionPage.value?.isCurrent == true
        }
        compose.onNodeWithTag("ambition-detail-title").assertTextEquals(ambition.name)
        assertEquals(ambition, requireNotNull(vm.ambitionPage.value).goal)
        compose.onNodeWithText("Feuille de route adaptative").assertDoesNotExist()

        val candidate = requireNotNull(vm.ambitionPage.value).path.sessions.first().candidate
        compose.openAmbitionProgramDetails()
        compose.onNodeWithTag("ambition-detail-session-${candidate.id}").performScrollTo().performClick()
        compose.onNodeWithTag("training-preview").assertExists()
        assertNull(vm.ambitionPlacement.state.value.candidate)
        compose.onNodeWithTag("training-preview-close").performClick()
        compose.awaitOrDump("preview returns to the same canonical ambition") { has("ambition-detail") && !has("global-search") }
        assertEquals(ambition.id, vm.ambitionPage.value?.goalId)
        back()
        compose.awaitOrDump("ambition returns to its inventory") { has("ambition-new") && !has("ambition-detail") }
        compose.onNodeWithTag("global-search").assertDoesNotExist()
        back()
        compose.awaitOrDump("inventory returns to the original search") { has("global-search-hit-goal-${ambition.id}") }
        assertEquals(ambitionQuery, vm.globalSearchContext.query)
        assertTrue(vm.globalSearchContext.personal)

        val classicQuery = "navigation classique"
        search(classicQuery)
        compose.awaitOrDump("classic goal remains searchable") { has("global-search-hit-goal-${classic.id}") }
        compose.onNodeWithTag("global-search-hit-goal-${classic.id}").performScrollTo().performClick()
        compose.awaitOrDump("classic goal keeps its adaptive Coach roadmap", 20_000) {
            compose.onAllNodesWithText("Feuille de route adaptative").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText(classic.name, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("ambition-detail").assertDoesNotExist()
        back()
        compose.awaitOrDump("classic roadmap returns to its search result") { has("global-search-hit-goal-${classic.id}") }
        assertEquals(classicQuery, vm.globalSearchContext.query)
        assertTrue(vm.globalSearchContext.personal)
        assertEquals(journalBefore, compose.repositoryFixture { vm.repo.backup().entries })
        assertTrue(vm.state.value.activities.none { it.state == ActivityState.PLANNED })
    }
}
