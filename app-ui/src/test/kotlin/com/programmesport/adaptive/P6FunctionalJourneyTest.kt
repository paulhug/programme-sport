package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class P6FunctionalJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.of("Europe/Paris")
    private fun add(choice:String,amount:String?=null,target:String?=null) {
        compose.onNodeWithTag("simulation-open").performScrollTo().performClick()
        compose.onNodeWithTag("simulation-kind-$choice").performScrollTo().performClick()
        target?.let {compose.onNodeWithTag("simulation-target-$it").performScrollTo().performClick()}
        amount?.let {compose.onNodeWithTag("simulation-amount").performScrollTo().performTextReplacement(it)}
        compose.onNodeWithTag("simulation-add").performScrollTo().performClick()
    }
    private fun fixture(activityCount:Int=36,run:(AppModel,Long)->Unit) {
        val models=ViewModelStore();val vm=AppModel(ApplicationProvider.getApplicationContext<Application>());models.put("p6-real",vm)
        val now=System.currentTimeMillis();val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        try {
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,easyPace=390,coachMaxMinutes=60,
                    windows=listOf("15:00","23:59"),weeklyMinutes=mapOf(1 to 60,3 to 60,5 to 60),assistantHealthAccess=false)))
                val goal=RunningGoals.timedGoal(vm.pack,RunningGoalRequest(42000.0,null,now+10L*86400000),now,"p6-goal")
                vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
                vm.repo.saveSportEngagement(SportEngagement("p6-club","SYNTHETIC P6 club","swim",SportEngagement.Recurrence.RECURRENT,
                    dayIso=today.dayOfWeek.value,startMinute=23*60+30,minutes=20,zoneId=zone.id))
                repeat(activityCount) {i->
                    val day=if(activityCount==36)today.minusDays((i*2+1).toLong()) else today.minusYears(5).plusDays(i.toLong()*java.time.temporal.ChronoUnit.DAYS.between(today.minusYears(5),today)/activityCount)
                    val at=day.atTime(8,0).atZone(zone).toInstant().toEpochMilli()
                    val a=Activity("p6-activity-$i",if(i%2==0)"run" else "strength",at,zone.id,1800,
                        sources=listOf(Source(Origin.MANUAL,"SYNTHETIC P6",at=at)))
                    vm.repo.put("activity",a.id,Codec.json.encodeToString(a))}
            }
            compose.setContent {MaterialTheme {
                val state by vm.state.collectAsState()
                if(state.loaded)LifeThread2027(vm,state,{}, {}, {}, {})
            }}
            compose.awaitOrDump("Fil P6 prêt") {compose.onAllNodesWithTag("simulation-open").fetchSemanticsNodes().isNotEmpty()}
            run(vm,now)
        } finally {compose.runOnIdle {models.clear()}}
    }
    @Test fun threeTypedHypothesesShareTheRealComparisonAndReturnToTheCurrentJournal()=fixture {vm,_ ->
        val before=compose.repositoryFixture {vm.repo.current()}
        add("SESSION","30");add("SUSPEND",target="p6-club");add("DEADLINE","28","p6-goal")
        compose.onNodeWithTag("simulation-calculate").performScrollTo().performClick()
        compose.awaitOrDump("Trois avenirs calculés") {vm.trajectoryState.value.reading?.report?.arms?.size==3}
        val report=vm.trajectoryState.value.reading!!.report
        val real=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack)}
        assertEquals(TrajectoryBinding.simulate(vm.pack,real,report.now,vm.trajectoryController.hypotheses.value,400),report)
        compose.onNodeWithTag("timeline-futures-pending").assertDoesNotExist()
        compose.onNodeWithTag("futures-arm-choices").performScrollTo()
        compose.onNodeWithTag("futures-arm-suspend-p6-club").performScrollTo().performClick()
        compose.awaitOrDump("Sélection partagée") {vm.trajectoryState.value.selectedId=="suspend-p6-club"}
        compose.onNodeWithTag("futures-arm-suspend-p6-club").assertIsSelected()
        assertEquals(0,report.arms.single {it.hypothesisId=="suspend-p6-club"}.horizonCommittedSessions)
        assertSame(report,vm.trajectoryState.value.reading!!.report)
        compose.onNodeWithTag("simulation-read-only").assertExists()
        assertEquals(before,compose.repositoryFixture {vm.repo.current()})
        compose.onNodeWithTag("simulation-clear").performScrollTo().performClick()
        compose.onNodeWithTag("futures-compare").assertDoesNotExist()
        assertNull(vm.trajectorySimulation.value)
        assertEquals(before,compose.repositoryFixture {vm.repo.current()})
    }
    @Test fun aJournalCorrectionWithdrawsTheOldComparisonInsteadOfLeavingItAsCurrent()=fixture {vm,now ->
        add("SESSION","30");compose.onNodeWithTag("simulation-calculate").performScrollTo().performClick()
        compose.awaitOrDump("Simulation initiale") {vm.trajectoryState.value.reading!=null}
        val goal=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack)}.input.goals.single()
        compose.repositoryFixture {vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal.copy(deadline=now+80L*86400000)))}
        compose.awaitOrDump("Ancienne lecture retirée") {vm.trajectoryState.value.reading==null && vm.trajectoryController.hypotheses.value.isEmpty()}
        compose.onNodeWithTag("futures-compare").assertDoesNotExist()
        compose.awaitOrDump("Message du Fil actualisé") {compose.onAllNodesWithTag("simulation-message").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("simulation-message").assertExists()
    }
    @Test fun declaredWeeklyMinutesUseTheExistingEditorButSaveOnlyAHypothesis()=fixture {vm,_ ->
        val before=compose.repositoryFixture {vm.repo.current()}
        compose.onNodeWithTag("simulation-open").performScrollTo().performClick()
        compose.onNodeWithTag("simulation-kind-WEEKLY").performScrollTo().performClick()
        compose.onNodeWithTag("budget-edit-day-1").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-30").performScrollTo().performClick()
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithTag("budget-confirm").performClick()
        assertEquals(before,compose.repositoryFixture {vm.repo.current()})
        compose.onNodeWithTag("simulation-calculate").performScrollTo().performClick()
        compose.awaitOrDump("Budget sous hypothèse") {vm.trajectoryState.value.reading!=null}
        assertEquals(180,vm.trajectoryState.value.reading!!.report.baseline.declaredMinutesSum)
        assertEquals(150,vm.trajectoryState.value.reading!!.report.arms.single().declaredMinutesSum)
        compose.onAllNodesWithTag("futures-divergence-budget").assertCountEquals(2)
        assertEquals(before,compose.repositoryFixture {vm.repo.current()})
    }

    @Test fun fiveYearThreadChangesAllFourScalesWithoutRecomputingTheActiveSimulation()=fixture(2000) {vm,_ ->
        val before=compose.repositoryFixture {vm.repo.current()}
        add("SESSION","30");add("SUSPEND",target="p6-club");add("DEADLINE","28","p6-goal")
        compose.onNodeWithTag("simulation-calculate").performScrollTo().performClick()
        compose.awaitOrDump("Comparaison de cinq ans",60_000) {vm.trajectoryState.value.reading?.report?.arms?.size==3}
        val reading=requireNotNull(vm.trajectoryState.value.reading)
        val rows=mutableListOf<kotlinx.serialization.json.JsonObject>()
        repeat(2) {pass->
            for(scale in com.programmesport.experience.timeline.TimeScale.entries) {
                val start=System.nanoTime()
                compose.onNodeWithTag("timeline-scale-${scale.name}").performSemanticsAction(SemanticsActions.OnClick)
                compose.onNodeWithTag("timeline-scale-${scale.name}").assertIsSelected()
                compose.waitForIdle()
                assertSame(reading,vm.trajectoryState.value.reading)
                assertFalse(vm.trajectoryState.value.loading)
                rows+=kotlinx.serialization.json.buildJsonObject {
                    put("pass",kotlinx.serialization.json.JsonPrimitive(pass));put("scale",kotlinx.serialization.json.JsonPrimitive(scale.name))
                    put("elapsed_ns",kotlinx.serialization.json.JsonPrimitive(System.nanoTime()-start))
                }
            }
        }
        assertEquals(before,compose.repositoryFixture {vm.repo.current()})
        val out=java.io.File("build/reports/p6-functional/five-year-navigation.json");out.parentFile.mkdirs()
        out.writeText(kotlinx.serialization.json.buildJsonObject {
            put("source_sha",kotlinx.serialization.json.JsonPrimitive(System.getenv("GITHUB_SHA") ?: "uncommitted-development"))
            put("activities",kotlinx.serialization.json.JsonPrimitive(2000));put("hypotheses",kotlinx.serialization.json.JsonPrimitive(3))
            put("classification",kotlinx.serialization.json.JsonPrimitive("Robolectric 360dp, actual Fil; elapsed includes test/idle synchronization, not frames/s or a Galaxy scene benchmark"))
            put("rows",kotlinx.serialization.json.JsonArray(rows))
        }.toString())
    }

}
