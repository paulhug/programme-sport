package com.programmesport.chemin.c4.composition

import com.programmesport.*
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.Qualification.Disposition
import com.programmesport.chemin.c4.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.Clock
import java.time.ZoneOffset

/** Pure candidate composition. Admission belongs to PathMethods; this critic cannot widen its scope.
 * The ledger is a conservative feasibility envelope, NOT a second SportPlanner or a future journal.
 * It reserves whole civil days, subtracts declared commitments, and never supplies an appointment.
 */
object PathComposer {
    private const val HORIZON = 14

    fun compose(ambitions: List<AmbitionSpec>, requirements: List<PathRequirement>, facts: PathFacts,
        capacities: CandidateCapacityReport, offers: List<MethodOffer>, applyDeclaredPractices: Boolean = true): PathProject {
        val reasons = mutableListOf<String>()
        val unknowns = mutableListOf<String>()
        val limits = mutableListOf("Candidat sans écriture ni adoption. Aucune réussite future n'alimente le journal.",
            "Les dates restent à placer et confirmer : SportPlanner ne reçoit pas les prescriptions externes.",
            "Les séances suivantes répètent seulement une prescription reçue ; toute progression exige une recomposition après le réalisé.")
        val input = facts.journal.input
        val zone = runCatching { ZoneId.of(input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrNull()
        if (zone == null) reasons += "Fuseau horaire non reconnu : vérifie tes réglages avant de préparer des séances."
        val revisionValid = capacities.canonicalRevision == facts.canonicalRevision && capacities.at == facts.at
        val idsValid = requirements.map { it.id }.distinct().size == requirements.size && requirements.all { it.ambitionIndex in ambitions.indices }
        val guardBlocked = zone == null || ambitions.isEmpty() || ambitions.any { !it.qualification.proceeds } || !facts.understandingConfirmed || !revisionValid || !idsValid
        if (!facts.understandingConfirmed) unknowns += "La compréhension doit être confirmée avant toute séance."
        if (!revisionValid) reasons += "Les capacités et les faits ne portent pas le même instant et la même révision canonique."
        if (!idsValid) reasons += "Les exigences doivent avoir des identifiants uniques et une ambition existante."
        ambitions.mapNotNullTo(reasons) { it.qualification.reasonFr }
        val qualified = offers.filter { offer ->
            val method = offer.method
            method != null && PathMethods.admits(method) && method.id.isNotBlank() && method.version.isNotBlank() && method.solverId.isNotBlank() &&
                method.authority.isNotBlank() && method.support != MethodSupport.UNSUPPORTED &&
                method.selection.scopeId != null && method.namedTests.isNotEmpty() && PathMethods.inputsAdmitted(method, facts) &&
                offer.seal !in setOf(PathSeal.OUT_OF_SCOPE, PathSeal.REFUSED) &&
                offer.requirementIds.isNotEmpty() && offer.requirementIds.all { id ->
                    requirements.any { it.id == id && it.selection == method.selection }
                }
        }
        val admitted = qualified.filter { offer -> offer.blockersFr.isEmpty() && offer.sources.isNotEmpty() &&
            offer.sources.all { it.kind.isNotBlank() && it.id.isNotBlank() && (it.at == null || it.at <= facts.at) } }
        offers.filter { it !in admitted }.forEach { limits += "Offre écartée (${it.method?.id ?: "méthode absente"}) : périmètre, protocole, test nommé, provenance ou prérequis non admissibles." }
        limits += offers.flatMap { it.method?.limitsFr.orEmpty() }
        reasons += offers.flatMap { it.blockersFr }
        val coverage = requirements.map { req ->
            val matching = CheminProjector.coverageOffers(req, qualified, requirements)
            val accompanied = CheminProjector.componentSupervision(req, ambitions)
            val seal = if (accompanied) PathSeal.ACCOMPANIED else
                matching.minByOrNull { rank(offerSeal(it)) }?.let(::offerSeal) ?: PathSeal.OUT_OF_SCOPE
            PathCoverage(req, seal, matching.mapNotNull { it.method?.id }.distinct(),
                if (accompanied) listOf("Cette composante se travaille avec un encadrement.")
                else if (matching.isEmpty()) listOf("Aucune méthode admissible pour ce périmètre exact.") else matching.flatMap { it.measurementsFr })
        }
        var seal = CheminProjector.coverageCeiling(coverage.map { it.requirement to it.seal }, ambitions)
        if (guardBlocked) seal = if (ambitions.any { it.qualification.disposition == Disposition.REFUSE }) PathSeal.REFUSED else PathSeal.OUT_OF_SCOPE
        requirements.forEach { req ->
            val state = capacities.states.firstOrNull { it.selection == req.selection }
            if (state?.value == null) unknowns += "${req.id} : capacité inconnue, jamais assimilée à zéro ; mesurer ou préciser le protocole."
            else if (state.comparison != CapacityComparison.EXACT || state.freshness != CapacityFreshness.CURRENT_BY_RULE)
                unknowns += "${req.id} : comparabilité ou fraîcheur non confirmée ; aucune progression déduite."
        }
        val sessions = mutableListOf<PathSessionCandidate>()
        if (!guardBlocked) {
            val budgetIssues = WeeklyBudgets.issues(input.settings.weeklyMinutes)
            if (budgetIssues.isNotEmpty()) reasons += budgetIssues
            else {
                val zone = requireNotNull(zone) // guarded before entering civil composition
                val today = Instant.ofEpochMilli(facts.at).atZone(zone).toLocalDate()
                val commitments = SportPlanner.plan(facts.pack, input, facts.journal.engagements, facts.at,
                    HORIZON, WeeklyBudgets.availability(input.settings), commitmentsOnly = true)
                reasons += commitments.discarded
                val occupied = commitments.occurrences.filterNot { it.cancelled }.map { it.movedTo ?: it }
                // All commitments, including a cross-midnight occurrence, debit every intersected day.
                val used = mutableMapOf<LocalDate, Int>()
                occupied.forEach { occurrence ->
                    var cursor = occurrence.startAt
                    val end = cursor + occurrence.minutes * 60_000L
                    while (cursor < end) {
                        val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
                        val boundary = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        val until = minOf(end, boundary)
                        used[date] = (used[date] ?: 0) + ((until - cursor + 59_999) / 60_000).toInt()
                        cursor = until
                    }
                }
                val busy = occupied.map { it.startAt to it.startAt + it.minutes * 60_000L } +
                    commitments.unresolved.flatMap { u -> listOfNotNull(
                        u.blockedFrom?.let { start -> u.blockedUntil?.let { end -> start to end } },
                        u.resolvedMovedStartAt?.let { it to it + u.minutes * 60_000L }) } +
                    commitments.contradictions.flatMap { it.blocked }
                val unresolved = commitments.unresolved.flatMap { listOf(it.localDate) }.toSet() + commitments.contradictions.map { it.localDate }
                val ledger = mutableListOf<Pair<LocalDate, Set<String>>>()
                val choices = admitted.sortedWith(compareBy<MethodOffer> { offer ->
                    requirements.filter { it.id in offer.requirementIds }.minOfOrNull { it.importance.ordinal } ?: Int.MAX_VALUE
                }.thenBy { it.method!!.id }).flatMap { offer -> offer.plans.map { offer to it } }
                    .distinctBy { (offer, plan) -> offer.method!!.id to plan }
                var cursor = 0
                var attempts = 0
                while (sessions.size < 5 && choices.isNotEmpty() && attempts < choices.size * 5) {
                    val (offer, plan) = choices[cursor++ % choices.size]
                    attempts++
                    val failures = critique(plan, offer, facts)
                    if (failures.isNotEmpty()) { reasons += failures; continue }
                    val qualities = hardQualities(plan, facts.pack)
                    val minutes = Coach.estimateMinutes(plan)
                    val loadedDay = com.programmesport.chemin.c5.D38LoadedMethods.allowedCivilDay(offer, facts)
                    val date = (0 until HORIZON).map { today.plusDays(it.toLong()) }.firstOrNull { day ->
                        (offer.method!!.id != UltraRunning.METHOD || day == today) &&
                            (offer.method.id != com.programmesport.chemin.c5.D38LoadedMethods.WALK_METHOD || day.toString() == loadedDay) &&
                            day !in unresolved && day !in ledger.map { it.first } &&
                            (!D49MarathonAdmission.applies(offer, facts) || D49MarathonAdmission.blockers(plan, facts, day,
                                sessions.map { LocalDate.parse(it.envelope!!.civilDay) to it.plan }).isEmpty()) &&
                            hasRoom(day, zone, input.settings.windows, minutes, facts.at, busy) &&
                            (input.settings.weeklyMinutes?.get(day.dayOfWeek.value)?.let { minutes + (used[day] ?: 0) <= it } ?: true) &&
                            (input.settings.coachMaxMinutes?.let { minutes <= it } ?: true) &&
                            ledger.all { (previous, previousQualities) ->
                                val shared = qualities.intersect(previousQualities) // only shared hard work has a hardHours interval
                                val days = java.time.temporal.ChronoUnit.DAYS.between(previous, day)
                                days > 0 && (CivilInstant.startOfDay(day, zone) - CivilInstant.startOfDay(previous.plusDays(1), zone)) / 3_600_000.0 >= recoveryHours(shared, facts.pack)
                            } && occupied.none { occurrence ->
                                val dayStart = CivilInstant.startOfDay(day, zone)
                                val dayEnd = CivilInstant.startOfDay(day.plusDays(1), zone)
                                maxOf(dayStart - (occurrence.startAt + occurrence.minutes * 60_000L), occurrence.startAt - dayEnd, 0L) / 3_600_000.0 <
                                    recoveryHours(qualities.intersect(facts.pack.sports.find { it.id == occurrence.sport }?.qualities.orEmpty().filterValues { it > 0 }.keys), facts.pack)
                            }
                    }
                    if (date == null) { reasons += "${plan.id} : aucune enveloppe commune admissible dans les $HORIZON prochains jours (budget, fenêtres horaires, engagements ou récupération)."; continue }
                    val budget = input.settings.weeklyMinutes?.get(date.dayOfWeek.value)
                    if (budget == null) unknowns += "Budget du jour ${date.dayOfWeek.value} non déclaré : inconnu, à confirmer avant placement."
                    ledger += date to qualities
                    used[date] = (used[date] ?: 0) + minutes
                    val method = offer.method!!
                    sessions += PathSessionCandidate("candidate-${sessions.size + 1}", method.id, method.version,
                        offer.requirementIds, plan, null, offer.sources,
                        listOf("Prescription inchangée de ${method.solverId}, méthode ${method.id} ${method.version}."),
                        listOf("Enveloppe conditionnelle du $date : $minutes min estimées par Coach ; budget ${budget?.let { "$it min" } ?: "inconnu"} ; total commun ${used[date]} min engagements compris.",
                            "Une seule trajectoire : journée réservée dans le ledger commun ; récupération de toutes les capacités et engagements arbitrée.",
                            "Créneau horaire et récupération à revalider après chaque réalisé ; aucune date de séance n'est validée."),
                        PathTimeEnvelope(date.toString(), zone.id, minutes, budget, (used[date] ?: minutes) - minutes),
                        carriedKg = offer.carriedKg)
                }
            }
        }
        val milestones = if (guardBlocked) emptyList() else requirements.mapNotNull { req ->
            val matching = qualified.filter { req.id in it.requirementIds }
            val criteria = protocolCriteria(matching, facts.pack) + listOfNotNull(req.target?.let { "Cible déclarée : ${it.raw} (${it.value} ${it.unit}) ; vérifier avec le protocole comparable." })
            criteria.takeIf { it.isNotEmpty() }?.let { PathMilestone("milestone-${req.id}", setOf(req.id), it.joinToString(" "), matching.flatMap { it.sources }.distinct()) }
        }
        val requirementIds = requirements.map { it.id }.toSet()
        val measurementCriteria = protocolCriteria(qualified, facts.pack)
        val chapters = if (guardBlocked || milestones.isEmpty() || measurementCriteria.isEmpty()) emptyList() else listOf(
            PathChapter("references", "Établir les références communes", requirementIds,
                listOf("Compréhension confirmée, restrictions et disponibilité relues."), measurementCriteria, true),
            PathChapter("development", "Développer puis vérifier", requirementIds,
                measurementCriteria, milestones.map { it.criterionFr } + "Recomposer depuis les résultats réellement observés et les mêmes protocoles ; aucune durée de progression garantie.", true))
        if (sessions.isNotEmpty()) reasons += "Toutes les ambitions partagent un seul ledger de budget et de récupération ; ${sessions.size} séance(s) conditionnelle(s), sans programmation concurrente."
        val composed = PathProject(ambitions, facts.at, facts.canonicalRevision, requirements, capacities, coverage, seal,
            chapters, milestones, sessions, reasons.distinct(), unknowns.distinct(), limits.distinct(),
            measurementProtocolIds = qualified.flatMap { it.measurementProtocolIds }.filter { id -> facts.pack.tests.any { it.id == id } }.toSet())
        return if (applyDeclaredPractices && zone != null) com.programmesport.chemin.c5.D37PracticeProjection.project(
            com.programmesport.chemin.c5.D38LoadedProjection.project(composed, facts), facts) else composed
    }

    private fun protocolCriteria(offers: List<MethodOffer>, pack: Pack): List<String> =
        (offers.flatMap { it.measurementsFr } + offers.flatMap { it.declarationCriteriaFr } + offers.flatMap { offer ->
            offer.method?.takeIf { it.basis == MethodBasis.TEST }?.protocolIds.orEmpty().mapNotNull { id -> pack.tests.find { it.id == id }?.let {
                "Référence standardisée ${it.id} v${it.version} (${it.metric}), dans les conditions déclarées et comparables."
            } }
        }).distinct()

    /** Same civil 30-minute candidate grid as SportPlanner. Only a fit witness, never a placement. */
    private fun hasRoom(day: LocalDate, zone: ZoneId, windows: List<String>, minutes: Int, now: Long,
        busy: List<Pair<Long, Long>>): Boolean {
        fun parse(text: String): Int? {
            if (!text.matches(Regex("[0-9]{2}:[0-9]{2}"))) return null
            val h = text.take(2).toInt()
            val m = text.takeLast(2).toInt()
            return (h * 60 + m).takeIf { h in 0..23 && m in 0..59 }
        }
        if (windows.size < 2) return false
        val from = parse(windows.first()) ?: return false
        val to = parse(windows.last()) ?: return false
        if (to <= from) return false
        val windowEnd = CivilInstant.windowEnd(day, to, zone)
        return (from until to step 30).any { minute ->
            val start = CivilInstant.exactOrNull(day, minute, zone)
            if (start == null || start < now || minute + 30 > to) false else {
                val end = start + maxOf(minutes, 30) * 60_000L
                end <= windowEnd && busy.none { (a, b) -> start < b && end > a }
            }
        }
    }

    private fun rank(seal: PathSeal) = when (seal) { PathSeal.BUILT -> 0; PathSeal.ADAPTED -> 1; PathSeal.ACCOMPANIED -> 2; PathSeal.OUT_OF_SCOPE -> 3; PathSeal.REFUSED -> 4 }
    private fun offerSeal(offer: MethodOffer): PathSeal = if (offer.method?.support == MethodSupport.PROXY && offer.seal == PathSeal.BUILT) PathSeal.ADAPTED else offer.seal
    private fun hardQualities(plan: Plan, pack: Pack): Set<String> = plan.steps.filter { it.hard }.flatMap { step ->
        pack.exercises.find { it.id == step.exercise }?.transfers.orEmpty().filterValues { it > 0 }.keys
    }.toSet()
    // softDays is maintenance debt, never a recovery interval (Engine.replay).
    private fun recoveryHours(qualities: Set<String>, pack: Pack): Double = pack.qualities.filter { it.id in qualities }
        .maxOfOrNull { it.hardHours } ?: 0.0

    private fun critique(plan: Plan, offer: MethodOffer, facts: PathFacts): List<String> {
        val failures = mutableListOf<String>()
        val input = facts.journal.input
        val open = input.pain.filter { RestrictionGate.isOpen(it, facts.at) }
        if (RestrictionGate.redFlag(input.pain, facts.at) || open.any { RestrictionGate.unmapped(it.rules).isNotEmpty() }) failures += "${plan.id} : signal de sécurité ou restriction non interprétable."
        if (plan.steps.isEmpty() || plan.engine.isBlank() || plan.parameters.isBlank()) failures += "${plan.id} : prescription ou provenance moteur absente."
        plan.steps.forEach { step ->
            val exercise = facts.pack.exercises.find { it.id == step.exercise }
            if (exercise == null || RestrictionGate.matching(step, exercise, input.pain, facts.at).isNotEmpty()) failures += "${plan.id} : exercice inconnu ou restriction active (${step.exercise})."
            if (!step.load.valid() || step.sets <= 0 || step.rest < 0 || step.paceLow?.let { it <= 0 } == true || step.paceHigh?.let { it <= 0 || (step.paceLow != null && it < step.paceLow!!) } == true || step.seconds?.let { it <= 0 } == true || step.reps?.let { it <= 0 } == true || step.distanceM?.let { !it.isFinite() || it <= 0 } == true)
                failures += "${plan.id} : dose incohérente ; aucune réparation de prescription."
        }
        val recovery = offer.goal?.let { CoachRecovery.review(facts.pack, input, it, facts.at) }
        if (plan.steps.any { it.hard } && (recovery == null || recovery.blocksHardWork)) failures += "${plan.id} : récupération sans référence admissible pour le travail difficile."
        val q = hardQualities(plan, facts.pack)
        if (q.isNotEmpty()) {
            val state = Engine(facts.pack, Clock.fixed(Instant.ofEpochMilli(facts.at), ZoneOffset.UTC)).replay(input)
            if (facts.pack.qualities.filter { it.id in q }.any { definition ->
                    val observed = state[definition.id]
                    observed != null && (observed.fatigue >= facts.pack.policy.maxFatigue ||
                        observed.hardAt?.let { facts.at - it < definition.hardHours * 3_600_000 } == true)
                }) failures += "${plan.id} : récupération du travail difficile encore requise selon Engine ; recomposer après récupération."
        }
        return failures.distinct()
    }
}
