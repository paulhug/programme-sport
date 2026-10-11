package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Host must supply its current authorised scope on each call. No scope is saved or inferred
 * from Assistant consent. Health archive, measurements and conversations are never indexed. */
internal data class ObjectSearchAccess(val privateScopes:Set<ObjectKind> = emptySet(),val healthActivitiesAllowed:Boolean=false) {
    init {require(privateScopes.all {it in ObjectSearch.privateKinds})}
}

/** Android adapter to the actual encrypted journal, not a demonstration snapshot. No second
 * index/cache: each search and each selection reads current heads and rechecks current access. */
internal class AppObjectSearch(private val pack:Pack,private val repo:Repository) {
    private val storageKinds=mapOf(ObjectKind.PROGRAM to "goal_program",ObjectKind.GOAL to "goal",
        ObjectKind.SESSION to "session",ObjectKind.ACTIVITY to "activity",ObjectKind.ROUTE to "route")
    private fun globalKinds(personal:Boolean)=if(personal)storageKinds.values.toSet()+"equipment" else emptySet()
    /** No private head IDs are read until the user enables the personal perimeter. */
    fun globalRevisions(personal:Boolean):Flow<List<String>> =
        if(personal)repo.objectSearchRevisions(globalKinds(true)) else flowOf(emptyList())
    /** Current authorised heads for the accepted global search; owned equipment is personal too. */
    suspend fun globalSnapshot(personal:Boolean):Snapshot = withContext(Dispatchers.IO) {
        val kinds=globalKinds(personal)
        Snapshot(repo.currentKinds(kinds),true)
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
