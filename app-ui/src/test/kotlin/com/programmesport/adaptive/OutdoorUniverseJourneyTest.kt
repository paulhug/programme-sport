package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertContentDescriptionEquals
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
import com.programmesport.OsmPlaces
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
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

    @Test fun failedDocumentWriteKeepsTheVisibleDraftAndAllowsAnExplicitRetry() {
        val root = Files.createTempDirectory("universe-failure").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val disk = EncryptedOutingPersistence(File(root, "u")) { key }
        var fail = true
        val failing = object : com.programmesport.outing.OutingPersistence by disk {
            override fun importAbsent(id: String, lines: List<String>) {
                if (fail) throw java.io.IOException("injected write failure")
                disk.importAbsent(id, lines)
            }
        }
        val store = OutdoorUniverseStore(failing)
        try {
            compose.setContent { MaterialTheme {
                OutdoorUniverseHost(emptyList(), emptyList(), emptyList(), { OfflineHint.ABSENT }, emptyList(), store, {}, {}, {})
            } }
            compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("Mon objectif conservé")
            compose.onNodeWithTag("ou-create").performScrollTo().performClick()
            compose.onNodeWithTag("ou-error").assertExists()
            compose.onNodeWithTag("ou-name").performScrollTo().assertExists()
            assertTrue(store.index().expeditions.isEmpty())
            fail = false
            compose.onNodeWithTag("ou-create").performScrollTo().performClick()
            assertEquals("Mon objectif conservé", store.index().expeditions.single().name)
        } finally { root.deleteRecursively() }
    }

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
        compose.onNodeWithTag("ou-backup").performScrollTo().performClick()
        compose.onNodeWithTag("ou-backup-export").assertExists()
        compose.onNodeWithTag("ou-backup-import").assertExists()
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("CampementSecretXYZ")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        compose.onNodeWithText("CampementSecretXYZ").assertExists()
        compose.onNodeWithTag("ou-no-activity").assertExists()
        compose.onNodeWithTag("ou-propose").performScrollTo().performClick()
        compose.onNodeWithTag("ou-proposal").assertExists()
        assertTrue(store.index().adventures.isEmpty())
        compose.onNodeWithTag("ou-edit-${store.index().expeditions.single().days.first().id}").performScrollTo().performClick()
        compose.onNodeWithTag("ou-provenance").performScrollTo().assertExists()
        compose.onNodeWithTag("ou-offline").assertExists()
        compose.onNodeWithTag("ou-status-INTERRUPTED").performScrollTo().performClick()
        compose.onNodeWithText("État : Interrompue").assertExists()
        compose.onNodeWithTag("ou-day-edit").performScrollTo().performClick()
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
        compose.onNodeWithTag("ou-terrain-sources").performScrollTo().performClick()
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
        compose.onNodeWithTag("ou-back").assertContentDescriptionEquals("Retour à la journée").performClick()
        compose.onNodeWithTag("ou-back").assertContentDescriptionEquals("Retour aux journées").performClick()
        val firstId = store.index().expeditions.single().days.first().id
        compose.onNodeWithTag("ou-later-$firstId").performScrollTo().performClick()
        assertEquals("jour-2", store.index().expeditions.single().days.first().routeId)
        compose.onNodeWithTag("ou-roadbook-open").performScrollTo().performClick()
        compose.onNodeWithTag("ou-roadbook").assertExists()
        compose.onNodeWithText("Cabane déclarée", substring = true).assertExists()
        compose.onNodeWithTag("ou-back").assertContentDescriptionEquals("Retour à l'expédition").performClick()
        compose.onNodeWithTag("ou-back").assertContentDescriptionEquals("Toutes les expéditions").performClick()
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
        compose.onNodeWithTag("ou-terrain-sources").performScrollTo().performClick()
        compose.onNodeWithTag("ou-terrain-explanation").assertExists()
        assertNull(store.index().expeditions.single().days.single().activityId)
    }

    @Test fun anExplicitOsmSearchAttachesAPlaceAndDoesNotRepeatTheRequest() {
        val root = Files.createTempDirectory("universe-osm").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
        val calls = AtomicInteger()
        val shown = AtomicReference<Pair<Double, Double>?>(null)
        val parsed = OsmPlaces.Parse(
            places = listOf(
                OsmPlaces.Place(
                    "Fontaine du test",
                    "WATER",
                    45.7914068,
                    6.9690922,
                    "© contributeurs OpenStreetMap, ODbL. Nœud reçu.",
                    "Potabilité inconnue.",
                    "Cartographié dans OpenStreetMap. La nature cartographiée ne rend pas l'eau potable à elle seule.",
                ),
            ),
            dropped = 0,
            licenceFr = "© contributeurs OpenStreetMap, ODbL. Lecture 2026-10-20.",
            noticeFr = "",
        )
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(
                    listOf(route("osm-jour", null)),
                    emptyList(),
                    emptyList(),
                    { OfflineHint.ABSENT },
                    emptyList(),
                    store,
                    {},
                    {},
                    {},
                    onSearchOsm = {
                        calls.incrementAndGet()
                        parsed
                    },
                    onShowPlace = { lat, lon -> shown.set(lat to lon) },
                )
            }
        }
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("LieuxPublics")
        compose.onNodeWithTag("ou-days").performScrollTo().performTextReplacement("1")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        val dayId = store.index().expeditions.single().days.single().id
        compose.onNodeWithTag("ou-edit-$dayId").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-consent").performScrollTo().assertExists()
        compose.onNodeWithTag("ou-route-osm-jour").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-search").performScrollTo().performClick()
        compose.onNodeWithText("Fontaine du test", substring = true).assertExists()
        compose.onNodeWithText("Potabilité inconnue.", substring = true).assertExists()
        compose.onNodeWithTag("ou-osm-source-0").assertExists()
        compose.onNodeWithTag("ou-osm-cached").assertExists()
        assertEquals(1, calls.get())
        compose.onNodeWithTag("ou-osm-search").assertDoesNotExist()
        compose.onNodeWithTag("ou-osm-filter-LODGING").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-empty").assertExists()
        compose.onNodeWithTag("ou-osm-filter-WATER").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-attach-0").performScrollTo().performClick()
        val stopId = store.index().expeditions.single().days.single().stops.single().id
        compose.onNodeWithTag("ou-stop-$stopId").assertExists()
        compose.onNodeWithTag("ou-osm-map-0").performScrollTo().performClick()
        assertEquals(45.7914068 to 6.9690922, shown.get())
        val disk = File(root, "u").walk().filter { it.isFile }.joinToString("") { String(it.readBytes(), Charsets.ISO_8859_1) }
        assertFalse(disk.contains("Fontaine du test"))
        assertFalse(disk.contains("45.7914068"))
        assertEquals(1, store.index().expeditions.single().osmLookups.size)
    }

    @Test fun aFailedOsmSearchDoesNotInventAPlaceAndTheAntimeridianSendsNothing() {
        val root = Files.createTempDirectory("universe-osm-fail").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(
                    listOf(route("osm-fail", null), seam()),
                    emptyList(),
                    emptyList(),
                    { OfflineHint.ABSENT },
                    emptyList(),
                    store,
                    {},
                    {},
                    {},
                    onSearchOsm = {
                        OsmPlaces.Parse(emptyList(), 0, OsmPlaces.LICENCE, OsmPlaces.FAILURE_FR, failed = true)
                    },
                )
            }
        }
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("EchecLieux")
        compose.onNodeWithTag("ou-days").performScrollTo().performTextReplacement("1")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        val dayId = store.index().expeditions.single().days.single().id
        compose.onNodeWithTag("ou-edit-$dayId").performScrollTo().performClick()
        compose.onNodeWithTag("ou-route-osm-fail").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-search").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-failure").assertExists()
        compose.onNodeWithText(OsmPlaces.FAILURE_FR, substring = true).assertExists()
        compose.onNodeWithTag("ou-osm-search").assertDoesNotExist()
        assertTrue(store.index().expeditions.single().osmLookups.single().places.isEmpty())
        compose.onNodeWithTag("ou-back").performClick()
        compose.onNodeWithTag("ou-edit-$dayId").performScrollTo().performClick()
        compose.onNodeWithTag("ou-route-choose").performScrollTo().performClick()
        compose.onNodeWithTag("ou-route-seam").performScrollTo().performClick()
        compose.onNodeWithTag("ou-osm-refused").performScrollTo().assertExists()
        compose.onNodeWithText("antiméridien", substring = true).assertExists()
        compose.onNodeWithTag("ou-osm-search").assertDoesNotExist()
    }

    @Test fun portraitPixelsAreOrientedBeforeTheExifOrientationIsRemoved() {
        val file=Files.createTempFile("synthetic-portrait-", ".jpg").toFile()
        try {
            val bitmap=Bitmap.createBitmap(12,6,Bitmap.Config.ARGB_8888)
            try {file.outputStream().use {assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG,90,it))}}
            finally {bitmap.recycle()}
            android.media.ExifInterface(file.absolutePath).apply {
                setAttribute(android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val copy=checkNotNull(OutdoorPhotoIntake.privateCopy(file.readBytes()))
            val bounds=android.graphics.BitmapFactory.Options().apply {inJustDecodeBounds=true}
            android.graphics.BitmapFactory.decodeByteArray(copy,0,copy.size,bounds)
            assertEquals(6,bounds.outWidth);assertEquals(12,bounds.outHeight)
        } finally {file.delete()}
    }

    @Test fun aChosenImageDoesNotKeepALocationMarker() {
        val bitmap = Bitmap.createBitmap(12, 6, Bitmap.Config.ARGB_8888)
        val base = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val poisoned = base + "GPSLatitude=48.858".toByteArray(Charsets.US_ASCII)
        val copy = checkNotNull(OutdoorPhotoIntake.privateCopy(poisoned))
        assertFalse(String(copy, Charsets.ISO_8859_1).contains("GPSLatitude"))
        assertNull(OutdoorPhotoIntake.privateCopy("pas une image".toByteArray()))
    }

    private fun seam(): RunningRoute {
        val points = listOf(GeoPoint(-43.73, 179.8), GeoPoint(-43.73, -179.8))
        val distance = RouteMath.distance(points[0], points[1])
        return RunningRoute(
            "seam",
            "seam",
            points.first(),
            points,
            distance,
            null,
            null,
            ascentM = null,
            mode = RunMode.TRAIL,
            computedAt = 1,
            travel = TravelMode.WALK,
            imported = true,
        )
    }

    private fun route(id: String, elevation: Int?): RunningRoute {
        val points = (0 until 8).map { index -> GeoPoint(45.0 + index * 0.001, 6.0, elevation?.plus(index * 30)?.toDouble()) }
        val distance = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        return RunningRoute(id, id, points.first(), points, distance, null, 3600, ascentM = elevation?.toDouble(), mode = RunMode.TRAIL, computedAt = 1, travel = TravelMode.WALK, notes = listOf("Durée indicative de marche : base indicative de 4 km/h."))
    }
}
