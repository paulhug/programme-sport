package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
import com.programmesport.experience.outdoor.DayRole
import com.programmesport.experience.outdoor.DayStatus
import com.programmesport.experience.outdoor.Expedition2027
import com.programmesport.experience.outdoor.ExpeditionKind
import com.programmesport.experience.outdoor.ExpeditionResult
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import com.programmesport.experience.outdoor.StopKind
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures SYNTHÉTIQUES de l'univers Outdoor (Robolectric, pas un téléphone ni un GPU). Données de banc : aucune
 * personne réelle. Le nom du dossier vient de `-Pcapture.out` (par défaut `build/screenshots/outdoor`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class OutdoorUniverseCaptureTest {
    @get:Rule val compose = createComposeRule()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/outdoor")

    private fun capture(name: String) {
        out.mkdirs()
        File(out, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun route(id: String, name: String, base: Double, elevation: Int?): RunningRoute {
        val points = (0 until 24).map { i -> GeoPoint(45.0 + base + i * 0.0012, 6.0 + kotlin.math.sin(i / 3.0) * 0.002, elevation?.plus((kotlin.math.sin(i / 4.0) * 120 + i * 18).toInt())?.toDouble()) }
        val distance = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        return RunningRoute(id, name, points.first(), points, distance, null, 9000, ascentM = elevation?.let { 420.0 }, mode = RunMode.TRAIL, computedAt = 1,
            travel = TravelMode.WALK, notes = listOf("Durée indicative de marche : base indicative de 4 km/h."))
    }

    private val routes = listOf(route("r1", "Lac de la Fenêtre", 0.0, 1400), route("r2", "Col des Trois Lacs", 0.04, 1600), route("r3", "Descente vers le hameau", 0.08, null))
    private val activity = Activity("outdoor-trace-9", "hike", 1_790_000_000_000, "Europe/Paris", duration = 5400, distanceM = 9400.0,
        sources = listOf(Source(Origin.MEASURED, OutdoorJournal.SOURCE, "outdoor:trace-9", 1_790_000_000_000)),
        notes = "Montée au lac", rawObservationIds = setOf("outdoor:trace-9"), reviewState = ReviewState.VERIFIED, effortContinuity = EffortContinuity.CONTINUOUS)

    /** Grilles SYNTHÉTIQUES du banc (une colline, quelques trous laissés vides) : pour voir le maillage, pas une donnée. */
    private val grids = routes.filter { it.id != "r3" }.associate { r ->
        val probes = com.programmesport.experience.outdoor.AltitudeCorridor2027.probes(r)
        r.id to com.programmesport.experience.outdoor.AltitudeCorridor2027.grid(r.id, com.programmesport.experience.outdoor.AltitudeCorridor2027.stamp(r), probes,
            probes.mapIndexed { i, p -> if (i % 17 == 5) null else 1400.0 + p.alongM * 0.12 + kotlin.math.sin(p.offsetM / 60.0) * 40 + kotlin.math.cos(p.alongM / 400.0) * 60 }, 1)
    }

    private fun seeded(store: OutdoorUniverseStore): String {
        var exp = (Expedition2027.create("Tour des lacs", ExpeditionKind.TREK, 4, 1) as ExpeditionResult.Ok).expedition
        fun ok(r: ExpeditionResult) { exp = (r as ExpeditionResult.Ok).expedition }
        val d = exp.days.map { it.id }
        ok(Expedition2027.attachRoute(exp, d[0], "r1", 2)); ok(Expedition2027.attachRoute(exp, d[1], "r2", 2)); ok(Expedition2027.attachRoute(exp, d[3], "r3", 2))
        ok(Expedition2027.retitleDay(exp, d[0], "Vers le lac", 3)); ok(Expedition2027.retitleDay(exp, d[1], "Le col", 3)); ok(Expedition2027.retitleDay(exp, d[2], "Repos au refuge", 3))
        ok(Expedition2027.setRole(exp, d[2], DayRole.REST, 3)); ok(Expedition2027.setStatus(exp, d[0], DayStatus.DONE, 4)); ok(Expedition2027.setStatus(exp, d[1], DayStatus.STARTED, 4))
        ok(Expedition2027.setDate(exp, d[0], "2027-07-12", 4)); ok(Expedition2027.setDate(exp, d[1], "2027-07-13", 4))
        ok(Expedition2027.addStop(exp, d[1], StopKind.WATER, "Source du vallon", "", 5, 45.05, 6.0, "Position choisie sur la carte"))
        ok(Expedition2027.addStop(exp, d[1], StopKind.LODGING, "Refuge des Lacs", "", 5))
        ok(Expedition2027.addGear(exp, com.programmesport.experience.outdoor.GearSlot.SLEEP, "Sac de couchage", 6))
        ok(Expedition2027.addGear(exp, com.programmesport.experience.outdoor.GearSlot.WATER, "Filtre à eau", 6))
        ok(Expedition2027.toggleGear(exp, exp.gear.first().id, 7))
        store.saveExpedition(exp)
        return exp.id
    }

    private fun host(dark: Boolean, store: OutdoorUniverseStore, empty: Boolean = false) {
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                OutdoorUniverseHost(if (empty) emptyList() else routes, if (empty) emptyList() else listOf(activity),
                    if (empty) emptyList() else listOf(TraceChoice("trace-9", "Montée au lac")), { if (it == "r1") OfflineHint.CURRENT else OfflineHint.ABSENT },
                    emptyList(), store, {}, {}, {}, altitude = { id -> grids[id] }, loadTraceLines = { listOf((0 until 30).map { i -> GeoPoint(45.0 + i * 0.001, 6.0 + kotlin.math.cos(i / 5.0) * 0.002) }) })
            }
        }
        compose.waitForIdle()
    }

    private fun store(): OutdoorUniverseStore {
        val root = Files.createTempDirectory("universe-capture").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return OutdoorUniverseStore(EncryptedOutingPersistence(File(root, "u")) { key })
    }

    private fun tour(prefix: String, dark: Boolean) {
        val store = store()
        val id = seeded(store)
        host(dark, store)
        capture("$prefix-01-accueil")
        compose.onNodeWithTag("ou-open-$id").performScrollTo().performClick(); compose.waitForIdle()
        capture("$prefix-02-expedition")
        val day = store.index().expeditions.single().days[1].id
        compose.onNodeWithTag("ou-edit-$day").performScrollTo().performClick(); compose.waitForIdle()
        capture("$prefix-03-journee")
        compose.onNodeWithTag("ou-day-terrain").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithTag("ou-show-3d").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithTag("ou-host").performTouchInput { swipeUp() }
        compose.onNodeWithTag("ou-terrain-canvas").performScrollTo(); compose.waitForIdle()
        capture("$prefix-04-relief")
    }

    @Test fun lightTour() = tour("clair", false)
    @Test fun darkTour() = tour("sombre", true)
    @Test @Config(fontScale = 2f) fun largeTextTour() = tour("grand", false)

    @Test fun journalAndAdventure() {
        val store = store(); seeded(store); host(false, store)
        compose.onNodeWithTag("ou-journal").performScrollTo().performClick(); compose.waitForIdle()
        capture("carnet-01-chronologie")
        compose.onNodeWithTag("ou-lived-outdoor-trace-9").performScrollTo().performClick(); compose.waitForIdle()
        capture("carnet-02-aventure")
    }

    @Test fun writeError() {
        val root = Files.createTempDirectory("universe-capture-fail").toFile()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val disk = EncryptedOutingPersistence(File(root, "u")) { key }
        val failing = object : com.programmesport.outing.OutingPersistence by disk {
            override fun importAbsent(id: String, lines: List<String>) = throw java.io.IOException("panne de banc")
        }
        host(false, OutdoorUniverseStore(failing), empty = true)
        compose.onNodeWithTag("ou-name").performScrollTo().performTextInput("Traversée du massif")
        compose.onNodeWithTag("ou-create").performScrollTo().performClick()
        compose.onNodeWithTag("ou-error").performScrollTo()
        capture("erreur-01-ecriture")
    }

    @Test fun emptyUniverse() {
        host(false, store(), empty = true)
        capture("vide-01-accueil")
    }
}
