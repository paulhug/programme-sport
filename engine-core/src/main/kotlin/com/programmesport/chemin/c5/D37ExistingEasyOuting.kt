package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.WorkType
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathSessionCandidate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A supplied outing, never a request to manufacture more training. Not a write permit. */
class D37ExistingEasyOuting private constructor(val plan: Plan) {
    companion object {
        fun from(source: RunSessionsOnDemand.Explained): D37ExistingEasyOuting? {
            val plan = source.report.plan ?: return null
            val work = plan.steps.filter { it.block == Block.MAIN }
            return plan.takeIf { source.report.blockers.isEmpty() && work.isNotEmpty() && work.all { step ->
                source.intents[step.id]?.let { it.effort == Effort.EASY && it.workType == WorkType.EASY_RUN } == true
            } && safeShape(it) }?.let(::D37ExistingEasyOuting)
        }

        /** D35 has already prescribed this easy outing; this factory never invokes its solver. */
        fun fromDownhill(source: D35Downhill.Report): D37ExistingEasyOuting? = source.plan?.takeIf {
            source.blockers.isEmpty() && it.id == "d35-downhill-run" && safeShape(it) &&
                it.steps.count { step -> step.id == D35Downhill.SEGMENT } == 1
        }?.let(::D37ExistingEasyOuting)

        /** Exact member of a fresh C4 project, not a plan supplied by a note or a model response. */
        fun fromCandidate(candidate: PathSessionCandidate, project: PathProject, facts: PathFacts): D37ExistingEasyOuting? {
            if (!facts.understandingConfirmed || project.canonicalRevision != facts.canonicalRevision ||
                project.at != facts.at || project.sessions.singleOrNull { it.id == candidate.id } != candidate) return null
            val plan = candidate.plan
            val knownEasy = candidate.methodId == "eccentric-downhill-run" && plan.id == "d35-downhill-run" ||
                candidate.methodId == "running-flat" && plan.id.startsWith("custom-running-easy-") ||
                candidate.methodId == UltraRunning.METHOD && candidate.methodVersion == UltraRunning.VERSION &&
                    (plan.id.startsWith("ultra-running-j1-custom-running-easy-") ||
                        plan.id.startsWith("ultra-running-j2-custom-running-easy-") ||
                        plan.id.startsWith("custom-running-easy-"))
            return plan.takeIf { knownEasy && safeShape(it) }?.let(::D37ExistingEasyOuting)
        }

        private fun safeShape(plan: Plan): Boolean = plan.sport == "run" && !plan.calibration &&
            plan.steps.isNotEmpty() && plan.steps.map { it.id }.distinct().size == plan.steps.size &&
            plan.steps.none { it.hard || D37PracticeHistory.isPractice(it.id) } &&
            plan.steps.filter { it.block == Block.MAIN }.all {
                it.exercise == "run" && it.sets == 1 && it.seconds?.let { seconds -> seconds > 0 } == true &&
                    it.reps == null && it.distanceM == null && it.rest == 0 && it.load.kind == LoadKind.BODYWEIGHT
            }
    }
}

/** Snapshot supplied by the caller's already-authorized classifier; no Health read or threshold here. */
data class D37ShortSleepSignal(val at: Long, val forCivilDay: LocalDate, val alreadyRead: Boolean, val short: Boolean) {
    override fun toString() = "D37ShortSleepSignal(PRIVATE)"
}

data class D37PracticeReport(val original: Plan, val plan: Plan?, val applied: Boolean,
    val blockers: List<String>, val notes: List<String>) {
    val writes: Boolean get() = false
}

/** Closed, versioned machine identities retained in canonical targets. Never parse instruction/notes prose. */
internal object D37PracticeHistory {
    const val DESCENT = "d37-technical-v1/"
    const val NIGHT = "d37-night-v1/"
    fun isPractice(id: String) = id.startsWith(DESCENT) || id.startsWith(NIGHT)
    fun day(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    fun canonical(journal: SelfJournal, now: Long): List<Activity>? {
        val entries = journal.entries
        if (entries.map { it.kind to it.entity }.distinct().size != entries.size || entries.map { it.id }.distinct().size != entries.size) return null
        val rows = entries.filter { it.kind == "activity" && !it.deleted }
        val activities = runCatching { rows.map { entry ->
            require(entry.recorded in 0..now)
            Codec.json.decodeFromString<Activity>(entry.payload).also {
                require(it.id == entry.entity && it.at >= 0 && (ActivityFacts.isIntent(it) || it.at <= now))
            }
        } }.getOrNull() ?: return null
        // Training input intentionally excludes PLANNED/PROPOSED heads. They still reserve practice cadence.
        if (journal.input.activities.any { value -> activities.none { it == value } }) return null
        if (activities.any { value -> ActivityFacts.isTrainingInput(value) &&
                journal.input.activities.none { it == value } }) return null
        return activities
    }

    fun relevant(a: Activity, now: Long): Boolean = ActivityFacts.isIntent(a) || ActivityFacts.isObserved(a) && a.at <= now
    fun spacing(activities: List<Activity>, prefix: String, now: Long, startAt: Long, zone: ZoneId, days: Long,
        targetDay: LocalDate = day(startAt, zone)): Boolean =
        activities.none { a -> relevant(a, now) && a.targets.any { it.id.startsWith(prefix) } &&
            (if (prefix == NIGHT) nightOf(a, zone)?.let { abs(ChronoUnit.DAYS.between(it, targetDay)) < days } ?: true
                else abs(ChronoUnit.DAYS.between(day(a.at, zone), targetDay)) < days) }

    fun nightOf(activity: Activity, zone: ZoneId): LocalDate? {
        val marker = activity.targets.singleOrNull { it.id.startsWith(NIGHT) }?.id ?: return null
        val date = runCatching { LocalDate.parse(marker.removePrefix(NIGHT).substringBefore('/')) }.getOrNull() ?: return null
        return date.takeIf { day(activity.at, zone) in setOf(it, it.plusDays(1)) }
    }

    fun hardOn(activities: List<Activity>, journal: SelfJournal, now: Long, civilDay: LocalDate, zone: ZoneId): Boolean =
        activities.any { relevant(it, now) && day(it.at, zone) == civilDay && it.targets.any { target -> target.hard } } ||
            journal.input.sessions.any { session -> session.started <= now && day(session.started, zone) == civilDay && session.plan.steps.any { it.hard } }

    fun commonBlockers(base: Plan, journal: SelfJournal, now: Long, startAt: Long, zone: ZoneId): List<String> = buildList {
        if (startAt < now || now < 0) add("Choisis une date à venir pour cette sortie.")
        if (journal.input.settings.timeZoneId != zone.id) add("Le fuseau doit être celui de la sortie et de ton planning.")
        if (journal.input.live || journal.input.declined || journal.input.sessions.any { it.finished == null }) add("Repos choisi ou séance en cours : cette pratique attend.")
        val active = journal.input.pain.filter { RestrictionGate.isOpen(it, now) }
        if (RestrictionGate.redFlag(active, now) || active.any { pain ->
                RestrictionGate.unmapped(pain.rules).isNotEmpty() || "no_run" in pain.rules || "no_impact" in pain.rules ||
                    BodyLocation.affects(pain.zone, setOf("genou", "cheville"))
            }) add("Une douleur ou restriction active suspend cette pratique. Relis la sortie avant de partir.")
        if (base.steps.any { it.hard }) add("Cette pratique demande une sortie facile déjà prescrite.")
    }
}
