package com.programmesport.adaptive

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.location.LocationManager
import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorFreeRecordedPageJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()
    private fun serviceIntent():Intent=requireNotNull(shadowOf(app).nextStartedService)
    private fun phase(expected:OutdoorRecordingPhase)=compose.awaitOrDump("phase réelle du service : $expected",20000) {
        shadowOf(Looper.getMainLooper()).idle();app.outdoorRecording.state.value.phase==expected
    }
    @Test fun aFreeDepartureOpensThePageAndKeepsFixedControlsAndTheTerminalJournalAction() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java));gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(app.repo.current(),true)}
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        // Nouvelle interface : le départ libre part de la carte, bouton « Démarrer une sortie »
        // (le bouton « Commencer » du panneau n'est actif qu'avec un parcours tracé).
        if(compose.onAllNodesWithTag("outdoor-secondary").fetchSemanticsNodes().isEmpty())compose.onNodeWithTag("outdoor-more").performClick();compose.waitForIdle()
        compose.onNodeWithTag("outdoor-secondary").assertTextContains("Démarrer une sortie",substring=true).performClick()
        compose.onNodeWithTag("outing-start-kind-walk").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val started=serviceIntent();assertEquals(OutdoorRecordingService.START,started.action)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create();val service=controller.get()
        try {
            service.onStartCommand(started,0,1);phase(OutdoorRecordingPhase.RECORDING)
            compose.awaitOrDump("page de sortie libre après accusé du runtime",20000) {compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText(com.programmesport.outing.OutingNotification.TEXT_NOTIFICATIONS_OFF).assertExists()
            val id=requireNotNull(app.outdoorRecording.state.value.metadata).id
            fun secondaryAction(tag:String):SemanticsNodeInteraction {
                val node=compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
                val bounds=node.getUnclippedBoundsInRoot()
                val footer=compose.onNodeWithTag("outing-commands").getUnclippedBoundsInRoot()
                val page=compose.onNodeWithTag("outing").getUnclippedBoundsInRoot()
                assertTrue("$tag must be fully above the fixed footer: action=$bounds footer=$footer",
                    bounds.top>=page.top && bounds.bottom<=footer.top && bounds.left>=page.left && bounds.right<=page.right)
                val visible=node.fetchSemanticsNode().boundsInRoot
                val density=app.resources.displayMetrics.density
                assertEquals("$tag must not be clipped by the scroll viewport", (bounds.bottom.value-bounds.top.value)*density, visible.height, 1f)
                return node
            }
            // Neither navigation action may be only partially visible behind the command bar.
            secondaryAction("outing-stop")
            secondaryAction("outing-route")
            listOf("outing-stop","outing-route").forEach { tag ->
                secondaryAction(tag).performTouchInput {click(center)}
                compose.onNodeWithTag("outing").assertDoesNotExist()
                assertEquals(OutdoorRecordingPhase.RECORDING,app.outdoorRecording.state.value.phase)
                assertEquals(id,app.outdoorRecording.state.value.metadata!!.id)
                assertNull(shadowOf(app).nextStartedService)
                compose.onNodeWithTag("outdoor-primary").performClick()
                compose.awaitOrDump("same recorded outing reopened after $tag",20000) {compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty()}
            }
            compose.onNodeWithTag("outing-command-PAUSE").performScrollTo().assertIsDisplayed().performClick()
            service.onStartCommand(serviceIntent(),0,2);phase(OutdoorRecordingPhase.PAUSED)
            compose.onNodeWithTag("outing-command-RESUME").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertNull(shadowOf(app).nextStartedService)
            compose.onNodeWithTag("outing-command-RESUME").performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            service.onStartCommand(serviceIntent(),0,3);phase(OutdoorRecordingPhase.RECORDING)
            compose.onNodeWithTag("outing-command-FINISH").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("outing-command-confirm").performClick()
            service.onStartCommand(serviceIntent(),0,4);phase(OutdoorRecordingPhase.FINISHED)
            compose.onNodeWithTag("outing").assertExists()
            compose.onNodeWithTag("recording-after").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("recording-journal-add").performScrollTo().assertExists()
            compose.onNodeWithTag("outing-commands").assertDoesNotExist()
            assertEquals(1,app.outdoorRecording.store.ids().size)
            assertEquals(0,app.outdoorRecording.state.value.samples)
            assertTrue(compose.repositoryFixture {app.repo.current().none {it.kind=="activity"}})
        } finally {controller.destroy()}
    }
    @Test fun deletingAnActiveOutingWaitsForTheActualProducerAndReturnsTheRealHostToExplorer() = discardJourney(false)
    @Test fun aConfirmedDiscardFinishesAfterLeavingTheRealHostDuringStop() = discardJourney(true)
    private fun discardJourney(leaveDuringStop:Boolean) {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(app.repo.current(),true)}
        var showingHost by mutableStateOf(true)
        compose.setContent {MaterialTheme {
            if(showingHost) RoutePlannerScreen(vm,snapshot,null,"Retour",{})
            else Text("Autre écran")
        }}
        // Départ libre depuis la carte : « Démarrer une sortie » (« Commencer » exige un parcours).
        if(compose.onAllNodesWithTag("outdoor-secondary").fetchSemanticsNodes().isEmpty())compose.onNodeWithTag("outdoor-more").performClick();compose.waitForIdle()
        compose.onNodeWithTag("outdoor-secondary").performClick()
        compose.onNodeWithTag("outing-start-kind-walk").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-record").performScrollTo().performClick()
        val started=serviceIntent();assertEquals(OutdoorRecordingService.START,started.action)
        val controller=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        val service=controller.get()
        var destroyed=false
        try {
            service.onStartCommand(started,0,1);phase(OutdoorRecordingPhase.RECORDING)
            val runtime=app.outdoorRecording
            val id=runtime.state.value.metadata!!.id
            val before=compose.repositoryFixture {vm.repo.backup().entries}
            compose.awaitOrDump("real outing host opened",20000) {compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.onNodeWithText("Supprimer").assertExists()
            compose.onNodeWithText("Continuer").assertExists()
            compose.onNodeWithTag("outing-command-confirm").assertTextEquals("Terminer")
            compose.onNodeWithTag("outing-command-cancel").performClick()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(id,runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.onNodeWithTag("outing-command-delete").performClick()
            compose.awaitOrDump("single discard confirmation",20000) {compose.onAllNodesWithText("Supprimer cette sortie ?").fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodes(isDialog()).assertCountEquals(1)
            compose.onNodeWithText("Rien ne sera gardé.").assertExists()
            compose.onNodeWithText("Annuler").performClick()
            assertNull(shadowOf(app).nextStartedService)
            assertEquals(id,runtime.state.value.metadata!!.id)
            assertNotNull(compose.repositoryFixture {runtime.store.metadata(id)})
            compose.onNodeWithTag("outing-command-FINISH").performClick()
            compose.onNodeWithTag("outing-command-delete").performClick()
            compose.onNodeWithTag("recording-confirm").performClick()
            compose.awaitOrDump("stop intent dispatched before deletion",20000) {shadowOf(app).peekNextStartedService()!=null}
            val stop=serviceIntent();assertEquals(OutdoorRecordingService.STOP,stop.action)
            if(leaveDuringStop) {
                compose.runOnIdle {showingHost=false}
                compose.onNodeWithText("Autre écran").performScrollTo().assertIsDisplayed()
            }
            service.onStartCommand(stop,0,2);phase(OutdoorRecordingPhase.FINISHED)
            assertTrue(runtime.serviceAttached)
            assertNotNull(compose.repositoryFixture {runtime.store.metadata(id)})
            if(leaveDuringStop) {
                // Android can acknowledge destruction after the first UI wait expires.
                // The original confirmation must keep waiting, never erase an attached producer,
                // and finish automatically once that real owner finally detaches.
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11))
                assertTrue("The real producer is still attached before framework destruction",runtime.serviceAttached)
                assertNotNull("The trace must survive the entire late acknowledgement",compose.repositoryFixture {runtime.store.metadata(id)})
            }
            controller.destroy();destroyed=true
            compose.awaitOrDump("deleted outing returns the actual host to Explorer",20000) {
                // The existing VM/Main dispatcher polls the producer's volatile detach flag.
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(25))
                runtime.state.value.phase==OutdoorRecordingPhase.EMPTY &&
                    compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isEmpty()
            }
            if(leaveDuringStop) compose.onNodeWithText("Autre écran").performScrollTo().assertIsDisplayed()
            else {
                compose.onNodeWithTag("outdoor-map-screen").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("outdoor-sheet-handle").assertDoesNotExist()
            }
            assertFalse(runtime.serviceAttached)
            assertFalse(compose.repositoryFixture {runtime.store.ids().contains(id)})
            assertNull(compose.repositoryFixture {runtime.store.metadata(id)})
            assertNull(compose.repositoryFixture {runtime.store.loadRecording(id)})
            assertEquals(before,compose.repositoryFixture {vm.repo.backup().entries})
        } finally {if(!destroyed)controller.destroy()}
    }

    @Test fun theMapEntryOpensTheSameConsentAndCancellationNeverStartsGps() {
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(app.repo.current(),true)}
        compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{})}}
        if(compose.onAllNodesWithTag("outdoor-secondary").fetchSemanticsNodes().isEmpty())compose.onNodeWithTag("outdoor-more").performClick();compose.waitForIdle()
        compose.onNodeWithTag("outdoor-secondary").assertTextContains("Démarrer une sortie",substring=true).performClick()
        compose.onNodeWithTag("outing-start-title").assertTextEquals("Commencer la sortie")
        compose.onNodeWithTag("outing-start-record").assertIsNotEnabled()
        compose.onNodeWithTag("outing-start-cancel").performScrollTo().performClick()
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
        assertTrue(compose.repositoryFixture {app.repo.current().none {it.kind=="activity"}})
    }

}
