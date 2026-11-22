package com.programmesport.adaptive

import android.app.Application
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real SportApp, AppModel, Room and authoritative commands. Activity/service tested separately. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveSessionNavigationStateTest {
    @get:Rule val compose=createComposeRule()
    private fun waitTag(tag:String)=compose.awaitOrDump(tag) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    @Test fun unvalidatedDraftSurvivesReductionAllUniversesAndCommitsOnceAfterResume() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,0f)
        val vm=AppModel(app)
        compose.repositoryFixture {vm.repo.reset()}
        val clock=vm.activeSession.runtime.clock.now()
        val step=Step("SYNTHETIC_STEP","pushup",Block.MAIN,1,reps=8,rest=0,
            instruction="Consigne synthétique",purpose="Navigation synthétique")
        val plan=Plan("SYNTHETIC_PLAN","Séance synthétique","strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC_LIVE",plan,clock.wall,clock).copy(current=step.id,stage=Stage.WORK)
        compose.repositoryFixture {vm.repo.start(session,Decision("SYNTHETIC_DECISION",clock.wall,plan.id,emptyList()))}
        compose.setContent {
            val state by vm.state.collectAsState()
            MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) {SportApp(vm,state)}
        }
        waitTag("training-live")
        compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
        for(tab in listOf("today","map","health")) {
            compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
            compose.onNodeWithTag("nav-$tab").performClick();waitTag("live-session-bar")
            assertEquals(session,compose.repositoryFixture {Snapshot(vm.repo.current(),true).live})
            compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        }
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        compose.openProductDestination("routes");waitTag("live-session-bar")
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        assertEquals(session,compose.repositoryFixture {Snapshot(vm.repo.current(),true).live})
        compose.onNodeWithTag("training-validate").performClick()
        compose.awaitOrDump("unique résultat réel") {vm.state.value.live?.actual?.size==1 && !vm.busy.value}
        assertEquals(9,vm.state.value.live!!.actual.single().reps)
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        assertEquals(1,vm.state.value.live!!.actual.size)
        compose.onNodeWithTag("training-finish").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-confirm").performClick();waitTag("training-recap")
        compose.awaitOrDump("activité véritable") {vm.state.value.live==null && vm.state.value.activities.any {it.id==session.id}}
        assertEquals(1,vm.state.value.activities.count {it.id==session.id})
        assertEquals(1,vm.state.value.sessions.single {it.id==session.id}.actual.size)
        // New identity must inherit neither the previous draft nor its return-to-map context.
        val secondClock=vm.activeSession.runtime.clock.now()
        val second=SessionReducer.start("SYNTHETIC_SECOND",plan,secondClock.wall,secondClock).copy(current=step.id,stage=Stage.WORK)
        compose.repositoryFixture {vm.repo.start(second,Decision("SYNTHETIC_SECOND_DECISION",secondClock.wall,plan.id,emptyList()))}
        // The recap of the finished session stays on screen; the new live session is offered by its bar.
        compose.awaitOrDump("nouvelle identité active") {vm.state.value.live?.id==second.id &&
            (compose.onAllNodesWithTag("training-live").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("live-session-bar").fetchSemanticsNodes().isNotEmpty())}
        if (compose.onAllNodesWithTag("training-live").fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        }
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        compose.onNodeWithText("À ciel ouvert · préparez votre prochaine sortie").assertDoesNotExist()
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        compose.onNodeWithTag("training-validate").performClick()
        compose.awaitOrDump("cible neuve non reprise de l'ancienne séance") {vm.state.value.live?.actual?.size==1 && !vm.busy.value}
        assertEquals(8,vm.state.value.live!!.actual.single().reps)
        compose.onNodeWithTag("training-finish").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-confirm").performClick()
        compose.awaitOrDump("deux activités distinctes") {vm.state.value.live==null && vm.state.value.activities.size==2}
    }
}
