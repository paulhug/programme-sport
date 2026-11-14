package com.programmesport.adaptive

import android.app.Instrumentation
import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.ByteArrayOutputStream
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SecurityAudit027IntegrationTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = createAndroidComposeRule<MainActivity>()

    /** Voir UiJourneyTest.openFromMore : « Carte » n'est plus un onglet depuis la 0.34. */
    private fun openSurface(id: String) {
        compose.openProductDestination(id)
        if (id == "routes") openOutdoorPlannerForTest(compose)
    }

    @Test fun aLargeGpxExportDoesNotPutTheWholeTrackInAndroidSavedState() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val points = List(20000) { GeoPoint(50.123456789 + it * 0.000001, 3.123456789) }
        val route = RunningRoute(id="large", name="Trace de test", origin=points.first(), points=points, distanceM=2224.0,
            requestedDistanceM=null, durationEstimateSeconds=null, mode=RunMode.EASY, source="GPX", computedAt=1800000000000L,
            segments = listOf(points), imported = true, closed = false)
        assertTrue(RouteMath.valid(route))
        compose.runOnIdle { vm.routeController.showImported(listOf(route)) }
        openSurface("routes")
        compose.onNodeWithText("Exporter le tracé GPX").performScrollTo().performClick()
        val state = Bundle()
        compose.runOnIdle { Instrumentation().callActivityOnSaveInstanceState(compose.activity, state) }
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(state)
            println("audit_saved_state_bytes=" + parcel.dataSize())
            assertTrue("État Android surdimensionné : ${parcel.dataSize()} octets", parcel.dataSize() < 256 * 1024)
        } finally { parcel.recycle() }
        compose.activityRule.scenario.recreate()
        assertSame(vm, ViewModelProvider(compose.activity)[AppModel::class.java])
        val uri = Uri.parse("content://audit/gpx")
        val output = ByteArrayOutputStream()
        shadowOf(compose.activity.application.contentResolver).registerOutputStream(uri, output)
        compose.runOnIdle { vm.prepareRouteExport(route); vm.exportPreparedRoute(uri) }  // the screen now exports through its own owner
        compose.waitUntil(20000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            !vm.busy.value
        }
        assertEquals(points, GpxImport.parse(output.toByteArray(), 1800000000000L).single().points)
        compose.runOnIdle {
            vm.prepareRouteExport(route)
            vm.exportPreparedRoute(null)
            vm.exportPreparedRoute(uri)
        }
        assertTrue(vm.message.value.orEmpty().contains("Recommence l"))
    }

    @Test fun exportPreparationClearsTheCallerPasswordArray() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val password = "Une phrase longue pour ce test".toCharArray()
        compose.runOnIdle { vm.prepareBackupExport(password) }
        assertTrue(password.all { it == '\u0000' })
        compose.runOnIdle { vm.cancelBackupExport() }
    }

    @Test fun impossibleJournalDatesAreRejectedInsteadOfSilentlyChanged() {
        for (text in listOf("2026-02-31 12:00", "2025-02-29 12:00", "2026-09-17 24:00"))
            assertTrue(text, runCatching { parseDate(text) }.isFailure)
        assertEquals("2028-02-29 12:00", inputDate(parseDate("2028-02-29 12:00")))
    }

    @Test fun malformedBackupDoesNotReplaceExistingJournalAndValidBackupStillRestores() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        // A malformed restore must leave the entire journal byte-for-byte unchanged.
        // Finish the real automatic Today references and leave their producer before
        // taking that snapshot; do not filter editorial entries out of the oracle.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("les références Today engagées avant la fixture de restauration") {
            compose.onAllNodesWithTag("today-epigraph").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        openSurface("settings")
        restoreOwner.attach((compose.activity.application as TestSportApplication).fixtureJournalDatabase)
        compose.repositoryFixture {
            val a = Activity("existing", "walk", 1800000000000L, "UTC", duration=60, sources=emptyList())
            vm.repo.put("activity", a.id, Codec.json.encodeToString(a))
            val before = vm.repo.backup()
            val invalid = Entry("bad", "settings", "settings", a.at, Long.MAX_VALUE, "UTC",
                Codec.json.encodeToString(Settings(easyPace=Int.MAX_VALUE)))
            try {
                vm.repo.restore(Backup(Versions.DB, a.at, listOf(invalid)))
                fail("La restauration malformée doit être refusée")
            } catch (refused: IllegalArgumentException) { assertNotEquals("AUTOMATIC_BACKUP_OWNER_UNAVAILABLE",refused.message) }
            assertEquals(before.entries, vm.repo.backup().entries)
            val restoreReceipt=vm.repo.restore(before)
            assertAuthenticatedRestore(vm.repo,restoreReceipt,before.entries,before.entries)
            assertEquals(before.entries, vm.repo.backup().entries)
        }
    }
}
