package com.programmesport.adaptive

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.osmdata.OsmModuleState
import com.programmesport.osmdata.OsmModules
import com.programmesport.osmdata.OsmRegion
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Cartes téléchargées (chantier OsmAnd, 20/11) : les régions et leurs modules, leur taille, leur état.
 * Le téléchargement et le traitement tournent en arrière-plan ; cet écran ne fait que montrer et commander.
 * Sous chaque région, le module « Relief et 3D » a sa propre ligne, son état et ses commandes.
 */
internal fun bytesFr(b: Long): String = when {
    b >= 1_000_000_000 -> String.format(Locale.FRANCE, "%.1f Go", b / 1e9)
    b >= 1_000_000 -> "${Math.round(b / 1e6)} Mo"
    else -> "${Math.max(1, Math.round(b / 1e3))} Ko"
}

@Composable
internal fun DownloadedMaps2027(modules: OsmModules, dem: DemModuleControls? = null, modifier: Modifier = Modifier) {
    val states by modules.states.collectAsState()
    // Recette S21+ (E2) : cet écran masque la carte ; le traitement mis en pause « carte utilisée » doit pouvoir reprendre.
    if (modules is OsmModulesImpl) DisposableEffect(modules) {
        val before = modules.mapInUse; modules.mapInUse = false
        onDispose { modules.mapInUse = before }
    }
    val demStates by (dem?.states ?: remember { MutableStateFlow(emptyMap<String, DemModuleState>()) }).collectAsState()
    var query by remember { mutableStateOf("") }
    // Propriétaire, 21/11 : zones pliables, pas une liste sans fin. La France reste ouverte ; une recherche ouvre tout.
    var openZones by remember { mutableStateOf(setOf("France")) }
    val used = modules.installedBytes() + (dem?.installedBytes() ?: 0L)
    val c = MaterialTheme.colorScheme
    val installed = modules.catalog.filter { states[it.id] != null && states[it.id] !is OsmModuleState.NotInstalled }
    val others = modules.catalog.filter { it !in installed && (query.isBlank() || it.nameFr.contains(query, ignoreCase = true)) }
    LazyColumn(modifier.fillMaxWidth().testTag("downloaded-maps"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cartes téléchargées", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text("Une région téléchargée s'affiche sans réseau, plus vite, avec plus de détails (surfaces des chemins, horaires, difficulté). " +
                    "L'assistant s'en sert en premier.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                LinearProgressIndicator(progress = { (used.toFloat() / OsmModules.BUDGET_BYTES).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                Text("${bytesFr(used)} utilisés sur ${bytesFr(OsmModules.BUDGET_BYTES)}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
        if (installed.isNotEmpty()) {
            item { SectionTitle("Sur ce téléphone") }
            items(installed, key = { it.id }) { RegionRow(it, states[it.id] ?: OsmModuleState.NotInstalled, modules, dem, demStates[it.id] ?: DemModuleState.NotInstalled) }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionTitle("Ajouter une région")
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("downloaded-maps-search"),
                    placeholder = { Text("Chercher une région ou un pays") }, singleLine = true, shape = RoundedCornerShape(28.dp))
            }
        }
        // Par zone (France, Europe, puis les autres continents par ordre alphabétique), et dans chaque zone par nom.
        val collator = java.text.Collator.getInstance(java.util.Locale.FRENCH).apply { strength = java.text.Collator.PRIMARY }
        val zoneRank = { g: String -> when (g) { "France" -> "0"; "Europe" -> "1"; else -> "2$g" } }
        others.groupBy { it.groupFr }.toSortedMap(compareBy(collator) { zoneRank(it) })
            .mapValues { (_, list) -> list.sortedWith(compareBy(collator) { it.nameFr }) }.forEach { (group, regions) ->
            val open = query.isNotBlank() || group in openZones
            item(key = "group-$group") {
                Row(Modifier.fillMaxWidth().clickable { openZones = if (group in openZones) openZones - group else openZones + group }
                    .heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag("zone-$group").semantics { stateDescription = if (open) "ouverte" else "fermée" },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("$group · ${regions.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (open) "▲" else "▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (open) items(regions, key = { it.id }) { RegionRow(it, OsmModuleState.NotInstalled, modules, dem, demStates[it.id] ?: DemModuleState.NotInstalled) }
        }
    }
}

@Composable
private fun SectionTitle(t: String) =
    Text(t, Modifier.padding(start = 16.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun RegionRow(region: OsmRegion, state: OsmModuleState, modules: OsmModules, dem: DemModuleControls?,
    demState: DemModuleState = DemModuleState.NotInstalled) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = c.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        .testTag("region-${region.id.substringAfterLast('/')}")) {
        Column(Modifier.padding(14.dp).heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(region.nameFr, style = MaterialTheme.typography.titleMedium)
                    Text(when (state) {
                        is OsmModuleState.NotInstalled -> "Données détaillées · environ ${bytesFr(region.approxDownloadBytes)}"
                        is OsmModuleState.Waiting -> "En attente : ${state.reasonFr}"
                        is OsmModuleState.Downloading -> "Téléchargement " + (state.totalBytes?.let { "${bytesFr(state.bytes)} / ${bytesFr(it)}" } ?: bytesFr(state.bytes))
                        is OsmModuleState.Verifying -> "Vérification…"
                        is OsmModuleState.Processing -> "Préparation ${Math.round(state.fraction * 100)} %"
                        is OsmModuleState.Ready -> "Prête · ${bytesFr(state.databaseBytes)}" + (state.dataDateIso?.let { " · données du $it" } ?: "")
                        is OsmModuleState.Failed -> "Échec : ${state.reasonFr}"
                        else -> ""
                    }, style = MaterialTheme.typography.bodySmall, color = if (state is OsmModuleState.Failed) c.error else c.onSurfaceVariant)
                }
                when (state) {
                    is OsmModuleState.NotInstalled -> FilledTonalButton({ modules.download(region.id) }, enabled = modules.remainingBudgetBytes() > region.approxDownloadBytes) { Text("Télécharger") }
                    is OsmModuleState.Downloading, is OsmModuleState.Waiting -> TextButton({ modules.pause(region.id) }) { Text("Pause") }
                    // Recette S21+ (E1) : un échec ne doit jamais laisser l'utilisateur sans geste ; un nouvel essai ne coûte rien.
                    is OsmModuleState.Failed -> if (state.retryable) FilledTonalButton({ modules.download(region.id) }) { Text("Réessayer") }
                        else TextButton({ modules.download(region.id) }) { Text("Réessayer") }
                    is OsmModuleState.Ready -> TextButton({ modules.delete(region.id) }) { Text("Supprimer") }
                    else -> Unit
                }
            }
            val fraction = when (state) {
                is OsmModuleState.Downloading -> state.totalBytes?.takeIf { it > 0 }?.let { state.bytes.toFloat() / it }
                is OsmModuleState.Processing -> state.fraction
                else -> null
            }
            fraction?.let { LinearProgressIndicator(progress = { it.coerceIn(0f, 1f) }, Modifier.fillMaxWidth()) }
            if (state is OsmModuleState.Ready) Text("${state.places} lieux · ${state.paths} chemins · ${state.routes} itinéraires balisés",
                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            // Mesures de la région (durée du traitement, taille, latence de la dernière requête de l'IA) : lecture seule, petite police.
            if (state is OsmModuleState.Ready) modules.diagnosticFr(region.id)?.let {
                Text(it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = c.onSurfaceVariant,
                    modifier = Modifier.testTag("region-diagnostic-${region.id.substringAfterLast('/')}"))
            }
            if (dem != null) ReliefRow(region, dem, demState, modules.installedBytes())
        }
    }
}

/** Le module « Relief et 3D » d'une région : estimation avant, état pendant, taille une fois prêt. */
@Composable
private fun ReliefRow(region: OsmRegion, dem: DemModuleControls, state: DemModuleState, osmInstalledBytes: Long) {
    val c = MaterialTheme.colorScheme
    val estimate = dem.estimateBytes(region)
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().testTag("dem-${region.id.substringAfterLast('/')}")) {
        Column(Modifier.weight(1f)) {
            Text(when (state) {
                is DemModuleState.NotInstalled -> if (estimate != null) "Relief et 3D · environ ${bytesFr(estimate)}" else "Relief et 3D · région trop étendue"
                is DemModuleState.Waiting -> "Relief : en attente — ${state.reasonFr}"
                is DemModuleState.Downloading -> "Relief et 3D · ${Math.round(state.fraction * 100)} %"
                is DemModuleState.Ready -> "Relief prêt · ${bytesFr(state.bytes)} · zooms 0 à ${state.maxZoom}"
                is DemModuleState.Failed -> "Relief : échec — ${state.reasonFr}"
            }, style = MaterialTheme.typography.bodySmall, color = if (state is DemModuleState.Failed) c.error else c.onSurfaceVariant)
            if (state is DemModuleState.Downloading)
                LinearProgressIndicator(progress = { state.fraction.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        when (state) {
            is DemModuleState.NotInstalled -> if (estimate != null)
                FilledTonalButton({ dem.download(region.id) }, modifier = Modifier.testTag("dem-download-${region.id}"),
                    enabled = dem.remainingBudgetBytes(osmInstalledBytes) > estimate) { Text("Télécharger") }
            is DemModuleState.Waiting, is DemModuleState.Downloading ->
                TextButton({ dem.pause(region.id) }, modifier = Modifier.testTag("dem-pause-${region.id}")) { Text("Pause") }
            is DemModuleState.Failed -> if (state.retryable)
                FilledTonalButton({ dem.download(region.id) }, modifier = Modifier.testTag("dem-retry-${region.id}")) { Text("Réessayer") }
            else TextButton({ dem.download(region.id) }, modifier = Modifier.testTag("dem-retry-${region.id}")) { Text("Réessayer") }
            is DemModuleState.Ready ->
                TextButton({ dem.delete(region.id) }, modifier = Modifier.testTag("dem-delete-${region.id}")) { Text("Supprimer") }
        }
    }
}
