package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** D35 §4.2 specialization of the existing easy outing, never an additional training volume. */
object D35Downhill {
    const val VERSION = "d35-c5-v1"
    const val SCOPE = "muscle.eccentric_tolerance:downhill_exposure"
    const val METRIC = "downhill_exposure_seconds"
    const val J2_METRIC = "downhill_soreness_j2"
    const val J2_UNIT = "score_0_10"
    const val SEGMENT = "d35-downhill-run-segment"
    private const val DAY = 86_400_000L
    data class Request(val terrain: String, val slopePercent: Double, val technical: Boolean)
    data class Report(val plan: Plan?, val blockers: List<String>, val sources: List<SourceRef>, val notes: List<String>)

    /** Host contract: explicit voluntary score, actual date/zone, review then canonical observation write.
     * No Activity, completion, health permission or consent grant is created by this factory.
     * Entry must retain the observation id; Source.recordId links the actual activity, context stays human.
     * The host selects a completed canonical activity and asks for the actual J+2 civil date in its zone,
     * never a default zero. It confirms once against fresh heads, retaining revisions and HEALTH provenance.
     * Read permission remains the existing explicit HealthReadGrant; online consent is separate.
     * Corrections/deletions use the existing canonical observation path and force a fresh projection.
     * This factory validates the scalar shape only; build independently validates day, sources and heads.
     */
    fun j2Observation(id: String, activityId: String, score: Double, at: Long, zoneId: String, context: String?): Observation {
        require(id.isNotBlank() && activityId.isNotBlank() && score.isFinite() && score in 0.0..10.0 && at >= 0)
        ZoneId.of(zoneId)
        return Observation(id, J2_METRIC, score, J2_UNIT, at, zoneId,
            Source(Origin.MANUAL, "Courbatures à J2 après descente", activityId, at, SourceDataDomain.HEALTH), context)
    }

    fun handles(s: CapacitySelection) = s.capacityId == "muscle.eccentric_tolerance" && s.scopeId == SCOPE
    fun descriptor(s: CapacitySelection): PathMethod? {
        val c = s.conditions
        if (!handles(s) || s.facets != mapOf("modality" to "run") || s.metric != METRIC ||
            c.keys != setOf("protocol", "protocol_version", "terrain", "slope_percent", "technical") ||
            c["protocol"] != "run_continuous_minutes" || c["protocol_version"] != VERSION || c["technical"] != "false" ||
            c["terrain"].isNullOrBlank() || c.getValue("terrain").length > 200 ||
            c["slope_percent"]?.toDoubleOrNull()?.let { it.isFinite() && it > 0 && it <= 10 } != true) return null
        return PathMethod("eccentric-downhill-run", VERSION, "RunSessionsOnDemand.downhillExposure", s,
            setOf("run_continuous_minutes"), MethodSupport.QUALIFIED_SCOPED,
            listOf("engine-core/src/test/kotlin/com/programmesport/chemin/c5/D35DownhillTest.kt#eccentricExposureSpacingAndCap"),
            "docs/le-chemin/DECISION-CLAUDE-C5-V1.md §4.2 (D-35)",
            listOf("Course facile sur pente déclarée au plus 10 %, non technique ; marche hors champ sans protocole approuvé.",
                "Le protocole de course continue documente seulement le prérequis, jamais une mesure de tolérance excentrique.",
                "10 min initiales, au moins 7 jours entre expositions, +5 min seulement avec un vrai J2 admissible ≤3/10 ; plafond 30 min.",
                "J2 absent, retenu ou invalide : aucune progression ; >5/10 ou douleur articulaire : pause.",
                "Transfert vers le trail technique supposé ; progression règle de prudence de Claude, pas résultat démontré."))
    }

    fun evaluate(r: PathRequirement, f: PathFacts): MethodOffer {
        val method = descriptor(r.selection)
        if (method == null || r.target != null) return MethodOffer(setOf(r.id), null, PathSeal.OUT_OF_SCOPE,
            emptyList(), null, emptyList(), listOf("Conditions de descente non admises ; aucune cible ou modalité n’est convertie."), emptyList())
        if (!f.understandingConfirmed) return MethodOffer(setOf(r.id), method, PathSeal.BUILT, emptyList(), null,
            emptyList(), listOf("Confirme d’abord ce que j’ai compris."), emptyList())
        val c = r.selection.conditions
        val report = RunSessionsOnDemand.downhillExposure(f.pack, f.journal, f.at,
            Request(c.getValue("terrain"), c.getValue("slope_percent").toDouble(), false))
        return MethodOffer(setOf(r.id), method, PathSeal.BUILT, listOfNotNull(report.plan), null, report.sources,
            report.blockers, report.notes)
    }

    private data class State(val activities: List<Activity>, val heads: Map<Pair<String, String>, Entry>)
    private fun state(journal: SelfJournal): State? {
        // Input snapshots are current heads, including tombstones. Never pick an arbitrary revision.
        if (journal.entries.groupBy { it.kind to it.entity }.values.any { it.size != 1 }) return null
        val heads = journal.entries.associateBy { it.kind to it.entity }
        val activities = runCatching { journal.entries.filter { it.kind == "activity" && !it.deleted }.map {
            Codec.json.decodeFromString<Activity>(it.payload).also { a -> require(a.id == it.entity) }
        } }.getOrNull() ?: return null
        if (journal.input.activities.any { a -> activities.none { it == a } }) return null
        return State(activities, heads)
    }
    private fun dose(step: Step): Int? = step.seconds?.takeIf { it in 600..1800 && it % 300 == 0 &&
        step.id == SEGMENT && step.exercise == "run" && step.block == Block.MAIN && step.sets == 1 && step.rest == 0 &&
        step.load.kind == LoadKind.BODYWEIGHT && !step.perSide && step.reps == null && step.distanceM == null && !step.hard }
    private fun actualDose(a: Activity, now: Long): Int? {
        val target = a.targets.singleOrNull { it.id == SEGMENT } ?: return null
        val expected = dose(target) ?: return null
        val set = a.sets.singleOrNull { it.step == SEGMENT && it.exercise == "run" && it.block == Block.MAIN } ?: return null
        return expected.takeIf { ActivityFacts.isCompleted(a) && a.reviewState == ReviewState.VERIFIED && a.conflicts.isEmpty() &&
            set.at in a.at..now && set.context == "normal" && set.ordinal == 1 &&
            set.seconds == expected && set.techniqueOk == true && set.load.kind == LoadKind.BODYWEIGHT && !set.perSide }
    }
    private fun relevant(a: Activity) = a.targets.any { it.id == SEGMENT } || a.sets.any { it.step == SEGMENT }
    private fun exposureAt(a: Activity, now: Long): Long = if (ActivityFacts.isObserved(a))
        a.sets.filter { it.step == SEGMENT && it.at in a.at..now }.maxOfOrNull { it.at } ?: a.at else a.at

    // D37 reserves recovery only. It never becomes a D35 dose/J2/progression reference.
    private fun spacingStep(id: String): Boolean {
        if (id == SEGMENT) return true
        val marker = D37PracticeMarkers.read(id) ?: return false
        return marker.kind == D37PracticeMarkers.Kind.TECHNICAL_DESCENT || marker.originalStepId == SEGMENT
    }
    private fun spacingRelevant(a: Activity) = a.targets.any { spacingStep(it.id) } || a.sets.any { spacingStep(it.step) }
    private fun spacingExposureAt(a: Activity, now: Long): Long = if (ActivityFacts.isObserved(a))
        a.sets.filter { spacingStep(it.step) && it.at in a.at..now }.maxOfOrNull { it.at } ?: a.at else a.at

    /** Existing D35 recovery rule only; does not build a plan, infer a dose or qualify a level. */
    fun spacingBlockers(journal: SelfJournal, now: Long, startAt: Long): List<String> {
        if (startAt < now) return listOf("Choisir une date future pour la descente.")
        val state = state(journal) ?: return listOf("Têtes canoniques incohérentes : espacement de descente non vérifiable.")
        return spacing(state, now, startAt)
    }

    private fun spacing(state: State, now: Long, startAt: Long): List<String> {
        if (state.activities.any { a -> spacingRelevant(a) &&
                (ActivityFacts.isIntent(a) || ActivityFacts.isObserved(a) && a.at <= now) &&
                abs(startAt - spacingExposureAt(a, now)) < 7 * DAY })
            return listOf("Il faut au moins 7 jours entre deux expositions à la descente, réalisées ou déjà prévues.")
        return emptyList()
    }

    fun build(pack: Pack, journal: SelfJournal, now: Long, request: Request): Report {
        val notes = mutableListOf("Études sur tapis à −20 % chez de jeunes hommes ; transfert au trail supposé.",
            "Pente ≤10 %, progression : règle de prudence D35 ; aucune prévention des blessures annoncée.")
        fun blocked(reason: String) = Report(null, listOf(reason), emptyList(), notes)
        if (!request.slopePercent.isFinite() || request.slopePercent <= 0 || request.slopePercent > 10 || request.technical || request.terrain.isBlank())
            return blocked("Déclare une pente modérée au plus 10 %, un terrain non technique et la surface comparable.")
        val input = journal.input
        val zone = input.settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: return blocked("Déclare le fuseau pour la descente et le suivi J2.")
        if (input.live || input.declined || input.sessions.any { it.finished == null }) return blocked("Repos choisi ou séance en cours : aucune nouvelle sortie.")
        val pains = input.pain.filter { RestrictionGate.isOpen(it, now) }
        if (RestrictionGate.redFlag(input.pain, now) || pains.any { RestrictionGate.unmapped(it.rules).isNotEmpty() ||
                BodyLocation.affects(it.zone, setOf("genou", "cheville")) })
            return blocked("Douleur active aux appuis, quadriceps, articulation ou signal de sécurité : descente en pause.")
        val state = state(journal) ?: return blocked("Les têtes canoniques courantes et les activités doivent être cohérentes avant toute descente.")
        spacing(state, now, now).firstOrNull()?.let { return blocked(it) }
        val p = pack.tests.singleOrNull { it.id == "run_continuous_minutes" && D35ManualProtocols.supports(it) }
            ?: return blocked("Le protocole exact du prérequis de course continue est absent.")
        if (journal.tests.groupBy { it.id }.values.any { it.distinct().size > 1 }) return blocked("Tests contradictoires : aucune dose choisie arbitrairement.")
        val tests = journal.tests.filter { it.at in 0..now && D35ManualProtocols.qualified(pack, it)?.terrain == request.terrain }
        val reference = tests.maxByOrNull { it.at } ?: return blocked("Mesurer d’abord la course continue sur le terrain déclaré ; aucune base n’est supposée.")
        if (reference.protocol != p.id || tests.filter { it.at == reference.at }.map { it.value }.distinct().size > 1)
            return blocked("Le dernier prérequis comparable doit être de protocole exact et sans contradiction.")
        val testHead = state.heads["test" to reference.id]
        if (testHead == null || testHead.deleted || testHead.recorded > now ||
            runCatching { Codec.json.decodeFromString<TestResult>(testHead.payload) }.getOrNull() != reference)
            return blocked("La révision canonique courante du prérequis de course doit correspondre au résultat relu.")
        var seconds = 600
        val sources = mutableListOf(SourceRef("test", reference.id, testHead.id, reference.at))
        val prior = state.activities.filter { relevant(it) && ActivityFacts.isObserved(it) && it.at <= now }.maxByOrNull { exposureAt(it, now) }
        if (prior != null) {
            seconds = actualDose(prior, now) ?: return blocked("Dernière exposition incomplète ou dose inconnue : relire les repères avant toute nouvelle descente.")
            if (prior.zone != zone.id) return blocked("Le fuseau de la dernière exposition doit être identique au suivi J2.")
            val activityHead = state.heads.getValue("activity" to prior.id)
            sources += SourceRef("activity", prior.id, activityHead.id, prior.at)
            val j2Day = Instant.ofEpochMilli(prior.at).atZone(zone).toLocalDate().plusDays(2)
            val related = journal.observations.filter { it.metric == J2_METRIC && it.source.recordId == prior.id }
            val admissible = related.filter { o ->
                // Gate first, before reading any score or health payload. Missing authorization is unknown, never zero.
                if (!HealthGate.admits(input.settings, journal.health, o.at)) return@filter false
                val head = state.heads["observation" to o.id]
                o.unit == J2_UNIT && o.value.isFinite() && o.value in 0.0..10.0 && o.at in 0..now && o.zone == zone.id &&
                    Instant.ofEpochMilli(o.at).atZone(zone).toLocalDate() == j2Day && o.source.origin == Origin.MANUAL &&
                    o.source.dataDomain == SourceDataDomain.HEALTH && o.source.at == o.at &&
                    head != null && !head.deleted && head.recorded <= now && activityHead.recorded <= head.recorded &&
                    runCatching { Codec.json.decodeFromString<Observation>(head.payload) }.getOrNull() == o
            }
            if (admissible.map { it.value }.distinct().size > 1) return blocked("Des scores J2 contradictoires empêchent toute nouvelle descente.")
            val j2 = admissible.maxByOrNull { it.at }
            if (j2 == null) notes += "J2 absent, retenu par le consentement ou non vérifiable : courbatures inconnues, aucune progression."
            else {
                sources += SourceRef("observation", j2.id, state.heads.getValue("observation" to j2.id).id, j2.at)
                if (j2.value > 5) return blocked("Courbatures supérieures à 5/10 à J2 : descente en pause, relire les repères.")
                if (j2.value <= 3) seconds = (seconds + 300).coerceAtMost(1800)
                else notes += "J2 supérieur à 3/10 : maintien du palier, aucune progression."
            }
        }
        if (reference.value * 60 < seconds) return blocked("La descente dépasserait la course continue réellement mesurée ; aucune endurance supplémentaire n’est supposée.")
        val budget = input.settings.coachMaxMinutes?.takeIf { it > 0 } ?: return blocked("Déclare le budget ; aucune durée disponible n’est déduite.")
        val direct = RunSessionsOnDemand.build(pack, input, journal.tests, now, RunSessionsOnDemand.Kind.EASY, budget)
        val base = direct.plan ?: return Report(null, direct.blockers, sources, notes)
        val main = base.steps.singleOrNull { it.block == Block.MAIN && it.exercise == "run" && it.sets == 1 }
            ?: return blocked("La sortie facile ne contient pas de segment continu réutilisable.")
        val total = main.seconds ?: return blocked("La durée du travail continu est inconnue.")
        if (total < seconds || total > reference.value * 60) return blocked("La sortie entière ne tient pas dans les repères mesurés et le segment D35 ; aucune dose n’est rallongée.")
        val segment = main.copy(id = SEGMENT, seconds = seconds,
            instruction = "Descente facile ${seconds / 60} min, pente déclarée ${request.slopePercent} %, non technique. Raccourcir le pas ; arrêter à toute douleur articulaire ou vive.",
            purpose = "Exposition excentrique D35 bornée, comprise dans la sortie facile.")
        val replacement = listOf(segment) + if (total > seconds) listOf(main.copy(seconds = total - seconds)) else emptyList()
        val plan = base.copy(id = "d35-downhill-run", name = "Course facile avec segment de descente",
            steps = base.steps.flatMap { if (it.id == main.id) replacement else listOf(it) }, reasons = base.reasons + notes)
        val engine = Engine(pack, fixedClock(now))
        val errors = Validator(pack).errors(plan, input.equipment) + plan.steps.flatMap { engine.stepSafetyErrors(it, input, false) }
        if (errors.isNotEmpty() || Coach.estimateMinutes(plan) > budget) return Report(null,
            errors.ifEmpty { listOf("La sortie entière dépasse le budget déclaré.") }, sources, notes)
        return Report(plan, emptyList(), sources, notes)
    }

    fun placementBlockers(plan: Plan, journal: SelfJournal, now: Long, startAt: Long): List<String> {
        val segment = plan.steps.singleOrNull { it.id == SEGMENT || D37PracticeMarkers.read(it.id)?.originalStepId == SEGMENT }
        // A temporary validation copy preserves the exact legacy dose check; no canonical identity is rewritten.
        val checked = segment?.let { if (it.id == SEGMENT) it else it.copy(id = SEGMENT) }
        if (plan.id != "d35-downhill-run" || checked?.let(::dose) == null)
            return listOf("La prescription ne correspond pas aux bornes exactes de la descente D35.")
        if (startAt < now) return listOf("Choisir une date future pour la descente.")
        val state = state(journal) ?: return listOf("Têtes canoniques incohérentes : espacement de descente non vérifiable.")
        return spacing(state, now, startAt)
    }
}
