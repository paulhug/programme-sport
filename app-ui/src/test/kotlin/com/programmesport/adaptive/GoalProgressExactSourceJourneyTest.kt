package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.progress.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real GoalProgress -> ProgressUniverse -> Compose -> canonical source lease. SDK execution pending. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class GoalProgressExactSourceJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val now=1_000_000L
    private val zone=ZoneId.of("UTC")
    private val pack=ContentPack.load()
    private val goal=Goal("weight-goal","Poids","body","weight",70.0,"kg",1.0,null,GoalStatus.ACTIVE,1000,1000,lowerIsBetter=true)
    private fun observation(id:String,at:Long,value:Double)=Observation(id,"weight",value,"kg",at,"UTC",Source(Origin.MANUAL,"Saisie",at=at))
    private fun snapshot(observations:List<Observation>)=Snapshot(observations.map {o ->Entry("head-${o.id}-${o.value}",o.id,"observation",o.at,now,"UTC",Codec.json.encodeToString(o))},true)
    private fun detail(observations:List<Observation>):ProgressDetail {
        val input=Input(emptyList(),listOf(goal),emptyList(),emptyList(),Settings())
        val review=GoalProgress.analyze(pack,goal,input,emptyList(),observations,now)
        return ProgressUniverse.goalDetail(ProgressInputs(emptyList(),emptyList(),emptyList(),listOf(goal),mapOf(goal.id to review),
            emptyMap(),ProgressPeriod.ALL,Instant.ofEpochMilli(now),zone),goal.id)
    }
    @Test fun backfillKeepsTheSelectedActualSourceAndItsSourceButtonOpensThatObservation() {
        val chosen=observation("chosen",3000,80.25)
        var values by mutableStateOf(listOf(chosen,observation("latest",5000,79.75)))
        var opened:String?=null
        compose.setContent {
            val displayed=snapshot(values)
            MaterialTheme {ProgressDetail2027(detail(values),onOpenSource={proof ->
                val lease=GoalProgressSourceBinding.lease(proof,displayed)
                if(lease.isCurrent(displayed))opened=ProgressSources.resolve(lease.source!!,displayed)?.navigation?.id
            },back={})}
        }
        val previous=compose.onNodeWithTag("progress-chart").fetchSemanticsNode().config[SemanticsActions.CustomActions].first {it.label=="Point précédent"}
        compose.runOnIdle {previous.action()}
        compose.runOnIdle {values=listOf(observation("backfill",1000,82.0))+values}
        compose.onNodeWithTag("progress-readout").assertTextContains("80,25",substring=true)
        compose.onNodeWithTag("progress-selection-missing").assertDoesNotExist()
        compose.onNodeWithTag("progress-open-source").performScrollTo().performClick()
        compose.runOnIdle {assertEquals("chosen",opened)}
    }
    @Test fun aQueuedSourceClickCannotOpenACorrectedOrDeletedSourceFromAnOldReading() {
        val original=observation("chosen",3000,80.25)
        var displayed by mutableStateOf(listOf(original))
        var live=snapshot(displayed)
        var opened:String?=null
        var refused=false
        compose.setContent {
            val read=snapshot(displayed)
            MaterialTheme {ProgressDetail2027(detail(displayed),onOpenSource={proof ->
                val lease=GoalProgressSourceBinding.lease(proof,read)
                if(!lease.isCurrent(live))refused=true
                else opened=ProgressSources.resolve(lease.source!!,live)?.navigation?.id
            },back={})}
        }
        val oldClick=compose.onNodeWithTag("progress-open-source").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {live=snapshot(listOf(original.copy(value=81.25)));oldClick();assertTrue(refused);assertNull(opened)}
        compose.runOnIdle {refused=false;live=snapshot(emptyList());oldClick();assertTrue(refused);assertNull(opened)}
        compose.runOnIdle {displayed=listOf(original.copy(value=81.25));live=snapshot(displayed);refused=false}
        compose.onNodeWithTag("progress-readout").assertTextContains("81,25",substring=true)
        compose.onNodeWithTag("progress-open-source").performScrollTo().performClick()
        compose.runOnIdle {assertFalse(refused);assertEquals("chosen",opened)}
    }
    @Test fun aQueuedSourceClickFromARemovedProgressPageCannotOpenARecordOnAnotherPage() {
        val values=listOf(observation("chosen",3000,80.25))
        var visible by mutableStateOf(true)
        var opened=0
        compose.setContent {MaterialTheme {
            if(visible)ProgressDetail2027(detail(values),onOpenSource={opened++},back={})
            else androidx.compose.material3.Text("Autre page")
        }}
        val oldClick=compose.onNodeWithTag("progress-open-source").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnIdle {visible=false}
        compose.waitForIdle()
        compose.runOnIdle {oldClick();assertEquals(0,opened)}
    }
}
