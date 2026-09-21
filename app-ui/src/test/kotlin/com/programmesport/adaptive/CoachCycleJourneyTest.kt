package com.programmesport.adaptive

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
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
class CoachCycleJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    /**
     * Le cycle de vie d'un objectif vit dans la feuille commune depuis le cycle 0.38 : « Gérer »
     * l'ouvre, chaque action y porte son propre testTag, et la feuille se referme sur l'action.
     * Piloter par le tag plutôt que par le libellé évite de recasser ces parcours à chaque
     * reformulation. Voir EntityLifecycle.
     */
    private fun manageGoal(name: String, actionTag: String) {
        click("Gérer : $name")
        compose.awaitOrDump("la feuille d'actions ouverte sur « $name », avec $actionTag") {
            compose.onAllNodesWithTag(actionTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(actionTag).performScrollTo().performClick()
        compose.awaitOrDump("la feuille refermée après $actionTag") {
            compose.onAllNodesWithTag(actionTag).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun settled(check:()->Boolean) {compose.waitUntil(15000) {compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm().busy.value && check()}}
    private fun snackGone() {compose.waitUntil(10000) {compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm().message.value==null}}
    private fun click(text:String) {snackGone();compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()}
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun choose(label:String,value:String) {
        snackGone()
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(value) and hasAnyAncestor(isPopup())).performClick()
    }
    private fun setup() {
        runBlocking {vm().repo.reset();vm().repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390)))}
        settled {vm().state.value.loaded && vm().state.value.settings.easyPace==390}
        compose.onNodeWithTag("shortcut-coach").performScrollTo().performClick()
        compose.waitUntil(15000) {compose.onAllNodesWithText("Voir la séance complète").fetchSemanticsNodes().isNotEmpty()}
    }
    private fun capture(name:String) {
        val f=java.io.File("build/screenshots/029-$name-api${android.os.Build.VERSION.SDK_INT}.png");f.parentFile!!.mkdirs()
        val d=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf{it.isShowing}
        val b=if(d==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle {val v=d.window!!.decorView;android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888).also {v.draw(android.graphics.Canvas(it))}}
        f.outputStream().use {b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun DraftsRequireExplicitConfirmationSurviveRecreationAndExposeRevisionHistory() {
        setup();choose("Vue du Coach","Tous mes objectifs");click("Décrire plusieurs objectifs")
        field("Mes objectifs en une phrase","15 tractions ; 70 pompes en 2 min")
        click("Préparer les propositions")
        assertTrue(vm().state.value.goals.isEmpty())
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Confirmer ces objectifs").performScrollTo().assertIsEnabled()
        capture("propositions-a-confirmer")
        click("Confirmer ces objectifs")
        settled {vm().state.value.goals.size==2}
        val goal=vm().state.value.goals.first {it.exerciseTarget?.exercise=="pullup"}
        assertEquals(15.0,goal.target!!,0.0)
        field("Rechercher un objectif","tractions")
        manageGoal(goal.name, "goal-action-pause")
        settled {vm().state.value.goals.first {it.id==goal.id}.status==GoalStatus.PAUSED}
        choose("Filtrer les objectifs",goalLabel(GoalStatus.PAUSED))
        compose.onNodeWithText("1 objectif(s) correspondant(s)").performScrollTo().assertExists()
        click("Historique : ${goal.name}")
        compose.waitUntil(15000) {compose.onAllNodesWithText("Statut modifié").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Statut modifié").performScrollTo().assertExists()
        capture("revisions-objectif")
        compose.onNodeWithText("Fermer").assertIsDisplayed()
        compose.onNodeWithText("Fermer").performClick()
        assertTrue(vm().state.value.activities.isEmpty());assertTrue(vm().state.value.tests.isEmpty())
    }
    @Test fun InvalidDraftsCannotPartiallyActivateAndCanBeCorrected() {
        setup();choose("Vue du Coach","Tous mes objectifs");click("Décrire plusieurs objectifs")
        field("Mes objectifs en une phrase","15 tractions ; 5 km avant avril")
        click("Préparer les propositions")
        compose.onNodeWithText("Confirmer ces objectifs").performScrollTo().assertIsNotEnabled()
        assertTrue(vm().state.value.goals.isEmpty())
        field("Mes objectifs en une phrase","15 tractions ; 5 km en 18:00")
        compose.onNodeWithText("Confirmer ces objectifs").assertDoesNotExist()
        click("Préparer les propositions");click("Confirmer ces objectifs")
        settled {vm().state.value.goals.size==2}
        assertEquals(1080.0,vm().state.value.goals.first {it.quality=="run"}.target!!,0.0)
    }
    @Test fun TimeBudgetAndQualityPreferencePersistAndMultisportContributionsRemainVisible() {
        setup()
        choose("Temps disponible","30 min")
        settled {vm().state.value.settings.coachMaxMinutes==30}
        choose("Qualité préférée pour la prochaine séance",vm().pack.qualities.first {it.id=="run"}.name)
        settled {vm().state.value.settings.coachPreferredQuality=="run"}
        compose.activityRule.scenario.recreate()
        settled {vm().state.value.loaded && vm().state.value.settings.coachMaxMinutes==30}
        val model=vm();val r=Coach.build(model.pack,model.state.value.input(model.pack),emptyList(),System.currentTimeMillis())
        assertTrue(r.candidates.all {Coach.estimateMinutes(it)<=30})
        val now=System.currentTimeMillis();val a=Activity("climb","climb",now,"UTC",duration=3600,rpe=6.0,sources=emptyList())
        runBlocking {model.repo.put("activity",a.id,Codec.json.encodeToString(a),a.at)}
        settled {model.state.value.activities.size==1}
        assertFalse(CoachPreferences.active(model.state.value.input(model.pack),now))
        choose("Vue du Coach","Besoins par qualité")
        val name=model.pack.qualities.first {it.id=="grip"}.name
        compose.waitUntil(15000) {compose.onAllNodesWithText("Contributions : $name").fetchSemanticsNodes().isNotEmpty()}
        click("Contributions : $name")
        compose.waitUntil(15000) {compose.onAllNodes(hasText(" · Escalade",substring=true)).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(hasText(" · Escalade",substring=true)).performScrollTo().assertExists()
        capture("contributions-grip")
        compose.onNodeWithText("Fermer").assertIsDisplayed()
        compose.onNodeWithText("Fermer").performClick()
    }
    @Test fun SeveralExerciseAndQualityGoalsCanBeSelectedTogetherAndPersist() {
        setup();val model=vm();val now=System.currentTimeMillis()
        val pull=Goal("pull","Tractions","pull","exercise_pullup_reps",15.0,"répétitions",1.5,null,GoalStatus.ACTIVE,now,now,exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS))
        val grip=Goal("grip","Grip durable","grip","general_grip",null,"qualité",1.0,null,GoalStatus.ACTIVE,now,now)
        runBlocking {model.repo.createGoals(listOf(pull,grip))}
        settled {model.state.value.goals.size==2}
        compose.onNodeWithText("Exercice · Tractions").performScrollTo().assertExists().performClick()
        settled {model.state.value.settings.coachGoalIds==setOf("grip")}
        compose.onNodeWithText("Exercice · Tractions").performClick()
        settled {model.state.value.settings.coachGoalIds==setOf("pull","grip")}
        compose.activityRule.scenario.recreate()
        settled {vm().state.value.settings.coachGoalIds==setOf("pull","grip")}
        val report=Coach.build(vm().pack,vm().state.value.input(vm().pack),emptyList(),System.currentTimeMillis())
        assertEquals(setOf("pull","grip"),Coach.focusedGoals(vm().state.value.input(vm().pack)).map {it.id}.toSet())
        assertTrue(report.relationships.any {it.contains("Tractions") && it.contains("Grip durable")})
    }
    @Test fun CoachHeadingsAndGoalSelectionsExposeAccessibleSemantics() {
        setup();val model=vm();val now=System.currentTimeMillis()
        val goal=Goal("grip","Grip durable","grip","general_grip",null,"qualité",1.0,null,GoalStatus.ACTIVE,now,now)
        runBlocking {model.repo.createGoals(listOf(goal))}
        settled {model.state.value.goals.size==1}
        val heading=compose.onNodeWithText("Coach multisport").fetchSemanticsNode()
        assertTrue(heading.config.contains(SemanticsProperties.Heading))
        val chip=compose.onNodeWithText("Qualité · Grip durable").fetchSemanticsNode()
        assertEquals("Objectif suivi",chip.config[SemanticsProperties.StateDescription])
    }
    @Test fun AnalysisSourceChoiceSeparatesManualMeasurementsAndShowsObservedGap() {
        setup();val model=vm();val now=System.currentTimeMillis();val day=86400000L
        runBlocking {
            val g=Goal("weight","Poids suivi","aerobic","weight",72.0,"kg",1.0,null,GoalStatus.ACTIVE,now,now,lowerIsBetter=true)
            model.repo.createGoals(listOf(g))
            listOf(Observation("a","weight",80.0,"kg",now-day,"UTC",Source(Origin.MANUAL,"Balance A",at=now-day)),Observation("b","weight",76.0,"kg",now,"UTC",Source(Origin.MANUAL,"Balance A",at=now)),Observation("c","weight",95.0,"kg",now-1000,"UTC",Source(Origin.MANUAL,"Balance B",at=now-1000))).forEach {model.repo.put("observation",it.id,Codec.json.encodeToString(it),it.at)}
        }
        settled {model.state.value.observations.size==3}
        choose("Vue du Coach","Analyse et progression")
        compose.waitUntil(15000) {compose.onAllNodesWithTag("choice-Source suivie pour Poids suivi").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Écart restant à la cible : 4 kg").performScrollTo().assertExists()
        choose("Source suivie pour Poids suivi","Balance B · saisie")
        compose.onNodeWithText("Écart restant à la cible : 23 kg").performScrollTo().assertExists()
        capture("source-choisie")
        assertEquals(3,model.state.value.observations.size);assertTrue(model.state.value.activities.isEmpty())
    }
}
