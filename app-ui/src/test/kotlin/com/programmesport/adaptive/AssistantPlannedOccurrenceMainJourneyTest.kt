package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantPlannedOccurrenceMainJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label:String,test:()->Boolean)=compose.awaitOrDump(label,30000,test)
    private fun tap(tag:String) {ready(tag){has(tag)};val node=compose.onNodeWithTag(tag);runCatching {node.performScrollTo()};node.performClick()}
    @Test fun frenchOccurrenceInConversationOpensOnlyItsRealMoveReviewAndCanBeUndone() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val now=System.currentTimeMillis();val zone=ZoneId.of("Europe/Paris")
        val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val plan=vm.pack.templates.first {it.id=="foundation"}
        fun planned(id:String,days:Long)=Activity(id,plan.sport,today.plusDays(days).atTime(18,0).atZone(zone).toInstant().toEpochMilli(),zone.id,
            duration=Coach.estimateMinutes(plan)*60L,sources=listOf(Source(Origin.MANUAL,plan.name,at=now,recordId="planner:${plan.id}")),
            targets=plan.steps,state=ActivityState.PLANNED)
        val first=planned("first",2);val second=planned("second",3)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=false,timeZoneId=zone.id,
                windows=listOf("06:00","23:00"),weeklyMinutes=(1..7).associateWith {180},coachMaxMinutes=180)))
            vm.pack.equipment.forEach {vm.repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
            listOf(first,second).forEach {vm.repo.put("activity",it.id,Codec.json.encodeToString(it),it.at)}
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        ready("two occurrences"){vm.state.value.activities.size==2}
        compose.openProductDestination("assistant")
        ready("composer"){has("assistant-input")}
        val format=DateTimeFormatter.ofPattern("d MMMM uuuu",Locale.FRENCH)
        compose.onNodeWithTag("assistant-input").performTextReplacement("Déplace la séance de renforcement du ${today.plusDays(3).format(format)} au ${today.plusDays(5).format(format)} à 18 heures")
        tap("assistant-send")
        ready("exact proposal"){compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        ready("real P4"){has("action-card-prepared")}
        assertEquals(second.id,vm.actionDraft.value!!.entity)
        assertEquals(listOf(first,second).toSet(),vm.state.value.activities.toSet())
        tap("action-confirm")
        ready("real receipt"){vm.actionReceipt.value?.capability=="move_planned_activity"}
        val receipt=requireNotNull(vm.actionReceipt.value)
        compose.repositoryFixture {
            val saved=Snapshot(vm.repo.current(),true)
            assertEquals(first,saved.activities.single {it.id==first.id})
            assertEquals(today.plusDays(5).atTime(18,0).atZone(zone).toInstant().toEpochMilli(),saved.activities.single {it.id==second.id}.at)
            vm.repo.undoJournalChange(receipt.undo)
            assertEquals(second,Snapshot(vm.repo.current(),true).activities.single {it.id==second.id})
        }
    }
}
