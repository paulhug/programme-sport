package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import kotlin.math.roundToInt

/** Un point touché sur un calque de la carte (eau, toilettes, refuge, camping, sommet), tel que la tuile le décrit. */
internal data class MapPoi(val nameFr: String?, val categoryFr: String, val kind: Kind, val altitudeM: Int?, val point: GeoPoint,
    val distanceM: Double? = null) {
    enum class Kind { WATER, TOILETS, HUT, SHELTER, CAMPING, PEAK, TRACK, FITNESS, PITCH }
}

/**
 * Lecture des propriétés d'une entité OpenMapTiles (couches poi et mountain_peak). Aucune donnée inventée : un point sans
 * nom garde sa catégorie, une altitude absente ou hors bornes n'est pas affichée.
 */
internal object MapPoiReading {
    /** Les calques qu'un toucher interroge, du plus précis au plus large. */
    val LAYERS = listOf("theme-water", "theme-toilets", "theme-huts", "theme-camping", "theme-peaks", "theme-tracks-points", "theme-tracks-pitches", "theme-tracks-fill", "theme-fitness")

    fun from(properties: Map<String, Any?>, point: GeoPoint, from: GeoPoint? = null): MapPoi? {
        if (!point.valid()) return null
        val cls = properties["class"]?.toString().orEmpty()
        val sub = properties["subclass"]?.toString().orEmpty()
        fun any(vararg v: String) = cls in v || sub in v
        val (kind, category) = when {
            any("drinking_water", "water_point", "spring") -> MapPoi.Kind.WATER to "Point d'eau potable"
            any("toilets") -> MapPoi.Kind.TOILETS to "Toilettes"
            any("alpine_hut", "wilderness_hut") -> MapPoi.Kind.HUT to "Refuge"
            any("shelter") -> MapPoi.Kind.SHELTER to "Abri"
            any("caravan_site") -> MapPoi.Kind.CAMPING to "Aire de camping-car"
            any("camp_site") -> MapPoi.Kind.CAMPING to "Camping"
            any("peak", "volcano") || (cls.isEmpty() && properties.containsKey("ele")) -> MapPoi.Kind.PEAK to "Sommet"
            any("saddle") -> MapPoi.Kind.PEAK to "Col"
            any("fitness_station") -> MapPoi.Kind.FITNESS to "Parc de sport (agrès)"
            any("athletics") || cls == "track" -> MapPoi.Kind.TRACK to "Piste d'athlétisme"
            cls == "pitch" && sub.split(';').any { it == "soccer" } -> MapPoi.Kind.PITCH to "Terrain de football"
            else -> return null
        }
        val name = (properties["name:fr"] ?: properties["name"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val ele = (properties["ele"] as? Number)?.toDouble() ?: properties["ele"]?.toString()?.toDoubleOrNull()
        val altitude = ele?.takeIf { it.isFinite() && it in -500.0..9000.0 }?.roundToInt()
        val distance = from?.takeIf { it.valid() }?.let { RouteMath.distance(it, point) }
        return MapPoi(name, category, kind, altitude, point, distance)
    }

    /** « 1,2 km » au-delà d'un kilomètre, sinon « 350 m » arrondi à la dizaine. */
    fun distanceFr(meters: Double): String =
        if (meters >= 1000) "%.1f km".format(java.util.Locale.FRENCH, meters / 1000) else "${((meters / 10).roundToInt() * 10).coerceAtLeast(10)} m"

    /** La ligne sous le nom : catégorie, altitude, distance (seulement ce qui est connu). */
    fun detailFr(poi: MapPoi): String = listOfNotNull(
        poi.categoryFr.takeIf { poi.nameFr != null },
        poi.altitudeM?.let { "$it m d'altitude" },
        poi.distanceM?.let { "à ${distanceFr(it)} de toi" },
    ).joinToString(" · ")
}

private fun MapPoi.Kind.icon(): ImageVector = when (this) {
    MapPoi.Kind.WATER -> OutdoorIcons2027.Water; MapPoi.Kind.TOILETS -> SportIcons.Toilet; MapPoi.Kind.HUT -> SportIcons.Hut
    MapPoi.Kind.SHELTER -> SportIcons.Hut; MapPoi.Kind.CAMPING -> OutdoorIcons2027.Tent; MapPoi.Kind.PEAK -> SportIcons.Mountain
    MapPoi.Kind.TRACK -> SportIcons.Trophy; MapPoi.Kind.FITNESS -> SportIcons.Flame; MapPoi.Kind.PITCH -> SportIcons.Trophy
}

private fun MapPoi.Kind.tint(): Color = when (this) {
    MapPoi.Kind.WATER -> Color(0xFF1E6FD9); MapPoi.Kind.TOILETS -> Color(0xFF3B6EA8); MapPoi.Kind.HUT, MapPoi.Kind.SHELTER -> Color(0xFF8A4B2A)
    MapPoi.Kind.CAMPING -> Color(0xFF2E7A28); MapPoi.Kind.PEAK -> Color(0xFF6B4E2E); MapPoi.Kind.TRACK -> Color(0xFFC8553D); MapPoi.Kind.FITNESS -> Color(0xFF6A4BB5); MapPoi.Kind.PITCH -> Color(0xFF2E7A28)
}

/**
 * « Voir sur le web » : une recherche du nom et de la catégorie quand le lieu est nommé, sinon la fiche OpenStreetMap
 * du point touché (jamais la position de la personne). Recette du 20/11 : une piste sans nom ne disait rien d'utile.
 */
internal fun mapPoiWebUrl(poi: MapPoi): String = poi.nameFr?.let { name ->
    "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode("$name ${poi.categoryFr}", "UTF-8")
} ?: "https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=18/%.5f/%.5f".format(java.util.Locale.ROOT, poi.point.lat, poi.point.lon, poi.point.lat, poi.point.lon)

/** La fiche d'un point touché, posée au-dessus des actions de la carte ; une croix la ferme. */
@Composable
internal fun OutdoorPoiNotice2027(poi: MapPoi, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("outdoor-poi")) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(poi.kind.icon(), poi.kind.tint(), 36.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(poi.nameFr ?: poi.categoryFr, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("outdoor-poi-name"))
                MapPoiReading.detailFr(poi).takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("outdoor-poi-detail"))
                }
            }
            if (poi.kind in setOf(MapPoi.Kind.TRACK, MapPoi.Kind.PITCH, MapPoi.Kind.FITNESS)) {
                val context = androidx.compose.ui.platform.LocalContext.current
                androidx.compose.material3.TextButton({ runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(mapPoiWebUrl(poi))).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                    Modifier.testTag("outdoor-poi-web")) { Text("Voir sur le web") }
            }
            IconButton(onDismiss, Modifier.testTag("outdoor-poi-dismiss")) { Icon(SportIcons.Close, "Fermer la fiche du lieu", Modifier.size(22.dp)) }
        }
    }
}
