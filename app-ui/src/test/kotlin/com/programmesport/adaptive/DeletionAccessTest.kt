package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class DeletionAccessTest {
    @get:Rule val compose=createComposeRule()
    @Test fun ordinarySessionDetailExposesDeleteAndCancelDoesNotWrite() {
        val activity=Activity("fixture-session","running",1000,"UTC",sources=emptyList())
        var deleted=false
        compose.setContent {MaterialTheme {ActivityRecordDetails(activity,onRemove={deleted=true},dismiss={})}}
        compose.onNodeWithTag("activity-record-delete").performScrollTo().performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertFalse(deleted)
        compose.onNodeWithTag("activity-record-delete").performScrollTo().performClick()
        compose.onNodeWithText("Supprimer",substring=false).performClick()
        assertTrue(deleted)
    }
    @Test fun programListReachesConfirmationWithoutOpeningDetail() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val program=GoalProgram("fixture-program","Programme personnel",created=1,modified=1)
        val state=runBlocking {vm.repo.reset();vm.repo.saveGoalProgram(program,emptyList());Snapshot(vm.repo.current(),true)}
        compose.setContent {MaterialTheme {GoalProgramsScreen(vm,state,{})}}
        compose.onNodeWithTag("program-list-actions-${program.id}").performScrollTo().performClick()
        compose.onNodeWithTag("program-action-delete").performScrollTo().performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(program,runBlocking {Snapshot(vm.repo.current(),true).goalPrograms.single()})
    }
    @Test fun savedPlanDetailDeletesAndRestoresOnlyItsRecordedRevision() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val saved=runBlocking {vm.repo.reset();vm.repo.saveWorkoutTemplate(WorkoutDraft(name="Plan personnel",steps=listOf(
            Step("fixture-step","squat",Block.MAIN,2,reps=8,rest=60,rir=4,instruction="Contrôlé",purpose="Personnel"))))}
        var currentId by mutableStateOf(saved.templateId)
        val initial=runBlocking {Snapshot(vm.repo.current(),true)}
        compose.setContent {MaterialTheme {WorkoutTemplateRemoval(vm,initial,currentId,false,{currentId=null})}}
        compose.onNodeWithTag("studio-detail-delete").performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(1,runBlocking {Snapshot(vm.repo.current(),true).values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size})
        compose.onNodeWithTag("studio-detail-delete").performClick()
        compose.onNodeWithText("Supprimer le modèle",substring=false).performClick()
        compose.awaitOrDump("reçu de suppression du plan") {currentId==null}
        assertTrue(runBlocking {Snapshot(vm.repo.current(),true).values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).isEmpty()})
        compose.onNodeWithText("Annuler la suppression du modèle").performClick()
        compose.awaitOrDump("reçu de restauration du plan") {compose.onAllNodesWithText("Annuler la suppression du modèle").fetchSemanticsNodes().isEmpty()}
        assertEquals(1,compose.repositoryFixture {Snapshot(vm.repo.current(),true).values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size})
    }
}
