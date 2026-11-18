package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** An expired intention is unconfirmed, never proof of inactivity, failure or a realized dose. */
object PlannedSessionFollowUp {
    data class Intention(val activity: Activity, val source: SourceRef, val civilDate: LocalDate,
        val sourceZoneId: String, val originPlanId: String?)
    data class Reading(val intentions: List<Intention>, val next: SportPlanner.ProposedSession?,
        val alreadyPlanned: List<SourceRef>, val reasonsFr: List<String>, val journalRevisions: List<String>,
        val requiresPlacementReview: Boolean = true) {
        override fun toString()="PlannedSessionFollowUp.Reading(REDACTED)"
    }

    /** Shared legacy boundary: an actual/started/cancelled head never leaves its stale intention reserved. */
    internal fun pending(activities: List<Activity>, input: Input): List<Activity> {
        val superseded=(input.activities+activities).filter { it.state !in setOf(ActivityState.PLANNED,ActivityState.PROPOSED) }
            .map { it.id }.toSet() + input.sessions.map { it.id }
        return activities.filter { it.state==ActivityState.PLANNED && it.id !in superseded }.distinct()
    }
    internal fun origin(activity: Activity): String? = PlannedSessionProvenance.read(activity)?.planId

    /** SessionOnDemand stamps its kind with the review clock, not a distinct programme identity. */
    internal fun recipe(id: String): String {
        val known=SessionKind.entries.firstOrNull { kind ->
            id.startsWith("on-demand-${kind.name.lowercase()}-") &&
                id.removePrefix("on-demand-${kind.name.lowercase()}-").toLongOrNull()?.let {it>=0}==true
        }
        return known?.let {"on-demand:${it.name}"} ?: id
    }

    fun read(pack: Pack, snapshot: SportJournalSnapshot, now: Long, horizonDays: Int = 7): Reading {
        val all=snapshot.entries.filter { it.kind=="activity" && !it.deleted }
            .map { Codec.json.decodeFromString<Activity>(it.payload) }
        val heads=snapshot.entries.filter { it.kind=="activity" && !it.deleted }.associateBy { it.entity }
        return read(pack,UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements,plannedActivities=all),
            now,horizonDays,snapshot.revision) { activity -> SourceRef("activity",activity.id,heads[activity.id]?.id,activity.at) }
    }

    fun read(pack: Pack, facts: UserTrajectoryFacts, now: Long, horizonDays: Int = 7): Reading =
        read(pack,facts,now,horizonDays,emptyList()) { SourceRef("activity",it.id,null,it.at) }

    private fun read(pack: Pack, facts: UserTrajectoryFacts, now: Long, horizonDays: Int,
        revisions: List<String>, source: (Activity)->SourceRef): Reading {
        require(horizonDays in 1..31)
        val input=facts.input.copy(activities=facts.input.activities.filter(ActivityFacts::isTrainingInput))
        val zone=ZoneId.of(input.settings.timeZoneId ?: ZoneId.systemDefault().id)
        val pending=pending(facts.plannedActivities,facts.input)
        val conflicting=pending.groupBy { it.id }.values.any { it.distinct().size>1 }
        val intentions=pending.mapNotNull { a ->
            val sourceZone=ActivityCivilTime.zone(a,zone)
            val day=Instant.ofEpochMilli(a.at).atZone(sourceZone).toLocalDate()
            val today=Instant.ofEpochMilli(now).atZone(sourceZone).toLocalDate()
            if(!day.isBefore(today)) return@mapNotNull null
            val estimate=if(a.targets.isEmpty()) 0L else runCatching { Coach.estimateMinutes(WeekActions.adoptedPlan(a))*60L }.getOrDefault(0L)
            val duration=maxOf(a.duration?.takeIf {it>0} ?: 0L,estimate)
            val end=if(duration>0) runCatching { Math.addExact(a.at,Math.multiplyExact(duration,1000L)) }.getOrNull()
                else day.plusDays(1).atStartOfDay(sourceZone).toInstant().toEpochMilli()
            if(end==null || end>now) return@mapNotNull null
            Intention(a,source(a),day,sourceZone.id,origin(a))
        }.sortedWith(compareBy<Intention> { it.activity.at }.thenBy { it.activity.id })
        if(intentions.isEmpty()) return Reading(emptyList(),null,emptyList(),emptyList(),revisions)
        val reasons=mutableListOf("${intentions.size} séance(s) prévue(s) dont la journée est passée sans réalisation renseignée. Ce n’est pas une preuve d’inactivité ni un échec enregistré.",
            "Les intentions restent au journal. Aucune séance n’est annulée, déplacée ou ajoutée automatiquement ; aucune dette ni séance de rattrapage n’est créée.")
        if(conflicting) return Reading(intentions,null,emptyList(),reasons+"Des intentions de même identité se contredisent : relis leurs sources avant toute proposition.",revisions)
        if(input.live || input.sessions.any {it.finished==null}) return Reading(intentions,null,emptyList(),reasons+"Une séance est en cours : termine-la avant de préparer la suivante.",revisions)
        val planner=SportPlanner.plan(pack,input,facts.engagements,now,horizonDays,
            WeeklyBudgets.availability(input.settings),plannedActivities=pending)
        val until=Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(horizonDays.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        val owners=intentions.associateWith { PlannedSessionProvenance.read(it.activity) }
        val attributed=owners.values.all { it?.attributed==true }
        fun sameOwnerRecipe(a: Activity, intention: Intention): Boolean {
            val owner=owners[intention] ?: return false
            val future=PlannedSessionProvenance.read(a) ?: return false
            return future.attributed && future.goalId==owner.goalId && future.programId==owner.programId &&
                recipe(future.planId)==recipe(owner.planId)
        }
        val origins=intentions.mapNotNull {it.originPlanId?.let(::recipe)}.toSet()
        val upcoming=pending.filter { a -> a.at in now until until &&
            if(attributed) intentions.any {sameOwnerRecipe(a,it)} else origin(a)?.let(::recipe) in origins }
        val uncovered=if(attributed) intentions.filter { intention -> upcoming.none {sameOwnerRecipe(it,intention)} } else intentions
        val next=planner.proposals.sortedBy {it.slot.startAt}.firstOrNull { proposal ->
            if(attributed) uncovered.any { intention ->
                val owner=owners.getValue(intention)!!
                proposal.placedForGoalId==owner.goalId && input.goals.any {it.id==owner.goalId && it.programId==owner.programId} &&
                    proposal.proposal.plan?.plan?.sport==intention.activity.sport
            } else upcoming.isEmpty() && proposal.proposal.plan?.plan?.sport in intentions.map {it.activity.sport}.toSet()
        }
        if(upcoming.isNotEmpty()) reasons += if(attributed)
            "Des intentions de la même famille moteur sont déjà prévues pour leurs objectifs et rattachements d’origine. Elles restent réservées ; aucune copie n’est ajoutée pour les rattraper."
        else "Une intention de la même famille moteur est déjà prévue dans cet horizon : relis cette séance, aucune deuxième proposition n’est ajoutée pour la rattraper."
        if(!attributed) reasons += "L’objectif d’origine des anciennes intentions n’est pas attribué ; cette lecture reste limitée à leur famille moteur."

        if(next!=null) reasons += listOf(next.reason,
            "Prochaine proposition normale recalculée par le moteur avec les réalisations, la fatigue, le matériel, les contraintes et les réservations actuels ; aucune ancienne dose n’est recopiée.",
            "L’heure et le contenu attendent une nouvelle revue et confirmation au placement.")
        else if(upcoming.isEmpty()) reasons += planner.discarded.ifEmpty {listOf("Aucune prochaine proposition compatible dans cet horizon ; relis les disponibilités et les contraintes.")}
        return Reading(intentions,next,upcoming.map(source),reasons.distinct(),revisions)
    }
}
