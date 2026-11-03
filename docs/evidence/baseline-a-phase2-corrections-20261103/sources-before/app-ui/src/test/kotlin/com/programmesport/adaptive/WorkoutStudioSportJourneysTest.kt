package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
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
class WorkoutStudioSportJourneysTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun waitFor(label:String, p:()->Boolean)=compose.awaitOrDump(label,20_000,p)
    private fun tap(tag:String) {
        waitFor(tag){!vm().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val node=compose.onNodeWithTag(tag)
        if(!node.isDisplayed())node.performScrollTo()
        node.assertIsEnabled().performClick()
    }
    private fun click(text:String) {
        waitFor(text){!vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        val node=compose.onAllNodesWithText(text).onLast()
        if(!node.isDisplayed())node.performScrollTo()
        node.assertIsEnabled().performClick()
    }
    private fun run(draft:WorkoutDraft, confirmations:List<String>, exercise:String) {
        val model=vm()
        compose.repositoryFixture {
            model.repo.reset()
            model.pack.equipment.filter { it.id=="pool" }.forEach {
                model.repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))
            }
            model.repo.saveWorkoutTemplate(draft)
        }
        waitFor("modèle durable"){vm().state.value.loaded && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==1}
        tap("find-feature")
        compose.onNodeWithText("Que cherchez-vous ?").performTextInput("composer")
        tap("global-search-hit-feature-builder")
        confirmations.forEach(::click)
        click("Vérifier la séance complète")
        tap("training-start")
        waitFor("séance réelle"){vm().state.value.live!=null}
        val session=vm().state.value.live!!
        // Finir aussi le retour au calme : un arrêt anticipé reste PARTIAL et ne compte pas comme séance complète.
        val performed=session.plan.steps.flatMap { step -> List(step.sets) { step } }
        val count=performed.size
        var measured=false
        repeat(count) { n ->
            val expected=performed[n]
            waitFor("étape prête ${expected.id}") {
                val live=model.state.value.live
                live?.current==expected.id && live.stage in setOf(Stage.WARMUP,Stage.WORK,Stage.COOLDOWN) &&
                    !model.busy.value
            }
            val measuring=exercise=="swim_freestyle" && !measured && expected.exercise==exercise
            if (measuring) {
                tap("training-more");click("Noter une distance mesurée")
                compose.onNodeWithTag("training-validate").assertIsNotEnabled()
                compose.onNodeWithText("Distance réellement nagée (mètres)").performScrollTo().performTextReplacement("25")
                compose.onNodeWithTag("training-validate").assertTextContains("25 m",substring=true)
                click("Maîtrisée")
                compose.onNodeWithTag("training-validate").assertTextContains("25 m",substring=true)
                measured=true
            }
            tap("training-validate")
            waitFor("réalisé ${n+1}"){vm().state.value.live?.actual?.size==n+1}
            if (measuring) assertEquals(25.0,model.state.value.live!!.actual.last().distanceM ?: -1.0,0.0)
            if(n<count-1)tap("training-ready")
        }
        tap("training-tools");tap("training-finish-tool");tap("training-finish-confirm")
        waitFor("bilan canonique"){vm().state.value.live==null && vm().state.value.activities.any { it.id==session.id }}
        val activity=vm().state.value.activities.single { it.id==session.id }
        assertEquals(ActivityState.COMPLETED,activity.state)
        assertEquals(3,activity.sets.count { it.exercise==exercise })
        if(exercise=="swim_freestyle") {
            assertEquals(25.0,activity.sets.first { it.exercise==exercise }.distanceM!!,0.0)
            assertTrue(activity.sets.filter { it.exercise==exercise }.drop(1).all { it.distanceM==null })
            val goal=Goal("school-goal","Natation personnelle","aerobic","school-duration",null,"s",
                1.0,null,GoalStatus.ACTIVE,activity.at,activity.at)
            val goalInput=Input(listOf(activity),listOf(goal),emptyList(),emptyList(),Settings())
            val series=GoalProgress.series(model.pack,goal,goalInput,emptyList(),emptyList(),System.currentTimeMillis())
                .single { it.id=="discipline:swim" }
            assertTrue(GoalProgress.series(model.pack,goal,goalInput.copy(activities=listOf(activity.copy(state=ActivityState.PARTIAL))),
                emptyList(),emptyList(),System.currentTimeMillis()).none { it.id=="discipline:swim" })
            assertEquals(3,series.review.facts.size)
            assertEquals("s",series.review.valueUnit)
            assertEquals(activity.sets.filter { it.exercise==exercise }.sumOf { it.seconds!! }.toDouble(),
                series.review.facts.sumOf { it.point.value },0.0)
        }
        assertEquals(1,vm().state.value.activities.size)
        val before=activity
        compose.repositoryFixture {
            val backup=Journal.inspect(Codec.json.encodeToString(model.repo.backup()))
            model.repo.reset()
            val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
            restoreOwner.attach(database)
            val first=model.repo.restore(backup);val second=model.repo.restore(backup)
            assertEquals(0,first.automaticBackup.entryCount)
            assertEquals(backup.entries.size,second.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,first.automaticBackup)
            restoreOwner.assertPrivateArchive(database,second.automaticBackup)
            assertEquals(setOf(first.automaticBackup,second.automaticBackup),model.repo.automaticJournalBackups().toSet())
            assertEquals(backup.entries,model.repo.backup().entries)
        }
        waitFor("bilan restauré"){vm().state.value.activities.singleOrNull()?.id==session.id}
        assertEquals(before,vm().state.value.activities.single())
    }
    @Test fun supervisedSchoolProducesOnlyTheThreePerformedTechnicalPassages() {
        val part=WorkoutGuidedPart("pool",WorkoutGuidedSport.SWIM,30,swimFocus="BREATHING",poolLengthM=25.0)
        run(WorkoutDraft(name="SYNTHETIC école",steps=listOf(WorkoutStudio.anchor(part)),guided=listOf(part)),
            listOf("Je nage aujourd’hui dans une piscine surveillée","Je sais déjà nager seul et rejoindre le bord en sécurité"),
            "swim_freestyle")
    }
    @Test fun personalCombatRoundsUseTheSameLiveScreenTimersAndJournal() {
        val step=Step("rounds",CombatTraining.EXERCISE,Block.MAIN,3,seconds=60,rest=60,
            instruction="Gestes déjà appris, sans contact.",purpose="Rounds personnels.")
        run(WorkoutDraft(name="SYNTHETIC boxe",steps=listOf(step)),
            listOf("Sans contact, gestes déjà appris, espace dégagé"),CombatTraining.EXERCISE)
    }
    @Test fun aStudioPoolSlotUsesTheExistingPlanningAndCreatesNoRealizedActivity() {
        val model=vm()
        val part=WorkoutGuidedPart("pool",WorkoutGuidedSport.SWIM,30)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.saveWorkoutTemplate(WorkoutDraft(name="Piscine personnelle",steps=listOf(WorkoutStudio.anchor(part)),guided=listOf(part)))
        }
        waitFor("brouillon chargé"){vm().state.value.loaded && vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size==1}
        tap("find-feature");compose.onNodeWithText("Que cherchez-vous ?").performTextInput("composer")
        tap("global-search-hit-feature-builder");click("Prévoir un créneau dans mon planning")
        waitFor("formulaire du planning"){compose.onAllNodesWithTag("planning-form-name").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("planning-form-name").assertTextContains("Piscine personnelle",substring=true)
        compose.onNodeWithTag("planning-form-sport-swim").assertIsSelected()
        val date=java.time.LocalDate.now().plusDays(2).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        compose.onNodeWithTag("planning-form-date").performScrollTo().performTextReplacement(date)
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("18:30")
        compose.onNodeWithTag("planning-form-custom-minutes").performScrollTo().performTextReplacement("30")
        tap("planning-form-submit")
        waitFor("créneau canonique"){vm().sportState.value?.engagements?.size==1}
        assertEquals("swim",vm().sportState.value!!.engagements.single().sport)
        assertTrue(vm().state.value.activities.isEmpty())
        assertEquals(1,vm().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
    }
}
