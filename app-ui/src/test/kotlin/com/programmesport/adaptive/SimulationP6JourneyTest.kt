package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class SimulationP6JourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun planningGestureRunsCoachOnCopyAndShowsSeparateComparison() {
        val models=ViewModelStore()
        val vm=AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("p6",vm)
        try {
            val now=System.currentTimeMillis()
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390,coachMaxMinutes=60,windows=listOf("15:00","23:00"),timeZoneId="Europe/Paris")))
                val goal=RunningGoals.timedGoal(vm.pack,RunningGoalRequest(42000.0,null,now+120L*86400000),now,"marathon")
                vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            }
            val before=compose.repositoryFixture { vm.repo.current() }
            val thread = androidx.compose.runtime.mutableStateOf(false)
            compose.setContent {MaterialTheme {
                if(thread.value) LifeThread2027(vm,Snapshot(before,true),{}, {}, {}, {})
                else SportPlanningScreen(vm,{}, {})
            }}
            compose.awaitOrDump("simulation disponible") {compose.onAllNodesWithTag("simulation-open").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("simulation-open").performScrollTo().performClick()
            compose.onNodeWithTag("simulation-kind-FEWER").performScrollTo().performClick()
            compose.onNodeWithTag("simulation-add").performScrollTo().performClick()
            compose.onNodeWithTag("simulation-calculate").performScrollTo().performClick()
            compose.awaitOrDump("comparaison moteur") {vm.trajectorySimulation.value!=null && !vm.busy.value}
            compose.onNodeWithText("Comparaison sur copie — aucune écriture").assertExists()
            val report=vm.trajectorySimulation.value!!.second
            val snapshot=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack)}
            val direct=TrajectorySimulator.simulate(vm.pack,SimulationRequest(UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements),
                listOf(FewerConditionalProposalsHypothesis("fewer-1","Une proposition conditionnelle de moins",1)),report.now,400))
            assertEquals(direct,report)
            compose.runOnIdle {thread.value=true}
            compose.awaitOrDump("futur dans le Fil") {compose.onAllNodesWithTag("futures-compare").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("futures-compare").assertExists()
            compose.onNodeWithTag("timeline-futures-pending").assertDoesNotExist()
            assertEquals(before,compose.repositoryFixture {vm.repo.current()})
        } finally {compose.runOnIdle {models.clear()}}
    }
}
