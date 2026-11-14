package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachJourneyTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun settled(test:()->Boolean) { compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm().busy.value && test() } }
    private fun click(text:String) {
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText("Proposition écartée pour aujourd’hui ; aucune séance à rattraper.").fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(10000) {compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        val node = compose.onAllNodesWithText(text).onLast()
        if (text in setOf("Enregistrer l’objectif", "Commencer cette séance")) { runCatching { node.performScrollTo() }; node.performScrollTo().assertIsDisplayed().performClick() }  // form actions share the form scroll (Forms.kt)
        else node.performScrollTo().performClick()
    }
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun view(label:String) {
        compose.waitUntil(30000) { compose.onAllNodesWithTag("choice-Vue du Coach").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText(label).onLast().performClick()
    }
    private fun capture(name:String) {
        val f=File("build/screenshots/028-$name-api${android.os.Build.VERSION.SDK_INT}.png");f.parentFile!!.mkdirs()
        val d=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf{it.isShowing}
        val b=if(d==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle { val v=d.window!!.decorView;Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also{v.draw(android.graphics.Canvas(it))} }
        f.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    private fun setup() {
        val vm=vm();val now=System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390)))
            vm.repo.put("goal","run",Codec.json.encodeToString(Goal("run","Mon 5 km","run","run_5k_seconds",1080.0,"s",1.5,now+90*86400000L,GoalStatus.ACTIVE,now,now)))
        }
        settled {vm.state.value.goals.size==1}
        // Home can still be measuring the same words. The Coach page is the choice below,
        // composed with the screen itself. "Voir la séance complète" is the later report.
        compose.waitUntil(15000) {compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty()}
        compose.openProductDestination("coach")
        compose.awaitOrDump("le sélecteur « Vue du Coach » après la navigation", 10_000) {
            compose.onAllNodesWithTag("choice-Vue du Coach").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().assertIsDisplayed()
        compose.awaitOrDump("la séance proposée par le rapport du Coach", 10_000) {
            compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty()
        }
    }
    @Test fun GoalSummaryKeepsTechnicalDetailsFoldedEvenForTheExpertInterface() {
        setup()
        val model=vm()
        compose.repositoryFixture {model.repo.put("settings","preferences",Codec.json.encodeToString(model.state.value.settings.copy(interfaceLevel="expert")))}
        settled {model.state.value.settings.interfaceLevel=="expert"}
        val goals=model.state.value.goals
        val activities=model.state.value.activities
        compose.onNodeWithText("Traçabilité de l’analyse").assertDoesNotExist()
        compose.onNodeWithText("Ce qui a changé depuis la dernière décision").assertDoesNotExist()
        compose.onNodeWithTag("coach-goal-summary-run").assertTextContains("Mon 5 km",substring=true)
            .assertTextContains("Cible",substring=true)
        compose.awaitOrDump("the existing comparable-series reader has finished") {
            compose.onAllNodesWithText("Repère non établi",substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.onNodeWithText("Traçabilité de l’analyse").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-goal-manage-run").assertExists()
        compose.onNodeWithTag("coach-roadmap-run").assertExists()
        compose.onNodeWithText("Ce qui a changé depuis la dernière décision").assertExists()
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.onNodeWithText("Traçabilité de l’analyse").assertDoesNotExist()
        compose.onNodeWithText("Ce qui a changé depuis la dernière décision").assertDoesNotExist()
        assertEquals(goals,model.state.value.goals)
        assertEquals(activities,model.state.value.activities)
    }

    @Test fun ADisciplineDurationIsNotPresentedAsTheReferenceForAGlobalDistanceTarget() {
        setup();val model=vm();val now=System.currentTimeMillis()
        val goal=Goal("multi","Objectif multisport","hybrid","general_hybrid",40.0,"km",1.0,null,GoalStatus.ACTIVE,now,now)
        // Same measured mono-discipline fixture used by ActiveConsumersTest.
        val ride=Activity("bike-reference","bike",now-3_600_000,"UTC",duration=1000,distanceM=25000.0,
            sources=listOf(Source(Origin.MEASURED,"SYNTHETIC GPS",at=now-3_600_000)),activeDuration=800,
            effortContinuity=EffortContinuity.PAUSES_DECLARED)
        compose.repositoryFixture {
            model.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            model.repo.put("activity",ride.id,Codec.json.encodeToString(ride))
        }
        settled {model.state.value.goals.size==2 && model.state.value.activities.size==1}
        val actual=GoalProgress.series(model.pack,goal,model.state.value.input(model.pack),model.state.value.tests,
            model.state.value.observations,now).first()
        assertEquals("s",actual.review.valueUnit);assertEquals(800.0,actual.review.latest!!.value,0.0)
        val summary=compose.onNodeWithTag("coach-goal-summary-multi")
        compose.awaitOrDump("the actual discipline reference is resolved") {
            summary.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .any {"800" in it.text || "par discipline" in it.text}
        }
        summary.assertTextContains("Cible 40 km",substring=true)
            .assertTextContains("Repère par discipline dans les détails",substring=true)
        assertFalse(summary.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].any {"800" in it.text})
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.onNode(hasText("Discipline bike",substring=true) and hasText("800 s",substring=true)).assertExists()
    }

    @Test fun ExplicitPriorityChoiceOverridesTheProgramEvenWhenEqualToTheOldStoredValue() {
        setup();val vm=vm();val now=System.currentTimeMillis()
        val goal=vm.state.value.goals.single()
        val program=GoalProgram("p","Commun",defaultPriority=.5,created=now,modified=now)
        compose.repositoryFixture {vm.repo.saveGoalProgram(program,listOf(GoalPrograms.attach(program,goal,now)))}
        settled {vm.state.value.goalPrograms.size==1}
        view("Tous mes objectifs")
        compose.onNodeWithTag("choice-Priorité de Mon 5 km").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) {it()}
        compose.onNode(hasText("HAUTE") and hasAnyAncestor(isPopup()))
            .performSemanticsAction(SemanticsActions.OnClick) {it()}
        settled {!vm.state.value.goals.single().inheritProgramPriority}
        assertEquals(1.5,vm.state.value.input(vm.pack).goals.single().priority,0.0)
        assertEquals(.5,vm.state.value.goalPrograms.single().defaultPriority!!,0.0)
    }

    @Test fun GlobalTrajectoryDeclineRecreateAndStartDoNotCreatePerformedActivities() {
        setup()
        val vm=vm()
        val first=Coach.build(vm.pack,vm.state.value.input(vm.pack),vm.state.value.tests,System.currentTimeMillis()).sessions.first().plan
        assertEquals(5,Coach.build(vm.pack,vm.state.value.input(vm.pack),vm.state.value.tests,System.currentTimeMillis()).sessions.size)
        compose.waitUntil(20000) { compose.onAllNodesWithText("Pourquoi cette séance ?").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Pourquoi cette séance ?").onFirst().performScrollTo().performClick()
        capture("trajectoire")
        click("Écarter pour aujourd'hui")
        settled {vm.state.value.decisions.any {it.deferredPlan==first.id}}
        compose.activityRule.scenario.recreate()
        settled {vm().state.value.goals.isNotEmpty()}
        assertFalse(Coach.build(vm().pack,vm().state.value.input(vm().pack),emptyList(),System.currentTimeMillis()).candidates.any {it.id==first.id})
        click("Voir la séance complète")
        click("Commencer cette séance")
        settled {vm().state.value.live!=null}
        compose.onNodeWithText("Séance en cours").assertExists()
        assertTrue(vm().state.value.activities.isEmpty());assertTrue(vm().state.value.tests.isEmpty())
    }
    @Test fun ExerciseGoalPriorityLifecycleAnalysisAndBackupAreIntegrated() {
        setup();var vm=vm()
        view("Tous mes objectifs")
        click("Objectif force ou capacité physique")
        field("Rechercher un exercice", "traction")
        compose.onNodeWithTag("choice-Exercice").performScrollTo().performClick()
        compose.onNodeWithText("Tractions pronation").performClick()
        compose.onNodeWithTag("choice-Performance suivie").performScrollTo().performClick()
        compose.onNodeWithText("Répétitions sur une série").performClick()
        compose.onNodeWithTag("choice-Comment compter la charge").performScrollTo().performClick()
        compose.onNodeWithText("Poids du corps").performClick()
        field("Nom de l’objectif","Mes tractions strictes")
        field("Cible · répétitions","15")
        field("Échéance facultative","01/04/2027")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("01/04/2027").assertExists()
        capture("objectif-exercice")
        click("Enregistrer l’objectif")
        vm=vm();settled {vm.state.value.goals.size==2}
        val goal=vm.state.value.goals.first {it.name=="Mes tractions strictes"}
        assertEquals("pullup",goal.exerciseTarget!!.exercise);assertEquals(15.0,goal.target!!,0.0)
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("choice-Priorité de Mes tractions strictes").performScrollTo().performClick()
        capture("priority-menu")
        compose.onNode(hasText("HAUTE") and hasAnyAncestor(isPopup())).performClick()
        settled {vm.state.value.goals.first {it.id==goal.id}.priority==1.5}
        compose.manageGoal(vm, "Mes tractions strictes", "goal-action-pause")
        settled {vm.state.value.goals.first {it.id==goal.id}.status==GoalStatus.PAUSED}
        compose.manageGoal(vm, "Mes tractions strictes", "goal-action-resume")
        settled {vm.state.value.goals.first {it.id==goal.id}.status==GoalStatus.ACTIVE}
        view("Analyse et progression")
        compose.onNodeWithTag("choice-Objectif analysé").performScrollTo().performClick()
        compose.onNode(hasText("Mes tractions strictes") and hasAnyAncestor(isPopup())).performClick()
        compose.onAllNodesWithText("Données insuffisantes pour une projection fiable.").onFirst().performScrollTo().assertExists()
        capture("analyse-sans-faux-resultat")
        val before=vm.state.value.goals.sortedBy {it.id}
        restoreOwner.attach((compose.activity.application as TestSportApplication).fixtureJournalDatabase)
        compose.repositoryFixture {
            val backup=vm.repo.backup()
            vm.repo.reset()
            vm.repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
        }
        settled {vm.state.value.goals.size==2}
        assertEquals(before,vm.state.value.goals.sortedBy {it.id})
        assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun RecordedProgressShowsDatesProvenanceAndConditionalScenarios() {
        setup();val vm=vm();val now=System.currentTimeMillis();val day=86400000L
        compose.repositoryFixture {
            vm.repo.put("goal","weight",Codec.json.encodeToString(Goal("weight","Mon poids suivi","aerobic","weight",72.0,"kg",1.0,now+90*day,GoalStatus.ACTIVE,now-49*day,now,lowerIsBetter=true)))
            for(n in 0..7) {
                val at=now-(7-n)*7*day
                val o=Observation("weight-$n","weight",81.0-n,"kg",at,"UTC",Source(Origin.MANUAL,"Balance déclarée",at=at))
                vm.repo.put("observation",o.id,Codec.json.encodeToString(o),at)
            }
        }
        settled {vm.state.value.observations.size==8}
        view("Analyse et progression")
        compose.onNodeWithTag("choice-Objectif analysé").performScrollTo().performClick()
        compose.onNode(hasText("Mon poids suivi") and hasAnyAncestor(isPopup())).performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithText("Évolution favorable observée").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Évolution favorable observée").performScrollTo().assertExists()
        compose.onNode(hasText("Scénarios conditionnels : favorable",substring=true)).performScrollTo().assertExists()
        capture("analyse-observee")
        assertTrue(vm.state.value.activities.isEmpty());assertTrue(vm.state.value.tests.isEmpty())
        assertEquals(GoalStatus.ACTIVE,vm.state.value.goals.first {it.id=="weight"}.status)
    }

}
