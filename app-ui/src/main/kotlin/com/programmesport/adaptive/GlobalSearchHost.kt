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
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.coroutineContext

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
        val whenFr = date(s.started)
        val volumeFr = "${s.actual.size} série${if (s.actual.size > 1) "s" else ""}"
        val monthFr = java.time.Instant.ofEpochMilli(s.started).atZone(java.time.ZoneId.systemDefault()).month
            .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.FRENCH)
        SearchItem(SearchKind.SESSION, s.id, Readable.planFr(s.plan.name), "$whenFr · $volumeFr",
            body = listOf(whenFr, volumeFr, monthFr), at = s.started)
    }
    val activities = state.activities.filter { ActivityFacts.isObserved(it) && !AssistantModelPrivacy.containsHealth(it) }.map { a ->
        val sport = sportName(a.sport)
        val facts = listOfNotNull(activityDateLabel(a), a.duration?.let { HumanDuration.seconds(it) },
            a.distanceM?.let { "${number(it / 1000)} km" })
        val monthFr = java.time.Instant.ofEpochMilli(a.at).atZone(com.programmesport.ActivityCivilTime.zone(a)).month
            .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.FRENCH)
        SearchItem(SearchKind.ACTIVITY, a.id, sport, facts.joinToString(" · "), body = facts + monthFr, at = a.at)
    }
    val routes = state.routes.map { r ->
        val facts = "${number(r.distanceM / 1000)} km" + (r.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "")
        SearchItem(SearchKind.ROUTE, r.id, r.name, facts, body = listOf(facts), at = null)
    }
    return library + goals + programs + sessions + activities + routes
}

/** Volatile ViewModel context: survives returning/recreation, never puts personal queries or grants in a Bundle. */
internal data class GlobalSearchContext(val query:String="",val personal:Boolean=false,val expanded:List<String> = emptyList()) {
    override fun toString()="GlobalSearchContext(REDACTED)"
}

/** Resolve an ID against freshly read authorised objects; no name-based substitute, no free notes/health source. */
internal suspend fun AppObjectSearch.resolveGlobal(pack:Pack,hit:SearchHit,personal:Boolean):ObjectSearchTarget? = withContext(Dispatchers.Default) {
    val current=globalSnapshot(personal)
    if(searchItems(pack,current).none {it.kind==hit.item.kind && it.id==hit.item.id})return@withContext null
    val id=hit.item.id
    when(hit.item.kind) {
        SearchKind.EQUIPMENT -> (current.equipment.firstOrNull {it.id==id && it.confirmed} ?: pack.equipment.firstOrNull {it.id==id})?.let(ObjectSearchTarget::EquipmentItem)
        else -> ObjectSearch.resolve(ObjectHit(if(hit.item.kind==SearchKind.FEATURE)ObjectKind.DESTINATION else ObjectKind.valueOf(hit.item.kind.name),id,""),
            ObjectSearchInputs(pack,current.goalPrograms,current.goals,current.sessions,current.activities,current.routes),
            if(personal)ObjectSearch.privateKinds else emptySet())
    }
}

/** Accepted Claude screen, supplied by Work’s fresh-journal adapter on background dispatchers. */
@Composable
internal fun GlobalSearchHost(vm:AppModel,state:Snapshot,dismiss:()->Unit,selectFeature:(String)->Unit,open:(ObjectSearchTarget)->Unit) {
    val context=vm.globalSearchContext
    val query=context.query
    val personal=context.personal
    val scope=SearchScope(personal=personal)
    val revisions by remember(vm,personal) {vm.objectSearch.globalRevisions(personal)}.collectAsState(emptyList())
    val latestContext by rememberUpdatedState(context)
    val coroutine=rememberCoroutineScope()
    data class Result(val context:GlobalSearchContext,val revisions:List<String>,val scene:com.programmesport.experience.search.SearchScene)
    val result by produceState<Result?>(null,vm,revisions,context) {
        value=try {
            val current=vm.objectSearch.globalSnapshot(personal)
            withContext(Dispatchers.Default) {Result(context,revisions,GlobalSearch.scene(query,searchItems(vm.pack,current),scope,
                expanded=context.expanded.mapNotNull {k->SearchKind.entries.firstOrNull {it.name==k}}.toSet(),
                checkActive=coroutineContext.let { jobContext -> { jobContext.ensureActive() } }))}
        } catch(cancelled:CancellationException) {throw cancelled} catch(failure:Throwable) {
            if(ScreenFailures.fatal(failure))throw failure
            Result(context,revisions,GlobalSearch.scene(query,emptyList(),scope).copy(summaryFr="Recherche indisponible ; données conservées."))
        }
    }
    // Revoke old groups immediately while the new read is in flight, including scope and tombstones.
    val scene=result?.takeIf {it.context==context && it.revisions==revisions}?.scene
        ?: GlobalSearch.scene(query,emptyList(),scope).copy(summaryFr="Recherche en cours…")
    Dialog(dismiss,DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                GlobalSearch2027(query,{vm.globalSearchContext=context.copy(query=it.take(200),expanded=emptyList())},scene,personal,
                    {vm.globalSearchContext=context.copy(personal=it)},
                    {k->vm.globalSearchContext=context.copy(expanded=(context.expanded+k.name).distinct())},open={hit->
                        coroutine.launch {
                            val requested=latestContext
                            val target=try {vm.objectSearch.resolveGlobal(vm.pack,hit,requested.personal)}
                            catch(cancelled:CancellationException) {throw cancelled} catch(failure:Throwable) {
                                if(ScreenFailures.fatal(failure))throw failure
                                vm.message.value="Ce résultat ne peut pas être ouvert ; données conservées."
                                return@launch
                            }
                            if(latestContext!=requested || (hit.item.kind.personal && !latestContext.personal))return@launch
                            if(target==null)vm.message.value="Ce résultat n’est plus disponible."
                            else if(target is ObjectSearchTarget.Feature)selectFeature(target.value.id) else open(target)
                        }
                    },dismiss=dismiss,thumbnail={hit->ExerciseSketchPreview(hit.item.id,Modifier.size(40.dp))},browse={FeatureBrowse(selectFeature)})
            }
        }
    }
}
