package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Prepares ONE explicit placement for existing P4 review. Pure: no adoption, calendar or dose repair. */
object PathPlacement {
    data class Choice(val civilDate: LocalDate, val localTime: LocalTime, val zoneId: String,
        val chosenAt: Long, val offsetSeconds: Int? = null)
    enum class Code { STALE_SNAPSHOT, INVALID_PROJECT, UNKNOWN_CANDIDATE, MISSING_P4_REVISIONS,
        INVALID_P4_REVISIONS, INVALID_CHOICE, STALE_CHOICE, INVALID_ZONE, RECOMPOSE_FOR_OTHER_DAY,
        DST_GAP, DST_OVERLAP, INVALID_OFFSET, MISSING_BUDGET, INVALID_BUDGET,
        MISSING_AVAILABILITY, OUTSIDE_AVAILABILITY, PAST_CHOICE, OVERLAP, UNRESOLVED_COMMITMENT, BUDGET_EXCEEDED,
        UNKNOWN_INTENT_DURATION, RECOVERY_REVIEW_REQUIRED, DUPLICATE_ACTIVITY, METHOD_PLACEMENT_LIMIT }
    sealed interface Result {
        data class Ready(val review: Review) : Result
        data class Rejected(val code: Code, val reasonsFr: List<String>,
            val candidateInstants: List<Long> = emptyList()) : Result
    }
    data class Review(val choice: Choice, val candidate: PathSessionCandidate, val startAt: Long,
        val endAt: Long, val sources: List<SourceRef>, val adoption: WeekAdoption)

    /** p4JournalRevisions must come from dao.current(), including conversation heads. null is missing;
     * an explicitly supplied empty list is legitimate only for an empty canonical journal.
     * P4 rechecks exact identities and performs the sole eventual write after its own explicit review.
     */
    fun prepare(project: PathProject, facts: PathFacts, candidateId: String, choice: Choice,
        p4JournalRevisions: List<String>?): Result {
        fun reject(code: Code, reason: String) = Result.Rejected(code, listOf(reason))
        if (project.at != facts.at || project.canonicalRevision != facts.canonicalRevision ||
            facts.canonicalRevision != AmbitionAdoption.revision(facts.journal.entries))
            return reject(Code.STALE_SNAPSHOT, "Relire le projet et les têtes canoniques depuis le même instantané courant.")
        if (p4JournalRevisions == null) return reject(Code.MISSING_P4_REVISIONS, "La liste fraîche des révisions P4 est requise ; le condensat C6 ne la remplace pas.")
        val currentIds = facts.journal.entries.filterNot { it.deleted }.map { it.id }
        if (p4JournalRevisions.any { it.isBlank() } || p4JournalRevisions.distinct().size != p4JournalRevisions.size ||
            !p4JournalRevisions.containsAll(currentIds))
            return reject(Code.INVALID_P4_REVISIONS, "Les identités P4 ne correspondent pas aux têtes reçues.")
        val selected = project.sessions.singleOrNull { it.id == candidateId }
            ?: return reject(Code.UNKNOWN_CANDIDATE, "Choisir une seule séance candidate présente et non ambiguë.")
        val issues = PathStructureCritic.check(project, facts).map { it.textFr } + PathPrescriptionCritic.violations(project, facts)
        if (issues.isNotEmpty()) return Result.Rejected(Code.INVALID_PROJECT, issues)
        // Reuse the single composer: authenticates the day-wide recovery envelope as well as the dose.
        val replay = runCatching { CheminProjector.project(project.ambitions, facts,
            project.requirements.associate { it.id to it.selection }) }.getOrNull()
        if (replay == null || replay.sessions.none { it == selected })
            return reject(Code.INVALID_PROJECT, "Cette séance et son enveloppe ne sont plus produites par le C4 courant.")
        val zone = runCatching { ZoneId.of(choice.zoneId) }.getOrNull()
            ?: return reject(Code.INVALID_ZONE, "Un fuseau IANA explicite et valide est nécessaire.")
        val envelope = selected.envelope ?: return reject(Code.INVALID_PROJECT, "Enveloppe de la séance absente.")
        if (zone.id != envelope.zoneId || zone.id != facts.journal.input.settings.timeZoneId)
            return reject(Code.INVALID_ZONE, "Le fuseau choisi doit être celui de l’enveloppe et des disponibilités canoniques.")
        if (choice.civilDate.toString() != envelope.civilDay)
            return reject(Code.RECOMPOSE_FOR_OTHER_DAY, "Recomposer le chemin pour un autre jour ; une enveloppe conditionnelle n’est pas déplacée implicitement.")
        if (choice.chosenAt !in 0..facts.at || choice.localTime.second != 0 || choice.localTime.nano != 0)
            return reject(Code.INVALID_CHOICE, "Choix horodaté reçu dans l’instantané courant, à la minute exacte, requis.")
        if (facts.at - choice.chosenAt > AmbitionAdoption.REVIEW_MILLIS)
            return reject(Code.STALE_CHOICE, "Le choix a dépassé la fenêtre de revue C6 ; confirmer à nouveau date et heure.")
        val minute = choice.localTime.hour * 60 + choice.localTime.minute
        val resolution = CivilInstant.resolve(choice.civilDate, minute, zone)
        val start = when (resolution) {
            is CivilInstant.Resolution.Nonexistent -> return reject(Code.DST_GAP, "Cette heure civile n’existe pas dans ce fuseau ; choisir une autre heure.")
            is CivilInstant.Resolution.Ambiguous -> {
                val choices = listOf(resolution.earlier, resolution.later)
                if (choice.offsetSeconds == null) return Result.Rejected(Code.DST_OVERLAP,
                    listOf("Cette heure existe deux fois ; choisir explicitement son décalage UTC."), choices)
                choices.singleOrNull { Instant.ofEpochMilli(it).atZone(zone).offset.totalSeconds == choice.offsetSeconds }
                    ?: return reject(Code.INVALID_OFFSET, "Le décalage choisi ne correspond à aucune occurrence de cette heure civile.")
            }
            is CivilInstant.Resolution.Exact -> {
                if (choice.offsetSeconds != null && Instant.ofEpochMilli(resolution.at).atZone(zone).offset.totalSeconds != choice.offsetSeconds)
                    return reject(Code.INVALID_OFFSET, "Le décalage choisi ne correspond pas à ce fuseau et à cette date.")
                resolution.at
            }
        }
        if (start < facts.at) return reject(Code.PAST_CHOICE, "Une séance ne peut pas être placée dans le passé.")
        val plan = selected.plan
        // Method-specific day/spacing caps use the actual chosen instant and canonical PLANNED rows.
        // A minute budget is not permission to exceed an admitted method's physical limits.
        val methodBlockers = PathMethods.placementBlockers(selected, facts, start)
        if (methodBlockers.isNotEmpty()) return Result.Rejected(Code.METHOD_PLACEMENT_LIMIT, methodBlockers)
        val minutes = Coach.estimateMinutes(plan)
        val end = start + minutes * 60_000L
        val settings = facts.journal.input.settings
        if (WeeklyBudgets.issues(settings.weeklyMinutes).isNotEmpty())
            return reject(Code.INVALID_BUDGET, "Corriger les budgets canoniques invalides avant de placer une séance.")
        val budget = settings.weeklyMinutes?.get(choice.civilDate.dayOfWeek.value)
            ?: return reject(Code.MISSING_BUDGET, "Déclarer le budget de ce jour avant de placer la séance ; un budget inconnu n’est pas inventé.")
        fun parse(text: String): Int? = runCatching { LocalTime.parse(text) }.getOrNull()
            ?.takeIf { it.second == 0 && it.nano == 0 }?.let { it.hour * 60 + it.minute }
        val from = settings.windows.firstOrNull()?.let(::parse)
        val until = settings.windows.lastOrNull()?.let(::parse)
        if (settings.windows.size < 2 || from == null || until == null || until <= from)
            return reject(Code.MISSING_AVAILABILITY, "Une fenêtre civile de disponibilité valide est nécessaire.")
        if (minute < from || minute >= until || end > CivilInstant.windowEnd(choice.civilDate, until, zone))
            return reject(Code.OUTSIDE_AVAILABILITY, "La prescription entière doit tenir dans la fenêtre déclarée ; son volume reste inchangé.")
        val commitments = SportPlanner.plan(facts.pack, facts.journal.input, facts.journal.engagements,
            facts.at, 14, WeeklyBudgets.availability(settings), commitmentsOnly = true)
        val occupied = commitments.occurrences.filterNot { it.cancelled }.map { it.movedTo ?: it }
            .map { it.startAt to it.startAt + it.minutes * 60_000L }
        val uncertain = commitments.unresolved.flatMap { u -> listOfNotNull(
            u.blockedFrom?.let { a -> u.blockedUntil?.let { b -> a to b } },
            u.resolvedMovedStartAt?.let { it to it + u.minutes * 60_000L }) } + commitments.contradictions.flatMap { it.blocked }
        if ((occupied + uncertain).any { (a, b) -> start < b && end > a })
            return reject(Code.OVERLAP, "L’heure choisie chevauche un engagement ou une occurrence civile non résolue.")
        val dayStart = CivilInstant.startOfDay(choice.civilDate, zone)
        val dayEnd = CivilInstant.startOfDay(choice.civilDate.plusDays(1), zone)
        if (uncertain.any { (a, b) -> a < dayEnd && b > dayStart })
            return reject(Code.UNRESOLVED_COMMITMENT, "Une occurrence non résolue touche ce jour civil ; son budget ne peut pas être déduit, même hors de l’heure choisie.")
        // Input is a training-only projection: PLANNED/PROPOSED activities live in canonical heads.
        val activities = runCatching { facts.journal.entries.filter { it.kind == "activity" && !it.deleted }
            .map { Codec.json.decodeFromString<Activity>(it.payload) } }.getOrNull()
            ?: return reject(Code.INVALID_PROJECT, "Une activité canonique est illisible ; aucune intention n’est ignorée.")
        val intents = activities.filter(ActivityFacts::isIntent)
        if (intents.any { it.at < end && it.duration?.let { duration -> duration > 0 } != true })
            return reject(Code.UNKNOWN_INTENT_DURATION, "La durée d’une activité prévue est inconnue ; son occupation ne peut pas être déduite.")
        val intentIntervals = runCatching { intents.filter { it.duration != null }.map {
            it.at to Math.addExact(it.at, Math.multiplyExact(it.duration!!, 1000L))
        } }.getOrNull() ?: return reject(Code.UNKNOWN_INTENT_DURATION, "La durée d’une activité prévue ne définit pas un intervalle admissible.")
        if (intentIntervals.any { (a, b) -> start < b && end > a })
            return reject(Code.OVERLAP, "Une activité déjà prévue occupe tout ou partie de ce créneau.")
        if (plan.steps.any { it.hard } && intents.isNotEmpty())
            return reject(Code.RECOVERY_REVIEW_REQUIRED, "Les intentions futures ne prouvent pas une récupération. Le raccord existant ne valide pas leur espacement avec ce travail difficile ; recomposer après revue.")
        val used = (occupied + intentIntervals).sumOf { (a, b) ->
            ((minOf(b, dayEnd) - maxOf(a, dayStart)).coerceAtLeast(0) + 59_999) / 60_000 }
        if (used + minutes > budget || settings.coachMaxMinutes?.let { minutes > it } == true)
            return reject(Code.BUDGET_EXCEEDED, "Budget du jour ou durée maximale dépassés, engagements et activités prévues compris.")
        val content = Codec.json.encodeToString(Plan.serializer(), plan)
        val id = "week-${AssistantGateway.digest((start.toString() + content).toByteArray(Charsets.UTF_8)).take(32)}"
        if (activities.any { it.id == id }) return reject(Code.DUPLICATE_ACTIVITY, "Cette séance est déjà présente dans le journal.")
        val activity = Activity(id, plan.sport, start, zone.id, duration = minutes * 60L,
            sources = listOf(Source(Origin.MANUAL, plan.name, at = facts.at, recordId = "planner:${plan.id}")),
            notes = "Le Chemin · placement explicite de ${selected.methodId} ${selected.methodVersion}. " +
                "Révision canonique : ${facts.canonicalRevision}. Références du solveur (pas de nouvelles mesures) : " +
                selected.sources.joinToString { "${it.kind}:${it.id} @${it.at} (révision ${it.revision ?: "non renseignée"})" },
            targets = plan.steps, state = ActivityState.PLANNED, context = if (plan.calibration) "calibration" else "normal",
            carriedKg = selected.carriedKg,
            planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } })
        val adoption = WeekAdoption.issued(listOf(activity), p4JournalRevisions, start, end,
            listOf("Une seule séance choisie explicitement, prescription inchangée de ${selected.methodId} ${selected.methodVersion}.",
                "Aucune activité réalisée ni autre enveloppe adoptée. Revue et validation P4 encore requises."))
        return Result.Ready(Review(choice, selected, start, end, selected.sources, adoption))
    }
}
