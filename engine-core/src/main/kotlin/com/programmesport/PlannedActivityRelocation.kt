package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/** Ephemeral domain proposal. The repository must compare its revisions and revalidate before writing. */
class PlannedActivityMove private constructor(val before: Activity, val after: Activity,
    val journalRevisions: List<String>, val estimatedMinutes: Int, val reasonsFr: List<String>) {
    companion object {
        internal fun issued(before: Activity, after: Activity, revisions: List<String>, minutes: Int,
            reasons: List<String>) = PlannedActivityMove(before,after,revisions.toList(),minutes,reasons.toList())
    }
}

/** Relocates an adopted plan; it never creates a result, adjusts a dose or invents a free slot. */
object PlannedActivityRelocation {
    fun prepare(pack: Pack, snapshot: SportJournalSnapshot, activityId: String, targetAt: Long,
        zone: ZoneId, now: Long): PlannedActivityMove {
        val input=snapshot.input
        val all=snapshot.entries.filter { it.kind=="activity" && !it.deleted }
            .map { Codec.json.decodeFromString<Activity>(it.payload) }
        val before=requireNotNull(all.singleOrNull { it.id==activityId }) { "Cette séance prévue n'existe plus. Relis la semaine." }
        require(before.state==ActivityState.PLANNED && before.sets.isEmpty()) {
            "Seule une séance prévue sans résultat peut être déplacée ; le réalisé conserve sa date."
        }
        require(before.course==null) { "Cette séance est associée à un cours : déplace l'engagement lui-même pour conserver son occurrence confirmée." }
        require(targetAt>=now) { "Choisis un horaire à venir : aucune séance n'est déplacée dans le passé." }
        require(before.at!=targetAt || before.zone!=zone.id) { "La date et le fuseau sont déjà ceux de cette séance." }
        require(!input.live && input.sessions.none { it.finished==null } && all.none { it.state==ActivityState.STARTED }) {
            "Termine la séance active avant de modifier la semaine."
        }
        require(before.targets.isNotEmpty()) { "Cette séance prévue ne porte pas de prescription vérifiable : son déplacement doit être préparé depuis son programme." }
        require(input.settings.availability[before.sport]?.let { it=="active" } != false) {
            "Cette discipline est en pause ou indisponible dans tes réglages."
        }
        val restZone=ZoneId.of(input.settings.timeZoneId ?: ZoneId.systemDefault().id)
        val targetRestDay=Instant.ofEpochMilli(targetAt).atZone(restZone).toLocalDate()
        val currentRestDay=Instant.ofEpochMilli(now).atZone(restZone).toLocalDate()
        require(!(targetRestDay==currentRestDay && input.declined) &&
            !DayRestDecision.declined(input.decisions,input.activities.filter { it.at<=now },targetAt,restZone)) {
            "Tu as choisi le repos pour cette journée civile : reprends explicitement les propositions ou choisis un autre jour."
        }
        val plan=WeekActions.adoptedPlan(before)
        val validatorErrors=Validator(pack).errors(plan,input.equipment)
        require(validatorErrors.isEmpty()) { validatorErrors.joinToString(" · ") }
        require(!RestrictionGate.redFlag(input.pain,now)) { "Un signal d'alerte actif interdit de préparer ce déplacement sportif." }
        // Current facts may decay until the chosen date; planned/future events never become completed evidence.
        val factual=input.copy(activities=input.activities.filter { it.at<=now && ActivityFacts.isCompleted(it) })
        val observed=input.copy(activities=input.activities.filter { it.at<=now && ActivityFacts.isTrainingInput(it) })
        val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(targetAt),ZoneOffset.UTC))
        // Partial work contributes to fatigue, while completed-only prerequisite rules stay unchanged.
        val state=engine.replay(observed)
        val safety=plan.steps.flatMap { engine.stepSafetyErrors(it,factual,plan.calibration,state) }.distinct()
        require(safety.isEmpty()) { safety.joinToString(" · ") }

        // Keep the adopted duration intact; use the larger existing budget estimate conservatively.
        val durationSeconds=maxOf(before.duration?.takeIf { it>0 } ?: 0L,Coach.estimateMinutes(plan)*60L)
        require(durationSeconds in 1..86_400L) { "La durée prévue n'est pas vérifiable dans une journée." }
        require(targetAt<=Long.MAX_VALUE-durationSeconds*1000L) { "Cet horaire dépasse les limites de date prises en charge." }
        val endAt=targetAt+durationSeconds*1000L
        val minutes=ceil(durationSeconds/60.0).toInt()
        val date=Instant.ofEpochMilli(targetAt).atZone(zone).toLocalDate()
        val windows=input.settings.windows
        fun minute(text: String): Int? {
            val match=Regex("""(\d{1,2}):(\d{2})""").matchEntire(text) ?: return null
            val hour=match.groupValues[1].toInt(); val min=match.groupValues[2].toInt()
            return (hour*60+min).takeIf { hour in 0..23 && min in 0..59 }
        }
        val from=windows.firstOrNull()?.let(::minute)
        val until=windows.lastOrNull()?.let(::minute)
        require(windows.size>=2 && from!=null && until!=null && until>from) {
            "Renseigne une fenêtre horaire valide pour vérifier ce déplacement."
        }
        val start=CivilInstant.exactOrNull(date,from,zone)
        require(start!=null) { "Le début de ta disponibilité est ambigu ou inexistant à cette date ; précise l'horaire." }
        val end=CivilInstant.windowEnd(date,until,zone)
        require(targetAt>=start && endAt<=end) { "La séance entière doit tenir dans ta fenêtre horaire disponible." }
        input.settings.coachMaxMinutes?.let { limit ->
            require(limit>0 && minutes<=limit) { "La séance dépasse ton temps disponible par séance ($limit min)." }
        }
        require(WeeklyBudgets.issues(input.settings.weeklyMinutes).isEmpty()) { WeeklyBudgets.INVALID_STORED }
        val dayBudget=WeeklyBudgets.availability(input.settings)?.minutesByDay?.get(date.dayOfWeek.value)
        fun duration(a: Activity): Long? {
            val saved=a.duration?.takeIf { it>0 }
            if(a.state!=ActivityState.PLANNED || a.targets.isEmpty()) return saved
            val estimate=Coach.estimateMinutes(WeekActions.adoptedPlan(a))*60L
            return maxOf(saved ?: 0L,estimate)
        }
        val others=all.filter { it.id!=before.id && it.state in setOf(ActivityState.PLANNED,ActivityState.COMPLETED,ActivityState.PARTIAL,ActivityState.STARTED) }
        fun ends(a: Activity): Long? = duration(a)?.let { seconds ->
            if(seconds>Long.MAX_VALUE/1000 || a.at>Long.MAX_VALUE-seconds*1000) Long.MAX_VALUE
            else a.at+seconds*1000
        }
        val dayStart=CivilInstant.startOfDay(date,zone)
        val dayEnd=CivilInstant.startOfDay(date.plusDays(1),zone)
        fun dayMinutes(fromAt: Long,untilAt: Long): Long {
            val f=maxOf(fromAt,dayStart); val t=minOf(untilAt,dayEnd)
            return if(t<=f) 0 else ceil((t-f)/60_000.0).toLong()
        }
        fun overlaps(fromAt: Long,untilAt: Long) = targetAt<untilAt && fromAt<endAt
        require(others.none { other ->
            val finish=ends(other)
            if(finish==null) other.state==ActivityState.PLANNED && PlannedActivityCalendar.sourceDay(other,zone).let {
                it.untilAt>now && overlaps(it.fromAt,it.untilAt)
            } else overlaps(other.at,finish)
        }) { "Ce créneau chevauche une autre activité enregistrée ou prévue ; choisis un autre horaire." }

        fun hardQualities(steps: List<Step>) = steps.filter { it.hard }.flatMap { st ->
            pack.exercises.find { it.id==st.exercise }?.transfers.orEmpty().filterValues { it>0 }.keys
        }.toSet()
        val hard=hardQualities(before.targets)
        fun recoveryHours(other: Set<String>) = pack.qualities.filter { it.id in hard.intersect(other) }.maxOfOrNull { it.hardHours } ?: 0.0
        fun separated(fromAt: Long,untilAt: Long,hours: Double) =
            maxOf(targetAt-untilAt,fromAt-endAt,0L)/3_600_000.0>=hours
        others.filter { it.state==ActivityState.PLANNED && it.at>=now }.forEach { other ->
            val hours=recoveryHours(hardQualities(other.targets))
            if(hours>0) require(ends(other)?.let { separated(other.at,it,hours) } == true) {
                "Ce déplacement rapprocherait deux travaux difficiles sollicitant les mêmes capacités : conserve leur récupération."
            }
        }
        // Reuse canonical recurrence, cancellation, move and DST ambiguity rules, including cross-midnight events.
        val lookAround=ceil((pack.qualities.filter { it.id in hard }.maxOfOrNull { it.hardHours } ?: 0.0)/24)
            .toLong().coerceIn(0,365)+1
        val planning=SportPlanner.plan(pack,input.copy(settings=input.settings.copy(timeZoneId=zone.id)),snapshot.engagements,
            CivilInstant.startOfDay(date.minusDays(lookAround),zone),(lookAround*2+1).toInt(),commitmentsOnly=true)
        val commitments=planning.occurrences.filter { !it.cancelled }.map { it.movedTo ?: it }
        require(commitments.none { overlaps(it.startAt,it.startAt+it.minutes*60_000L) }) {
            "Ce créneau chevauche un engagement sportif ; son annulation ou son déplacement doit être explicite."
        }
        commitments.forEach { commitment ->
            val qualities=pack.sports.find { it.id==commitment.sport }?.qualities.orEmpty().filterValues { it>0 }.keys
            require(separated(commitment.startAt,commitment.startAt+commitment.minutes*60_000L,recoveryHours(qualities))) {
                "Ce déplacement ne conserve pas la récupération entre ce travail difficile et un engagement sportif."
            }
        }
        val uncertain=planning.unresolved.mapNotNull { u -> u.blockedFrom?.let { f -> u.blockedUntil?.let { t -> f to t } } } +
            planning.unresolved.mapNotNull { u -> u.resolvedMovedStartAt?.let { it to it+u.minutes*60_000L } } +
            planning.contradictions.flatMap { it.blocked }
        require(uncertain.none { overlaps(it.first,it.second) }) {
            "Un engagement a un horaire ambigu ou contradictoire sur ce créneau : clarifie-le avant de déplacer la séance."
        }
        if(dayBudget!=null) {
            val sameDayUnknown=others.any { other ->
                if(ends(other)!=null) false
                else if(other.state==ActivityState.PLANNED) PlannedActivityCalendar.sourceDay(other,zone).let {
                    it.untilAt>now && dayStart<it.untilAt && it.fromAt<dayEnd
                } else Instant.ofEpochMilli(other.at).atZone(zone).toLocalDate()==date
            }
            require(!sameDayUnknown) { "Une autre activité du jour n'a pas de durée renseignée : le budget quotidien ne peut pas être vérifié." }
            val activityMinutes=others.sumOf { other -> ends(other)?.let { dayMinutes(other.at,it) } ?: 0 }
            val engagementMinutes=commitments.sumOf { dayMinutes(it.startAt,it.startAt+it.minutes*60_000L) } +
                uncertain.sumOf { dayMinutes(it.first,it.second) }
            require(activityMinutes+engagementMinutes+minutes<=dayBudget) { "Le total du jour, engagements compris, dépasserait ton budget déclaré de $dayBudget min." }
        }
        val after=before.copy(at=targetAt,zone=zone.id)
        val format=DateTimeFormatter.ofPattern("d MMMM yyyy à HH:mm",Locale.FRENCH)
        fun label(a: Activity) = Instant.ofEpochMilli(a.at).atZone(ZoneId.of(a.zone)).format(format)+" (${a.zone})"
        return PlannedActivityMove.issued(before,after,snapshot.revision,minutes,listOf(
            "Déplacer la séance du ${label(before)} au ${label(after)}.",
            "Prescription, doses et sources conservées ; aucun résultat n'est créé.",
            "$minutes min de budget vérifiées dans la fenêtre du fuseau choisi, hors chevauchements et engagements."))
    }

    fun validate(pack: Pack, snapshot: SportJournalSnapshot, move: PlannedActivityMove, now: Long): PlannedActivityMove {
        require(snapshot.revision==move.journalRevisions) { "Le journal a changé. Relis le déplacement avant de confirmer." }
        val fresh=prepare(pack,snapshot,move.before.id,move.after.at,ZoneId.of(move.after.zone),now)
        require(fresh.before==move.before && fresh.after==move.after) { "La séance prévue a changé. Prépare à nouveau son déplacement." }
        return fresh
    }
}
