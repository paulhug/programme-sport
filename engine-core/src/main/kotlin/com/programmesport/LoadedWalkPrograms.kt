package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields
import kotlin.math.abs

/** D38 policy around the existing walking frame, never a second planner or an invented walk reference. */
object LoadedWalkPrograms {
    const val VERSION = "d38-loaded-walk-v1"
    const val FLAT_METRIC = "loaded_walk_flat"
    const val PAIN_FREE_METRIC = "loaded_walk_pain_free"
    const val BOOLEAN_UNIT = "boolean"
    private const val DAY = LoadedCarryFacts.DAY
    private const val MAX_TOTAL_SECONDS = 2 * 60 * 60L
    private val notes = listOf(
        "Plafonds D38 : règles de prudence de Claude, pas une norme scientifique pour le grand public ; les études portent surtout sur des militaires entraînés.",
        "Farmer et suitcase servent la force de soutien, jamais de preuve d’endurance de portage.",
        "La durée complète inclut la préparation et le retour ; le départ suit une marche réellement faite, puis la progression reste au plus +20 % par semaine et 2 h au total.",
        "Relis le poids réel du sac avant de programmer cette sortie ; ce calcul ne crée aucune activité.",
    )

    fun build(pack: Pack, journal: SelfJournal, now: Long, startAt: Long, request: LoadedWalkRequest): LoadedWalkReport {
        fun refused(reason: String, sources: List<SourceRef> = emptyList(), accompanied: Boolean = false) =
            LoadedWalkReport(null, null, listOf(reason), sources, notes, accompanied)
        val common = LoadedCarryFacts.commonBlockers(journal, now, startAt, request.heat, running = false)
        if (common.isNotEmpty()) return LoadedWalkReport(null, null, common, emptyList(), notes)
        val state = LoadedCarryFacts.state(journal, now) ?: return refused("Les références du journal ont changé ou ne correspondent pas : relis-les avant de préparer un portage.")
        val kg = request.carriedKg?.takeIf { it.isFinite() && it > 0 }
            ?: return refused("Choisis explicitement la charge réelle du sac ; un plafond n’est pas une charge mesurée.")
        val terrain = request.terrain ?: return refused("Déclare le terrain plat ou vallonné, sans l’inférer du texte.")
        if (LoadedCarryFacts.weightConflict(state, now)) return refused("Les derniers repères de poids se contredisent : aucun n’est choisi arbitrairement avant le portage.")
        val weight = LoadedCarryFacts.weight(state, now)
        val maximum = weight?.kilograms?.times(0.20) ?: 15.0
        val initialCap = weight?.kilograms?.times(0.10) ?: 5.0
        if (kg > maximum) return refused("Cette charge dépasse le plafond de prudence (20 % du poids connu, sinon 15 kg) : portage accompagné par un club ou un guide.",
            listOfNotNull(weight?.source), accompanied = true)
        val walked = state.activities.filter { LoadedCarryFacts.completedWalk(it, now) }
        val longest = walked.maxWithOrNull(compareBy<Activity> { ActiveDuration.admissibleSeconds(it)!! }.thenBy { it.at })
            ?: return refused("Aucune marche réellement faite et admissible dans le journal : aucune durée de départ n’est fabriquée.")
        val loaded = walked.filter { LoadedCarryFacts.loadedWalk(it) }
        val latestAt = loaded.maxOfOrNull { it.at }
        val latest = loaded.filter { it.at == latestAt }
        if (latest.map { it.carriedKg to ActiveDuration.admissibleSeconds(it) }.distinct().size > 1)
            return refused("Les derniers portages de même date ne donnent pas une référence unique ; résous les sources avant de progresser.")
        val prior = latest.minByOrNull { it.id }
        if (prior != null && prior.carriedKg?.let { it.isFinite() && it > 0 } != true)
            return refused("La charge du dernier portage est inconnue : aucune progression ni charge zéro n’est déduite.")
        fun activitySource(a: Activity) = state.source("activity", a.id,
            if (ActivityFacts.isIntent(a)) state.heads.getValue("activity" to a.id).recorded else a.at)
        val sources = (listOfNotNull(activitySource(longest), prior?.let(::activitySource), weight?.source)).toMutableList()
        val close = state.activities.filter { LoadedCarryFacts.loadedWalk(it) &&
            (ActivityFacts.isIntent(it) || ActivityFacts.isObserved(it) && it.at <= now) && abs(startAt - it.at) < 4 * DAY }
        if (close.isNotEmpty()) return refused("Il faut au moins 4 jours entre sorties chargées, réalisées ou déjà prévues.", close.mapNotNull(::activitySource))
        val previousSeconds = prior?.let { ActiveDuration.admissibleSeconds(it)!! }
        val bound = if (prior == null) minOf(ActiveDuration.admissibleSeconds(longest)!!, MAX_TOTAL_SECONDS) else previousSeconds!!
        val target = request.durationSeconds ?: if (request.change == CarryChange.DURATION)
            return refused("Choisis explicitement la durée souhaitée ; +20 % est un plafond, pas une quantité automatiquement ajoutée.", sources)
            else bound
        if (target <= 0 || target > MAX_TOTAL_SECONDS) return refused("La sortie complète doit rester positive et au plus 2 h dans ce raccord prudent.", sources)
        if (prior == null) {
            if (request.change != CarryChange.INITIAL || kg > initialCap || target > bound)
                return refused("Au départ : charge au plus 10 % du poids connu, sinon 5 kg ; durée au plus la plus longue marche déjà faite, plafonnée à 2 h.", sources)
        } else {
            val loadChanged = kg != prior.carriedKg
            val durationChanged = target != previousSeconds
            if (loadChanged && durationChanged) return refused("Change la charge ou la durée, jamais les deux à la fois.", sources)
            when (request.change) {
                CarryChange.INITIAL -> return refused("Une référence chargée existe : relis-la avant de choisir maintien, charge ou durée.", sources)
                CarryChange.MAINTAIN -> if (loadChanged || durationChanged) return refused("Le maintien conserve exactement la charge et la durée précédentes.", sources)
                CarryChange.LOAD -> if (durationChanged || kg > prior.carriedKg!! + 2.0)
                    return refused("La progression de charge est au plus +2 kg, à durée identique.", sources)
                CarryChange.DURATION -> if (loadChanged || target > previousSeconds!! * 120 / 100)
                    return refused("La progression de durée est au plus +20 %, à charge identique.", sources)
            }
            val zone = ZoneId.of(journal.input.settings.timeZoneId!!)
            val targetWeek = week(startAt, zone)
            val relevant = state.activities.filter { LoadedCarryFacts.loadedWalk(it) &&
                (LoadedCarryFacts.completedWalk(it, now) || ActivityFacts.isIntent(it)) }.sortedWith(compareBy<Activity> { it.at }.thenBy { it.id })
            val changes = relevant.zipWithNext().filter { (_, next) -> week(next.at, zone) == targetWeek }
                .flatMap { (old, next) -> buildList {
                    if (old.carriedKg != next.carriedKg) add(CarryChange.LOAD)
                    if (ActiveDuration.admissibleSeconds(old) != ActiveDuration.admissibleSeconds(next)) add(CarryChange.DURATION)
                } }.toSet()
            val requested = if (loadChanged) CarryChange.LOAD else if (durationChanged) CarryChange.DURATION else CarryChange.MAINTAIN
            if (requested != CarryChange.MAINTAIN && changes.any { it != requested })
                return refused("Cette semaine civile a déjà fait varier l’autre paramètre : conserve la charge ou la durée, pas les deux dans la même semaine.", sources)
            if (kg > prior.carriedKg!! || target > previousSeconds!!) {
                // The last outing is not a new allowance every four days. Pin the week's
                // demonstrated starting point; planned outings never become that evidence.
                val demonstrated = relevant.filter { LoadedCarryFacts.completedWalk(it, now) }
                val baselineAt = demonstrated.filter { it.at < startAt && week(it.at, zone) != targetWeek }
                    .maxOfOrNull { it.at }
                    ?: demonstrated.filter { week(it.at, zone) == targetWeek }.minOfOrNull { it.at }
                    ?: return refused("Le repère de départ de la semaine est inconnu : aucune hausse n’est proposée.", sources)
                val baselines = demonstrated.filter { it.at == baselineAt }
                if (baselines.map { it.carriedKg to ActiveDuration.admissibleSeconds(it) }.distinct().size != 1)
                    return refused("Les repères de départ de cette semaine se contredisent : relis leurs sources avant d’augmenter.", sources)
                val baseline = baselines.minBy { it.id }
                sources += listOfNotNull(activitySource(baseline))
                if (kg > prior.carriedKg!!) {
                    val baselineKg = baseline.carriedKg?.takeIf { it.isFinite() && it > 0 }
                        ?: return refused("La charge au départ de la semaine est inconnue : aucune hausse n’est proposée.", sources)
                    if (kg > baselineKg + 2.0)
                        return refused("Le plafond de +2 kg concerne toute la semaine, pas chaque sortie chargée.", sources)
                }
                if (target > previousSeconds!! && target > ActiveDuration.admissibleSeconds(baseline)!! * 120 / 100)
                    return refused("Le plafond de +20 % concerne toute la semaine, pas chaque sortie chargée.", sources)
            }
        }
        if (terrain == LoadedTerrain.HILLY) {
            val proofs = flatPainFreeProofs(state, now)
            if (proofs.size < 2) return refused("Le dénivelé chargé attend deux sorties à plat avec déclaration sans douleur accessible et liée à leurs révisions exactes.", sources)
            sources += proofs.take(2).flatMap { (a, declarations) -> listOfNotNull(activitySource(a)) + declarations.mapNotNull { state.source("observation", it.id, it.at) } }
        }
        val declaredBudget = journal.input.settings.coachMaxMinutes?.takeIf { it > 0 }
            ?: return refused("Déclare le temps disponible ; aucun budget de marche n’est déduit.", sources)
        if (target > declaredBudget * 60L) return refused("La durée entière souhaitée dépasse le temps disponible déclaré ; aucun bloc n’est rogné en silence.", sources)
        val input = journal.input.copy(activities = state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now },
            pain = journal.input.pain.filter { RestrictionGate.isOpen(it, now) })
        val framed = MultisportOnDemand.d38LoadedWalkFrame(pack, input, now, target, kg, terrain)
        val plan = framed.plan ?: return LoadedWalkReport(null, null, framed.blockers, sources.distinct(), notes + framed.notices)
        val total = Coach.estimateMinutes(plan) * 60L
        if (prior != null && request.change != CarryChange.DURATION && total != previousSeconds)
            return refused("La structure complète ne conserve pas exactement la durée précédente ; aucune seconde variable n’est changée automatiquement.", sources)
        return LoadedWalkReport(plan, LoadedWalkDose(total, kg, terrain, request.change), emptyList(), sources.distinct(),
            notes + framed.notices + if (weight == null) listOf("Poids corporel inconnu ou non accessible : règle de départ 5 kg et plafond 15 kg, sans mesure supposée.") else emptyList())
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

    private fun week(at: Long, zone: ZoneId): Pair<Int, Int> = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let {
        it.get(WeekFields.ISO.weekBasedYear()) to it.get(WeekFields.ISO.weekOfWeekBasedYear())
    }
}
