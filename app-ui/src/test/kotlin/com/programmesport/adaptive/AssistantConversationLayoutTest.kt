package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.AssistantTurn
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bounded production layout with deterministic IME insets; real IME is qualified separately. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantConversationLayoutTest {
    @get:Rule val compose=createComposeRule()
    private val answer="Début intégral. "+"Réponse longue conservée. ".repeat(180)+"FIN INTÉGRALE"
    private val history=listOf(AssistantTurn("SYNTHETIC-ime","SYNTHETIC",0,"Question",answer,"test"))

    @Test fun keyboardLeavesBothControlsVisibleAndFullAnswerReachable()=checkLayout(false)
    @Test fun shortLandscapeAtTwoHundredPercentKeepsDraftAndNavigationReachable()=checkLayout(true)
    @Test fun largeLandscapeKeyboardAtTwoHundredPercentKeepsTranscriptScrollable()=checkLayout(true,260)
    @Test fun emptyWelcomeCannotPushComposerOutOfTheKeyboardViewport()=checkLayout(true,260,emptyList())
    @Test fun veryShortKeyboardViewportKeepsWholeDraftAndScrollableReply()=checkLayout(true,236)

    @Test fun conversationRestoresTheCallersWindowAdjustmentWhenLeaving() {
        var show by mutableStateOf(false)
        var window:android.view.Window?=null
        compose.setContent { MaterialTheme {
            val currentWindow=LocalContext.current.healthActivity()?.window
            SideEffect {window=currentWindow}
            if(show)AssistantConversationLayout(keyboardInsets=WindowInsets(bottom=0.dp),
                navigation={Text("Retour")},conversation={modifier,_ -> Box(modifier) {}},composer={_,_ -> Text("Saisie")})
            else Text("Origine")
        } }
        compose.waitForIdle()
        val target=requireNotNull(window)
        val original=target.attributes.softInputMode
        val before=android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        try {
            compose.runOnIdle {target.setSoftInputMode(before);show=true}
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
                    target.attributes.softInputMode and android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
                assertEquals(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED,
                    target.attributes.softInputMode and android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE)
            }
            compose.runOnIdle {show=false}
            compose.waitForIdle()
            compose.runOnIdle {assertEquals(before,target.attributes.softInputMode)}
        } finally {compose.runOnIdle {show=false;target.setSoftInputMode(original)}}
    }

    @Test fun contextHeaderNeverBecomesASavedConversationAnchor() {
        var saved:com.programmesport.AssistantViewport?=null
        var visible=emptySet<String>()
        compose.setContent { MaterialTheme {
            ChatThread(lifecycleTurns(),null,false,"",null,true,false,{},{},{_,_->},{},{},{},
                Modifier.fillMaxSize(),resumeViewport=com.programmesport.AssistantViewport("SYNTHETIC-lifecycle-5",0,40,false,1000),
                onViewport={saved=it},onVisibleTurns={visible=it},header={Text("Contexte joint")})
        } }
        compose.waitForIdle()
        assertTrue(visible.contains("SYNTHETIC-lifecycle-5"))
        assertTrue(visible.all {it.startsWith("SYNTHETIC-lifecycle-")})
        assertTrue(saved?.anchor in visible)
    }
    private fun checkLayout(short:Boolean,heightDp:Int=if(short)360 else 720,turns:List<AssistantTurn> = history) {
        var viewportHeight by mutableStateOf(if(short)720 else heightDp)
        var draft by mutableStateOf(if(short)"Brouillon complet\n".repeat(60) else "Suite")
        var sent:String?=null
        compose.setContent { MaterialTheme {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(short)2f else 1f)) {
                Box(Modifier.requiredSize(400.dp,viewportHeight.dp).testTag("test-window")) {
                    AssistantConversationLayout(keyboardInsets=WindowInsets(bottom=if(short)120.dp else 280.dp),
                        navigation={Text("Retour synthétique",Modifier.testTag("test-navigation"))},
                        conversation={modifier,scrollingNavigation -> ChatThread(turns,null,false,"",null,false,false,
                            {},{},{_,_->},{},{},{},modifier,header={
                                if(scrollingNavigation)Text("Retour synthétique",Modifier.testTag("test-navigation"))
                                Text("Contexte intégral",Modifier.height(180.dp).testTag("test-context"))
                            })},
                        composer={maxHeight,compact -> Composer(draft,{draft=it},false,{sent=draft},{},maxHeight,compact)})
                }
            }
        } }
        compose.waitForIdle()
        // Exercise the actual navigation/header branch transition, not just a static short layout.
        if(short) compose.runOnIdle {viewportHeight=heightDp}
        compose.waitForIdle()
        compose.onNodeWithTag("assistant-input").performScrollTo().assertIsDisplayed().assertTextContains(draft)
        compose.onNodeWithTag("assistant-send").performScrollTo().assertIsDisplayed()
        val window=compose.onNodeWithTag("test-window").fetchSemanticsNode().boundsInRoot
        val input=compose.onNodeWithTag("assistant-input").fetchSemanticsNode().boundsInRoot
        val send=compose.onNodeWithTag("assistant-send").fetchSemanticsNode().boundsInRoot
        val imePx=with(compose.density){(if(short)120.dp else 280.dp).toPx()}
        assertTrue(input.bottom<=window.bottom-imePx+1f)
        assertTrue(send.bottom<=window.bottom-imePx+1f)
        if(turns.isNotEmpty()) {
            compose.onNodeWithText(answer,substring=false).assertExists()
            val transcriptBounds=compose.onNodeWithTag("assistant-thread").getUnclippedBoundsInRoot()
            assertTrue(transcriptBounds.bottom.value-transcriptBounds.top.value>=24f)
            compose.onNodeWithTag("assistant-thread").performScrollToNode(hasTestTag("test-context"))
        } else compose.onNodeWithTag("test-context").performScrollTo()
        compose.onNodeWithTag("test-context").assertExists()
        compose.onNodeWithTag("test-navigation").assertExists()
        compose.onNodeWithTag("assistant-send").performClick()
        compose.runOnIdle {assertEquals(draft,sent)}
    }
}
