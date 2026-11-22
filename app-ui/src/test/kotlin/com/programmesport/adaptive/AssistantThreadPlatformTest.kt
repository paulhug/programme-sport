package com.programmesport.adaptive

import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantThreadPlatformTest {
    @get:Rule val compose=createComposeRule()
    private fun turns()=(0 until 20).map { AssistantTurn("SYNTHETIC-$it","SYNTHETIC",0,
        "Question synthétique $it","Réponse synthétique $it. "+"Une phrase de lecture. ".repeat(15),"test") }
    @Test fun userReadingHistoryKeepsPositionWhileStreamingContinues() {
        var stream by mutableStateOf("Début SYNTHETIC")
        var visible=emptySet<String>()
        compose.setContent { MaterialTheme { ChatThread(turns(),"Question en cours",true,stream,null,false,false,
            {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),onVisibleTurns={visible=it}) } }
        val node=compose.onNodeWithTag("assistant-thread")
        node.performTouchInput { swipeDown() };node.performTouchInput { swipeDown() }
        compose.waitForIdle();val before=visible.filter { it.startsWith("SYNTHETIC-") }.toSet()
        assertTrue(before.isNotEmpty())
        compose.runOnIdle { stream+=" Nouveau fragment. ".repeat(200) }
        compose.waitForIdle();assertEquals(before,visible.filter { it.startsWith("SYNTHETIC-") }.toSet())
    }
    @Test fun shortResumeRestoresAnchorRatherThanLatest() {
        val marker=AssistantViewport("SYNTHETIC-5",0,20,false,System.currentTimeMillis())
        compose.setContent { MaterialTheme { ChatThread(turns(),null,false,"",null,false,false,
            {},{},{_,_->},{},{},{},Modifier.fillMaxSize(),resumeViewport=marker) } }
        compose.onNodeWithText("Question synthétique 5").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Question synthétique 19").assertDoesNotExist()
    }
    @Test fun visibleHealthAcquiresPrivacyAndDisposalKeepsOtherWindowOwner() {
        var health by mutableStateOf(true);var window:Window?=null;var release:(()->Unit)?=null
        val turn=AssistantTurn("SYNTHETIC-health","SYNTHETIC",0,"Compare mon sommeil","SYNTHETIC","test")
        compose.setContent { MaterialTheme {
            window=LocalContext.current.healthActivity()?.window
            ChatThread(if(health)listOf(turn) else emptyList(),null,false,"",null,false,false,
                {},{},{_,_->},{},{},{},Modifier.fillMaxSize())
        } }
        compose.runOnIdle {
            assertTrue(window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
            release=HealthWindowPrivacy.acquire(window);health=false
        }
        compose.runOnIdle {
            assertTrue(window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
            release!!();assertEquals(0,window!!.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
