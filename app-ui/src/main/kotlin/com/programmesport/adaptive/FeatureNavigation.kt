package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

/**
 * Les destinations viennent de [AppDestinations], dans le moteur déterministe.
 *
 * Il y avait ici une seconde liste, avec ses propres identifiants, que rien ne comparait au
 * routage de `MainActivity`. Le cycle 0.37 avait déjà dû en renommer un (`running-program`)
 * après qu'il eut ouvert autre chose que ce qu'il annonçait. Une seule liste, plus un contrôle
 * statique qui la confronte aux branches réelles du routage : la dérive redevient impossible
 * plutôt que rattrapée après coup.
 */
private val features = AppDestinations.all

@Composable
fun FeatureTile(title: String, detail: String, modifier: Modifier = Modifier, action: () -> Unit) {
    OutlinedCard(onClick = action, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun QuickAccess(select: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Accès rapides", style = MaterialTheme.typography.titleMedium)
        AppDestinations.quickAccess.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { f ->
                    OutlinedCard(onClick={select(f.id)}, modifier=Modifier.weight(1f).heightIn(min=56.dp).testTag("shortcut-${f.id}")) {
                        Text(f.title, Modifier.padding(12.dp), style=MaterialTheme.typography.titleSmall, color=MaterialTheme.colorScheme.primary)
                    }
                }
                if(pair.size==1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FeatureFinder(dismiss: () -> Unit, select: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    FormDialog("Trouver une fonction", dismiss) {
        Field("Que cherchez-vous ?", query, { query = it }, "Ex. : poids, Cooper, corps, sauvegarde")
        val text = searchText(query)
        // Le texte comparé vient d'AppDestinations, mots-clés compris : « réglages » ou
        // « effacer » doivent trouver les Paramètres, pas seulement le mot exact.
        val matches = features.filter { searchText(AppDestinations.haystack(it)).contains(text) }
        if (matches.isEmpty()) Empty("Aucun accès correspondant. Essayez course, corps, poids ou sauvegarde.")
        matches.forEach { f -> FeatureTile(f.title, f.description) { select(f.id) } }
    }
}

@Composable
fun BodyOverview(state: Snapshot, dismiss: () -> Unit, signal: (BodyLocation.Spot?) -> Unit, edit: (Pain) -> Unit) {
    var zone by rememberSaveable { mutableStateOf("") }
    var side by rememberSaveable { mutableStateOf("") }
    var view by rememberSaveable { mutableStateOf<String?>(null) }
    FormDialog("Carte corporelle", dismiss) {
        Empty("Sélectionnez une zone pour consulter vos signalements. Cette carte ne mesure pas la fatigue musculaire.")
        BodyMap(zone, side, view, formFields = false) { zone = it.zone; side = it.side; view = it.view }
        WideButton(if (zone.isBlank()) "Signaler une douleur" else "Signaler sur cette zone") {
            signal(view?.let { v -> BodyLocation.spots(v).find { it.zone == zone && it.side == side } })
        }
        val pains = state.pain.filter { zone.isBlank() || it.zone == zone && (it.side == side || it.side == "bilateral") }
        Text(if (zone.isBlank()) "Vos signalements" else "Signalements de cette zone", style = MaterialTheme.typography.titleMedium)
        if (pains.isEmpty()) Empty("Aucun signalement enregistré. Cela ne constitue pas une évaluation de votre état physique.")
        pains.sortedByDescending { it.at }.forEach { pain ->
            FeatureTile(BodyLocation.label(pain), "${pain.intensity?.let { "$it/10" } ?: "Intensité inconnue"} · ${if (pain.status == "resolved") "résolue" else "à suivre"} · ${date(pain.at)}") { edit(pain) }
        }
    }
}
