package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Main callbacks after a real category purge/dataEpoch. No cloned head fixture. SDK CI. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class JournalUndoSourceMainJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val vm by lazy {ViewModelProvider(compose.activity)[AppModel::class.java]}
    private val goal=Goal("SYNTHETIC-source-undo","SYNTHETIC Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    @Before fun before()=releaseDeviceLock()
    @After fun after()=releaseDeviceLock()
    private fun seed() {
        vm
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",assistantHealthAccess=true)))
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            vm.repo.put("goal","${goal.id}-fresh",Codec.json.encodeToString(goal.copy(id="${goal.id}-fresh")))
        }
        compose.awaitOrDump("synthetic source journal loaded") {vm.state.value.loaded && vm.state.value.goals.size==2}
    }
    private fun p4(id:String) {
        compose.runOnIdle {vm.prepareCapabilityAction(CapabilityRequest.PauseGoal(id))}
        compose.awaitOrDump("current source P4") {compose.onAllNodesWithTag("action-confirm").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("canonical source receipt") {vm.journalUndo.value!=null && !vm.busy.value}
    }
    private fun purgeConversations() {
        val epoch=vm.dataEpoch.value
        compose.runOnIdle {vm.deleteCategory("conversations")}
        compose.awaitOrDump("real purge publishes data epoch") {vm.dataEpoch.value>epoch && !vm.busy.value}
    }
    private fun goals()=compose.repositoryFixture {Snapshot(vm.repo.current(),true).goals.associateBy {it.id}}

    @Test fun oldP4UndoCannotTouchPreservedHeadsAfterPurgeButNewP4UndoWorks() {
        seed();p4(goal.id)
        val oldReceipt=requireNotNull(vm.journalUndo.value)
        val oldUndo=requireNotNull(compose.onNodeWithTag("action-undo").performScrollTo()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val head=compose.repositoryFixture {vm.repo.currentHead("goal",goal.id)}
        purgeConversations()
        assertEquals(head,compose.repositoryFixture {vm.repo.currentHead("goal",goal.id)})
        compose.runOnIdle {oldUndo();assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.PAUSED,goals().getValue(goal.id).status)
        assertEquals(0,vm.repo.undoSecondsLeft(oldReceipt))
        p4("${goal.id}-fresh")
        val fresh=requireNotNull(vm.journalUndo.value)
        compose.runOnIdle {oldUndo();assertSame(fresh,vm.journalUndo.value);assertFalse(vm.busy.value)}
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("new source undo actually applied") {vm.journalUndo.value==null && !vm.busy.value}
        assertEquals(GoalStatus.ACTIVE,goals().getValue("${goal.id}-fresh").status)
        assertEquals(GoalStatus.PAUSED,goals().getValue(goal.id).status)
    }

    @Test fun queuedOldSnackbarActionAfterPurgeAndRotationCannotRestoreDeletedProgram() {
        seed()
        val program=GoalProgram("SYNTHETIC-source-program","SYNTHETIC programme",created=1,modified=1)
        compose.repositoryFixture {vm.repo.saveGoalProgram(program,listOf(goal.copy(programId=program.id)))}
        compose.runOnIdle {vm.deleteGoalProgram(program.id)}
        compose.awaitOrDump("actual snackbar undo before purge") {vm.journalUndo.value!=null &&
            compose.onAllNodesWithText("Annuler",substring=false).fetchSemanticsNodes().isNotEmpty()}
        val old=requireNotNull(compose.onNodeWithText("Annuler",substring=false).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        purgeConversations();compose.activityRule.scenario.recreate()
        assertSame(vm,ViewModelProvider(compose.activity)[AppModel::class.java])
        compose.runOnIdle {old();assertFalse(vm.busy.value)}
        assertTrue(compose.repositoryFixture {Snapshot(vm.repo.current(),true).goalPrograms.isEmpty()})
        assertNull(goals().getValue(goal.id).programId)
    }
}
