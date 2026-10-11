@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.outdoor.*
import com.programmesport.map.RouteIndex
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Outdoor 2027 — DÉMONSTRATION sur une géométrie et un terrain SYNTHÉTIQUES (aucune position réelle,
 * aucun appel réseau). La carte native de la plateforme n'est pas rendue ici : la fiche du parcours,
 * le profil avec son ruban de praticabilité, les passages, la préparation, puis la sortie.
 */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val zone = ZoneId.of("Europe/Paris")
    val now = ZonedDateTime.of(LocalDate.of(2026, 10, 11), LocalTime.of(15, 40), zone).toInstant()
    // Une traversée de 8 km : route, chemin, sentier avec gué, portail, montée raide, descente vers le lac.
    val pts = (0..160).map { k ->
        val t = k / 160.0
        GeoPoint(44.65 + t * 0.045 + 0.006 * sin(t * PI * 3), 6.78 + t * 0.06 + 0.004 * cos(t * PI * 2),
            1650 + 260 * sin(t * PI * 1.1) + 70 * sin(t * PI * 5) - 120 * t)
    }
    val bare = RunningRoute("demo", "Traversée du lac Sainte-Anne (démonstration)", pts.first(), pts, 0.0, null, 9600, mode = RunMode.TRAIL,
        computedAt = 1_790_000_000_000, travel = TravelMode.WALK, closed = false, shape = RouteShape.POINT_TO_POINT, trailShare = .58)
    val length = RouteIndex(bare).lengthM
    val route = bare.copy(distanceM = length, terrain = listOf(
        RouteTerrain("Route à 1 chaussée", length * .14),
        RouteTerrain("Chemin", length * .22, surface = "gravel"),
        RouteTerrain("Sentier", length * .18),
        RouteTerrain("Sentier", length * .05, ford = "yes"),
        RouteTerrain("Sentier", length * .16, barrier = "gate"),
        RouteTerrain("Chemin", length * .10, access = "Restreint aux ayants droit"),
        RouteTerrain("Sentier", length * .15)))
    val profile = OutdoorScenes.profile(route)!!
    val relief = OutdoorRelief.scene(profile)
    val confidence = OutdoorConfidence.scene(route, profile.totalM)!!
    val inputs = OutdoorInputs(route, offline = OfflineCoverage.NONE, zone = zone)
    val prep = OutdoorPreparation.scene(PrepInputs(inputs, profile, relief, confidence, now))!!
    val scene = OutdoorScenes.route(inputs, profile)
    // Un tracé GPX importé, sans aucune donnée de voie : « inconnu », jamais « dangereux ».
    val gpx = route.copy(id = "gpx", name = "Trace importée (démonstration)", terrain = emptyList(), imported = true)
    val gpxConfidence = OutdoorConfidence.scene(gpx, profile.totalM)!!
    var mode by mutableStateOf("route")
    var cursor by mutableStateOf<ProfileSample?>(null)
    runSkikoComposeUiTest(DeskWindow.canvas(1100f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames()
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png")); println("capture $name")
        }
        fun click(tag: String) { onNodeWithTag(tag).performScrollTo(); frames(5); onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick); frames(20) }
        fun scrollTo(tag: String) { onNodeWithTag(tag).performScrollTo(); frames(10) }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface(Modifier.fillMaxSize()) {
                        when (mode) {
                            "route" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                                OutdoorRoute2027(scene, cursor, { cursor = it }, {}, {}, onSave = {}, onExport = {},
                                    confidence = confidence, relief = relief, preparation = prep)
                            }
                            "gpx" -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                                RouteConfidence2027(gpxConfidence) {}
                            }
                            else -> {
                                val here = confidence.passages.first().fromM - 380
                                val outing = OutdoorOuting.scene(inputs.copy(tracking = true, offline = OfflineCoverage.CURRENT,
                                    location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE),
                                    progress = OutdoorRouteProgress(progressM = here, remainingM = length - here, progressFraction = here / length, reason = OutdoorProgressReason.RELIABLE)), profile)
                                OutdoorOuting2027(outing, {}, {}, confidence) { m -> androidx.compose.foundation.layout.Box(m.fillMaxSize()) }
                            }
                        }
                    }
                }
            }
        }
        shot("o01-route")
        scrollTo("outdoor-confidence"); shot("o02-confidence")
        scrollTo("outdoor-preparation"); shot("o03-preparation")
        click("outdoor-climb-0"); scrollTo("outdoor-profile"); shot("o04-climb")
        click("outdoor-passage-1"); scrollTo("outdoor-profile"); shot("o05-passage")
        mode = "gpx"; frames(); shot("o06-gpx-unknown")
        mode = "outing"; frames(); shot("o07-outing")
    }
}
