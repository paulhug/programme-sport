package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantSessionScopeMainJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label:String,test:()->Boolean)=compose.awaitOrDump(label,30000,test)
    private fun tap(tag:String) {ready(tag){has(tag)};val node=compose.onNodeWithTag(tag);runCatching {node.performScrollTo()};node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()}
    private fun fixture():Pair<AppModel,Session> {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val plan=vm.pack.templates.first {it.id=="foundation"};val target=plan.steps.first {it.block==Block.MAIN}
        val clock=vm.activeSession.runtime.clock.now()
        val recorded=SetResult("recorded",target.id,target.exercise,target.block,1,clock.wall,target.load,reps=target.reps,
            seconds=target.seconds,distanceM=target.distanceM,rir=4,rpe=4.0,techniqueOk=true,perSide=target.perSide)
        val session=SessionReducer.start("exact-live",plan,clock.wall,clock).copy(current=target.id,stage=Stage.WORK,actual=listOf(recorded),
            done=plan.steps.filter {it.block==Block.WARMUP}.map {it.id}.toSet())
        compose.repositoryFixture {
            vm.repo.reset();vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=false)))
            vm.pack.equipment.forEach {vm.repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
            vm.repo.start(session,Decision("start",clock.wall,plan.id,emptyList()))
        }
        compose.runOnUiThread {vm.activeSession.startFromVisibleUi(session.id)}
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        ready("session loaded"){vm.state.value.live?.id==session.id}
        compose.openProductDestination("assistant");ready("composer"){has("assistant-input")}
        return vm to session
    }
    private fun send(vm:AppModel,text:String) {
        val before=vm.assistantTurns.value
        compose.onNodeWithTag("assistant-input").performTextReplacement(text);tap("assistant-send")
        ready("canonical turn"){vm.assistantPending.value==null&&vm.assistantTurns.value>before}
    }
    @Test fun upcomingReplacementDoesNotTouchLiveAndExplicitLiveReplacementUsesTwoRealReviewGestures() {
        val(vm,source)=fixture();val name=vm.pack.exercises.single {it.id=="incline_pushup"}.fr
        send(vm,"Remplace l’exercice actuel par $name pour la prochaine séance")
        compose.repositoryFixture {
            assertEquals(source,Snapshot(vm.repo.current(),true).live)
            assertFalse(vm.repo.conversation(vm.assistantConversation.value).last().actions.any {it.kind==AssistantActions.REVIEW})
        }
        send(vm,"Remplace l’exercice actuel par $name")
        tap("assistant-action-review");ready("replacement sheet"){has("assistant-live-replacement")}
        compose.onNodeWithText("Garder ma séance").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        ready("cancelled review"){!has("assistant-live-replacement")}
        assertEquals(source,vm.state.value.live)
        tap("assistant-action-review");tap("assistant-review-replacement")
        ready("domain checked"){has("assistant-confirm-replacement")}
        assertEquals(source,vm.state.value.live)
        tap("assistant-confirm-replacement")
        ready("actual edit receipt"){vm.state.value.live?.retired?.contains(source.current)==true}
        compose.repositoryFixture {
            val state=Snapshot(vm.repo.current(),true);val changed=state.live!!
            assertEquals(source.id,changed.id);assertEquals(source.actual,changed.actual);assertNull(changed.finished)
            assertTrue(state.activities.isEmpty())
            assertTrue(changed.plan.steps.any {it.exercise=="incline_pushup"})
        }
    }
    @Test fun changedPrescriptionBetweenProposalAndOpeningCannotBeRebasedByTheOldReview() {
        val(vm,source)=fixture();val name=vm.pack.exercises.single {it.id=="incline_pushup"}.fr
        send(vm,"Remplace l’exercice actuel par $name")
        val external=source.copy(plan=source.plan.copy(steps=source.plan.steps.map {if(it.id==source.current)it.copy(sets=it.sets+1)else it}))
        compose.repositoryFixture {vm.repo.put("session",external.id,Codec.json.encodeToString(external),System.currentTimeMillis())}
        ready("external source loaded"){vm.state.value.live==external}
        compose.runOnIdle {vm.message.value=null}
        tap("assistant-action-review")
        ready("old proposal refused"){vm.message.value?.contains("changé")==true}
        assertFalse(has("assistant-live-replacement"))
        assertEquals(external,vm.state.value.live)
        assertNull(vm.actionDraft.value)
    }
}
