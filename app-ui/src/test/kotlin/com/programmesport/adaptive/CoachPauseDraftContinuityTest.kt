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

/** Real screen, AppModel, Room and session commands. No automatic result or simulated reducer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachPauseDraftContinuityTest {
    @get:Rule val compose=createComposeRule()
    private fun waitTag(tag:String)=compose.awaitOrDump(tag) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun editedSetSurvivesPauseAndReturnThenIsRecordedOnceInTheRecap() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,0f)
        val vm=AppModel(app)
        compose.repositoryFixture {vm.repo.reset()}
        val clock=vm.activeSession.runtime.clock.now()
        val step=Step("SYNTHETIC_PAUSE_STEP","pushup",Block.MAIN,1,reps=8,rest=0,
            instruction="Consigne synthétique",purpose="Continuité synthétique")
        val plan=Plan("SYNTHETIC_PAUSE_PLAN","Séance synthétique","strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC_PAUSE_SESSION",plan,clock.wall,clock).copy(current=step.id,stage=Stage.WORK)
        compose.repositoryFixture {vm.repo.start(session,Decision("SYNTHETIC_PAUSE_DECISION",clock.wall,plan.id,emptyList()))}
        compose.setContent {
            val state by vm.state.collectAsState()
            MaterialTheme(colorScheme=sportColors(false),typography=SportTypography,shapes=SportShapes) {SportApp(vm,state)}
        }
        waitTag("training-live")
        compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
        assertTrue(compose.repositoryFixture {Snapshot(vm.repo.current(),true).live!!.actual.isEmpty()})
        compose.onNodeWithTag("training-pause").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("pause réellement engagée") {vm.state.value.live?.stage==Stage.PAUSED && !vm.busy.value}
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-resume")
        compose.onNodeWithTag("training-resume").performClick()
        compose.awaitOrDump("reprise réellement engagée") {vm.state.value.live?.stage==Stage.WORK && !vm.busy.value}
        compose.onNodeWithTag("training-validate").performClick()
        compose.awaitOrDump("une série réelle") {vm.state.value.live?.actual?.size==1 && !vm.busy.value}
        assertEquals("pause must not replace the unvalidated personal entry with plan target",9,vm.state.value.live!!.actual.single().reps)
        compose.onNodeWithTag("training-finish").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-confirm").performClick();waitTag("training-recap")
        compose.awaitOrDump("bilan canonique") {vm.state.value.live==null && vm.state.value.activities.any {it.id==session.id}}
        val current=compose.repositoryFixture {Snapshot(vm.repo.current(),true)}
        assertEquals(9,current.sessions.single {it.id==session.id}.actual.single().reps)
        assertEquals(1,current.activities.count {it.id==session.id})
        assertEquals(9,current.activities.single {it.id==session.id}.sets.single().reps)
    }
}
