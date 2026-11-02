package com.programmesport.chemin.c5

import com.programmesport.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** D37 rehearsal of an existing easy outing. Never claims readiness or changes its dose/intensity. */
object NightRehearsal {
    const val SCOPE = "terrain.night:declared_rehearsal"
    const val METHOD = "method:night_rehearsal_v1"
    data class Checklist(val lightsCharged: Boolean? = null, val routeDoneByDay: Boolean? = null,
        val contactAndReturnTime: Boolean? = null, val warmClothing: Boolean? = null) {
        val complete get() = lightsCharged == true && routeDoneByDay == true && contactAndReturnTime == true && warmClothing == true
    }
    enum class Fatigue { NOT_STRONG, STRONG, UNKNOWN }
    data class Request(val startAt: Long, val zoneId: String, val routeId: String, val nightOf: LocalDate?, val nightExplicitlyChosen: Boolean,
        val checklist: Checklist, val fatigue: Fatigue?, val deadline: LocalDate? = null,
        val sleep: D37ShortSleepSignal? = null)

    fun cadenceDays(civilDay: LocalDate, deadline: LocalDate?): Long =
        if (deadline != null && ChronoUnit.DAYS.between(civilDay, deadline) in 0..55) 7 else 14

    fun apply(existing: D37ExistingEasyOuting, journal: SelfJournal, now: Long, request: Request): D37PracticeReport {
        val base = existing.plan
        val notes = listOf("Même sortie, même durée et même intensité. Cette répétition sert la sécurité et l'habitude, pas un niveau.",
            "Le manque de sommeil en ultra reste hors de ce périmètre.")
        fun refused(reason: String) = D37PracticeReport(base, null, false, listOf(reason), notes)
        val zone = runCatching { ZoneId.of(request.zoneId) }.getOrNull() ?: return refused("Précise le fuseau de la sortie.")
        D37PracticeHistory.commonBlockers(base, journal, now, request.startAt, zone).firstOrNull()?.let { return refused(it) }
        val activities = D37PracticeHistory.canonical(journal, now) ?: return refused("Relis le journal : les sorties prévues et réalisées ne sont pas cohérentes.")
        if (request.routeId.isBlank() || request.routeId.length > 200) return refused("Choisis l'itinéraire de cette répétition.")
        val nightOf = request.nightOf ?: return refused("Précise la nuit choisie, y compris pour un départ après minuit.")
        val startDay = D37PracticeHistory.day(request.startAt, zone)
        if (startDay !in setOf(nightOf, nightOf.plusDays(1))) return refused("La date de départ ne correspond pas à la nuit choisie.")
        if (!request.nightExplicitlyChosen || !request.checklist.complete)
            return D37PracticeReport(base, base, false, listOf("Un point manque ou la nuit n'est pas choisie : la sortie reste de jour."), notes)
        if (request.fatigue == Fatigue.STRONG) return refused("Fatigue forte déclarée : la proposition de nuit est retirée, sans jugement.")
        val sleep = request.sleep
        // Authorization and actual reading precede access to the classified health value. No new read/threshold.
        if (sleep != null && sleep.alreadyRead && sleep.at in 0..now && sleep.forCivilDay == nightOf &&
            HealthGate.admits(journal.input.settings, journal.health, sleep.at) && sleep.short)
            return refused("Sommeil court déjà lu avec ton autorisation : la proposition de nuit est retirée.")
        if (D37PracticeHistory.hardOn(activities, journal, now, nightOf, zone))
            return refused("La nuit suit une séance difficile : garde la sortie de jour.")
        // No canonical target classification means unknown, never an empty or EASY day.
        // RPE, provider names and imported prose cannot manufacture an effort classification.
        if (activities.any { D37PracticeHistory.relevant(it, now) &&
                D37PracticeHistory.day(it.at, zone) == nightOf && it.targets.isEmpty() })
            return refused("Une activité de cette journée a un effort inconnu : garde la sortie de jour.")
        val cadence = cadenceDays(nightOf, request.deadline)
        if (!D37PracticeHistory.spacing(activities, D37PracticeHistory.NIGHT, now, request.startAt, zone, cadence, nightOf))
            return refused("Garde au moins $cadence jours entre les sorties de nuit, prévues ou réalisées.")
        val step = base.steps.firstOrNull { it.block == Block.MAIN && it.exercise == "run" }
            ?: return refused("La sortie facile n'a pas de segment de course existant.")
        if (base.steps.any { step.id in it.dependsOn }) return refused("Ce segment a des dépendances : relis la sortie avant de le modifier.")
        val marked = step.copy(id = D37PracticeHistory.NIGHT + nightOf.toString() + "/" + step.id,
            instruction = step.instruction + "\nSortie de nuit choisie : vérifie la liste avant de partir et renonce si une condition manque.")
        return D37PracticeReport(base, base.copy(steps = base.steps.map { if (it.id == step.id) marked else it }), true, emptyList(),
            notes + if (request.fatigue == null || request.fatigue == Fatigue.UNKNOWN) listOf("Fatigue non précisée ; elle n'est pas supposée faible.") else emptyList())
    }

    /** Completed marked work is a reported fact, never a preparedness level. Planned targets alone count zero. */
    fun completedCount(journal: SelfJournal, now: Long): Int? {
        val activities = D37PracticeHistory.canonical(journal, now) ?: return null
        return activities.count { activity -> ActivityFacts.isCompleted(activity) && activity.at <= now &&
            runCatching { D37PracticeHistory.nightOf(activity, ZoneId.of(activity.zone)) }.getOrNull() != null &&
            activity.targets.any { target -> target.id.startsWith(D37PracticeHistory.NIGHT) &&
                activity.sets.any { it.step == target.id && it.at in activity.at..now && it.techniqueOk == true && (it.seconds ?: 0) > 0 } } }
    }
}
