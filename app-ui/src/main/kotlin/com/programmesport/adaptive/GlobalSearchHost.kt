package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import com.programmesport.experience.search.GlobalSearch
import com.programmesport.experience.search.SearchHit
import com.programmesport.experience.search.SearchItem
import com.programmesport.experience.search.SearchKind
import com.programmesport.experience.search.SearchScope
import com.programmesport.experience.training.Readable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Raccord de la recherche globale à l'application. Les objets cherchés sont ceux que l'application
 * montre déjà : catalogue embarqué, destinations, et — si « Mes données » est actif — objectifs,
 * programmes, séances guidées terminées, activités et parcours enregistrés, lus dans le journal
 * local. Jamais : mesures de santé, archive Health Connect / Samsung, conversations, notes libres.
 * Rien ne quitte le téléphone.
 *
 * À la convergence, Work peut alimenter [searchItems] par son adaptateur `AppObjectSearch` (lecture
 * fraîche du journal, périmètres explicites) : le classement et la présentation restent ceux-ci.
 */
internal fun searchItems(pack: Pack, state: Snapshot): List<SearchItem> {
    val equipmentNames = pack.equipment.associate { it.id to it.name }
    val owned = state.equipment.filter { it.confirmed }.associateBy { it.id }
    val type = mapOf("strength" to "Force", "core" to "Gainage", "mobility" to "Mobilité", "cardio" to "Cardio", "carry" to "Portés",
        "walk" to "Marche", "run" to "Course", "recovery" to "Récupération", "hold" to "Maintien")
    val library = pack.exercises.map { e ->
        SearchItem(SearchKind.EXERCISE, e.id, e.fr, listOfNotNull(type[e.type], e.equipment.mapNotNull(equipmentNames::get).take(2).joinToString(", ").ifBlank { null }).joinToString(" · "),
            aliases = (listOf(e.en) + e.aliases).distinct())
    } + (pack.equipment.map { it.id to it } + owned.map { it.key to it.value }).toMap().values.map { q ->
        SearchItem(SearchKind.EQUIPMENT, q.id, q.name, if (q.id in owned) "Dans votre matériel, confirmé" else "Matériel du catalogue")
    } + pack.templates.map { p ->
        SearchItem(SearchKind.TEMPLATE, p.id, p.name, "Séance type · ${p.steps.size} étapes", body = p.steps.mapNotNull { s -> pack.exercises.firstOrNull { it.id == s.exercise }?.fr })
    } + pack.glossary.map { g ->
        SearchItem(SearchKind.DEFINITION, g.id, g.term, g.definition, aliases = g.aliases, body = listOf(g.definition, g.example))
    } + AppDestinations.all.map { d ->
        SearchItem(SearchKind.FEATURE, d.id, d.title, d.description, aliases = d.keywords.split(' ').filter { it.length > 2 }, body = listOf(d.description))
    }
    val goals = state.goals.map { g ->
        SearchItem(SearchKind.GOAL, g.id, g.name, "Objectif · " + when (g.status) {
            GoalStatus.ACTIVE -> "actif"; GoalStatus.MAINTAIN -> "entretien"; GoalStatus.PAUSED -> "en pause"
            GoalStatus.COMPLETE -> "atteint"; GoalStatus.ABANDONED -> "abandonné"; GoalStatus.ARCHIVED -> "archivé"
        }, at = g.modified)
    }
    val programs = state.goalPrograms.map { p ->
        SearchItem(SearchKind.PROGRAM, p.id, p.title, p.description?.take(120) ?: "Programme d'objectifs", at = p.modified)
    }
    val sessions = state.sessions.filter { it.finished != null }.map { s ->
        SearchItem(SearchKind.SESSION, s.id, Readable.planFr(s.plan.name), "${date(s.started)} · ${s.actual.size} série${if (s.actual.size > 1) "s" else ""}", at = s.started)
    }
    val activities = state.activities.filter { it.state == ActivityState.COMPLETED }.map { a ->
        val sport = sports[a.sport] ?: Readable.planFr(a.sport)
        SearchItem(SearchKind.ACTIVITY, a.id, sport, listOfNotNull(date(a.at), a.duration?.let { HumanDuration.seconds(it) },
            a.distanceM?.let { "${number(it / 1000)} km" }).joinToString(" · "), at = a.at)
    }
    val routes = state.routes.map { r ->
        SearchItem(SearchKind.ROUTE, r.id, r.name, "${number(r.distanceM / 1000)} km" + (r.ascentM?.let { " · D+ ${it.toInt()} m" } ?: ""), at = null)
    }
    return library + goals + programs + sessions + activities + routes
}

/** La page de recherche, plein écran par-dessus l'application ; [open] reçoit l'objet choisi. */
@Composable
internal fun GlobalSearchHost(vm: AppModel, state: Snapshot, dismiss: () -> Unit, selectFeature: (String) -> Unit, open: (SearchHit) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var personal by rememberSaveable { mutableStateOf(true) }
    var expanded by rememberSaveable(query) { mutableStateOf(listOf<String>()) }
    val items by produceState(emptyList<SearchItem>(), vm.pack, state.goals, state.goalPrograms, state.sessions, state.activities, state.routes, state.equipment) {
        value = withContext(Dispatchers.Default) { searchItems(vm.pack, state) }
    }
    val scope = SearchScope(personal = personal)
    val scene by produceState(GlobalSearch.scene(query, emptyList(), scope), query, items, personal, expanded) {
        value = withContext(Dispatchers.Default) { GlobalSearch.scene(query, items, scope, expanded = expanded.mapNotNull { k -> SearchKind.entries.firstOrNull { it.name == k } }.toSet()) }
    }
    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                GlobalSearch2027(query, { query = it }, scene, personal, { personal = it }, { k -> expanded = expanded + k.name },
                    open = { hit -> if (hit.item.kind == SearchKind.FEATURE) selectFeature(hit.item.id) else open(hit) }, dismiss = dismiss,
                    thumbnail = { hit -> ExerciseSketchPreview(hit.item.id, Modifier.size(40.dp)) },
                    browse = { FeatureBrowse(selectFeature) })
            }
        }
    }
}
