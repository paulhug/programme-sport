package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real Main/Room route; requires the separately supplied Root Main destination patch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CoachRunningTestApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, condition: () -> Boolean) = compose.awaitOrDump(label, 30_000, condition)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag); runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun choose(label: String, value: String) {
        tap("choice-$label")
        compose.onNode(hasText(value) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    private val kinds = setOf("goal", "goal_program", "activity", "session", "test", "observation", "benchmark")
    private fun fixture(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("first opening") { vm.state.value.loaded && has("creation-welcome") }
        tap("creation-welcome-later")
        ready("real Later destination") { has("today-2027") && !has("creation-welcome") }
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", localAssistantEnabled = false)))
            vm.repo.saveGoalProgram(CompositeAxesFixture.parent, listOf(CompositeAxesFixture.goal), mapOf(CompositeAxesFixture.goal.id to null))
        }
        ready("one exact composite and parent") { vm.state.value.goals.singleOrNull() == CompositeAxesFixture.goal &&
            vm.state.value.goalPrograms.singleOrNull() == CompositeAxesFixture.parent }
        return vm
    }
    @Test fun coachPrepareOpensTheChosenRealProtocolAndReturnsToTheSameCourseChoiceAcrossTwoRotationsWithoutWriting() {
        val vm = fixture()
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        val protocol = RunningGoals.protocols(vm.pack).last()
        compose.openProductDestination("coach")
        choose("Vue du Coach", "Tous mes objectifs")
        tap("coach-running-goals"); choose("Épreuve", protocol.name)
        compose.activityRule.scenario.recreate()
        ready("same course choice after rotation") { has("running-goals-v2") }
        compose.onNodeWithTag("choice-Épreuve").performScrollTo().assertTextContains(protocol.name)
        val open = compose.onNodeWithTag("running-goal-prepare-test").performScrollTo().capturedClick()
        compose.runOnIdle { open(); open() }
        ready("real requested BenchmarkHub, not a closed course screen") {
            compose.onAllNodesWithText("Retour aux objectifs de course").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(protocol.name).performScrollTo().assertExists()
        compose.onNodeWithTag("running-goals-v2").assertDoesNotExist()
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        compose.activityRule.scenario.recreate()
        ready("same protocol after second rotation") {
            compose.onAllNodesWithText("Retour aux objectifs de course").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(protocol.name).performScrollTo().assertExists()
        compose.onNodeWithText("Retour aux objectifs de course").performScrollTo().performClick()
        ready("return to course, not Coach trajectory or a different programme") { has("running-goals-v2") }
        compose.onNodeWithTag("choice-Épreuve").performScrollTo().assertTextContains(protocol.name)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        compose.onAllNodesWithText("Retour").onLast().performScrollTo().performClick()
        compose.assertTagShowsText("choice-Vue du Coach", "Tous mes objectifs")
        assertEquals(listOf(CompositeAxesFixture.goal), vm.state.value.goals)
        assertEquals(listOf(CompositeAxesFixture.parent), vm.state.value.goalPrograms)
    }
    @Test fun catalogueCreateOpensTheSingleFreeCreatorAndRestoresItsDraftWithoutChangingTheExistingSixAxisParent() {
        val vm = fixture()
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        fun openCatalogue() {
            compose.openProductDestination("programs")
            compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
            ready("actual preparation catalogue") { has("programs-new-goal") }
        }
        openCatalogue()
        compose.assertTagShowsText("programs-new-goal", "Créer")
        tap("programs-new-goal")
        ready("creator, not the generic Coach") { has("ambition-phrase") && vm.ambitionAtelier.creationInputReady.value }
        compose.onNodeWithTag("choice-Vue du Coach").assertDoesNotExist()
        val phrase = "Améliorer mon cardio et mes tractions sans inventer de niveau."
        compose.onNodeWithText("Ton ambition").performScrollTo().performTextReplacement(phrase)
        compose.activityRule.scenario.recreate()
        ready("same private creation draft") { has("ambition-phrase") && vm.ambitionAtelier.presentation.value.phrase == phrase }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        // Une fois la phrase lue, le retour système ramène d'abord à l'étape de la phrase (AmbitionCreation2027, BackHandler) :
        // on ferme avec l'action explicite « Garder le brouillon et fermer ».
        tap("ambition-close")
        ready("creation sheet closed, draft retained") { !has("ambition-phrase") }
        openCatalogue(); tap("programs-new-goal")
        ready("same creator draft returned") { has("ambition-phrase") && vm.ambitionAtelier.presentation.value.phrase == phrase }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        assertEquals(listOf(CompositeAxesFixture.goal), vm.state.value.goals)
        assertEquals(listOf(CompositeAxesFixture.parent), vm.state.value.goalPrograms)
        assertTrue(vm.state.value.tests.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty())
    }
}
