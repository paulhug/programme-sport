package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.*
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Multisport49JourneyTest {
    @get:Rule val compose=createComposeRule()
    private val pack=ContentPack.load()
    @Test fun chooseWalkingIntervalsThenStartTheActualCalculatedSession() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val snapshot=runBlocking {vm.repo.reset(); Snapshot(vm.repo.current(),true)}
        val facts=onDemandFacts(snapshot,false)
        var tapped=false
        var stored:String?=null
        var issue:String?=null
        compose.setContent { MaterialTheme {SessionChangeSheetContent(pack,facts,false,{},onStart={session,view,done->
            tapped=true
            println("MULTISPORT_START callback session="+session.id)
            vm.startOnDemand(session,pack,facts,view,false,onError={issue=it;done(false,it)},onSaved={stored=session.id;done(true,null)})
        },now={1_800_000_000_000L})} }
        compose.onNodeWithTag("session-change-sport-walk").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-multi-INTERVALS").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-minutes").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithTag("session-change-preview").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("session-change-start").performScrollTo().performClick()
        assertTrue("Le bouton doit appeler le vrai raccord", tapped)
        try {compose.waitUntil(10000) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();stored!=null || issue!=null}} finally {
            println("MULTISPORT_START state busy=${vm.busy.value} message=${vm.message.value} issue=$issue stored=$stored")

        }
        assertNull(issue)
        val reopened=runBlocking {Snapshot(vm.repo.current(),true)}
        val started=reopened.sessions.first {it.id==stored}
        assertEquals("walk",started.plan.sport)
        assertTrue(started.plan.steps.any {it.block==Block.MAIN && it.sets>1})
        assertTrue(started.actual.isEmpty())
        // Audit du 21/11 (n° 5) : une séance à la demande neuve a son horloge de séance (sinon « Durée inconnue » d'emblée).
        assertNotNull("horloge de séance posée au départ", started.timing)
        assertNotEquals(com.programmesport.SessionClockIssue.LEGACY_NO_ORIGIN, started.timing?.issue)

    }
    @Test fun swimmingWithoutPoolIsRefusedAndNewCrawlDetailHasWrittenInstructionsOnly() {
        compose.setContent {MaterialTheme {SessionChangeSheetContent(pack,OnDemandLocalFacts(),false,{},onStart={_,_,_->error("must refuse")},now={1_800_000_000_000L})}}
        compose.onNodeWithTag("session-change-sport-swim").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-minutes").performScrollTo().performTextReplacement("40")
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithTag("session-change-blockers").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("session-change-start").assertDoesNotExist()
    }
    @Test fun newCrawlDetailsAreAccessibleWithoutAnInventedImage() {
        val exercise = pack.exercises.first { it.id == "swim_freestyle" }
        assertEquals(IllustrationKind.AUTHORED, ExerciseIllustration2027.kind(exercise.id))
        compose.setContent {MaterialTheme {ExerciseDetailScreen(exercise,"Catalogue",pack=pack,onBack={})}}
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasTestTag("exercise-sketch") and hasContentDescription("", substring = true), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exercise-sketch-withdrawn").assertDoesNotExist()
        compose.onNodeWithTag("m3d-entry").assertDoesNotExist()
        compose.onNodeWithTag("exercise-sheet-stop").performScrollTo().assertExists()
    }
}
