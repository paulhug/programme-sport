@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.programmesport.adaptive.LongRoutes2027
import com.programmesport.adaptive.OfflineZones2027
import com.programmesport.adaptive.PlaceSearch2027
import com.programmesport.adaptive.SportShapes
import com.programmesport.adaptive.SportTypography
import com.programmesport.adaptive.sportColors
import com.programmesport.experience.outdoor.OutdoorPlanning
import com.programmesport.experience.outdoor.PlaceHit
import com.programmesport.experience.outdoor.PlanningPhase
import com.programmesport.experience.outdoor.RouteStageInput
import com.programmesport.experience.outdoor.StageKind
import com.programmesport.experience.outdoor.ZoneInput
import com.programmesport.experience.outdoor.ZoneState
import java.io.File
import javax.imageio.ImageIO

/**
 * R10, R11, R12. Faits synthétiques, mêmes écrans que le produit. Banc de bureau, pas un téléphone.
 * 360 dp × 200 % et le thème sombre se règlent par l'environnement du banc et l'argument `dark`.
 */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val places = OutdoorPlanning.places("Annecy", PlanningPhase.READY, listOf(
        PlaceHit("a", "Annecy", "Haute-Savoie, France", "commune"),
        PlaceHit("b", "Annecy", "Nouvelle-Écosse, Canada", "commune"),
    ), null)
    val placesEmpty = OutdoorPlanning.places("", PlanningPhase.READY, emptyList(), null)
    val placesReading = OutdoorPlanning.places("Annecy", PlanningPhase.READING, emptyList(), null)
    val placesFailed = OutdoorPlanning.places("Lyon", PlanningPhase.FAILED, emptyList(), null)
    val route = OutdoorPlanning.route(listOf(
        RouteStageInput("1", "Vers le lac", StageKind.LINK, 1, 4_200.0),
        RouteStageInput("2", "Tour", StageKind.LOOP, 1, null),
    ))
    val routeEmpty = OutdoorPlanning.route(emptyList())
    val zones = OutdoorPlanning.zones(PlanningPhase.READY, listOf(
        ZoneInput("v", "Vercors", ZoneState.READY, 12_000_000L),
        ZoneInput("z", "Chartreuse", ZoneState.ABSENT, 0L),
    ))
    val zonesEmpty = OutdoorPlanning.zones(PlanningPhase.READY, emptyList())
    val zonesReading = OutdoorPlanning.zones(PlanningPhase.READING, emptyList())
    val zonesFailed = OutdoorPlanning.zones(PlanningPhase.FAILED, listOf(ZoneInput("v", "Vercors", ZoneState.FAILED, 12_000_000L)))
    runSkikoComposeUiTest(DeskWindow.canvas(1600f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun show(content: @Composable () -> Unit) {
            setContent {
                androidx.compose.runtime.CompositionLocalProvider(LocalContext provides android.content.Context()) {
                    MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                        Surface(Modifier.fillMaxSize()) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
                        }
                    }
                }
            }
            frames()
        }
        fun shot(name: String) {
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        show { PlaceSearch2027(places, {}, {}) }; shot("r10-lieux")
        show { PlaceSearch2027(placesEmpty, {}, {}) }; shot("r10-lieux-vide")
        show { PlaceSearch2027(placesReading, {}, {}) }; shot("r10-lieux-lecture")
        show { PlaceSearch2027(placesFailed, {}, {}) }; shot("r10-lieux-echec")
        show { LongRoutes2027(route, {}, {}) }; shot("r11-itineraire")
        show { LongRoutes2027(routeEmpty, {}, {}) }; shot("r11-itineraire-vide")
        show { OfflineZones2027(zones, {}, {}) }; shot("r12-zones")
        show { OfflineZones2027(zonesEmpty, {}, {}) }; shot("r12-zones-vide")
        show { OfflineZones2027(zonesReading, {}, {}) }; shot("r12-zones-lecture")
        show { OfflineZones2027(zonesFailed, {}, {}) }; shot("r12-zones-echec")
    }
}
