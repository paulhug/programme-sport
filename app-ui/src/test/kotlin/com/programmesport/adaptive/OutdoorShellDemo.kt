package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.outdoor.OutdoorScenes
import com.programmesport.experience.outdoor.RouteProfileScene
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Banc de la coque Outdoor 2027 : carte SYNTHÉTIQUE (relief stylisé et tracé dessinés ici, aucune tuile, aucune
 * position réelle) et parcours de DÉMONSTRATION (géométrie du banc Outdoor). Sert aux parcours Robolectric et aux
 * captures de revue ; jamais au produit.
 */
object OutdoorShellDemo {
    /** Traversée de 8 km de démonstration (même géométrie que `tools/v2/compose-check/desk/OutdoorRender.kt`). */
    val profile: RouteProfileScene by lazy {
        val pts = (0..160).map { k ->
            val t = k / 160.0
            GeoPoint(44.65 + t * 0.045 + 0.006 * sin(t * PI * 3), 6.78 + t * 0.06 + 0.004 * cos(t * PI * 2),
                1650 + 260 * sin(t * PI * 1.1) + 70 * sin(t * PI * 5) - 120 * t)
        }
        val bare = RunningRoute("demo", "Traversée (démonstration)", pts.first(), pts, 0.0, null, 9600, mode = RunMode.TRAIL,
            computedAt = 1_790_000_000_000, travel = TravelMode.WALK, closed = false, shape = RouteShape.POINT_TO_POINT, trailShare = .58)
        // Longueur à vol d'oiseau segment par segment (haversine), comme la géométrie du banc.
        val length = pts.zipWithNext().sumOf { (a, b) ->
            val r = 6_371_000.0; val dLat = Math.toRadians(b.lat - a.lat); val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2) * sin(dLon / 2)
            2 * r * kotlin.math.asin(kotlin.math.sqrt(h))
        }
        OutdoorScenes.profile(bare.copy(distanceM = length))!!
    }

    /** Les chiffres du résumé, lus sur le même profil que le graphique (jamais deux sources). */
    val stats: List<RouteStat2027> by lazy {
        val e = profile.samples.map { it.elevationM }
        val up = e.zipWithNext().sumOf { (a, b) -> maxOf(0.0, b - a) }
        val down = e.zipWithNext().sumOf { (a, b) -> maxOf(0.0, a - b) }
        fun m(v: Double) = "${(v / 10).roundToInt() * 10} m"
        listOf(RouteStat2027(SportIcons.Routes, String.format(Locale.FRANCE, "%.1f km", profile.totalM / 1000), "Distance"),
            RouteStat2027(null, "↗ ${m(up)}", "Dénivelé positif"), RouteStat2027(null, "↘ ${m(down)}", "Dénivelé négatif"),
            RouteStat2027(null, "≈ 2 h 40", "Durée estimée"))
    }

    val tabs = listOf(
        MapLayerTab2027("Carte de base", listOf(MapLayerSection2027("Fond", true, listOf(
            MapLayer2027("plan", "Plan", "Routes, chemins et lieux", true),
            MapLayer2027("relief", "Relief", "Courbes de niveau et ombrage", false),
            MapLayer2027("offline", "Fond hors ligne", null, false, unavailableFr = "Aucune zone téléchargée ici"))))),
        MapLayerTab2027("Calques", listOf(MapLayerSection2027("Sur la carte", false, listOf(
            MapLayer2027("saved", "Mes parcours", "Les parcours enregistrés", true),
            MapLayer2027("waypoints", "Points de passage", "Étapes et repères", true),
            MapLayer2027("practicability", "Praticabilité", "Sentier, chemin, gué, portail", false))))),
        MapLayerTab2027("Hors ligne", listOf(MapLayerSection2027("Zones", false, listOf(
            MapLayer2027("zone-vercors", "Vercors", "Disponible sans réseau · 12 Mo", true))))),
    )
}

/** Une carte synthétique : des courbes de niveau, un lac, un tracé ; teintes du thème (clair ou sombre). */
@Composable
internal fun SyntheticMap(modifier: Modifier, padding: PaddingValues, route: Boolean) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3 < .3f }
    val land = if (dark) Color(0xFF26302B) else Color(0xFFE6EEDF)
    val forest = if (dark) Color(0xFF2E4235) else Color(0xFFC9DFC0)
    val contour = if (dark) Color(0xFF3E4C44) else Color(0xFFB9C9B2)
    val water = if (dark) Color(0xFF1F4E68) else Color(0xFFA9D3EC)
    val trail = MaterialTheme.colorScheme.primary
    Canvas(modifier.background(land).testTag("synthetic-map")) {
        drawCircle(forest, size.minDimension * .42f, Offset(size.width * .2f, size.height * .3f))
        drawCircle(forest, size.minDimension * .35f, Offset(size.width * .85f, size.height * .55f))
        for (k in 1..9) {
            val p = Path().apply {
                moveTo(0f, size.height * (.08f * k))
                cubicTo(size.width * .3f, size.height * (.08f * k - .06f), size.width * .6f, size.height * (.08f * k + .07f), size.width, size.height * (.08f * k - .02f))
            }
            drawPath(p, contour, style = Stroke(1.2.dp.toPx()))
        }
        drawOval(water, Offset(size.width * .05f, size.height * .58f), androidx.compose.ui.geometry.Size(size.width * .3f, size.height * .1f))
        if (route) {
            val r = Path().apply {
                moveTo(size.width * .58f, size.height * .12f)
                cubicTo(size.width * .75f, size.height * .22f, size.width * .88f, size.height * .3f, size.width * .7f, size.height * .42f)
                cubicTo(size.width * .5f, size.height * .5f, size.width * .3f, size.height * .38f, size.width * .2f, size.height * .6f)
            }
            drawPath(r, Color.White, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
            drawPath(r, trail, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(Color.White, 9.dp.toPx(), Offset(size.width * .58f, size.height * .12f))
            drawCircle(trail, 6.dp.toPx(), Offset(size.width * .58f, size.height * .12f))
        }
    }
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopEnd) {
        Text("Carte synthétique · banc", Modifier.padding(top = 36.dp, end = 16.dp), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f))
    }
}

/** L'écran complet du banc : arrivée (aperçu), parcours choisi (moitié), couches (plein). */
@Composable
internal fun OutdoorShellDemoScreen(initial: OutdoorSheet, layers: Boolean, routeChosen: Boolean, onState: (OutdoorSheet) -> Unit = {}) {
    var sheet by remember { mutableStateOf(initial) }
    var mode by remember { mutableStateOf<RouteMode2027?>(RouteMode2027.LOOP) }
    var tab by remember { mutableIntStateOf(0) }
    OutdoorShell2027(sheet, { sheet = it; onState(it) },
        map = { m, p -> SyntheticMap(m, p, routeChosen) },
        topStart = { MapFab(SportIcons.Back, "Retour", {}) },
        controls = {
            MapFab(SportIcons.Layers, "Couches de la carte", {}, badge = "2")
            MapFab(SportIcons.Edit, "Tracer un parcours", {})
            MapFab(SportIcons.Search, "Rechercher un lieu", {})
        },
        locate = { MapFab(SportIcons.Locate, "Ma position", {}) },
        peek = {
            if (layers) Unit
            else if (routeChosen) RouteSummary2027("Traversée du lac (démonstration)", OutdoorShellDemo.stats, onOpen = {}, onClose = {})
            else {
                OutdoorSearchField2027("Où allez-vous ?", {})
                RouteModePicker2027(mode, { mode = it })
            }
        },
        body = {
            when {
                layers -> MapLayersSheet2027(OutdoorShellDemo.tabs, tab, { tab = it }, {}, onClose = {}, thumbnail = { l ->
                    LayerSwatch2027(when (l.id) { "plan" -> Color(0xFF8FB3A0); "relief" -> Color(0xFFB59F7B); "offline" -> Color(0xFF7D8A96)
                        "saved" -> Color(0xFF6A5ACD); "waypoints" -> Color(0xFF4F8F6E); else -> Color(0xFF9A8F5C) })
                })
                routeChosen -> RouteProfile2027(OutdoorShellDemo.profile, null, height = 150.dp) {}
                else -> ListRow("", "Mes parcours", "3 enregistrés · 1 zone hors ligne", Modifier.testTag("outdoor-saved"), SportIcons.Routes) {}
            }
        },
        actions = if (routeChosen) ({ OutdoorRouteActions2027("Télécharger", {}, "Commencer", {}) }) else null,
    )
}
