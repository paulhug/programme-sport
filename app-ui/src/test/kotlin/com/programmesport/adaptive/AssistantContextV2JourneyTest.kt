package com.programmesport.adaptive

import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantContextV2JourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun entry(kind:String,payload:String)=Entry("SYNTHETIC-$kind","SYNTHETIC-$kind",kind,1,1,"UTC",payload)
    private fun selection():AssistantContextSelection {
        val from=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        return AssistantContextSelection("health_metric",healthMetric=AssistantHealthMetricContext("heart_rate",
            """["health_connect","com.secret.application","DEVICE-SECRET",null,null]""","bpm",from.toEpochMilli(),from.plusSeconds(3600).toEpochMilli()))
    }
    private fun disabledState()=Snapshot(listOf(entry("settings",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))),true)
    private fun secure(window:Window?)=(window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_SECURE!=0

    @Test fun switchingThreadsClearsTheOldPendingPresentationAndRejectsItsStaleSend() {
        val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val old=vm.assistantConversation.value
        compose.runOnIdle {
            vm.assistantResumeNote="SYNTHETIC old thread resume"
            vm.sendToAssistant("Bonjour", disabledState(), old, selection())
            assertEquals("Bonjour", vm.assistantPending.value)
            vm.openAssistantConversation("SYNTHETIC-next-thread")
            assertNull(vm.assistantPending.value)
            assertEquals("", vm.assistantStreamed.value)
            assertNull(vm.assistantAccepted.value)
            vm.sendToAssistant("Stale callback", disabledState(), old)
            assertNull(vm.assistantPending.value)
            vm.openAssistantOnDemand(old, OnDemandConversationState(kind=SessionKind.WALK,minutes=45,startedAt=0))
            assertNull(vm.assistantOnDemand.value)
            assertNull(vm.assistantOnDemandOwner.value)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertNull(vm.assistantFailed.value)
            assertNull(vm.assistantFailedContext.value)
            assertNull(vm.assistantResumeNote)
        }
        runBlocking { assertTrue(vm.repo.conversation(old).isEmpty()) }
    }

    @Test fun futureOnlyJournalCanAttachAllWithoutInvertingTheWindowOrInventingCompletedWork() {
        val zone=ZoneId.systemDefault();val today=LocalDate.now(zone)
        val planned=Activity("SYNTHETIC-FUTURE","run",today.plusDays(2).atTime(10,0).atZone(zone).toInstant().toEpochMilli(),
            zone.id,duration=9000,state=ActivityState.PLANNED,sources=emptyList())
        val state=Snapshot(listOf(entry("activity",Codec.json.encodeToString(planned))),true)
        var attached:AssistantContextSelection?=null
        compose.setContent { MaterialTheme { AssistantContextPicker(state,{}) { attached=it } } }
        compose.onNodeWithText("Période").performClick()
        compose.onNodeWithTag("period-ALL").performScrollTo().performClick()
        compose.onNodeWithTag("assistant-attach-period").performScrollTo().performClick()
        compose.runOnIdle {
            val context=attached!!
            assertEquals("period",context.kind);assertTrue(context.from!!<=context.until!!)
            assertEquals(today.atStartOfDay(zone).toInstant().toEpochMilli(),context.from)
            assertEquals(today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1,context.until)
            val facts=AssistantSelectedContext.resolve(context,assistantWorld(state,ContentPack.load(),System.currentTimeMillis(),zone)).facts
            assertTrue(facts.any { "0 activités réalisées" in it })
            assertTrue(facts.none { "9000" in it || "Durées renseignées" in it })
        }
    }

    @Test fun incomingMetricIsPrivateRemovableAndConsumedOnceAcrossSavedScreenAndNewRequests() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app);val incoming=selection();val state=disabledState()
        compose.repositoryFixture { vm.repo.reset() }
        var window:Window?=null
        compose.setContent {
            var show by remember { mutableStateOf(true) };var request by remember { mutableLongStateOf(1) }
            val states=rememberSaveableStateHolder()
            val context=LocalContext.current
            SideEffect { window=context.healthActivity()?.window }
            MaterialTheme {
                Column {
                    Button({ show=!show },Modifier.testTag("fixture-toggle-assistant")) { Text("Ouvrir / fermer") }
                    Button({ request++ },Modifier.testTag("fixture-attach-again")) { Text("Joindre de nouveau") }
                    if(show)states.SaveableStateProvider("assistant") {
                        AssistantScreen(vm,state,{},"Explique ces données.",incoming,request)
                    }
                }
            }
        }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-selected-context").assertTextContains("Fréquence cardiaque",substring=true)
        compose.onAllNodesWithText("DEVICE-SECRET",substring=true).assertCountEquals(0)
        compose.runOnIdle { assertNotNull(window);assertTrue(secure(window)) }
        compose.onNodeWithTag("assistant-send").performClick()
        compose.waitUntil(20000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.assistantPending.value==null && vm.assistantTurns.value>0 }
        val first=runBlocking { vm.repo.conversation(vm.assistantConversation.value) }.single()
        assertEquals(incoming,first.selectedContext);assertTrue(first.answer.contains("désactivé"))
        compose.onAllNodesWithTag("assistant-selected-context").assertCountEquals(0)
        compose.onNodeWithTag("fixture-toggle-assistant").performClick()
        compose.onNodeWithTag("fixture-toggle-assistant").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("assistant-selected-context").assertCountEquals(0)
        compose.onNodeWithTag("fixture-attach-again").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-selected-context").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Retirer").performClick()
        compose.onAllNodesWithTag("assistant-selected-context").assertCountEquals(0)
        compose.onNodeWithTag("assistant-new").performClick()
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); !secure(window) }
        compose.onNodeWithTag("assistant-input").performTextReplacement("Pourquoi le ciel est bleu ?")
        compose.onNodeWithTag("assistant-send").performClick()
        compose.waitUntil(20000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.assistantPending.value==null && vm.assistantTurns.value>1 }
        val ordinary=runBlocking { vm.repo.conversation(vm.assistantConversation.value) }.single()
        assertNull(ordinary.selectedContext)
        assertTrue(ordinary.engineFacts.none { "Contexte explicitement choisi" in it })
        compose.runOnIdle { assertFalse(secure(window)) }
    }

    @Test fun retryRetainsItsTypedSelectionAndPrivacyWithoutReattachingToAnotherMessage() {
        val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val state=disabledState();val selected=selection();var window:Window?=null
        compose.repositoryFixture { vm.repo.reset() }
        vm.assistantViewports.save(vm.assistantConversation.value,
            AssistantViewport(null,0,0,true,System.currentTimeMillis()-Duration.ofDays(3).toMillis()))
        var screenGeneration by mutableIntStateOf(0)
        compose.setContent {
            val context=LocalContext.current
            SideEffect { window=context.healthActivity()?.window }
            MaterialTheme { key(screenGeneration) { AssistantScreen(vm,state,{}) } }
        }
        compose.waitForIdle()
        val resumeNote=requireNotNull(vm.assistantResumeNote)
        val repositoryMutex=Repository::class.java.getDeclaredField("mutex").apply { isAccessible=true }.get(vm.repo) as Mutex
        compose.waitUntil(15000) { repositoryMutex.tryLock() }
        try {
            compose.runOnIdle {
                vm.sendToAssistant("Explique ces données.",state,vm.assistantConversation.value,selected)
                assertNull(vm.assistantResumeNote)
                // Reading checkpoints become recent while a send is still pending.
                vm.assistantViewports.save(vm.assistantConversation.value,
                    AssistantViewport(null,0,0,true,System.currentTimeMillis()))
                val pending=AppModel::class.java.getDeclaredField("assistantJob").apply { isAccessible=true }.get(vm) as Job
                assertTrue(pending.isActive)
                // Same cancellation as Stop's grace deadline, while the real send awaits storage.
                // No model reply or journal success is manufactured for the interrupted request.
                pending.cancel()
            }
        } finally { repositoryMutex.unlock() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-retry").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Explique ces données.").performScrollTo().assertIsDisplayed()
        runBlocking { assertTrue(vm.repo.conversation(vm.assistantConversation.value).isEmpty()) }
        compose.runOnIdle {
            assertNull(vm.assistantPending.value)
            assertEquals(selected,vm.assistantFailedContext.value)
            assertEquals(resumeNote,vm.assistantResumeNote)
            assertTrue(secure(window))
            screenGeneration++
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(resumeNote,vm.assistantResumeNote) }
        val completed=vm.assistantTurns.value
        compose.onNodeWithTag("assistant-retry").performClick()
        compose.waitUntil(20000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.assistantPending.value==null && vm.assistantTurns.value>completed }
        val turn=runBlocking { vm.repo.conversation(vm.assistantConversation.value) }.single()
        assertEquals(selected,turn.selectedContext);assertTrue(turn.answer.contains("désactivé"))
        compose.onAllNodesWithTag("assistant-selected-context").assertCountEquals(0)
        compose.runOnIdle {
            assertTrue(secure(window))
            assertNull(vm.assistantResumeNote)
        }
    }
}
