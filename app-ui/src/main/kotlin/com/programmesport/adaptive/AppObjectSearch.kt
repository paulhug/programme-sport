package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.search.SearchHit
import com.programmesport.experience.search.SearchItem
import com.programmesport.experience.search.SearchKind
import com.programmesport.experience.search.SearchMaterialCache
import com.programmesport.experience.search.SearchMaterialStart
import com.programmesport.experience.search.SearchPublishGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlinx.serialization.decodeFromString

/** Host must supply its current authorised scope on each call. No scope is saved or inferred
 * from Assistant consent. Health archive, measurements and conversations are never indexed. */
internal data class ObjectSearchAccess(val privateScopes:Set<ObjectKind> = emptySet(),val healthActivitiesAllowed:Boolean=false) {
    init {require(privateScopes.all {it in ObjectSearch.privateKinds})}
}

/** Android adapter to the encrypted journal. Selection still reads the current head and rechecks
 * access. Search keeps one volatile catalogue and, only while consent holds, one personal
 * projection keyed by the current revision ids — not a second index and not a stored copy. */
internal class AppObjectSearch(private val pack:Pack,private val repo:Repository) {
    private val storageKinds=mapOf(ObjectKind.PROGRAM to "goal_program",ObjectKind.GOAL to "goal",
        ObjectKind.SESSION to "session",ObjectKind.ACTIVITY to "activity",ObjectKind.ROUTE to "route")
    private val materialGate=Any()
    private val material=SearchMaterialCache { catalogSearchItems(pack) }
    internal val corpusGate=SearchPublishGate()
    internal val rankGate=SearchPublishGate()
    private fun globalKinds(personal:Boolean)=if(personal)storageKinds.values.toSet()+"equipment" else emptySet()
    /** No private head IDs are read until the user enables the personal perimeter. */
    fun globalRevisions(personal:Boolean):Flow<List<String>> =
        if(personal)repo.objectSearchRevisions(globalKinds(true)) else flowOf(emptyList())
    /** Journal read used only after consent, and only when the volatile projection is missing. */
    private suspend fun personalSnapshot():Snapshot = withContext(Dispatchers.IO) {
        Snapshot(repo.currentKinds(globalKinds(true)),true)
    }
    /** Revocation is synchronous with the ViewModel grant, even if the dialog closes
     * before its next composition. A suspended old read cannot refill this cache. */
    fun revokePersonal() {
        synchronized(materialGate) { material.revokePersonal() }
        corpusGate.claim()
        rankGate.claim()
    }
    /** Catalogue and projection work stay off Main. Only journal changes reload private data. */
    suspend fun searchMaterial(personal:Boolean,revisions:List<String>):List<SearchItem> = withContext(Dispatchers.Default) {
        when(val started=synchronized(materialGate) { material.start(personal,revisions) }) {
            is SearchMaterialStart.Ready -> started.items
            is SearchMaterialStart.Read -> {
                if(synchronized(materialGate) { !material.current(started.ticket) }) {
                    return@withContext synchronized(materialGate) { material.catalogue() }
                }
                val state=personalSnapshot()
                coroutineContext.ensureActive()
                val built=personalSearchItems(state)
                coroutineContext.ensureActive()
                synchronized(materialGate) { material.commit(started.ticket,revisions,built) }
            }
        }
    }
    /** One canonical head, or the pack, inside the authorised scope. Never a full catalogue rebuild.
     * Deleted heads, unfinished sessions and health activities do not open. */
    suspend fun resolveGlobal(pack:Pack,hit:SearchHit,personal:Boolean):ObjectSearchTarget? {
        val id=hit.item.id
        if(hit.item.kind.personal && !personal)return null
        return when(hit.item.kind) {
            SearchKind.FEATURE -> AppDestinations.byId(id)?.let(ObjectSearchTarget::Feature)
            SearchKind.EXERCISE -> pack.exercises.firstOrNull {it.id==id}?.let(ObjectSearchTarget::ExerciseItem)
            SearchKind.DEFINITION -> pack.glossary.firstOrNull {it.id==id}?.let(ObjectSearchTarget::Definition)
            SearchKind.TEMPLATE -> pack.templates.firstOrNull {it.id==id}?.let(ObjectSearchTarget::Template)
            SearchKind.EQUIPMENT -> {
                if(personal) {
                    val owned=read<Equipment>("equipment",id)
                    if(owned!=null && owned.confirmed && owned.id==id)return ObjectSearchTarget.EquipmentItem(owned)
                }
                pack.equipment.firstOrNull {it.id==id}?.let(ObjectSearchTarget::EquipmentItem)
            }
            SearchKind.GOAL -> read<Goal>("goal",id)?.takeIf {it.id==id}?.let(ObjectSearchTarget::GoalItem)
            SearchKind.PROGRAM -> read<GoalProgram>("goal_program",id)?.takeIf {it.id==id}?.let(ObjectSearchTarget::Program)
            SearchKind.SESSION -> read<Session>("session",id)?.takeIf {it.id==id && it.finished!=null}?.let(ObjectSearchTarget::SessionItem)
            SearchKind.ACTIVITY -> withContext(Dispatchers.IO) { repo.activity(id) }
                ?.takeIf {it.id==id && ActivityFacts.isObserved(it) && !AssistantModelPrivacy.containsHealth(it)}
                ?.let(ObjectSearchTarget::ActivityItem)
            SearchKind.ROUTE -> withContext(Dispatchers.IO) { repo.route(id) }?.takeIf {it.id==id}?.let(ObjectSearchTarget::Route)
        }
    }
    private suspend inline fun <reified T> read(kind:String,id:String):T? = withContext(Dispatchers.Default) {
        // A finished session or programme can carry a large payload. Returning from
        // the DAO to a click handler must not decode it on Main.
        withContext(Dispatchers.IO) { repo.currentHead(kind,id) }?.let { Codec.json.decodeFromString<T>(it.payload) }
    }
    private suspend fun inputs(access:ObjectSearchAccess):ObjectSearchInputs {
        val entries=withContext(Dispatchers.IO) {repo.currentKinds(access.privateScopes.mapNotNull {storageKinds[it]}.toSet())}
        val state=Snapshot(entries,true)
        return ObjectSearchInputs(pack,state.goalPrograms,state.goals,state.sessions,state.activities,state.routes,access.healthActivitiesAllowed)
    }
    suspend fun find(query:String,access:ObjectSearchAccess=ObjectSearchAccess(),kinds:Set<ObjectKind> = ObjectKind.entries.toSet(),limit:Int=50):ObjectSearchSlice =
        withContext(Dispatchers.Default) {
            // An empty/invalid query does not load a private journal or act as a bulk listing.
            if(query.take(200).none {it.isLetterOrDigit()})ObjectSearch.find(query,ObjectSearchInputs(pack),access.privateScopes,kinds,limit)
            else ObjectSearch.find(query,inputs(access.copy(privateScopes=access.privateScopes.intersect(kinds))),access.privateScopes,kinds,limit)
        }
    suspend fun resolve(hit:ObjectHit,access:ObjectSearchAccess=ObjectSearchAccess()):ObjectSearchTarget? =
        withContext(Dispatchers.Default) {
            if(hit.kind in ObjectSearch.privateKinds && hit.kind !in access.privateScopes)null
            else ObjectSearch.resolve(hit,inputs(access.copy(privateScopes=access.privateScopes.intersect(setOf(hit.kind)))),access.privateScopes)
        }
}
