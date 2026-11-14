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
import org.robolectric.annotation.*

/** Real host/journal and catalogue; explicitly synthetic personal objects, no Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayFunctionalConvergenceTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun waitTag(tag:String)=compose.awaitOrDump(tag,20_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun todayResumesTheSameOpenSessionWithoutCreatingAProposalOrResult() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        waitTag("today-2027")
        val now=System.currentTimeMillis()
        val step=Step("SYNTHETIC_DAY_STEP","pushup",Block.MAIN,1,reps=8,rest=0,
            instruction="Consigne synthétique",purpose="Fixture de navigation")
        val plan=Plan("SYNTHETIC_DAY_PLAN","Séance à reprendre","strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC_DAY_SESSION",plan,now).copy(current=step.id,stage=Stage.WORK)
        compose.repositoryFixture {vm.repo.start(session,Decision("SYNTHETIC_DAY_DECISION",now,plan.id,emptyList()))}
        val journalBefore=compose.repositoryFixture {vm.repo.backup().entries.filter {it.kind in setOf("session","decision","activity")}}
        // Une séance récente s'ouvre conformément à LivePresence ; la réduction est volontaire.
        waitTag("training-live")
        compose.onNodeWithTag("training-minimize").performClick()
        waitTag("today-2027")
        waitTag("live-session-bar")
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("reprise depuis Aujourd'hui") {
            compose.onAllNodesWithTag("today-open-session").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-change-session").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("today-open-session").performScrollTo().assertTextContains("Reprendre la séance")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitTag("training-live")
        assertEquals(session,compose.repositoryFixture {Snapshot(vm.repo.current(),true).live})
        compose.onNodeWithTag("training-minimize").performClick()
        waitTag("today-2027")
        compose.onNodeWithTag("nav-training").performClick()
        waitTag("training-home-resume")
        compose.onNodeWithTag("training-home-choose-session").assertDoesNotExist()
        compose.onNodeWithTag("training-home-resume").performClick()
        waitTag("training-live")
        compose.onNodeWithTag("training-minimize").performClick()
        waitTag("training-home-resume")
        waitTag("live-session-bar")
        compose.onNodeWithTag("training-home-choose-session").assertDoesNotExist()
        compose.onNodeWithTag("training-home-resume").performClick()
        waitTag("training-live")
        val final=compose.repositoryFixture {Snapshot(vm.repo.current(),true)}
        assertEquals(session,final.live)
        assertEquals(listOf(session),final.sessions)
        assertTrue(final.activities.isEmpty())
        assertEquals(journalBefore,compose.repositoryFixture {vm.repo.backup().entries.filter {it.kind in setOf("session","decision","activity")}})
    }

    @Test fun anOldOpenSessionWaitsInTheBarUntilExplicitlyResumed() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        waitTag("today-2027")
        val started=System.currentTimeMillis()-2*60*60_000L
        val step=Step("SYNTHETIC_OLD_STEP","pushup",Block.MAIN,1,reps=8,rest=0,
            instruction="Consigne synthétique",purpose="Fixture de reprise ancienne")
        val plan=Plan("SYNTHETIC_OLD_PLAN","Séance restée ouverte","strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC_OLD_SESSION",plan,started).copy(current=step.id,stage=Stage.WORK)
        assertTrue(System.currentTimeMillis()-com.programmesport.experience.training.LivePresence.lastActivity(session) >
            com.programmesport.experience.training.LivePresence.REOPEN_WITHIN_MS)
        compose.repositoryFixture {vm.repo.start(session,Decision("SYNTHETIC_OLD_DECISION",started,plan.id,emptyList()))}
        waitTag("live-session-bar")
        waitTag("today-open-session")
        compose.onNodeWithTag("today-2027").assertExists()
        compose.onNodeWithTag("training-live").assertDoesNotExist()
        compose.onNodeWithTag("today-change-session").assertDoesNotExist()
        assertEquals(session,compose.repositoryFixture {Snapshot(vm.repo.current(),true).live})
        compose.onNodeWithTag("live-session-bar").performClick()
        waitTag("training-live")
        val final=compose.repositoryFixture {Snapshot(vm.repo.current(),true)}
        assertEquals(session,final.live)
        assertEquals(listOf(session),final.sessions)
        assertTrue(final.activities.isEmpty())
    }

    @Test fun realGestureGoalTrajectoryAndWeekRemainLinkedToCurrentProgramAndCompletedFacts() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        waitTag("today-2027")
        val now=System.currentTimeMillis()
        val program=GoalProgram("SYNTHETIC_CAP_PROGRAM","Programme synthétique",defaultDeadline=now+7*86_400_000L,created=now,modified=now)
        val goal=Goal("SYNTHETIC_CAP_GOAL","Cap synthétique",null,"custom",10.0,"répétitions",1.0,null,GoalStatus.ACTIVE,now,now,programId=program.id,inheritProgramDeadline=true)
        val activity=Activity("SYNTHETIC_WEEK_ACTIVITY","run",now-86_400_000L,"UTC",duration=1800,distanceM=5000.0,sources=emptyList())
        compose.repositoryFixture {
            vm.repo.saveGoalProgram(program,listOf(goal))
            vm.repo.put("activity",activity.id,Codec.json.encodeToString(activity))
        }
        waitTag("today-goal-${goal.id}");waitTag("today-gesture")
        val gesture=compose.onNodeWithTag("today-gesture")
        val description=gesture.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].joinToString(" ")
        val exercise=vm.pack.exercises.single {description.startsWith("Le geste du jour : ${it.fr}.")}
        gesture.performScrollTo().performClick();waitTag("exercise-sheet")
        compose.onNodeWithText(exercise.fr).assertExists()
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()};waitTag("today-2027")
        compose.onNodeWithTag("today-goal-${goal.id}").performScrollTo().performClick()
        compose.awaitOrDump("trajectoire canonique") {compose.onAllNodesWithText("TA TRAJECTOIRE").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText(goal.name,substring=true).assertExists()
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()};waitTag("today-goal-${goal.id}")
        compose.repositoryFixture {vm.repo.setGoalProgramStatus(program.id,GoalProgramStatus.PAUSED)}
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("cap suspendu avec son programme") {vm.state.value.goalPrograms.single().status==GoalProgramStatus.PAUSED && compose.onAllNodesWithTag("today-goal-${goal.id}").fetchSemanticsNodes().isEmpty()}
        assertEquals(goal,vm.state.value.goals.single())
        compose.repositoryFixture {vm.repo.setGoalProgramStatus(program.id,GoalProgramStatus.ACTIVE)}
        waitTag("today-goal-${goal.id}")
        assertEquals(program.defaultDeadline,vm.state.value.input(vm.pack).goals.single().deadline)
        compose.onNodeWithTag("today-week-details").performScrollTo().performClick()
        // La navigation et son contenu sont publiés par recomposition après le clic.
        // Progrès doit réellement être sélectionné dans Corps, avec ses commandes de période.
        compose.awaitOrDump("Progrès sélectionné dans Corps", 20_000) {
            compose.onAllNodes(hasTestTag("nav-health") and isSelected()).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasTestTag("space-tab-progress") and isSelected()).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("progress-periods").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("nav-health").assertIsSelected()
        compose.onNodeWithTag("space-tab-progress").assertIsSelected()
        compose.onNodeWithTag("progress-periods").assertExists()
        compose.onNodeWithText("Lire le chemin parcouru. Choisir la suite.").assertExists()
        assertEquals(listOf(activity),vm.state.value.activities)
        assertTrue(vm.state.value.sessions.isEmpty())
    }
}
