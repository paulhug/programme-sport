package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.experience.progress.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Production chart scenes and Compose detail. SDK qualification pending, no rendered/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ProgressReadingCorrectionJourneyTest {
    @get:Rule val compose=createComposeRule()
    private fun detail(ids:List<String>,key:String="run",proof:String="source-original"):ProgressDetail {
        val points=ids.mapIndexed {index,id ->ChartPoint(id,Instant.ofEpochMilli((index+1)*1000L),300.0+index,
            "${300+index} s/km","jour ${index+1}",noteFr=proof)}
        return ProgressDetail(key,"Allure enregistrée","Sources synthétiques distinctes",
            ProgressCharts.scene(points,{"$it s/km"},ZoneId.of("UTC"),lowerIsBetter=true),
            points.map {DetailRow(it.id,it.whenFr,it.valueFr,proof,true)},emptyList())
    }
    private fun previous() {
        val action=compose.onNodeWithTag("progress-chart").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .first {it.label=="Point précédent"}
        compose.runOnIdle {action.action()}
    }
    @Test fun latestFollowsNewSourceButDeletedExplicitSelectionDoesNotReadItsReplacement() {
        var reading by mutableStateOf(detail(listOf("activity-a","activity-b")))
        compose.setContent {MaterialTheme {ProgressDetail2027(reading,back={})}}
        compose.onNodeWithTag("progress-readout").assertTextContains("jour 2",substring=true)
        compose.runOnIdle {reading=detail(listOf("activity-a","activity-b","activity-c"))}
        compose.onNodeWithTag("progress-readout").assertTextContains("jour 3",substring=true)
        previous()
        compose.runOnIdle {reading=detail(listOf("activity-a","different-source","activity-c"))}
        compose.onNodeWithTag("progress-selection-missing").assertExists()
        compose.onNodeWithTag("progress-readout").assertDoesNotExist()
        compose.onNodeWithTag("progress-follow-latest").performScrollTo().performClick()
        compose.onNodeWithTag("progress-readout").assertTextContains("jour 3",substring=true)
    }
    @Test fun legacyGoalIndexCannotSilentlyPointToABackfilledFact() {
        var reading by mutableStateOf(detail(listOf("g:0","g:1"),"goal:g","observation-original"))
        compose.setContent {MaterialTheme {ProgressDetail2027(reading,back={})}}
        previous()
        compose.onNodeWithTag("progress-readout").assertTextContains("jour 1",substring=true)
        compose.runOnIdle {reading=detail(listOf("g:0","g:1","g:2"),"goal:g","backfilled-other-observation")}
        compose.onNodeWithTag("progress-selection-missing").assertExists()
        compose.onNodeWithTag("progress-readout").assertDoesNotExist()
    }
}
