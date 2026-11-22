package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.FactNarrator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Automatic payload/cached prose fixtures only, never a provider, model or account. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NarrationPayloadPrivacyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun withdrawingHealthRemovesAPublicSceneBodyNarrativeAndStillAllowsPublicBarbellFacts() {
        var policy by mutableStateOf(NarrationPolicy(true,true,revision="SYNTHETIC-r1"))
        var facts by mutableStateOf(listOf("Poids : 84 kg → 71 kg"))
        var calls=0
        val narrator:suspend (FactNarrator.Scene,List<String>,String)->String?={_,_,_->calls++;"SYNTHETIC_NARRATED_REPLY"}
        compose.setContent {MaterialTheme {CompositionLocalProvider(LocalNarrate provides narrator,LocalNarrationPolicy provides policy) {
            rememberScopedNarration(FactNarrator.Scene.PROGRAM,facts,"Programme")?.let {Text(it)}
        }}}
        compose.waitUntil(5_000) {calls==1}
        compose.onNodeWithText("SYNTHETIC_NARRATED_REPLY").assertExists()
        compose.runOnIdle {policy=policy.copy(health=false,revision="SYNTHETIC-r2",privateScenesSeen=setOf(FactNarrator.Scene.PROGRAM))}
        compose.onAllNodesWithText("SYNTHETIC_NARRATED_REPLY").assertCountEquals(0)
        compose.runOnIdle {facts=listOf("Développé couché : objectif 140 kg")}
        compose.waitForIdle() // waitUntil only advances frames: deliver the snapshot write to the Recomposer
        compose.waitUntil(5_000) {calls==2}
        compose.onNodeWithText("SYNTHETIC_NARRATED_REPLY").assertExists()
    }
    @Test fun aLateOldRequestCannotFillTheNewSlotAfterWithdrawalAndReopening() {
        var policy by mutableStateOf(NarrationPolicy(true,true,revision="SYNTHETIC-r1"))
        val old=CompletableDeferred<String?>();val fresh=CompletableDeferred<String?>();var calls=0
        val narrator:suspend (FactNarrator.Scene,List<String>,String)->String?={_,_,_->
            val index=++calls
            withContext(NonCancellable) {if(index==1)old.await() else fresh.await()}
        }
        compose.setContent {MaterialTheme {CompositionLocalProvider(LocalNarrate provides narrator,LocalNarrationPolicy provides policy) {
            rememberScopedNarration(FactNarrator.Scene.PROGRAM,listOf("Poids : 84 kg"),"Programme")?.let {Text(it)}
        }}}
        compose.waitUntil(5_000) {calls==1}
        compose.runOnIdle {policy=policy.copy(health=false,revision="SYNTHETIC-r2")}
        compose.runOnIdle {policy=policy.copy(health=true,revision="SYNTHETIC-r3")}
        compose.waitForIdle()
        compose.waitUntil(5_000) {calls==2}
        compose.runOnIdle {old.complete("SYNTHETIC_OLD_PRIVATE_REPLY")}
        compose.onAllNodesWithText("SYNTHETIC_OLD_PRIVATE_REPLY").assertCountEquals(0)
        compose.runOnIdle {fresh.complete("SYNTHETIC_FRESH_REPLY")}
        compose.onNodeWithText("SYNTHETIC_FRESH_REPLY").assertExists()
    }
    @Test fun memoryAndLegacyStickySceneHaveIndependentContentAndRevocationChecks() {
        val memory=NarrationMemory();val open=NarrationPolicy(true,true)
        val private=FactNarrator.request(FactNarrator.Scene.PROGRAM,listOf("Note privée : SYNTHETIC_NOTE"),"Bilan")
        val public=FactNarrator.request(FactNarrator.Scene.PROGRAM,listOf("Développé couché : 140 kg"),"Bilan")
        memory.put(private,"SYNTHETIC_PRIVATE_REPLY",open);memory.put(public,"SYNTHETIC_PUBLIC_REPLY",open)
        val denied=open.copy(health=false,privateScenesSeen=setOf(FactNarrator.Scene.PROGRAM))
        assertFalse(denied.allows(FactNarrator.Scene.PROGRAM)) // pinned legacy caller, no facts parameter
        assertTrue(denied.allows(public));assertFalse(denied.allows(private))
        memory.forgetDisallowed(denied)
        assertNull(memory.get(private,open));assertEquals("SYNTHETIC_PUBLIC_REPLY",memory.get(public,denied))
    }
    private class Owner:LifecycleOwner {
        val registry=LifecycleRegistry(this)
        override val lifecycle:Lifecycle get()=registry
    }
    @Test fun pauseWithoutStoppingRetiresTheDisplayedSlotAndResumeRequestsAFreshNarrative() {
        val owner=Owner();var calls=0
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.RESUMED}
        val narrator:suspend (FactNarrator.Scene,List<String>,String)->String?={_,_,_->"SYNTHETIC_REPLY_${++calls}"}
        compose.setContent {MaterialTheme {CompositionLocalProvider(LocalNarrate provides narrator,
            LocalNarrationPolicy provides NarrationPolicy(true,true),LocalLifecycleOwner provides owner) {
            rememberScopedNarration(FactNarrator.Scene.PROGRAM,listOf("Poids : 84 kg"),"Programme")?.let {Text(it)}
        }}}
        compose.waitUntil(5_000) {calls==1}
        compose.onNodeWithText("SYNTHETIC_REPLY_1").assertExists()
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.STARTED}
        compose.onAllNodesWithText("SYNTHETIC_REPLY_1").assertCountEquals(0)
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.RESUMED}
        compose.waitUntil(5_000) {calls==2}
        compose.onAllNodesWithText("SYNTHETIC_REPLY_1").assertCountEquals(0)
        compose.onNodeWithText("SYNTHETIC_REPLY_2").assertExists()
    }

}
