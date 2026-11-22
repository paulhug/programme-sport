package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class ProgressGoalLifecycleJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun ready():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        compose.awaitOrDump("journal rechargé") {vm.state.value.loaded}
        val now=System.currentTimeMillis()-86400000
        val goal=Goal("PROGRESS_SYNTHETIC","Poids synthétique",null,"weight",72.0,"kg",1.0,null,GoalStatus.ACTIVE,now,now)
        compose.repositoryFixture {
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            vm.repo.put("observation","SYNTHETIC_MEASURE",Codec.json.encodeToString(Observation("SYNTHETIC_MEASURE","weight",80.0,"kg",now,"UTC",Source(Origin.MANUAL,"synthetic",at=now))),now)
        }
        compose.openProductDestination("progress")
        compose.awaitOrDump("ligne de l'objectif dans Progrès") {compose.onAllNodesWithTag("progress-line-goal:PROGRESS_SYNTHETIC").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("progress-line-goal:PROGRESS_SYNTHETIC").performScrollTo().performClick()
        return vm
    }
    private fun manage() {
        compose.awaitOrDump("détail d'objectif accessible") {compose.onAllNodesWithTag("progress-goal-manage").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("progress-goal-manage").performScrollTo().performClick()
        compose.awaitOrDump("feuille de cycle de vie") {compose.onAllNodesWithTag("goal-action-edit").fetchSemanticsNodes().isNotEmpty()}
    }
    private fun status(vm:AppModel,status:GoalStatus) = compose.awaitOrDump("état durable $status") {vm.state.value.goals.single().status==status}
    @Test fun pauseResumeArchiveAndUnarchiveUseTheSameDurableGoalAndKeepItsFacts() {
        var vm=ready();manage()
        compose.onNodeWithTag("goal-action-pause").performScrollTo().performClick()
        compose.confirmGoalActionReview(vm, "Poids synthétique", "goal-action-pause");status(vm,GoalStatus.PAUSED)
        // Android Activity recreation, not a claim of physical OS process death.
        compose.activityRule.scenario.recreate()
        vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("journal et détail restaurés") {vm.state.value.loaded && compose.onAllNodesWithTag("progress-goal-manage").fetchSemanticsNodes().isNotEmpty()}
        manage();compose.onNodeWithTag("goal-action-resume").performScrollTo().performClick();status(vm,GoalStatus.ACTIVE)
        manage();compose.onNodeWithTag("goal-action-archive").performScrollTo().performClick();status(vm,GoalStatus.ARCHIVED)
        manage();compose.onNodeWithTag("goal-action-unarchive").performScrollTo().performClick();status(vm,GoalStatus.ACTIVE)
        assertEquals("PROGRESS_SYNTHETIC",vm.state.value.goals.single().id)
        assertEquals(80.0,vm.state.value.observations.single().value,0.0)
    }
    @Test fun editingUsesTheExistingGoalFormAndReturnsToTheSameProgressDetail() {
        val vm=ready();manage()
        compose.onNodeWithTag("goal-action-edit").performScrollTo().performClick()
        compose.awaitOrDump("formulaire de l'objectif") {compose.onAllNodesWithText("Modifier l’objectif").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Nom").performTextReplacement("Poids synthétique modifié")
        // V1.1 : un objectif chiffré ne s'enregistre qu'avec un sens de progression choisi par la personne ;
        // l'objectif synthétique hérité n'en a pas, le formulaire le demande explicitement.
        compose.onNodeWithTag("choice-Sens de l’objectif").performScrollTo().performClick()
        compose.onNodeWithText("Diminuer la valeur").performClick()
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        compose.awaitOrDump("nom engagé et retour au détail") {vm.state.value.goals.single().name=="Poids synthétique modifié" && compose.onAllNodesWithTag("progress-goal-manage").fetchSemanticsNodes().isNotEmpty()}
        assertEquals("PROGRESS_SYNTHETIC",vm.state.value.goals.single().id)
        assertEquals(true,vm.state.value.goals.single().lowerIsBetter)
        assertEquals(1,vm.state.value.observations.size)
    }
    @Test fun returnFromALowGoalDetailRestoresTheHomeScrollPosition() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("journal rechargé") { vm.state.value.loaded }
        val now=System.currentTimeMillis()-86400000
        compose.repositoryFixture {
            repeat(20) { i ->
                val id="SCROLL_SYNTHETIC_"+i.toString().padStart(2,'0')
                val goal=Goal(id,"Objectif synthétique $i",null,"weight",72.0,"kg",1.0,null,GoalStatus.ACTIVE,now,now)
                vm.repo.put("goal",id,Codec.json.encodeToString(goal))
            }
            vm.repo.put("observation","SCROLL_MEASURE",Codec.json.encodeToString(Observation("SCROLL_MEASURE","weight",80.0,"kg",now,"UTC",Source(Origin.MANUAL,"synthetic",at=now))),now)
        }
        compose.openProductDestination("progress")
        val tag="progress-line-goal:SCROLL_SYNTHETIC_19"
        compose.awaitOrDump("ligne basse présente") { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        val before=compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag(tag).performClick()
        compose.awaitOrDump("détail ouvert") { compose.onAllNodesWithTag("progress-detail-back").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("progress-detail-back").performScrollTo().performClick()
        compose.awaitOrDump("accueil revenu") { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithTag("progress-detail-back").fetchSemanticsNodes().isEmpty() }
        compose.waitForIdle()
        // No performScrollTo on return: losing the scroll must fail this assertion.
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        assertEquals(before,compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top,2f)
        assertEquals(20,vm.state.value.goals.size)
        assertEquals(1,vm.state.value.observations.size)
    }

}

