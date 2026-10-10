package com.programmesport.production

import com.programmesport.*

/** Candidate, test/tool classpath only. Does not read a repository or choose a navigation/rank. */
enum class ObjectKind { EXERCISE, EQUIPMENT, DEFINITION, TEMPLATE, PROGRAM, GOAL, SESSION, ACTIVITY, ROUTE }
data class ObjectSearchInputs(val pack: Pack?, val programs: List<GoalProgram> = emptyList(), val goals: List<Goal> = emptyList(),
    val sessions: List<Session> = emptyList(), val activities: List<Activity> = emptyList(), val routes: List<RunningRoute> = emptyList())
data class ObjectHit(val kind: ObjectKind, val id: String, val label: String)
data class ObjectSearchSlice(val hits: List<ObjectHit>, val limited: Boolean, val omittedPrivateKinds: Set<ObjectKind>)

object ObjectSearchBridge {
    val privateKinds=setOf(ObjectKind.PROGRAM,ObjectKind.GOAL,ObjectKind.SESSION,ObjectKind.ACTIVITY,ObjectKind.ROUTE)
    /** Callers supply objects already readable in their consent context. Explicit scopes are a
     * SECOND boundary, never a permission request/grant. Empty query returns no bulk listing.
     * Source order is retained; Claude owns ranking, layout, labels and navigation. */
    fun find(query: String, input: ObjectSearchInputs, privateScopes: Set<ObjectKind> = emptySet(),
        kinds: Set<ObjectKind> = ObjectKind.entries.toSet(), limit: Int = 50): ObjectSearchSlice {
        require(limit in 1..500 && privateScopes.all {it in privateKinds})
        val omitted=privateKinds.intersect(kinds)-privateScopes
        if(query.take(200).none {it.isLetterOrDigit()})return ObjectSearchSlice(emptyList(),false,omitted)
        val found=ArrayList<ObjectHit>()
        var limited=false
        val seen=hashSetOf<Pair<ObjectKind,String>>()
        fun offer(kind: ObjectKind,id: String,label: String,words: List<String>) {
            if(limited || kind !in kinds || !seen.add(kind to id) || !ContentSearch.matches(query,words))return
            if(found.size==limit)limited=true else found+=ObjectHit(kind,id,label)
        }
        input.pack?.let { p ->
            if(ObjectKind.EXERCISE in kinds)p.exercises.forEach {offer(ObjectKind.EXERCISE,it.id,it.fr,listOf(it.fr,it.en)+it.aliases)}
            if(ObjectKind.EQUIPMENT in kinds)p.equipment.forEach {offer(ObjectKind.EQUIPMENT,it.id,it.name,listOf(it.name))}
            if(ObjectKind.DEFINITION in kinds)p.glossary.forEach {offer(ObjectKind.DEFINITION,it.id,it.term,listOf(it.term,it.definition)+it.aliases)}
            if(ObjectKind.TEMPLATE in kinds)p.templates.forEach {offer(ObjectKind.TEMPLATE,it.id,it.name,listOf(it.name))}
        }
        // Check scopes BEFORE reading private labels/prose; neither counts nor IDs escape denial.
        if(ObjectKind.PROGRAM in privateScopes && ObjectKind.PROGRAM in kinds)input.programs.forEach {
            offer(ObjectKind.PROGRAM,it.id,it.title,listOfNotNull(it.title,it.description))}
        if(ObjectKind.GOAL in privateScopes && ObjectKind.GOAL in kinds)input.goals.forEach {
            offer(ObjectKind.GOAL,it.id,it.name,listOf(it.name))}
        if(ObjectKind.SESSION in privateScopes && ObjectKind.SESSION in kinds)input.sessions.forEach {
            offer(ObjectKind.SESSION,it.id,it.plan.name,listOf(it.plan.name))}
        if(ObjectKind.ACTIVITY in privateScopes && ObjectKind.ACTIVITY in kinds)input.activities.forEach {
            offer(ObjectKind.ACTIVITY,it.id,it.sport,listOfNotNull(it.sport,it.notes))}
        if(ObjectKind.ROUTE in privateScopes && ObjectKind.ROUTE in kinds)input.routes.forEach {
            offer(ObjectKind.ROUTE,it.id,it.name,listOf(it.name))}
        return ObjectSearchSlice(found,limited,omitted)
    }
}
