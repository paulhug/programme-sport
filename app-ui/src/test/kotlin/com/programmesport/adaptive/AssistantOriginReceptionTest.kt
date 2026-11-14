package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real connected screen/repository. Heights model available space; real IME is a separate native proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
class AssistantOriginReceptionTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun portraitLongAnswerKeepsAnActualReturn()=receive(720,1f)
    @Test fun portraitKeyboardSizedViewportAtTwoHundredPercentKeepsAnActualReturn()=receive(360,2f)
    @Test fun shortLandscapeLongAnswerKeepsAnActualReturn()=receive(260,1f)
    @Test fun shortLandscapeAtTwoHundredPercentKeepsAnActualReturn()=receive(260,2f)
    @Test fun keyboardSizedViewportAtTwoHundredPercentKeeepsTheReturnWithoutStealingTranscriptSpace()=receive(116,2f)

    private fun receive(height:Int,font:Float) {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val thread="SYNTHETIC-origin-thread"
        compose.repositoryFixture {
            vm.repo.reset()
            repeat(15) {i->
                val turn=AssistantTurn("SYNTHETIC-origin-$i",thread,1000L+i,"Question $i",
                    "Réponse synthétique conservée. ".repeat(120)+" FIN-$i","fixture")
                vm.repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
            }
        }
        compose.runOnIdle { vm.openAssistantConversation(thread) }
        val exercise=vm.pack.exercises.first {it.id=="bench"}
        var open by mutableStateOf(true)
        var viewport by mutableIntStateOf(height)
        var returned:String?=null
        compose.activity.setContent { MaterialTheme {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,font)) {
                Box(Modifier.requiredSize(360.dp,viewport.dp).testTag("origin-test-window")) {
                    val state by vm.state.collectAsState()
                    if(open) AssistantScreenConnected(vm,state,{},initialContext=AssistantContextSelection("exercise",exercise.id),
                        onSessionSwitchAction={},origin=AssistantOrigin(exercise.fr,"exercice",com.programmesport.experience.copilot.LiveCard.Unknown("Ce que le journal permet de lire sur cet exercice","SYNTHETIC sans mesure"),{returned=exercise.id;open=false}))
                    else ExerciseDetailScreen(exercise,"Retour au contexte",pack=vm.pack) {}
                }
            }
        } }
        compose.awaitOrDump("longue réponse chargée") { compose.onAllNodesWithText("FIN-14",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-thread").performScrollToIndex(0)
        compose.onAllNodesWithTag("assistant-origin-back").assertCountEquals(1)
        compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("FIN-14",substring=true))
        compose.onNodeWithTag("assistant-send").performScrollTo().assertIsDisplayed()
        val bounds=compose.onNodeWithTag("assistant-thread").getUnclippedBoundsInRoot()
        assertTrue("conversation retains at least 24dp",bounds.bottom.value-bounds.top.value>=24f)
        compose.onAllNodesWithTag("assistant-origin-back").assertCountEquals(1)
        compose.onNodeWithTag("assistant-origin-back").assertHasClickAction().assertIsDisplayed().performClick()
        compose.runOnIdle {assertEquals(exercise.id,returned);viewport=720}
        compose.onNodeWithTag("return-from-exercise").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(exercise.fr).performScrollTo().assertIsDisplayed()
        assertEquals(thread,vm.assistantConversation.value)
        assertEquals(15,compose.repositoryFixture {vm.repo.conversationTurnCount(thread)})
    }
}
