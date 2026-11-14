package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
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
import org.robolectric.util.ReflectionHelpers

/** Actual Main callbacks, lifecycle, lock controller and Room. No biometric/device claim. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class JournalGestureLockJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val vm by lazy {ViewModelProvider(compose.activity)[AppModel::class.java]}
    private val lock get()=ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
    private val goal=Goal("SYNTHETIC-p4-lock","SYNTHETIC Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    @Before fun before()=releaseDeviceLock()
    @After fun after()=releaseDeviceLock()
    private fun seed() {
        vm
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",assistantHealthAccess=true)))
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
        }
        compose.awaitOrDump("journal for P4 lock") {vm.state.value.loaded && vm.state.value.goals.any {it.id==goal.id}}
    }
    private fun preview(request:CapabilityRequest=CapabilityRequest.PauseGoal(goal.id)) {
        compose.runOnIdle {vm.prepareCapabilityAction(request)}
        compose.awaitOrDump("review for P4 lock") {compose.onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()}
    }
    // The old application callback, not Compose's live node (CapturedApplicationClick).
    private fun click(tag:String):()->Boolean = compose.onNodeWithTag(tag).also { runCatching { it.performScrollTo() } }
        .captureApplicationClick().let { callback -> { callback(); true } }
    private fun background(block:()->Unit) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {block()}
    }
    private fun resume() {compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)}
    private fun currentGoals()=compose.repositoryFixture {Snapshot(vm.repo.current(),true).goals}

    @Test fun pauseWithoutDeviceLockRejectsOldConfirmAndDismissWhileNewRenderedConfirmStillWorks() {
        seed();preview()
        val draft=requireNotNull(vm.actionDraft.value)
        val confirm=click("action-confirm");val dismiss=click("action-dismiss")
        background {confirm();dismiss();assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)}
        resume()
        compose.runOnIdle {confirm();dismiss();assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("fresh unlocked P4 confirmation") {vm.actionReceipt.value!=null}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
    }

    @Test fun lockThenUnlockKeepsTheSameDraftButNeverRevivesItsOldConfirm() {
        seed();preview()
        val draft=requireNotNull(vm.actionDraft.value)
        val confirm=click("action-confirm")
        compose.runOnIdle {lock.success(requireNotNull(lock.begin(LockAction.ENABLE)))}
        background {confirm();assertSame(draft,vm.actionDraft.value)}
        resume()
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
        compose.runOnIdle {confirm();assertSame(draft,vm.actionDraft.value)}
        compose.runOnIdle {lock.success(requireNotNull(lock.begin(LockAction.UNLOCK)))}
        compose.awaitOrDump("same P4 after unlock") {compose.onAllNodesWithTag("action-confirm").fetchSemanticsNodes().isNotEmpty()}
        compose.runOnIdle {confirm();assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("new post-unlock confirmation") {vm.actionReceipt.value!=null}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
    }

    @Test fun anOldReviewCallbackCannotConfirmOrDismissANewerDraftInTheSameUnlockedEpoch() {
        seed();preview()
        val oldConfirm=click("action-confirm");val oldDismiss=click("action-dismiss")
        preview(CapabilityRequest.CompleteGoal(goal.id))
        val fresh=requireNotNull(vm.actionDraft.value)
        compose.runOnIdle {oldConfirm();oldDismiss()}
        compose.awaitOrDump("old callback refused without replacing new review") {!vm.busy.value}
        assertSame(fresh,vm.actionDraft.value)
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("fresh complete P4") {vm.actionReceipt.value?.capability=="complete_goal"}
        assertEquals(GoalStatus.COMPLETE,currentGoals().single().status)
    }

    @Test fun oldUndoAfterPauseCannotMutateButNewUndoForTheSameReceiptStillWorks() {
        seed();preview()
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("P4 receipt before pause") {vm.actionReceipt.value!=null}
        val receipt=requireNotNull(vm.journalUndo.value)
        val undo=click("action-undo")
        background {undo();assertSame(receipt,vm.journalUndo.value);assertFalse(vm.busy.value)}
        resume()
        compose.runOnIdle {undo();assertSame(receipt,vm.journalUndo.value);assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("fresh P4 undo after return") {vm.journalUndo.value==null && !vm.busy.value}
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
    }

    @Test fun aGestureAcceptedBeforeHidingMayFinishItsAlreadyAuthorizedRoomTransaction() {
        seed();preview()
        val confirm=click("action-confirm")
        val gate=ReflectionHelpers.getField<Mutex>(vm.repo,"mutex")
        runBlocking {gate.lock()}
        try {
            compose.runOnIdle {confirm();assertTrue(vm.busy.value);assertNull(vm.actionDraft.value)}
            background {}
        } finally {gate.unlock()}
        compose.awaitOrDump("accepted transaction finishes behind hidden surface") {!vm.busy.value}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
        assertNotNull(vm.actionReceipt.value)
        resume()
    }

    @Test fun withdrawingHealthSettingsAfterReviewStillRefusesTheOldHeadsWithoutWritingTheGoal() {
        seed();preview()
        val old=click("action-confirm")
        compose.repositoryFixture {vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",assistantHealthAccess=false)))}
        compose.runOnIdle {old()}
        compose.awaitOrDump("old health heads rejected") {!vm.busy.value}
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
        assertNull(vm.actionReceipt.value)
        preview()
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("public goal fresh review after withdrawal") {vm.actionReceipt.value!=null}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
    }

    @Test fun oldSnackbarUndoDoesNotResurrectAProgramAfterPauseAndFreshSnackbarUndoDoes() {
        seed()
        val program=GoalProgram("SYNTHETIC-snackbar-program","SYNTHETIC programme",created=1,modified=1)
        compose.repositoryFixture {vm.repo.saveGoalProgram(program,listOf(goal.copy(programId=program.id)))}
        compose.runOnIdle {vm.deleteGoalProgram(program.id)}
        compose.awaitOrDump("real canonical snackbar receipt") {vm.journalUndo.value!=null && compose.onAllNodesWithText("Annuler",substring=false).fetchSemanticsNodes().isNotEmpty()}
        val receipt=requireNotNull(vm.journalUndo.value)
        val old=compose.onNodeWithText("Annuler",substring=false).captureApplicationClick()
        background {old()}
        resume()
        compose.runOnIdle {old();assertSame(receipt,vm.journalUndo.value)}
        assertTrue(compose.repositoryFixture {Snapshot(vm.repo.current(),true).goalPrograms.isEmpty()})
        compose.awaitOrDump("fresh snackbar opportunity after return") {compose.onAllNodesWithText("Annuler",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Annuler",substring=false).performClick()
        compose.awaitOrDump("fresh snackbar actual Room undo") {vm.journalUndo.value==null && !vm.busy.value}
        assertEquals(program.id,compose.repositoryFixture {Snapshot(vm.repo.current(),true).goalPrograms.single().id})
    }
    @Test fun pauseOnlyStartedThenResumedRejectsTheOldCallbackEvenWhenLockSerialNeverChanges() {
        seed();preview()
        val draft=requireNotNull(vm.actionDraft.value)
        val oldConfirm=click("action-confirm");val oldDismiss=click("action-dismiss")
        val lockSerial=lock.authorizationGeneration
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            oldConfirm();oldDismiss()
            assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)
            assertEquals(lockSerial,lock.authorizationGeneration)
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {
            oldConfirm();oldDismiss()
            assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)
            assertEquals(lockSerial,lock.authorizationGeneration)
        }
        assertEquals(GoalStatus.ACTIVE,currentGoals().single().status)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("new P4 callback after pause only") {vm.actionReceipt.value!=null}
        assertEquals(GoalStatus.PAUSED,currentGoals().single().status)
    }

}
