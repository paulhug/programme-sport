package com.programmesport.adaptive

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.OfflineCoverage
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import java.io.File
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Parcours conservé : relu tel quel, son roadbook le retrouve ; parcours retiré : son roadbook disparaît de l'appareil. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class OutdoorRoadbookRouteDeletionTest {
    private val route = RunningRoute("saved-synthetic-l", "Parcours conservé synthétique", GeoPoint(45.0, 6.0),
        OutdoorGuidanceChainTest.densify(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.0054, 6.0), GeoPoint(45.0054, 6.00762))), 1200.0, null, null, mode = RunMode.EASY, computedAt = 1)

    @Test fun aSavedRouteKeepsItsGeometryKeyAndDeletingItErasesItsRoadbook() {
        // Le dépôt local conserve le parcours en JSON (LocalStore.route) : la relecture garde la même clé de géométrie.
        val reread = Json { ignoreUnknownKeys = true }.let { it.decodeFromString(RunningRoute.serializer(), it.encodeToString(RunningRoute.serializer(), route)) }
        assertEquals(OfflineCoverage.geometryKey(route), OfflineCoverage.geometryKey(reread))

        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val seeded = OutdoorRoadbookStore(EncryptedOutingPersistence(File(app.noBackupFilesDir, "outdoor-roadbooks")) { key })
        seeded.save(route.id, Roadbook("rb", OfflineCoverage.geometryKey(route), OutdoorKind.HIKE,
            points = listOf(Roadbook.Point("pause", Roadbook.Role.PAUSE, "Pause", 45.0054, 6.0, pauseSeconds = 300))))
        assertNotNull(seeded.load(reread.id, OfflineCoverage.geometryKey(reread)))

        val vm = AppModel(app)
        vm.delete("route", route.id)
        val deadline = System.currentTimeMillis() + 10_000
        while (seeded.count() > 0 && System.currentTimeMillis() < deadline) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(50) }
        assertEquals("roadbook effacé avec le parcours", 0, seeded.count())
    }
}
