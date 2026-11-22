package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",fontScale=2f,application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutStudioAdvancedJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun waitFor(label:String, predicate:()->Boolean)=compose.awaitOrDump(label,20000,predicate)
    private fun use(node:SemanticsNodeInteraction) {
        if(!node.isDisplayed())node.performScrollTo()
        waitFor("commande visible"){node.isDisplayed()}
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun click(text:String) {
        waitFor(text){!vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        use(compose.onAllNodesWithText(text).onLast())
    }
    private fun tag(tag:String) {
        waitFor(tag){!vm().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        use(compose.onNodeWithTag(tag))
    }
    private fun field(label:String,value:String) {
        waitFor(label){compose.onAllNodesWithText(label).fetchSemanticsNodes().size==1}
        val node=compose.onNodeWithText(label)
        if(!node.isDisplayed())node.performScrollTo()
        waitFor(label){node.isDisplayed()}
        node.performTextReplacement(value)
    }
    private fun open() {
        tag("find-feature");field("Que cherches-tu ?","composer")
        tag("global-search-hit-feature-builder")
        waitFor("Studio ouvert"){compose.onAllNodesWithText("Nom de la séance").fetchSemanticsNodes().size==1}
    }
    private fun draft()=WorkoutDraft(name="Alternance personnelle",steps=listOf(
        Step("a","squat",Block.MAIN,2,reps=8,rest=30,rir=4,instruction="Geste contrôlé.",purpose="Choix personnel."),
        Step("b","pushup",Block.MAIN,2,reps=6,rest=30,rir=4,instruction="Geste contrôlé.",purpose="Choix personnel."),
    ))

    @Test fun createASupersetPerformAlternateSetsPauseRecreateAndKeepTheRealJournal() {
        val model=vm()
        compose.repositoryFixture { model.repo.reset();model.repo.saveWorkoutTemplate(draft()) }
        waitFor("modèle chargé"){vm().state.value.loaded && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==1}
        open()
        for(id in listOf("a","b")) {
            waitFor("grouper $id"){!vm().busy.value}
            use(compose.onNode(hasText("Grouper") and hasAnyAncestor(hasTestTag("builder-step-$id"))))
        }
        field("Nom du bloc","Alternance A B")
        tag("choice-Enchaînement du bloc");click("Alterner les exercices à chaque passage")
        field("Passages du superset","2")
        field("Repos entre exercices du superset (secondes)","0")
        field("Repos après chaque passage (secondes)","30")
        click("Créer ce bloc")
        click("Mettre à jour mon modèle")
        waitFor("superset durable"){!vm().busy.value && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().blocks.size==1}
        click("Vérifier la séance complète");tag("training-start")
        waitFor("séance ouverte"){vm().state.value.live!=null}
        val session=vm().state.value.live!!
        val groupSteps=session.plan.steps.filter { it.instruction.contains("Alternance A B") }
        assertEquals(listOf("squat","pushup","squat","pushup"),groupSteps.map { it.exercise })
        val warmups=session.plan.steps.takeWhile { it.id!=groupSteps.first().id }.sumOf { it.sets }
        repeat(warmups) { n ->
            tag("training-validate")
            waitFor("préparation validée"){vm().state.value.live!!.actual.size==n+1}
            tag("training-ready")
        }
        groupSteps.forEachIndexed { index, step ->
            waitFor("alternance ${step.id}"){vm().state.value.live?.current==step.id && vm().state.value.live?.stage==Stage.WORK}
            tag("training-validate")
            waitFor("série réelle"){vm().state.value.live!!.actual.size==warmups+index+1}
            if(index==0) {
                waitFor("transition affichée"){compose.onAllNodesWithTag("training-ready").fetchSemanticsNodes().isNotEmpty()}
                compose.runOnIdle { vm().message.value=null }
                tag("training-pause")
                waitFor("pause"){
                    assertNull("La commande de pause a été refusée : ${vm().activeSession.runtime.diagnostics.snapshot()}",vm().message.value)
                    vm().state.value.live?.stage==Stage.PAUSED
                }
                compose.activityRule.scenario.recreate()
                waitFor("reprise fidèle"){vm().state.value.loaded && vm().state.value.live?.id==session.id}
                tag("training-resume")
            }
            if(index<groupSteps.lastIndex)tag("training-ready")
        }
        tag("training-tools");tag("training-finish-tool");tag("training-finish-confirm")
        waitFor("bilan"){vm().state.value.live==null && vm().state.value.activities.any { it.id==session.id }}
        val activity=vm().state.value.activities.single { it.id==session.id }
        assertEquals(groupSteps.map { it.id },activity.sets.filter { it.step in groupSteps.map { s->s.id } }.map { it.step })
        assertEquals(listOf(8,6,8,6),activity.sets.filter { it.step in groupSteps.map { s->s.id } }.map { it.reps })
    }

    @Test fun searchTwoHundredSimilarModelsDeleteTheChosenOneAndUndoAtLargeText() {
        val model=vm()
        val chosen=compose.repositoryFixture {
            model.repo.reset()
            (1..200).map { model.repo.saveWorkoutTemplate(draft().copy(name="Force ${it%10}")) }.last()
        }
        waitFor("bibliothèque chargée"){vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==200}
        open();tag("studio-tab-MODELS")
        assertTrue(compose.onAllNodesWithText("200 modèles",substring=true).fetchSemanticsNodes().isNotEmpty())
        click("Modèles suivants")
        field("Rechercher mes modèles",chosen.templateId!!)
        waitFor("un modèle précis"){
            compose.onAllNodesWithText("1 modèle · page 1 sur 1").fetchSemanticsNodes().size==1 &&
                compose.onAllNodesWithTag("studio-template-${chosen.templateId}").fetchSemanticsNodes().size==1
        }
        compose.onNodeWithText("1 modèle · page 1 sur 1").assertExists()
        compose.onNodeWithTag("studio-template-${chosen.templateId}").assertExists()
        tag("studio-delete-${chosen.templateId}")
        click("Supprimer le modèle")
        waitFor("suppression exacte"){vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==199}
        assertTrue(vm().state.value.activities.isEmpty())
        assertNull(vm().state.value.values<WorkoutDraft>(WorkoutStudio.DRAFT).single().templateId)
        click("Annuler la suppression du modèle")
        waitFor("modèle restauré"){vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==200}
        click("Fermer")
        compose.activityRule.scenario.recreate()
        waitFor("bibliothèque après recréation"){vm().state.value.loaded && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==200}
        assertEquals(1,vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).count { it.id==chosen.templateId })
    }
}
