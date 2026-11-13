package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.experience.outdoor.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Shared production bar contract; callbacks are fixture ports, not a claim that Android STOP ran. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutingCommandAuthorityTest {
    @get:Rule val compose=createComposeRule()

    @Test fun anOpenFinishQuestionKeepsItsOriginalCommandAndDeleteInsteadOfRetargetingOnRepaint() {
        val first=mutableListOf<OutingCommand2027>();val replacement=mutableListOf<OutingCommand2027>()
        var commands by mutableStateOf<(OutingCommand2027)->Unit>({first+=it})
        var deleted=0;var newerDelete=0
        var deletion by mutableStateOf<()->Unit>({deleted++})
        val authority=Any()
        compose.setContent {MaterialTheme {OutingCommandBar2027(OutdoorRecordingPhase2027.RECORDING,
            commands,deletion,commandAuthority=authority)}}
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        assertTrue(first.isEmpty());assertTrue(replacement.isEmpty())
        compose.runOnIdle {commands={replacement+=it};deletion={newerDelete++}}
        compose.onNodeWithTag("outing-command-confirm").performClick()
        assertEquals(listOf(OutingCommand2027.FINISH),first)
        assertTrue(replacement.isEmpty());assertEquals(0,deleted);assertEquals(0,newerDelete)
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        compose.runOnIdle {deletion={error("A newly painted callback did not authorise the open deletion")}}
        compose.onNodeWithTag("outing-command-delete").performClick()
        assertEquals(1,newerDelete)
        assertEquals(listOf(OutingCommand2027.FINISH),first)
        assertTrue(replacement.isEmpty())
    }

    @Test fun replacingAuthorityRetiresAnOpenQuestionAndItsLateConfirmCannotDismissANewerOne() {
        var authority by mutableStateOf(Any())
        val sent=mutableListOf<OutingCommand2027>()
        val command:(OutingCommand2027)->Unit={sent+=it}
        compose.setContent {MaterialTheme {OutingCommandBar2027(OutdoorRecordingPhase2027.RECORDING,
            command,commandAuthority=authority)}}
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        val oldFinish=compose.onNodeWithTag("outing-command-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        val oldCancel=compose.onNodeWithTag("outing-command-cancel").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {authority=Any()}
        compose.onNodeWithTag("outing-command-confirm").assertDoesNotExist()
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        compose.runOnIdle {oldFinish();oldCancel()}
        compose.onNodeWithTag("outing-command-confirm").assertExists()
        assertTrue(sent.isEmpty())
        val fresh=compose.onNodeWithTag("outing-command-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {fresh();fresh()}
        assertEquals(listOf(OutingCommand2027.FINISH),sent)
    }

    @Test fun rotationDropsTheQuestionAndPauseDoesNotBecomeAFinishOrDelete() {
        val restore=StateRestorationTester(compose)
        val sent=mutableListOf<OutingCommand2027>();var deleted=0
        val authority=Any();val command:(OutingCommand2027)->Unit={sent+=it}
        restore.setContent {MaterialTheme {OutingCommandBar2027(OutdoorRecordingPhase2027.RECORDING,
            command,{deleted++},commandAuthority=authority)}}
        compose.onNodeWithTag("outing-command-PAUSE").performClick()
        assertEquals(listOf(OutingCommand2027.PAUSE),sent)
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        val oldFinish=compose.onNodeWithTag("outing-command-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle {oldFinish()}
        compose.onNodeWithTag("outing-command-confirm").assertDoesNotExist()
        assertEquals(listOf(OutingCommand2027.PAUSE),sent)
        assertEquals(0,deleted)
        compose.onNodeWithTag("outing-command-FINISH").performClick()
        compose.onNodeWithTag("outing-command-cancel").performClick()
        assertEquals(listOf(OutingCommand2027.PAUSE),sent)
    }
}
