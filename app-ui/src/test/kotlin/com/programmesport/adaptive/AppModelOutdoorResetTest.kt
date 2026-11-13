package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.outing.OutdoorKind
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real AppModel reset and a real persisted Outdoor resume snapshot, not an encrypted-disk or GPS claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class,
    shadows=[ShadowResetHealthArchivePurge::class,ShadowResetOfflineMapPurge::class])
class AppModelOutdoorResetTest {
    @get:Rule val compose=createComposeRule()

    @Test fun resetThatReportsLocalErasureAlsoRemovesTheOutdoorSnapshotAndRetainedRoadbook() {
        compose.setContent {Text("SYNTHETIC Outdoor erasure boundary")}
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val model=AppModel(app)
        val owner=ViewModelStore().apply {put("SYNTHETIC-outdoor-reset",model)}
        try {
            compose.awaitOrDump("SYNTHETIC reset journal loaded") {model.state.value.loaded&&!model.busy.value}
            val route=RunningRoute("SYNTHETIC-reset-route","SYNTHETIC retained name",GeoPoint(45.0,6.0),
                listOf(GeoPoint(45.0,6.0),GeoPoint(45.001,6.0)),111.0,null,null,mode=RunMode.EASY,computedAt=1)
            val guidance=app.outdoorGuidance
            assertTrue(guidance.open(route,OutdoorKind.WALK,announce=false))
            val snapshot=File(app.noBackupFilesDir,"outdoor-guidance/resume.json")
            assertTrue(snapshot.isFile)
            assertNotNull(guidance.roadbook)
            val before=snapshot.readBytes()
            assertTrue(before.isNotEmpty())
            compose.runOnIdle {model.reset()}
            compose.awaitOrDump("SYNTHETIC full reset completed") {!model.busy.value&&model.dataEpoch.value==1L}
            assertTrue(compose.repositoryFixture {model.repo.current()}.isEmpty())
            assertFalse("Reset completed but a persisted Outdoor snapshot remains",snapshot.exists())
            assertNull("The retained roadbook still carries personal route geometry",guidance.roadbook)
            assertEquals(OutdoorGuidanceView(),guidance.state.value)
        } finally {compose.runOnIdle {owner.clear()}}
    }
}
