package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import com.programmesport.experience.search.GlobalSearch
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
 * Le catalogue est préparé une fois. Le journal n'est relu que lorsque le consentement vient d'être
 * donné ou que les têtes autorisées ont changé. Une frappe reclasse ce matériau, elle ne relance
 * pas la lecture. L'ouverture revérifie l'identité courante, sans reconstruire le catalogue.
 */
internal fun catalogSearchItems(pack: Pack): List<SearchItem> {
    val equipmentNames = pack.equipment.associate { it.id to it.name }
    val type = mapOf("strength" to "Force", "core" to "Gainage", "mobility" to "Mobilité", "cardio" to "Cardio", "carry" to "Portés",
        "walk" to "Marche", "run" to "Course", "recovery" to "Récupération", "hold" to "Maintien")
    return pack.exercises.map { e ->
        SearchItem(SearchKind.EXERCISE, e.id, e.fr, listOfNotNull(type[e.type], e.equipment.mapNotNull(equipmentNames::get).take(2).joinToString(", ").ifBlank { null }).joinToString(" · "),
            aliases = (listOf(e.en) + e.aliases).distinct())
    } + pack.equipment.map { it ->
        SearchItem(SearchKind.EQUIPMENT, it.id, it.name, "Matériel du catalogue")
    } + pack.templates.map { p ->
        SearchItem(SearchKind.TEMPLATE, p.id, p.name, "Séance type · ${p.steps.size} étapes", body = p.steps.mapNotNull { s -> pack.exercises.firstOrNull { it.id == s.exercise }?.fr })
    } + pack.glossary.map { g ->
        SearchItem(SearchKind.DEFINITION, g.id, g.term, g.definition, aliases = g.aliases, body = listOf(g.definition, g.example))
    } + AppDestinations.all.map { d ->
        SearchItem(SearchKind.FEATURE, d.id, d.title, d.description, aliases = d.keywords.split(' ').filter { it.length > 2 }, body = listOf(d.description))
    }
}

/** Projection personnelle déjà filtrée : séances terminées, activités observées hors santé, matériel confirmé. */
internal fun personalSearchItems(state: Snapshot): List<SearchItem> {
    val equipment = state.equipment.filter { it.confirmed }.map { q ->
        SearchItem(SearchKind.EQUIPMENT, q.id, q.name, "Dans votre matériel, confirmé")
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
    return equipment + goals + programs + sessions + activities + routes
}

/** Volatile ViewModel context: survives returning/recreation, never puts personal queries or grants in a Bundle. */
internal data class GlobalSearchContext(val query:String="",val personal:Boolean=false,val expanded:List<String> = emptyList()) {
    override fun toString()="GlobalSearchContext(REDACTED)"
}

private data class SearchCorpus(val personal:Boolean,val revisions:List<String>,val items:List<SearchItem>?,val failed:Boolean)
private data class RankedSearch(val personal:Boolean,val revisions:List<String>,val failed:Boolean,val query:String,val expanded:List<String>,val scene:com.programmesport.experience.search.SearchScene)

/** Accepted Claude screen. The journal key is consent + revision ids; the query only re-ranks. */
@Composable
internal fun GlobalSearchHost(vm:AppModel,state:Snapshot,dismiss:()->Unit,selectFeature:(String)->Unit,askAssistant:((String)->Unit)?=null,open:(ObjectSearchTarget)->Unit) {
    val context=vm.globalSearchContext
    val query=context.query
    val personal=context.personal
    val expanded=context.expanded
    val scope=SearchScope(personal=personal)
    // Null until the first personal emission: the collectAsState initial value would otherwise
    // look like an empty journal and read the database twice.
    var revisions by remember(vm,personal) { mutableStateOf<List<String>?>(if(personal) null else emptyList()) }
    LaunchedEffect(vm,personal) { vm.objectSearch.globalRevisions(personal).collect { revisions=it } }
    val latestContext by rememberUpdatedState(context)
    val coroutine=rememberCoroutineScope()
    val corpus by produceState<SearchCorpus?>(null,vm,personal,revisions) {
        val ticket=vm.objectSearch.corpusGate.claim()
        val revision=revisions
        try {
            if(revision==null) {
                if(vm.objectSearch.corpusGate.current(ticket)) value=null
                return@produceState
            }
            val items=vm.objectSearch.searchMaterial(personal,revision)
            coroutineContext.ensureActive()
            if(!vm.objectSearch.corpusGate.current(ticket)) return@produceState
            value=SearchCorpus(personal,revision,items,failed=false)
        } catch(cancelled:CancellationException) {throw cancelled} catch(failure:Throwable) {
            if(ScreenFailures.fatal(failure))throw failure
            val kept=revision ?: return@produceState
            if(!vm.objectSearch.corpusGate.current(ticket)) return@produceState
            coroutineContext.ensureActive()
            value=SearchCorpus(personal,kept,null,failed=true)
        }
    }
    val ranked by produceState<RankedSearch?>(null,corpus,query,expanded) {
        val incoming=corpus
        val ticket=vm.objectSearch.rankGate.claim()
        if(incoming==null) {
            if(vm.objectSearch.rankGate.current(ticket)) value=null
            return@produceState
        }
        val source=incoming
        val scene=try {
            withContext(Dispatchers.Default) {
                val job=coroutineContext
                job.ensureActive()
                val expandedKinds=expanded.mapNotNull { name -> SearchKind.entries.firstOrNull { it.name==name } }.toSet()
                val items=source.items
                if(source.failed || items==null) GlobalSearch.scene(query,emptyList(),SearchScope(personal=source.personal))
                    .copy(summaryFr="Recherche indisponible ; données conservées.")
                else GlobalSearch.scene(query,items,SearchScope(personal=source.personal),expanded=expandedKinds,
                    checkActive={ job.ensureActive() })
            }
        } catch(cancelled:CancellationException) {throw cancelled} catch(failure:Throwable) {
            if(ScreenFailures.fatal(failure))throw failure
            GlobalSearch.scene(query,emptyList(),SearchScope(personal=source.personal)).copy(summaryFr="Recherche indisponible ; données conservées.")
        }
        coroutineContext.ensureActive()
        if(!vm.objectSearch.rankGate.current(ticket)) return@produceState
        value=RankedSearch(source.personal,source.revisions,source.failed,query,expanded,scene)
    }
    val ready=corpus?.takeIf { it.personal==personal && it.revisions==revisions }
    val aligned=ready?.let { current -> ranked?.takeIf { it.personal==current.personal && it.revisions==current.revisions && it.failed==current.failed } }
    // A new query keeps the previous scene of the same corpus. Consent or revision changes do not.
    val scene=when {
        ready==null -> GlobalSearch.scene(query,emptyList(),scope).copy(summaryFr="Recherche en cours…")
        aligned!=null -> aligned.scene
        ready.failed -> GlobalSearch.scene(query,emptyList(),scope).copy(summaryFr="Recherche indisponible ; données conservées.")
        else -> GlobalSearch.scene(query,emptyList(),scope).copy(summaryFr="Recherche en cours…")
    }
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
                    },dismiss=dismiss,thumbnail={hit->ExerciseSketchPreview(hit.item.id,Modifier.size(40.dp))},browse={FeatureBrowse(selectFeature)},askAssistant=askAssistant)
            }
        }
    }
}
