package com.programmesport.adaptive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal fun lifecycleTurns() = (0 until 40).map { AssistantTurn("SYNTHETIC-lifecycle-$it","SYNTHETIC",0,
    "Question synthétique lifecycle $it","Réponse synthétique. "+"Lecture conservée. ".repeat(20),"test") }

/** SavedState + explicit lifecycle events, not process death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantLifecyclePlatformTest {
    @get:Rule val compose=createComposeRule()
    @Test fun savedStateRecreationKeepsVoluntaryReadingEvenWithAnOlderResumeMarker() {
        val restoration=StateRestorationTester(compose)
        var visible=emptySet<String>();var stream by mutableStateOf("SYNTHETIC début")
        val initial=AssistantViewport("SYNTHETIC-lifecycle-5",0,40,false,1000)
        restoration.setContent { MaterialTheme { ChatThread(lifecycleTurns(),"SYNTHETIC pending",true,stream,null,false,false,
            {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),resumeViewport=initial,onVisibleTurns={visible=it}) } }
        compose.onNodeWithTag("assistant-thread").performTouchInput { swipeUp(durationMillis=800) }
        compose.waitForIdle();val before=visible.toSet()
        assertFalse(before.contains(initial.anchor))
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { stream+="SYNTHETIC fragment ".repeat(160) }
        compose.waitForIdle();assertEquals(before,visible)
    }
    @Test fun shortLifecycleResumeKeepsAnchorAndLongResumeShowsRecentWithOlderHistoryAccessible() {
        val owner=object:LifecycleOwner { val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry }
        owner.registry.currentState=Lifecycle.State.RESUMED
        var time=1000L;var visible=emptySet<String>();var saved:AssistantViewport?=null
        var history by mutableStateOf(lifecycleTurns().takeLast(20));var more by mutableStateOf(true)
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { MaterialTheme {
            ChatThread(history,null,false,"",null,more,false,
                {history=lifecycleTurns();more=false},{},{_,_->},{},{},{},Modifier.fillMaxSize(),
                resumeViewport=AssistantViewport("SYNTHETIC-lifecycle-25",0,20,false,time),now={time},
                onViewport={saved=it},onVisibleTurns={visible=it})
        } } }
        compose.waitForIdle();val before=visible.toSet()
        compose.runOnIdle { owner.registry.currentState=Lifecycle.State.STARTED;time+=1000;owner.registry.currentState=Lifecycle.State.RESUMED }
        compose.waitForIdle();assertEquals(before,visible);assertNotNull(saved)
        compose.runOnIdle { owner.registry.currentState=Lifecycle.State.STARTED;time+=3*86400000L;owner.registry.currentState=Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.onNodeWithText("Question synthétique lifecycle 39").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("Messages plus anciens"))
        compose.onNodeWithText("Messages plus anciens").performClick()
        compose.waitUntil(10_000) { history.size == 40 }
        compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("Question synthétique lifecycle 0"))
        compose.onNodeWithText("Question synthétique lifecycle 0").performScrollTo().assertIsDisplayed()
    }
    @Test fun closeAndReopenHonorsLongAbsenceEvenWhenNavigationRetainsSavedState() {
        var open by mutableStateOf(true);var longAbsence=false;var visible=emptySet<String>()
        compose.setContent { val states=rememberSaveableStateHolder();MaterialTheme {
            if(open)states.SaveableStateProvider("thread") { ChatThread(lifecycleTurns(),null,false,"",null,false,false,
                {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),
                resumeViewport=if(longAbsence)null else AssistantViewport("SYNTHETIC-lifecycle-5",0,40,false,1000),
                resumeAfterLongAbsence=longAbsence,onVisibleTurns={visible=it}) }
        } }
        compose.waitForIdle();val historical=visible.toSet()
        compose.runOnIdle { open=false };compose.runOnIdle { open=true }
        compose.waitForIdle();assertEquals(historical,visible)
        compose.runOnIdle { open=false };compose.runOnIdle { longAbsence=true;open=true }
        compose.onNodeWithText("Question synthétique lifecycle 39").performScrollTo().assertIsDisplayed()
    }
    @Test fun olderMessagesHeaderDoesNotEraseTheHistoricalAnchorOnCloseAndReopen() {
        val owner=object:LifecycleOwner { val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry }
        owner.registry.currentState=Lifecycle.State.RESUMED
        var open by mutableStateOf(true);var saved:AssistantViewport?=AssistantViewport("SYNTHETIC-lifecycle-5",0,40,false,1000)
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { MaterialTheme {
            if(open)ChatThread(lifecycleTurns(),null,false,"",null,true,false,
                {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),resumeViewport=saved,now={2000},onViewport={saved=it})
        } } }
        compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("Messages plus anciens"))
        compose.runOnIdle { owner.registry.currentState=Lifecycle.State.STARTED }
        assertEquals("SYNTHETIC-lifecycle-0",saved!!.anchor);assertEquals(0,saved!!.offset)
        compose.runOnIdle { open=false };compose.runOnIdle { owner.registry.currentState=Lifecycle.State.RESUMED;open=true }
        compose.onNodeWithText("Question synthétique lifecycle 0").performScrollTo().assertIsDisplayed()
    }
    @Test fun hugeSavedOffsetStaysWithinItsAnchorMessage() {
        var visible=emptySet<String>()
        compose.setContent { MaterialTheme { ChatThread(lifecycleTurns(),null,false,"",null,false,false,
            {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),
            resumeViewport=AssistantViewport("SYNTHETIC-lifecycle-5",Int.MAX_VALUE,40,false,1000),onVisibleTurns={visible=it}) } }
        compose.waitForIdle();assertTrue(visible.contains("SYNTHETIC-lifecycle-5"))
        assertFalse(visible.contains("SYNTHETIC-lifecycle-39"))
    }
}

/** ActivityScenario.recreate creates a new Activity under Robolectric; the JVM survives. */
class AssistantRecreationProbeActivity:ComponentActivity() {
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val store=AssistantViewportStore(this)
        val marker=AssistantViewportPolicy.restore(store.load("SYNTHETIC-recreation"),System.currentTimeMillis())
        setContent { MaterialTheme { ChatThread(if(AssistantRecreationProbe.health)lifecycleTurns().map { it.copy(userText="Compare mon sommeil") } else lifecycleTurns(),null,false,"",null,false,false,
            {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),resumeViewport=marker,
            onViewport={store.save("SYNTHETIC-recreation",it)},onVisibleTurns={AssistantRecreationProbe.visible=it}) } }
    }
}
private object AssistantRecreationProbe { var visible=emptySet<String>();var health by mutableStateOf(false) }
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantActivityRecreationTest {
    @get:Rule(order=0) val registration=object:org.junit.rules.ExternalResource() {
        override fun before() {
            val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            val info=android.content.pm.ActivityInfo().apply {
                name=AssistantRecreationProbeActivity::class.java.name;packageName=context.packageName
                applicationInfo=context.applicationInfo;enabled=true;exported=false
            }
            org.robolectric.Shadows.shadowOf(context.packageManager).addOrUpdateActivity(info)
        }
    }
    @get:Rule(order=1) val compose=createAndroidComposeRule<AssistantRecreationProbeActivity>()
    @Test fun activityRecreationAndThreadReopenRestoreReadingWithoutTranscriptInPreferences() {
        compose.onNodeWithTag("assistant-thread").performTouchInput { swipeDown(durationMillis=800) }
        compose.waitForIdle();val before=AssistantRecreationProbe.visible.toSet()
        assertFalse(before.contains("SYNTHETIC-lifecycle-39"))
        val first=compose.activity
        compose.activityRule.scenario.recreate()
        compose.waitForIdle();assertNotSame(first,compose.activity);assertEquals(before,AssistantRecreationProbe.visible)
        val prefs=compose.activity.getSharedPreferences("assistant-viewport",0).all
        assertFalse(prefs.values.any { it.toString().contains("Réponse synthétique") || it.toString().contains("Question synthétique") })
        val reopened=AssistantViewportStore(compose.activity).load("SYNTHETIC-recreation")!!
        assertFalse(reopened.atBottom);assertTrue(before.contains(reopened.anchor))
        // Simulated landscape resources + a new Activity, not a physical Galaxy rotation.
        org.robolectric.RuntimeEnvironment.setQualifiers("fr-rFR-w891dp-h411dp-land")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertEquals(android.content.res.Configuration.ORIENTATION_LANDSCAPE,compose.activity.resources.configuration.orientation)
        assertTrue(AssistantRecreationProbe.visible.contains(reopened.anchor))
    }
    @Test fun activityRecreationReacquiresPrivateRowsAndOldWindowDisposalCannotClearTheNewLock() {
        fun secure(window:android.view.Window)=window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE!=0
        val old=compose.activity.window
        try {
            compose.runOnIdle { HealthWindowPrivacy.lock(old,false);AssistantRecreationProbe.health=true }
            compose.runOnIdle { assertTrue(secure(old)) }
            compose.activityRule.scenario.recreate()
            val fresh=compose.activity.window
            compose.runOnIdle { assertNotSame(old,fresh);assertTrue(secure(fresh));assertFalse(secure(old))
                HealthWindowPrivacy.lock(fresh,true);AssistantRecreationProbe.health=false }
            compose.runOnIdle { assertTrue(secure(fresh));HealthWindowPrivacy.lock(fresh,false);assertFalse(secure(fresh)) }
        } finally { compose.runOnIdle { AssistantRecreationProbe.health=false } }
    }
}
