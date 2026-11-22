package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import android.Manifest
import android.os.Looper
import android.location.LocationManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", fontScale = 2f, application = RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RunningOpponentJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createComposeRule()
    private fun prepareAndStart(reference:Boolean) {
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val runtime=app.outdoorRecording
        var previousId:String?=null
        compose.repositoryFixture {
            app.repo.reset()
            if(reference) {
                var at=app.recordingNow().minusSeconds(200)
                val previous=OutdoorRecordingRuntime(runtime.store) { at }
                previous.start(OutdoorKind.RUN,"SYNTHETIC référence",null,null,true,true)
                repeat(21) { n ->
                    val p=RouteMath.destination(GeoPoint(48.0,2.0),n*10.0,90.0)
                    previous.accept(p.lat,p.lon,at,3.0,50.0)
                    at=at.plusSeconds(5)
                }
                previous.finish()
                previousId=previous.state.value.metadata!!.id
                runtime.refresh()
            }
        }
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        var started=0
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutdoorRecordingPanel(runtime,null,{},onRecordStarted={started++})
            }
        } }
        fun tap(tag:String) {
            val node=compose.onNodeWithTag(tag)
            if(!node.isDisplayed())node.performScrollTo()
            node.assertIsEnabled().performClick()
        }
        fun choose(text:String)=compose.onNodeWithText(text).performScrollTo().performClick()
        if(reference) choose("Préparer une autre sortie")
        tap("recording-start");tap("outing-start-kind-run")
        if(reference) {
            choose("Performance précédente")
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("opponent-preparation-reference-$previousId").fetchSemanticsNodes().isNotEmpty() }
            tap("opponent-preparation-reference-$previousId")
        } else {
            choose("Cible chronométrique")
            compose.onNodeWithTag("outing-start-record").assertIsNotEnabled()
            compose.onNodeWithText("Objectif de distance (mètres)").performScrollTo().performTextInput("1000")
            compose.onNodeWithText("Objectif de temps (minutes)").performScrollTo().performTextInput("8")
        }
        assertEquals(if(reference) OutdoorRecordingPhase.FINISHED else OutdoorRecordingPhase.EMPTY,runtime.state.value.phase)
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(compose.repositoryFixture { app.repo.current().none { it.kind==RunningOpponentEngine.KIND } })
        tap("outing-start-cancel")
        assertEquals(0,started)
        tap("recording-start");tap("outing-start-kind-run")
        tap("outing-start-record")
        val intent=checkNotNull(shadowOf(app).nextStartedService)
        assertEquals(OutdoorRecordingService.START,intent.action)
        val control=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            control.get().onStartCommand(intent,0,1)
            compose.waitUntil(20_000) { pumpDueMainTask();started==1 }
            val id=runtime.state.value.metadata!!.id
            val selected=compose.repositoryFixture {
                Snapshot(app.repo.current(),true).values<RunningOpponent>(RunningOpponentEngine.KIND).single()
            }
            assertEquals(id,selected.recordingId)
            if(reference) assertEquals(previousId,selected.referenceId)
            else { assertEquals(1000.0,selected.distanceM!!,0.0);assertEquals(480,selected.targetSeconds) }
            tap("recording-stop");tap("recording-confirm")
            control.get().onStartCommand(checkNotNull(shadowOf(app).nextStartedService),0,2)
            compose.waitUntil(20_000) { pumpDueMainTask();runtime.state.value.phase==OutdoorRecordingPhase.FINISHED }
            assertEquals(1,started)
            assertTrue(compose.repositoryFixture { Snapshot(app.repo.current(),true).activities.isEmpty() })
        } finally { control.destroy();shadowOf(Looper.getMainLooper()).idle() }
    }
    @Test fun prepareATargetCancelThenStartTheExistingRecorderWithNoPreparationTimeCounted() = prepareAndStart(false)
    @Test fun prepareAPreviousTraceBeforeStartingAndKeepItBoundToTheNewRecording() = prepareAndStart(true)

    @Test fun chooseCorrectRestoreAndRemoveATargetWithoutCreatingAPerformance() {
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        var at = Instant.ofEpochMilli(System.currentTimeMillis() - 100_000)
        val runtime = OutdoorRecordingRuntime(app.outdoorRecording.store) { at }
        compose.repositoryFixture {
            app.repo.reset()
            runtime.start(OutdoorKind.RUN, "SYNTHETIC course", null, null, true, true)
            val origin = GeoPoint(48.0, 2.0)
            repeat(21) { n ->
                val p = RouteMath.destination(origin, n * 10.0, 90.0)
                runtime.accept(p.lat, p.lon, at, 3.0, 50.0)
                at = at.plusSeconds(5)
            }
            runtime.finish()
        }
        val id = runtime.state.value.metadata!!.id
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { RunningOpponentPanel(runtime) } } }
        fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
        assertTrue(compose.onAllNodesWithText("Choisir l’adversaire").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("running-opponent-choose").performScrollTo().performClick()
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Distance : 100 à 100 000 m",substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.repositoryFixture { app.repo.current().none { it.kind==RunningOpponentEngine.KIND } })
        compose.onNodeWithText("Distance cible (mètres)").performScrollTo().performTextInput("1000")
        compose.onNodeWithText("Temps cible (minutes)").performScrollTo().performTextInput("8")
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.repositoryFixture { app.repo.current().any { it.kind == RunningOpponentEngine.KIND } } }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("running-opponent-reading").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Modifier l’adversaire").assertExists()
        compose.onNodeWithTag("running-opponent-choose").performScrollTo().performClick()
        compose.onNodeWithText("Distance cible (mètres)").assertTextContains("1000",substring=true)
        compose.onNodeWithText("Temps cible (minutes)").performScrollTo().performTextReplacement("9")
        compose.onNodeWithTag("running-opponent-target").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.repositoryFixture {
                Snapshot(app.repo.current(),true).values<RunningOpponent>(RunningOpponentEngine.KIND).singleOrNull()?.targetSeconds==540
            }
        }
        compose.repositoryFixture {
            val before = Snapshot(app.repo.current(), true)
            assertTrue(before.activities.isEmpty())
            val intent = before.values<RunningOpponent>(RunningOpponentEngine.KIND).single()
            assertEquals(id, intent.recordingId)
            assertEquals(540,intent.targetSeconds)
            val backup = Journal.inspect(Codec.json.encodeToString(app.repo.backup()))
            app.repo.reset()
            restoreOwner.attach(app.fixtureJournalDatabase)
            val firstRestore=app.repo.restore(backup)
            assertAuthenticatedRestore(app.repo,firstRestore,backup.entries,emptyList())
            val secondRestore=app.repo.restore(backup)
            assertAuthenticatedRestore(app.repo,secondRestore,backup.entries,backup.entries)
            assertEquals(2,app.repo.automaticJournalBackups().size)
            assertEquals(listOf(intent), Snapshot(app.repo.current(), true).values<RunningOpponent>(RunningOpponentEngine.KIND))
        }
        click("Retirer l’adversaire")
        compose.waitUntil(20_000) { compose.repositoryFixture { app.repo.current().none { it.kind == RunningOpponentEngine.KIND } } }
        assertNotNull(runtime.store.loadRecording(id))
        assertTrue(compose.repositoryFixture { Snapshot(app.repo.current(), true).activities.isEmpty() })
    }
}
