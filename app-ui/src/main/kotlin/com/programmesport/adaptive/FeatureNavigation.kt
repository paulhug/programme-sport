package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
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

/** Presentation groups only. Destination IDs and search terms remain canonical. */
private fun featureGroup(id: String): String = when (id) {
    "training", "coach", "programs", "goal-projects", "running-program", "roadmap", "builder", "equipment", "exercises", "tests" -> "S’entraîner"
    "health", "body", "sync" -> "Santé et corps"
    "routes", "progress" -> "Explorer et progresser"
    else -> "Personnel et Assistant"
}

@Composable
fun FeatureTile(title: String, detail: String, modifier: Modifier = Modifier, action: () -> Unit) {
    Surface(onClick = action, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun QuickAccess(select: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Accès rapides")
        AppDestinations.quickAccess.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { f ->
                    val icon = when (featureGroup(f.id)) {
                        "S’entraîner" -> SportIcons.Programs
                        "Santé et corps" -> SportIcons.Body
                        else -> SportIcons.Routes
                    }
                    TrainingDestination(f.title, f.description, icon, Modifier.weight(1f).testTag("shortcut-${f.id}")) { select(f.id) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FeatureFinder(dismiss: () -> Unit, select: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    val groups = features.groupBy { featureGroup(it.id) }
    FormDialog("Trouver une fonction", dismiss) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Toutes les fonctions")
            Text("Où voulez-vous aller ?", style = MaterialTheme.typography.headlineMedium)
            Text("Entraînement, santé, parcours et outils personnels : retrouvez chaque univers depuis un seul endroit.")
        }
        Field("Que cherchez-vous ?", query, { query = it }, "Ex. : poids, Cooper, corps, sauvegarde")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("") + groups.keys).forEach { group ->
                FilterChip(category == group, { category = group }, label = { Text(group.ifBlank { "Tout" }) })
            }
        }
        val text = searchText(query)
        val matches = features.filter {
            (category.isBlank() || featureGroup(it.id) == category) && searchText(AppDestinations.haystack(it)).contains(text)
        }
        Text("${matches.size} fonctions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (matches.isEmpty())
            EmptyState(SportIcons.Search, "Aucun accès correspondant", "Essayez course, corps, poids ou sauvegarde, ou élargissez les catégories.", "Réinitialiser la recherche", { query = ""; category = "" })
        matches.groupBy { featureGroup(it.id) }.forEach { (group, destinations) ->
            SectionHeader(group)
            destinations.forEach { f -> FeatureTile(f.title, f.description, Modifier.testTag("feature-${f.id}")) { select(f.id) } }
        }
    }
}

@Composable
fun BodyOverview(state: Snapshot, dismiss: () -> Unit, signal: (BodyLocation.Spot?) -> Unit, edit: (Pain) -> Unit) {
    var zone by rememberSaveable { mutableStateOf("") }
    var side by rememberSaveable { mutableStateOf("") }
    var view by rememberSaveable { mutableStateOf<String?>(null) }
    FormDialog("Carte corporelle", dismiss) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Carte corporelle")
            Text("Localiser. Comprendre. Suivre.", style = MaterialTheme.typography.headlineMedium)
            Text("${state.pain.size} signalements enregistrés", style = MaterialTheme.typography.titleMedium)
            Text("Sélectionnez une zone pour consulter vos signalements. Cette carte ne mesure pas la fatigue musculaire.",
                style = MaterialTheme.typography.bodySmall)
        }
        BodyMap(zone, side, view, formFields = false) { zone = it.zone; side = it.side; view = it.view }
        WideButton(if (zone.isBlank()) "Signaler une douleur" else "Signaler sur cette zone") {
            signal(view?.let { v -> BodyLocation.spots(v).find { it.zone == zone && it.side == side } })
        }
        val pains = state.pain.filter { zone.isBlank() || it.zone == zone && (it.side == side || it.side == "bilateral") }
        Text(if (zone.isBlank()) "Vos signalements" else "Signalements de cette zone", style = MaterialTheme.typography.titleMedium)
        if (pains.isEmpty()) EmptyState(SportIcons.Body, "Aucun signalement dans cette zone", "Les signalements décrivent ce que vous avez déclaré. Leur absence ne constitue pas une évaluation de votre état physique.")
        pains.sortedByDescending { it.at }.forEach { pain ->
            FeatureTile(BodyLocation.label(pain), "${pain.intensity?.let { "$it/10" } ?: "Intensité inconnue"} · ${if (pain.status == "resolved") "résolue" else "à suivre"} · ${date(pain.at)}") { edit(pain) }
        }
    }
}
