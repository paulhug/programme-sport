package com.programmesport.adaptive

import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicBoolean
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

/** Actual Main callbacks/VM and Room after an independent temporary composition disappears. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class JournalGestureCrossHostRoomJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val vm by lazy {ViewModelProvider(compose.activity)[AppModel::class.java]}
    private val goal=Goal("SYNTHETIC-cross-host-p4","SYNTHETIC Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    private var sibling:ComposeView?=null
    @Before fun before()=releaseDeviceLock()
    @After fun after() {if(sibling!=null)removeSibling();releaseDeviceLock()}
    private fun seedAndPreview() {
        vm
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="UTC",assistantHealthAccess=true)))
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
        }
        compose.awaitOrDump("synthetic cross-host goal") {vm.state.value.loaded && vm.state.value.goals.any {it.id==goal.id}}
        compose.runOnIdle {vm.prepareCapabilityAction(CapabilityRequest.PauseGoal(goal.id))}
        compose.awaitOrDump("real review before sibling disposal") {compose.onAllNodesWithTag("action-confirm").fetchSemanticsNodes().isNotEmpty()}
    }
    private fun click(tag:String):()->Boolean=requireNotNull(compose.onNodeWithTag(tag).performScrollTo()
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun currentGoal()=compose.repositoryFixture {Snapshot(vm.repo.current(),true).goals.single {it.id==goal.id}}
    private fun addSibling() {
        val ready=AtomicBoolean()
        compose.runOnIdle {
            val authority=ReflectionHelpers.getField<JournalGestureAuthority>(vm,"journalGestureAuthority")
            val leaf=ComposeView(compose.activity)
            leaf.setContent {CompositionLocalProvider(LocalJournalGestureAuthority provides authority) {
                journalGestureLease()
                SideEffect {ready.set(true)}
            }}
            (compose.activity.window.decorView as ViewGroup).addView(leaf,ViewGroup.LayoutParams(1,1))
            sibling=leaf
        }
        compose.awaitOrDump("independent temporary gesture owner") {ready.get()}
    }
    private fun removeSibling()=compose.runOnIdle {
        sibling?.let {leaf->leaf.disposeComposition();(leaf.parent as? ViewGroup)?.removeView(leaf)}
        sibling=null
    }

    @Test fun closingAnotherSheetRefusesOldConfirmAndDismissButFreshMainConfirmationStillWritesOnce() {
        seedAndPreview();addSibling()
        val draft=requireNotNull(vm.actionDraft.value)
        val oldConfirm=click("action-confirm");val oldDismiss=click("action-dismiss")
        removeSibling()
        compose.runOnIdle {oldConfirm();oldDismiss();assertSame(draft,vm.actionDraft.value);assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.ACTIVE,currentGoal().status)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("fresh Main P4 after peer disposal") {vm.actionReceipt.value!=null && !vm.busy.value}
        assertEquals(GoalStatus.PAUSED,currentGoal().status)
        compose.runOnIdle {oldConfirm();oldDismiss()}
        assertEquals(GoalStatus.PAUSED,currentGoal().status)
    }

    @Test fun closingAnotherSheetRetiresOldUndoButTheSameVisibleReceiptCanBeUndoneWithANewMainGesture() {
        seedAndPreview()
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("real receipt before peer disposal") {vm.actionReceipt.value!=null && vm.journalUndo.value!=null}
        addSibling()
        val receipt=requireNotNull(vm.journalUndo.value);val oldUndo=click("action-undo")
        removeSibling()
        compose.runOnIdle {oldUndo();assertSame(receipt,vm.journalUndo.value);assertFalse(vm.busy.value)}
        assertEquals(GoalStatus.PAUSED,currentGoal().status)
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("fresh Main undo after peer disposal") {vm.journalUndo.value==null && !vm.busy.value}
        assertEquals(GoalStatus.ACTIVE,currentGoal().status)
        compose.runOnIdle {oldUndo()};assertEquals(GoalStatus.ACTIVE,currentGoal().status)
    }
}
