package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable internal fun RouteSlopeSummary(points: List<GeoPoint>) {
    val slopes = remember(points) { RouteProfile.slopes(points) }
    if (slopes.pairs == 0) Text("Pentes : profil insuffisant entre des points espacés de 20 m à 2 km.")
    else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Montée moyenne", style = MaterialTheme.typography.labelMedium)
                Text(slopes.uphillPercent?.let { "+${number(it)} %" } ?: "Non observée", style = MaterialTheme.typography.headlineSmall)
            }
            Column(Modifier.weight(1f)) {
                Text("Descente moyenne", style = MaterialTheme.typography.labelMedium)
                Text(slopes.downhillPercent?.let { "${number(it)} %" } ?: "Non observée", style = MaterialTheme.typography.headlineSmall)
            }
        }
        Text("${slopes.pairs} tronçons de 20 m à 2 km · ${number(slopes.coveredM / 1000)} km couverts. Estimation à la résolution du profil ; une portion plus raide peut se trouver entre deux points.", style = MaterialTheme.typography.bodySmall)
    }
}

/** A surface bar describes the supplied terrain distances, never a claim of route completeness. */
@Composable internal fun RouteTerrainDetails(route: RunningRoute) {
    val ground = remember(route) { RouteNetworkRank.read(route) }
    Column(Modifier.testTag("route-ground-reading"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ground.linesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    var open by rememberSaveable(route.id) { mutableStateOf(false) }
    var selectedSurface by rememberSaveable(route.id) { mutableStateOf<String?>(null) }
    val surfaces = remember(route.terrain) {
        route.terrain.groupBy { it.surface ?: "Non renseigné" }
            .mapValues { e -> e.value.sumOf { it.distanceM } }.entries.sortedByDescending { it.value }
    }
    val suppliedDistance = surfaces.sumOf { it.value }.coerceAtLeast(0.0)
    val combinations = remember(route.terrain, selectedSurface) {
        route.terrain.filter { selectedSurface == null || (it.surface ?: "Non renseigné") == selectedSurface }
            .groupBy { it.copy(distanceM = 0.0) }.entries.toList()
    }
    val feedback = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    SignatureSurface(SignatureTone.CALM, Modifier.testTag("route-terrain-details")) {
        Text("Le terrain, en détail", style = MaterialTheme.typography.titleLarge)
        if (surfaces.isEmpty()) Text("Surfaces et difficulté technique : non renseignées par cette source.")
        else {
            Text("Revêtements fournis · ${number(suppliedDistance / 1000)} km de données", style = MaterialTheme.typography.labelLarge)
            Text("Touchez une surface pour explorer ses accès et ses passages. Les barres comparent uniquement les distances fournies.", style = MaterialTheme.typography.bodySmall)
            surfaces.take(12).forEach { entry ->
                Surface(onClick = {
                    if (haptics) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedSurface = if (selectedSurface == entry.key) null else entry.key
                    open = true
                }, shape = RoundedCornerShape(18.dp), color = if (selectedSurface == entry.key)
                    MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = .75f),
                    modifier = Modifier.fillMaxWidth().testTag("route-surface-${entry.key}")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(surfaceLabel(entry.key), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text("${number(entry.value / 1000)} km", style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(progress = { if (suppliedDistance > 0) (entry.value / suppliedDistance).toFloat().coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth().height(5.dp))
                    }
                }
            }
            if (surfaces.size > 12) Text("Les douze surfaces les plus représentées sont affichées ; les attributs ci-dessous conservent les autres données.", style = MaterialTheme.typography.bodySmall)
        }
        val grades = route.terrain.mapNotNull { it.hikingGrade ?: it.mtbGrade }.distinct()
        Text(if (grades.isEmpty()) "Difficulté technique : non renseignée par la source ; elle ne se déduit pas du dénivelé seul."
            else "Cotation technique source : ${grades.joinToString()} · ne vaut pas validation des conditions actuelles.", style = MaterialTheme.typography.bodySmall)
        TextButton({ open = !open; if (!open) selectedSurface = null }) {
            Text(if (open) "Masquer les attributs du terrain" else "Voir les surfaces, accès et passages")
        }
        if (open) {
            selectedSurface?.let { surface ->
                Text("${surfaceLabel(surface)} · accès et passages", style = MaterialTheme.typography.titleMedium)
                TextButton({ selectedSurface = null }) { Text("Toutes les surfaces") }
            }
            combinations.take(30).forEach { (part, rows) ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .72f)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${part.nature} · ${number(rows.sumOf { it.distanceM } / 1000)} km", style = MaterialTheme.typography.titleSmall)
                        val attributes = listOfNotNull(part.surface?.let { "Surface : ${surfaceLabel(it)}" },
                            part.smoothness?.let { "Régularité source : $it" }, part.access?.let { "Accès source : $it" },
                            part.hikingGrade?.let { "Randonnée : $it" }, part.mtbGrade?.let { "VTT : $it" },
                            part.bridge?.let { "Pont : $it" }, part.ford?.let { "Gué : $it" }, part.barrier?.let { "Barrière : $it" })
                        Text(if (attributes.isEmpty()) "Attributs de ce passage : non renseignés." else attributes.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (combinations.size > 30) Text("Premières 30 combinaisons d’attributs affichées ; aucun total de distance n’est recalculé à partir de cet extrait.", style = MaterialTheme.typography.bodySmall)
            Text("${route.source}. Attribut absent = information inconnue. Carte, accès et cotations ne garantissent ni ouverture ni praticabilité.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun surfaceLabel(value: String) = mapOf("asphalt" to "Asphalte", "paved" to "Revêtu", "unpaved" to "Non revêtu", "gravel" to "Gravier",
    "fine_gravel" to "Gravier fin", "dirt" to "Terre", "ground" to "Sol naturel", "grass" to "Herbe", "sand" to "Sable", "rock" to "Roche",
    "paving_stones" to "Pavés réguliers", "sett" to "Pavés", "concrete" to "Béton", "compacted" to "Compacté")[value] ?: value
