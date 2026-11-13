package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields

/** D38 policy around the existing walking frame, never a second planner or an invented walk reference. */
object LoadedWalkPrograms {
    const val VERSION = "d38-loaded-walk-v1"
    const val FLAT_METRIC = "loaded_walk_flat"
    const val PAIN_FREE_METRIC = "loaded_walk_pain_free"
    const val BOOLEAN_UNIT = "boolean"
    private const val DAY = LoadedCarryFacts.DAY
    private const val MAX_TOTAL_SECONDS = 2 * 60 * 60L
    private val notes = listOf(
        "Ces plafonds sont des précautions, pas une norme pour tout le monde.",
        "Les études concernent surtout des militaires entraînés.",
        "Les portés lourds (farmer, valise) renforcent, mais ne remplacent pas la marche avec sac.",
        "2 h au plus, préparation comprise.",
    )

    fun build(pack: Pack, journal: SelfJournal, now: Long, startAt: Long, request: LoadedWalkRequest,
        defaultZone: ZoneId = ZoneId.systemDefault()): LoadedWalkReport {
        fun refused(reason: String, sources: List<SourceRef> = emptyList(), accompanied: Boolean = false) =
            LoadedWalkReport(null, null, listOf(reason), sources, notes.filterNot { it == reason }, accompanied)
        val zone = LoadedCarryFacts.zone(journal, defaultZone) ?: return refused("Le fuseau indiqué n'est pas valide.")
        val common = LoadedCarryFacts.commonBlockers(journal, now, startAt, request.heat, running = false, zone = zone)
        if (common.isNotEmpty()) return LoadedWalkReport(null, null, common, emptyList(), notes)
        val state = LoadedCarryFacts.state(journal, now) ?: return refused("Ton journal a changé : relis tes sorties.")
        val kg = request.carriedKg?.takeIf { it.isFinite() && it > 0 }
            ?: return refused("Indique le poids réel de ton sac.")
        val terrain = request.terrain ?: return refused("Terrain : plat ou vallonné ?")
        if (LoadedCarryFacts.weightConflict(state, now)) return refused("Tes repères de poids se contredisent : vérifie-les.")
        val weight = LoadedCarryFacts.weight(state, now)
        val maximum = weight?.kilograms?.times(0.20) ?: 15.0
        val initialCap = weight?.kilograms?.times(0.10) ?: 5.0
        if (kg > maximum) return refused("Au-delà de ${LoadedCarryFacts.amount(maximum)} kg, fais-le avec un club ou un guide.",
            listOfNotNull(weight?.source), accompanied = true)
        val walked = state.activities.filter { LoadedCarryFacts.completedWalk(it, now) }
        val longest = walked.maxWithOrNull(compareBy<Activity> { ActiveDuration.admissibleSeconds(it)!! }.thenBy { it.at })
            ?: return refused("Fais d'abord une marche sans sac et note-la : elle donnera la durée de départ.")
        val loaded = walked.filter { LoadedCarryFacts.loadedWalk(it) }
        val latestAt = loaded.maxOfOrNull { it.at }
        val latest = loaded.filter { it.at == latestAt }
        if (latest.map { it.carriedKg to ActiveDuration.admissibleSeconds(it) }.distinct().size > 1)
            return refused("Tes derniers portages se contredisent : vérifie-les.")
        val prior = latest.minByOrNull { it.id }
        if (prior != null && prior.carriedKg?.let { it.isFinite() && it > 0 } != true)
            return refused("Quel poids portais-tu la dernière fois ?")
        fun activitySource(a: Activity) = state.source("activity", a.id,
            if (ActivityFacts.isIntent(a)) state.heads.getValue("activity" to a.id).recorded else a.at)
        val sources = (listOfNotNull(activitySource(longest), prior?.let(::activitySource), weight?.source)).toMutableList()
        val cadence = LoadedCarryFacts.cadenceBlocker(state.activities, now, startAt, 4, zone, LoadedCarryFacts::loadedWalk)
        if (cadence != null) return refused(cadence, state.activities.filter { LoadedCarryFacts.loadedWalk(it) &&
            (ActivityFacts.isIntent(it) || ActivityFacts.isObserved(it) && it.at <= now) }.mapNotNull(::activitySource))
        val previousSeconds = prior?.let { ActiveDuration.admissibleSeconds(it)!! }
        val bound = if (prior == null) minOf(ActiveDuration.admissibleSeconds(longest)!!, MAX_TOTAL_SECONDS) else previousSeconds!!
        val target = request.durationSeconds ?: if (request.change == CarryChange.DURATION) {
            val baselines = weekBaselines(loaded, startAt, zone)
            if (prior != null && baselines.map { it.carriedKg to ActiveDuration.admissibleSeconds(it) }.distinct().size != 1)
                return refused("Tes repères de début de semaine sont à vérifier.", sources)
            baselines.minByOrNull { it.id }?.let { baseline -> sources += listOfNotNull(activitySource(baseline)) }
            val weeklyCap = baselines.firstOrNull()?.let { ActiveDuration.admissibleSeconds(it)!! * 120 / 100 } ?: bound
            val available = journal.input.settings.coachMaxMinutes?.takeIf { it > 0 }?.times(60L) ?: MAX_TOTAL_SECONDS
            val ceiling = minOf(MAX_TOTAL_SECONDS, previousSeconds?.let { it * 120 / 100 } ?: bound, weeklyCap, available)
            return refused("Choisis ta durée (au plus ${LoadedCarryFacts.minutes(ceiling)} min).", sources)
        } else bound
        if (target <= 0 || target > MAX_TOTAL_SECONDS) return refused("2 h au plus, préparation comprise.", sources)
        if (prior == null) {
            if (request.change != CarryChange.INITIAL || kg > initialCap || target > bound)
                return refused("Pour commencer : ${LoadedCarryFacts.amount(initialCap)} kg et ${LoadedCarryFacts.minutes(bound)} min au plus.", sources)
        } else {
            val loadChanged = kg != prior.carriedKg
            val durationChanged = target != previousSeconds
            if (loadChanged && durationChanged) return refused("Change le poids du sac ou la durée, pas les deux.", sources)
            when (request.change) {
                CarryChange.INITIAL -> return refused("Tu as déjà marché avec un sac : choisis de maintenir ou d'ajuster.", sources)
                CarryChange.MAINTAIN -> if (loadChanged || durationChanged) return refused("Garde le même poids et la même durée.", sources)
                CarryChange.LOAD -> if (durationChanged || kg > prior.carriedKg!! + 2.0)
                    return refused("Au plus ${LoadedCarryFacts.amount(minOf(maximum, prior.carriedKg!! + 2.0))} kg, à durée identique.", sources)
                CarryChange.DURATION -> if (loadChanged || target > previousSeconds!! * 120 / 100)
                    return refused("Au plus ${LoadedCarryFacts.minutes(minOf(MAX_TOTAL_SECONDS, previousSeconds!! * 120 / 100))} min, avec le même sac.", sources)
            }
            if (kg > prior.carriedKg!! || target > previousSeconds!!) {
                // The last outing is not a new allowance every four days. Pin the week's
                // demonstrated starting point; planned outings never become that evidence.
                val baselines = weekBaselines(loaded, startAt, zone)
                if (baselines.isEmpty()) return refused("Le départ de la semaine n'est pas connu : garde le même poids et la même durée.", sources)
                if (baselines.map { it.carriedKg to ActiveDuration.admissibleSeconds(it) }.distinct().size != 1)
                    return refused("Tes repères de début de semaine se contredisent : vérifie-les.", sources)
                val baseline = baselines.minBy { it.id }
                sources += listOfNotNull(activitySource(baseline))
                if (kg > prior.carriedKg!!) {
                    val baselineKg = baseline.carriedKg?.takeIf { it.isFinite() && it > 0 }
                        ?: return refused("Quel poids portais-tu au début de la semaine ?", sources)
                    if (kg > baselineKg + 2.0)
                        return refused("${LoadedCarryFacts.weekLabel(startAt, now, zone)} : ${LoadedCarryFacts.amount(minOf(maximum, baselineKg + 2.0))} kg au plus.", sources)
                }
                if (target > previousSeconds!! && target > ActiveDuration.admissibleSeconds(baseline)!! * 120 / 100)
                    return refused("${LoadedCarryFacts.weekLabel(startAt, now, zone)} : ${LoadedCarryFacts.minutes(minOf(MAX_TOTAL_SECONDS, ActiveDuration.admissibleSeconds(baseline)!! * 120 / 100))} min au plus.", sources)
            }
        }
        if (terrain == LoadedTerrain.HILLY) {
            val proofs = flatPainFreeProofs(state, now)
            if (proofs.size < 2) return refused("Avant le dénivelé : note deux sorties à plat sans douleur.", sources)
            sources += proofs.take(2).flatMap { (a, declarations) -> listOfNotNull(activitySource(a)) + declarations.mapNotNull { state.source("observation", it.id, it.at) } }
        }
        val declaredBudget = journal.input.settings.coachMaxMinutes?.takeIf { it > 0 }
            ?: return refused("Combien de temps as-tu ?", sources)
        if (target > declaredBudget * 60L) return refused("C'est plus long que ton temps disponible : réduis la durée.", sources)
        val input = journal.input.copy(settings = journal.input.settings.copy(timeZoneId = zone.id), activities = state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now },
            pain = journal.input.pain.filter { RestrictionGate.isOpen(it, now) })
        val framed = MultisportOnDemand.d38LoadedWalkFrame(pack, input, now, target, kg, terrain)
        val plan = framed.plan ?: return LoadedWalkReport(null, null, framed.blockers, sources.distinct(), (notes + framed.notices).distinct().filterNot { it in framed.blockers })
        val total = Coach.estimateMinutes(plan) * 60L
        if (prior != null && request.change != CarryChange.DURATION && total != previousSeconds)
            return refused("Je ne peux pas préparer cette sortie avec sac pour l'instant.", sources)
        // Calendar doses constrain intentions only. They never enter walked/loaded, the
        // demonstrated starting duration, or the observed weekly progression baseline.
        data class CalendarDose(val at: Long, val id: String, val kilograms: Double?, val seconds: Long?,
            val source: SourceRef?, val observed: Boolean)
        val candidate = CalendarDose(startAt, "candidate", kg, total, null, false)
        val calendar = state.activities.filter { LoadedCarryFacts.loadedWalk(it) &&
            (LoadedCarryFacts.completedWalk(it, now) || ActivityFacts.isIntent(it)) }.map { activity ->
            CalendarDose(activity.at, activity.id, activity.carriedKg?.takeIf { it.isFinite() && it > 0 },
                if (ActivityFacts.isIntent(activity)) activity.duration?.takeIf { it > 0 }
                else ActiveDuration.admissibleSeconds(activity), activitySource(activity), ActivityFacts.isObserved(activity))
        } + candidate
        val ordered = calendar.sortedWith(compareBy<CalendarDose> { it.at }.thenBy { it.id })
        // Inserting a Sunday outing also changes the transition to Thursday next week.
        // Check the affected weeks separately, allowing each week its own chosen axis.
        val affectedWeeks = setOfNotNull(week(startAt, zone),
            ordered.getOrNull(ordered.indexOf(candidate) + 1)?.let { week(it.at, zone) })
        val transitions = ordered.zipWithNext().filter { (_, next) -> week(next.at, zone) in affectedWeeks }
        val calendarSources = transitions.flatMap { (old, next) -> listOfNotNull(old.source, next.source) }
        sources += calendarSources
        if (transitions.any { (old, next) -> old.kilograms == null || next.kilograms == null })
            return refused("Le poids d'un sac prévu manque : relis-le.", (sources + calendarSources).distinct())
        if (transitions.any { (old, next) -> old.seconds == null || next.seconds == null })
            return refused("La durée d'une sortie prévue manque : relis-la.", (sources + calendarSources).distinct())
        for (weeklyTransitions in transitions.groupBy { (_, next) -> week(next.at, zone) }.values) {
            val changes = weeklyTransitions.flatMap { (old, next) -> buildList {
                if (old.kilograms != next.kilograms) add(CarryChange.LOAD)
                if (old.seconds != next.seconds) add(CarryChange.DURATION)
            } }.toSet()
            if (changes.size > 1) {
                val requested = if (prior == null) CarryChange.INITIAL else if (kg != prior.carriedKg) CarryChange.LOAD
                    else if (total != previousSeconds) CarryChange.DURATION else CarryChange.MAINTAIN
                if (requested == CarryChange.LOAD || requested == CarryChange.DURATION) {
                    val other = if (requested == CarryChange.LOAD) "la durée" else "la charge"
                    val causes = weeklyTransitions.filter { (old, next) -> if (requested == CarryChange.LOAD)
                        old.seconds != next.seconds else old.kilograms != next.kilograms }
                    val verb = if (causes.any { it.second.observed }) "changé" else "prévu de changer"
                    return refused("${LoadedCarryFacts.weekLabel(weeklyTransitions.first().second.at, now, zone)}, tu as déjà $verb $other. Garde l'autre identique.",
                        (sources + calendarSources).distinct())
                }
                return refused("${LoadedCarryFacts.weekLabel(weeklyTransitions.first().second.at, now, zone)}, garde le poids ou la durée identique.",
                    (sources + calendarSources).distinct())
            }
        }
        return LoadedWalkReport(plan, LoadedWalkDose(total, kg, terrain, request.change), emptyList(), sources.distinct(),
            (notes + framed.notices + if (weight == null) listOf("Poids du corps inconnu : 5 kg au départ, 15 kg au plus.") else emptyList()).distinct())
    }

    /** New closed boolean declarations in the existing Observation stream, not a new Activity format.
     * Source.recordId pins the ACTIVITY EVENT id, so editing/deleting that event invalidates the declaration.
     * Pain-free statements require the existing authorized Health window, never an invented grant.
     */
    private fun flatPainFreeProofs(state: LoadedCarryFacts.State, now: Long): List<Pair<Activity, List<Observation>>> =
        state.activities.filter { LoadedCarryFacts.completedWalk(it, now) && it.carriedKg?.let { kg -> kg.isFinite() && kg > 0 } == true }.mapNotNull { a ->
            val head = state.heads["activity" to a.id] ?: return@mapNotNull null
            fun claim(metric: String): Observation? {
                val candidates = state.observations.filter { it.metric == metric && it.source.recordId == head.id && it.at in a.at..now }
                val lastAt = candidates.maxOfOrNull { it.at } ?: return null
                val last = candidates.filter { it.at == lastAt }
                if (last.any { it.unit != BOOLEAN_UNIT || it.value != 1.0 || it.source.origin != Origin.MANUAL ||
                        it.source.at != it.at || it.zone != a.zone || metric == PAIN_FREE_METRIC && it.source.dataDomain != SourceDataDomain.HEALTH }) return null
                return last.minByOrNull { it.id }
            }
            val flat = claim(FLAT_METRIC) ?: return@mapNotNull null
            val free = claim(PAIN_FREE_METRIC) ?: return@mapNotNull null
            a to listOf(flat, free)
        }

    private fun weekBaselines(loaded: List<Activity>, startAt: Long, zone: ZoneId): List<Activity> {
        val targetWeek = week(startAt, zone)
        val at = loaded.filter { it.at < startAt && week(it.at, zone) != targetWeek }.maxOfOrNull { it.at }
            ?: loaded.filter { week(it.at, zone) == targetWeek }.minOfOrNull { it.at }
            ?: return emptyList()
        return loaded.filter { it.at == at }
    }

    private fun week(at: Long, zone: ZoneId): Pair<Int, Int> = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let {
        it.get(WeekFields.ISO.weekBasedYear()) to it.get(WeekFields.ISO.weekOfWeekBasedYear())
    }
}
