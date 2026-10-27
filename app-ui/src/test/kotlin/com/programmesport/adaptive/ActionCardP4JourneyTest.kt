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

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class ActionCardP4JourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val model by lazy { ViewModelProvider(compose.activity)[AppModel::class.java] }
    private fun vm()=model
    private val goal=Goal("p4-goal","Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    private val activity=Activity("p4-run","run",1893456000000,"Europe/Paris",duration=1800,sources=emptyList(),state=ActivityState.PLANNED)
    private fun seed() {
        vm() // Resolve the Android owner on the test thread before repository IO.
        compose.repositoryFixture {vm().repo.reset();vm().repo.put("goal",goal.id,Codec.json.encodeToString(goal));vm().repo.saveActivity(activity)}
        compose.awaitOrDump("journal") {vm().state.value.loaded && vm().state.value.goals.any {it.id==goal.id}}
    }
    private fun preview(request:CapabilityRequest) {
        compose.runOnIdle {vm().prepareCapabilityAction(request)}
        compose.awaitOrDump("aperçu P4") {compose.onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun goalPreviewConfirmationReceiptAndRealUndoInApplication() {
        seed();preview(CapabilityRequest.PauseGoal(goal.id))
        compose.onNode(hasText("Montagne") and hasAnyAncestor(hasTestTag("action-card-prepared"))).assertExists()
        compose.onNodeWithText("actif").assertExists()
        compose.repositoryFixture {assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)}
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("reçu") {vm().actionReceipt.value!=null}
        compose.repositoryFixture {assertEquals(GoalStatus.PAUSED,Snapshot(vm().repo.current(),true).goals.single().status)}
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("annulation réelle") {vm().state.value.goals.single().status==GoalStatus.ACTIVE}
    }
    @Test fun completionUsesTheSameReviewedCardAndRealUndo() {
        seed();preview(CapabilityRequest.CompleteGoal(goal.id))
        compose.onNodeWithText("terminé").assertExists()
        compose.repositoryFixture {assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)}
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("reçu terminé") {vm().actionReceipt.value?.capability=="complete_goal"}
        compose.repositoryFixture {assertEquals(GoalStatus.COMPLETE,Snapshot(vm().repo.current(),true).goals.single().status)}
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("annulation réelle") {vm().state.value.goals.single().status==GoalStatus.ACTIVE}
    }
    @Test fun plannedCancellationDismissesWithoutWriteThenConfirmsThroughSameCard() {
        seed();val canonical=compose.repositoryFixture {vm().repo.activity(activity.id)!!}
        preview(CapabilityRequest.CancelPlannedActivity(activity.id))
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.repositoryFixture {assertEquals(canonical,vm().repo.activity(activity.id))}
        preview(CapabilityRequest.CancelPlannedActivity(activity.id))
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("reçu annulation") {vm().actionReceipt.value?.capability=="cancel_planned_activity"}
        compose.repositoryFixture {assertEquals(canonical.copy(state=ActivityState.CANCELLED),vm().repo.activity(activity.id))}
    }
    private fun capture(label:String) {
        compose.waitForIdle()
        val view=requireNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView)
        compose.runOnIdle {
            assertTrue(view.width>0 && view.height>0)
            val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val file=java.io.File("build/p4-captures/$label.png");file.parentFile.mkdirs()
            file.outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        }
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.repositoryFixture {assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)}
    }
    @Test fun reviewLight360() {seed();preview(CapabilityRequest.PauseGoal(goal.id));capture("light-360")}
    @Test @Config(qualifiers="fr-rFR-w360dp-h800dp-night") fun reviewDark360() {seed();preview(CapabilityRequest.PauseGoal(goal.id));capture("dark-360")}
    @Test @Config(fontScale=2f) fun reviewLarge360() {seed();preview(CapabilityRequest.PauseGoal(goal.id));capture("large-360")}
    @Test fun recreationKeepsReviewButNeverWritesBeforeConfirmation() {
        seed();preview(CapabilityRequest.PauseGoal(goal.id))
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("aperçu recréé") {compose.onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)}
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.repositoryFixture {assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)}
    }
    @Test fun successiveRequestsOnlyExposeLatestReviewAndDismissedCallbackCannotWrite() {
        seed()
        compose.runOnIdle {
            vm().prepareCapabilityAction(CapabilityRequest.PauseGoal(goal.id))
            vm().prepareCapabilityAction(CapabilityRequest.CancelPlannedActivity(activity.id))
        }
        compose.awaitOrDump("dernière demande") {vm().actionDraft.value?.capability=="cancel_planned_activity"}
        val old=vm().actionDraft.value!!
        compose.runOnIdle {vm().dismissActionDraft();vm().confirmCapabilityAction(old)}
        compose.awaitOrDump("refus du callback ancien") {!vm().busy.value}
        compose.repositoryFixture {
            assertEquals(GoalStatus.ACTIVE,Snapshot(vm().repo.current(),true).goals.single().status)
            assertEquals(ActivityState.PLANNED,vm().repo.activity(activity.id)!!.state)
        }
        assertNull(vm().actionReceipt.value)
    }
}
