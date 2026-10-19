package com.programmesport.adaptive

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/** Vrai ContentResolver et vrais fichiers temporaires, aucune permission ajoutée ni Activity créée. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LongGpxSafJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private class Files : ContentProvider() {
        val authority = "synthetic.long-gpx." + java.util.UUID.randomUUID()
        var opens = 0
        fun uri(index: Int) = Uri.parse("content://$authority/part-$index.gpx")
        fun file(index: Int) = File(context!!.cacheDir, "$authority-$index.gpx")
        fun install() {
            attachInfo(ApplicationProvider.getApplicationContext(), android.content.pm.ProviderInfo().apply { this.authority = this@Files.authority })
            ShadowContentResolver.registerProviderInternal(authority, this)
        }
        override fun onCreate() = true
        override fun getType(uri: Uri) = "application/gpx+xml"
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            opens++
            val index = uri.lastPathSegment!!.removePrefix("part-").removeSuffix(".gpx").toInt()
            return ParcelFileDescriptor.open(file(index), ParcelFileDescriptor.parseMode(mode))
        }
    }

    private fun route(): RunningRoute {
        val a = List(20_001) { i -> GeoPoint(45.0, 6.0 + i * 0.00001) }
        val b = listOf(GeoPoint(46.0, 7.0), GeoPoint(46.001, 7.001))
        return requireNotNull(LongGpx.plannedRoute(listOf(a, emptyList(), b), "Synthétique", TravelMode.WALK, 0))
    }

    @Test fun twoSafFilesRestoreAllSegmentsWithoutCreatingJournalFactsAndRejectAMissingPart() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        val before = compose.repositoryFixture { vm.repo.current() }
        val files = Files().also { it.install() }
        val expected = route()
        var session: LongGpx.Session? = null
        compose.runOnIdle { session = vm.beginLongExport(expected) }
        assertEquals(2, session!!.bytes.size)
        repeat(2) { index ->
            var ended = false
            compose.waitUntil(15_000) { pumpDueMainTask(); !vm.busy.value }
            compose.runOnIdle { vm.writeLongPart(files.uri(index)) { _, next ->
                if (index == 0) assertEquals(session!!.names[1], next) else assertNull(next)
                ended = true
            } }
            compose.waitUntil(15_000) { pumpDueMainTask(); ended }
        }
        assertFalse(vm.hasPendingLongExport())
        compose.runOnIdle { vm.importLongParts(listOf(files.uri(1), files.uri(0)), TravelMode.WALK) }
        compose.waitUntil(15_000) { pumpDueMainTask(); !vm.routeController.state.value.loading && vm.routeController.state.value.selected != null }
        val restored = vm.routeController.state.value.selected!!
        assertEquals(expected.segments, restored.segments)
        assertEquals(TravelMode.WALK, restored.travel)
        assertTrue(restored.imported)
        assertNull(restored.durationEstimateSeconds)
        compose.runOnIdle { vm.importLongParts(listOf(files.uri(0)), TravelMode.WALK) }
        compose.waitUntil(15_000) { pumpDueMainTask(); !vm.routeController.state.value.loading && vm.routeController.state.value.error != null }
        assertNull(vm.routeController.state.value.selected)
        val after = compose.repositoryFixture { vm.repo.current() }
        val ambient = setOf("editorial_shown", "editorial_favorite")
        assertEquals(before.filter { it.kind !in ambient }, after.filter { it.kind !in ambient })
        assertTrue(Snapshot(after, true).emptyExceptTodayEditorial)
    }

    @Test fun cancellationNeverReportsACompleteExportOrOpensAnotherFile() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val files = Files().also { it.install() }
        compose.runOnIdle {
            vm.beginLongExport(route())
            assertTrue(vm.cancelLongExport().contains("aucune partie enregistrée"))
            assertFalse(vm.hasPendingLongExport())
            vm.writeLongPart(files.uri(0)) { notice, next ->
                assertEquals("Aucun export en cours.", notice)
                assertNull(next)
            }
        }
        assertEquals(0, files.opens)
    }
}
