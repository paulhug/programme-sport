package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.Activity
import com.programmesport.EffortContinuity
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.Origin
import com.programmesport.OutdoorJournal
import com.programmesport.ReviewState
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.Source
import com.programmesport.TravelMode
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Parcours Robolectric de l'univers Outdoor. Pas un téléphone, pas un GPU, pas un Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorUniverseJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fiveDaysStaySharedAcrossTheRoadbookTheReliefAndTheNotebook() {
        val root = Files.createTempDirectory("universe-ui").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
        val routes = (1..5).map { index -> route("jour-$index", if (index == 1) 900 else null) }
        val activity = Activity(
            "outdoor-trace-9", "hike", 1_700_000_000_000, "Europe/Paris", duration = 1200, distanceM = 3000.0,
            sources = listOf(Source(Origin.MEASURED, OutdoorJournal.SOURCE, "outdoor:trace-9", 1_700_000_000_000)),
            notes = "Sortie du col", rawObservationIds = setOf("outdoor:trace-9"), reviewState = ReviewState.VERIFIED,
            effortContinuity = EffortContinuity.CONTINUOUS,
        )
        var classic: String? = null
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(
                    routes, listOf(activity), listOf(TraceChoice("trace-9", "Sortie du col")),
                    { OfflineHint.ABSENT }, emptyList(), store, {}, {}, { classic = it },
                    loadTraceLines = { emptyList() },
                )
            }
        }
        compose.onNodeWithTag("ou-backup-export").assertExists()
        compose.onNodeWithTag("ou-backup-import").assertExists()
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("CampementSecretXYZ")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        compose.onNodeWithText("CampementSecretXYZ").assertExists()
        compose.onNodeWithTag("ou-no-activity").assertExists()
        compose.onNodeWithTag("ou-propose").performScrollTo().performClick()
        compose.onNodeWithTag("ou-proposal").assertExists()
        assertTrue(store.index().adventures.isEmpty())
        compose.onAllNodesWithText("Ouvrir")[0].performScrollTo().performClick()
        compose.onNodeWithTag("ou-provenance").performScrollTo().assertExists()
        compose.onNodeWithTag("ou-offline").assertExists()
        compose.onNodeWithTag("ou-status-INTERRUPTED").performScrollTo().performClick()
        compose.onNodeWithText("État : Interrompue").assertExists()
        compose.onNodeWithTag("ou-day-date").performScrollTo().performTextInput("2027-06-12")
        compose.onNodeWithTag("ou-save-date").performScrollTo().performClick()
        compose.onNodeWithTag("ou-day-date-shown").assertExists()
        compose.onNodeWithTag("ou-stop-name").performScrollTo().performTextInput("Cabane déclarée")
        compose.onNodeWithTag("ou-stop-kind-BIVOUAC").performScrollTo().performClick()
        compose.onNodeWithTag("ou-add-stop").performScrollTo().performClick()
        compose.onNodeWithText("Bivouac : Cabane déclarée").assertExists()
        compose.onNodeWithTag("ou-classic-map").performScrollTo().performClick()
        assertEquals("jour-1", classic)
        compose.onNodeWithTag("ou-day-terrain").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-explanation").assertExists()
        compose.onNodeWithTag("ou-plan-canvas").assertExists()
        compose.onNodeWithTag("ou-show-3d").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("ou-view-mode").assertTextEquals("Vue en relief")
        compose.onNodeWithTag("ou-terrain-canvas").assertExists()
        val before = compose.onNodeWithTag("ou-yaw").fetchSemanticsNode()
        compose.onNodeWithTag("ou-yaw-right").performScrollTo().performClick()
        val after = compose.onNodeWithTag("ou-yaw").fetchSemanticsNode()
        assertFalse(before.config.get(androidx.compose.ui.semantics.SemanticsProperties.Text).toString() == after.config.get(androidx.compose.ui.semantics.SemanticsProperties.Text).toString())
        compose.onNodeWithTag("ou-show-2d").performScrollTo().performClick()
        compose.onNodeWithTag("ou-plan-canvas").assertExists()
        compose.onNodeWithText("Retour").performScrollTo().performClick()
        compose.onNodeWithText("Retour aux journées").performScrollTo().performClick()
        val firstId = store.index().expeditions.single().days.first().id
        compose.onNodeWithTag("ou-later-$firstId").performScrollTo().performClick()
        assertEquals("jour-2", store.index().expeditions.single().days.first().routeId)
        compose.onNodeWithTag("ou-roadbook-open").performScrollTo().performClick()
        compose.onNodeWithTag("ou-roadbook").assertExists()
        compose.onNodeWithText("Cabane déclarée", substring = true).assertExists()
        compose.onNodeWithText("Retour à l'expédition").performScrollTo().performClick()
        compose.onNodeWithText("Toutes les expéditions").performScrollTo().performClick()
        compose.onNodeWithTag("ou-journal").performScrollTo().performClick()
        compose.onNodeWithTag("ou-planned").assertExists()
        compose.onNodeWithTag("ou-lived-outdoor-trace-9").performScrollTo().performClick()
        compose.onNodeWithTag("ou-adventure-title").assertExists()
        compose.onNodeWithTag("ou-adventure-message").assertExists()
        compose.onNodeWithTag("ou-note-draft").performScrollTo().performTextInput("Barrière observée")
        compose.onNodeWithTag("ou-add-note").performScrollTo().performClick()
        compose.onNodeWithText("Barrière observée").assertExists()
        val noteId = store.index().adventures.single().notes.single().id
        compose.onNodeWithTag("ou-delete-note-$noteId").performScrollTo().performClick()
        compose.onNodeWithText("Barrière observée").assertDoesNotExist()
        compose.onNodeWithTag("ou-adventure-title").assertExists()
        assertEquals("outdoor-trace-9", store.index().adventures.single().activityId)
        assertEquals("trace-9", store.index().adventures.single().traceId)
        val disk = File(root, "u").walk().filter { it.isFile }.joinToString("") { String(it.readBytes(), Charsets.ISO_8859_1) }
        assertFalse(disk.contains("CampementSecretXYZ"))
        assertFalse(disk.contains("Barrière"))
    }

    @Test fun withoutReliefThePlanStaysUsableAndTheThirdDimensionStaysClosed() {
        val root = Files.createTempDirectory("universe-flat").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(listOf(route("plat", null)), emptyList(), emptyList(), { OfflineHint.ABSENT }, emptyList(), store, {}, {}, {})
            }
        }
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("Plat")
        compose.onNodeWithTag("ou-days").performScrollTo().performTextReplacement("1")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-open").performScrollTo().performClick()
        compose.onNodeWithTag("ou-show-3d").assertIsNotEnabled()
        compose.onNodeWithTag("ou-plan-canvas").assertExists()
        compose.onNodeWithTag("ou-terrain-explanation").assertExists()
        assertNull(store.index().expeditions.single().days.single().activityId)
    }

    @Test fun aChosenImageDoesNotKeepALocationMarker() {
        val bitmap = Bitmap.createBitmap(12, 6, Bitmap.Config.ARGB_8888)
        val base = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val poisoned = base + "GPSLatitude=48.858".toByteArray(Charsets.US_ASCII)
        val copy = checkNotNull(OutdoorPhotoIntake.privateCopy(poisoned))
        assertFalse(String(copy, Charsets.ISO_8859_1).contains("GPSLatitude"))
        assertNull(OutdoorPhotoIntake.privateCopy("pas une image".toByteArray()))
    }

    private fun route(id: String, elevation: Int?): RunningRoute {
        val points = (0 until 8).map { index -> GeoPoint(45.0 + index * 0.001, 6.0, elevation?.plus(index * 30)?.toDouble()) }
        val distance = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        return RunningRoute(id, id, points.first(), points, distance, null, 3600, ascentM = elevation?.toDouble(), mode = RunMode.TRAIL, computedAt = 1, travel = TravelMode.WALK, notes = listOf("Durée indicative de marche : base indicative de 4 km/h."))
    }
}
