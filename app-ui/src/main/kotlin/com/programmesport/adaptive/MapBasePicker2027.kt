package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Un fond de carte proposé : son nom d'usage, son icône et son fournisseur. */
internal data class MapBase2027(val layer: MapLayer, val titleFr: String, val providerFr: String, val icon: ImageVector)

internal val MAP_BASES_2027 = listOf(
    MapBase2027(MapLayer.IGN, "Rando", "Plan IGN", OutdoorIcons2027.Mountain),
    MapBase2027(MapLayer.PHOTO, "Satellite", "Photos IGN", SportIcons.Satellite),
    MapBase2027(MapLayer.OSM, "Routes", "OpenFreeMap", SportIcons.Road),
)

/**
 * Le sélecteur de fond : trois tuiles égales, un toucher. La tuile choisie se reconnaît à sa surface teintée, jamais à un
 * contour. [selected] null : un fond local ou hors ligne est actif.
 */
@Composable
internal fun MapBasePicker2027(selected: MapLayer?, choose: (MapLayer) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Fond de carte", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MAP_BASES_2027.forEach { base ->
                val on = selected == base.layer
                Surface(shape = RoundedCornerShape(18.dp), color = if (on) c.primaryContainer else c.surfaceContainer,
                    contentColor = if (on) c.onPrimaryContainer else c.onSurface,
                    modifier = Modifier.weight(1f).heightIn(min = 96.dp)
                        .selectable(on, role = Role.RadioButton) { choose(base.layer) }
                        .semantics { contentDescription = "Fond ${base.titleFr}, ${base.providerFr}" }
                        .testTag("map-base-${base.layer.name}")) {
                    Column(Modifier.padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconBadge(base.icon, if (on) c.primary else c.onSurfaceVariant, 40.dp)
                        Text(base.titleFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center)
                        Text(base.providerFr, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

internal fun mapThemeIcon(theme: MapTheme): ImageVector = when (theme) {
    MapTheme.CYCLE -> SportIcons.Routes; MapTheme.RUN -> OutdoorIcons2027.Trace; MapTheme.WATER -> OutdoorIcons2027.Water
    MapTheme.BOUNDARIES -> SportIcons.Layers; MapTheme.HUTS -> SportIcons.Hut; MapTheme.PEAKS -> SportIcons.Mountain
    MapTheme.TOILETS -> SportIcons.Toilet; MapTheme.HIKING -> OutdoorIcons2027.Trace; MapTheme.MTB -> SportIcons.Routes; MapTheme.CYCLE_ROUTES -> SportIcons.Routes; MapTheme.SKI -> SportIcons.Mountain; MapTheme.CAMPING -> SportIcons.Hut
    MapTheme.TRACKS -> SportIcons.Trophy; MapTheme.FITNESS -> SportIcons.Flame
}

/** Une section du panneau des calques : un titre, des lignes à interrupteur. */
@Composable
internal fun MapLayerSection2027(titleFr: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(titleFr, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp))
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

/** Une ligne de calque : icône, nom, interrupteur ; toute la ligne se touche. */
@Composable
internal fun MapLayerRow2027(titleFr: String, icon: ImageVector, on: Boolean, tag: String, toggle: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
        .toggleable(on, role = Role.Switch) { toggle() }.testTag(tag)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        androidx.compose.material3.Icon(icon, null, Modifier.size(22.dp), tint = if (on) c.primary else c.onSurfaceVariant)
        Text(titleFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
    }
}

/** Légende du fond vectoriel : les traits qu'on voit sans avoir activé de calque. */
@Composable
internal fun MapLegend2027(dark: Boolean) {
    val p = com.programmesport.map.VectorBasemapStyle.palette(dark)
    fun color(hex: String) = androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex))
    MapLayerSection2027("Légende du fond") {
        listOf(
            Triple(p.cycle, true, "Piste cyclable"),
            Triple(p.path, true, "Sentier, chemin ou piste"),
            Triple(p.road, false, "Route"),
            Triple(p.water, false, "Cours d'eau, lac"),
        ).forEach { (hex, dashed, label) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                androidx.compose.foundation.Canvas(Modifier.size(width = 28.dp, height = 12.dp)) {
                    drawLine(color(hex), androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                        strokeWidth = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        pathEffect = if (dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx())) else null)
                }
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
