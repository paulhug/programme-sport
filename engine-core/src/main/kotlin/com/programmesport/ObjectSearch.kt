package com.programmesport


/** Canonical object search. Pure matching; no persistent index, navigation layout or editorial rank. */
enum class ObjectKind { EXERCISE, EQUIPMENT, DEFINITION, TEMPLATE, PROGRAM, GOAL, SESSION, ACTIVITY, ROUTE, DESTINATION }
data class ObjectSearchInputs(val pack: Pack?, val programs: List<GoalProgram> = emptyList(), val goals: List<Goal> = emptyList(),
    val sessions: List<Session> = emptyList(), val activities: List<Activity> = emptyList(), val routes: List<RunningRoute> = emptyList(), val healthActivitiesAllowed: Boolean = false) { override fun toString()="ObjectSearchInputs(REDACTED)" }
data class ObjectHit(val kind: ObjectKind, val id: String, val label: String) { override fun toString()="ObjectHit(REDACTED)" }
data class ObjectSearchSlice(val hits: List<ObjectHit>, val limited: Boolean, val omittedPrivateKinds: Set<ObjectKind>)

object ObjectSearch {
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
        if(ObjectKind.DESTINATION in kinds)AppDestinations.all.forEach {offer(ObjectKind.DESTINATION,it.id,it.title,listOf(AppDestinations.haystack(it)))}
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
        if(ObjectKind.ACTIVITY in privateScopes && ObjectKind.ACTIVITY in kinds)input.activities.filter { input.healthActivitiesAllowed || !AssistantModelPrivacy.containsHealth(it) }.forEach {
            offer(ObjectKind.ACTIVITY,it.id,it.sport,listOfNotNull(it.sport,it.notes))}
        if(ObjectKind.ROUTE in privateScopes && ObjectKind.ROUTE in kinds)input.routes.forEach {
            offer(ObjectKind.ROUTE,it.id,it.name,listOf(it.name))}
        return ObjectSearchSlice(found,limited,omitted)
    }
}

/** Resolution rechecks canonical identity and access, including after modification/deletion.
 * Each target contains the actual object; consumers choose the existing Android navigation. */
sealed class ObjectSearchTarget {
    final override fun toString()="ObjectSearchTarget(REDACTED)"
    data class Feature(val value:AppDestinations.Destination):ObjectSearchTarget()
    data class ExerciseItem(val value:Exercise):ObjectSearchTarget()
    data class EquipmentItem(val value:Equipment):ObjectSearchTarget()
    data class Definition(val value:GlossaryTerm):ObjectSearchTarget()
    data class Template(val value:Plan):ObjectSearchTarget()
    data class Program(val value:GoalProgram):ObjectSearchTarget()
    data class GoalItem(val value:Goal):ObjectSearchTarget()
    data class SessionItem(val value:Session):ObjectSearchTarget()
    data class ActivityItem(val value:Activity):ObjectSearchTarget()
    data class Route(val value:RunningRoute):ObjectSearchTarget()
}
fun ObjectSearch.resolve(hit:ObjectHit,input:ObjectSearchInputs,privateScopes:Set<ObjectKind> = emptySet()):ObjectSearchTarget? {
    require(privateScopes.all {it in privateKinds})
    if(hit.kind in privateKinds && hit.kind !in privateScopes)return null
    return when(hit.kind) {
        ObjectKind.DESTINATION -> AppDestinations.byId(hit.id)?.let(ObjectSearchTarget::Feature)
        ObjectKind.EXERCISE -> input.pack?.exercises?.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::ExerciseItem)
        ObjectKind.EQUIPMENT -> input.pack?.equipment?.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::EquipmentItem)
        ObjectKind.DEFINITION -> input.pack?.glossary?.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::Definition)
        ObjectKind.TEMPLATE -> input.pack?.templates?.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::Template)
        ObjectKind.PROGRAM -> input.programs.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::Program)
        ObjectKind.GOAL -> input.goals.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::GoalItem)
        ObjectKind.SESSION -> input.sessions.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::SessionItem)
        ObjectKind.ACTIVITY -> input.activities.firstOrNull {it.id==hit.id && (input.healthActivitiesAllowed || !AssistantModelPrivacy.containsHealth(it))}?.let(ObjectSearchTarget::ActivityItem)
        ObjectKind.ROUTE -> input.routes.firstOrNull {it.id==hit.id}?.let(ObjectSearchTarget::Route)
    }
}
