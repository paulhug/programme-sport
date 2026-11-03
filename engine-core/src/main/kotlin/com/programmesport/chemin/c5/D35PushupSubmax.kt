package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c4.*
import java.time.ZoneId

/** D35/CW035: the existing manual repetition reference, never MAX_REPS or an estimated maximum.
 * Conditions are entered explicitly; prose is neither classified nor converted into RIR.
 * The three optional manual metadata fields are proposed separately for the shared model.
 */
object D35PushupSubmax {
    const val ID = "pushup_submax"
    const val VERSION = "ps-pushup-submax-v1"
    const val METRIC = "pushup_reps"
    const val SCOPE = "muscle.strength_endurance:pushup_repetitions"
    const val COACH_VARIANT = "pushup"
    const val COACH_AMPLITUDE = "catalogue"
    private const val CAPACITY = "muscle.strength_endurance"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c5/D35PushupSubmaxTest.kt#pushupGoalProducesCoachSessions"
    private val keys = setOf("protocol", "protocol_version", "variant", "amplitude", "margin")

    fun supports(protocol: TestProtocol): Boolean = protocol.id == ID && protocol.version == VERSION &&
        protocol.metric == METRIC && protocol.unit == "répétitions" && protocol.guided == null && !protocol.audioRequired

    private fun text(value: String?) = value != null && value.isNotBlank() && value == value.trim() && value.length <= 200

    fun valid(context: ManualProtocolConditions): Boolean = context.protocol == ID &&
        text(context.variant) && text(context.amplitude) && text(context.margin) &&
        context == ManualProtocolConditions(ID, variant = context.variant, amplitude = context.amplitude, margin = context.margin)

    fun benchmarkConditions(context: ManualProtocolConditions): BenchmarkConditions {
        require(valid(context)) { "Décris la variante, l'amplitude et la marge réellement conservée." }
        val variant = if (context.variant == COACH_VARIANT) "pompes au sol, sans lest" else context.variant
        val amplitude = if (context.amplitude == COACH_AMPLITUDE) "celle de la fiche des pompes au sol" else context.amplitude
        return BenchmarkConditions("Variante : $variant ; amplitude : $amplitude ; marge conservée : ${context.margin}.",
            warmupDose = 0, manual = context)
    }

    /** A new-version manual source only; old results keep their original version and validity. */
    fun qualified(pack: Pack, result: TestResult, at: Long): ManualProtocolConditions? {
        val protocol = pack.tests.singleOrNull { it.id == ID && supports(it) } ?: return null
        val context = result.conditions?.manual?.takeIf(::valid) ?: return null
        if (result.protocol != protocol.id || result.version != VERSION || result.at !in 0..at ||
            !result.value.isFinite() || result.value < 0 || result.value % 1.0 != 0.0 ||
            result.context != "standardized" || !result.warmupDone || !result.respected || result.deviations.isNotEmpty() ||
            result.attempt != null || result.seconds != null || result.reps60 != null || result.distanceM != null ||
            result.shuttle != null || result.rpe != null || result.audio != null || result.heartRate != null || result.lowerIsBetter ||
            result.conditions != benchmarkConditions(context) || !BenchmarkReducer.validResult(result)) return null
        return context
    }

    fun comparisonSelection(protocol: TestProtocol, fields: Map<String, String>): CapacitySelection? {
        if (!supports(protocol) || fields.keys != setOf("variant", "amplitude", "margin") ||
            fields["variant"] != COACH_VARIANT || fields["amplitude"] != COACH_AMPLITUDE) return null
        val context = ManualProtocolConditions(ID, variant = fields["variant"], amplitude = fields["amplitude"], margin = fields["margin"])
        if (!valid(context)) return null
        return CapacitySelection(CAPACITY, emptyMap(), SCOPE, METRIC,
            mapOf("protocol" to ID, "protocol_version" to VERSION) + fields)
    }

    fun handles(selection: CapacitySelection) = selection.capacityId == CAPACITY && selection.scopeId == SCOPE &&
        selection.conditions["protocol"] == ID

    fun descriptor(selection: CapacitySelection): PathMethod? {
        if (!handles(selection) || selection.facets.isNotEmpty() || selection.metric != METRIC || selection.conditions.keys != keys ||
            selection.conditions["protocol_version"] != VERSION || selection.conditions["variant"] != COACH_VARIANT ||
            selection.conditions["amplitude"] != COACH_AMPLITUDE) return null
        val context = ManualProtocolConditions(ID, variant = selection.conditions["variant"], amplitude = selection.conditions["amplitude"],
            margin = selection.conditions["margin"])
        if (!valid(context)) return null
        return PathMethod("d35-pushup-submax", VERSION, "Coach", selection, setOf(ID), MethodSupport.QUALIFIED_SCOPED,
            listOf(TEST), "docs/le-chemin/DECISION-CLAUDE-C5-V1.md §1 ; CW-UX27-035",
            listOf("Répétitions sous-maximales réellement relevées, avec variante, amplitude et marge déclarées ; aucun maximum déduit.",
                "Aucune équivalence avec pushup_max ou pushup_120, aucune conversion des anciens résultats 1.0.0.",
                "Préparation avec le seul geste pushup et l'amplitude de sa fiche explicitement choisis ; aucune autre variante n'est transformée en pompe au sol.",
                "Le Coach conserve ses plans, sources de dose et garde-fous ; aucun pourcentage, plafond de répétitions ou RIR n'est calculé depuis ce relevé."))
    }

    /** Exact manual-count evidence only. This does not claim maximal capacity or add a freshness rule. */
    internal fun evidence(prepared: Prepared, registry: CandidateCapacityRegistry): List<CapacityEvidence> {
        val binding = registry.tests[ID]?.takeIf { it.version == VERSION && it.metric == METRIC && it.unit == "répétitions" }
            ?: return emptyList()
        val links = binding.links.filter { it.capacityId == CAPACITY && it.scopeId == SCOPE &&
            it.facets.isEmpty() && it.assessment == "QUALIFIED_PROTOCOL" }
        return prepared.tests.flatMap { result ->
            val context = qualified(prepared.pack, result, prepared.now) ?: return@flatMap emptyList()
            val conditions = mapOf("protocol" to ID, "protocol_version" to VERSION, "variant" to context.variant!!,
                "amplitude" to context.amplitude!!, "margin" to context.margin!!)
            links.map { link -> CapacityEvidence("d35-submax:${result.id}", CAPACITY, emptyMap(), SCOPE,
                listOf(CapacityDatum(METRIC, result.value, binding.unit)), CapacityNature.MEASUREMENT,
                listOf(SourceRef("test", result.id, prepared.revisionByEntity[result.id], result.at)), conditions, true,
                listOf(link.limit, "Relevé sous-maximal uniquement ; aucune mesure du maximum."), "D35 manual submaximal reference") }
        }
    }

    fun evaluate(requirement: PathRequirement, facts: PathFacts): MethodOffer {
        val method = descriptor(requirement.selection)
        fun offer(blockers: List<String>, plans: List<Plan> = emptyList(), sources: List<SourceRef> = emptyList(),
            goal: Goal? = null, measurements: Set<String> = emptySet(), unavailable: Boolean = false) =
            MethodOffer(setOf(requirement.id), if (unavailable) null else method,
                if (method == null || unavailable) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT, plans, goal, sources, blockers,
                emptyList(), measurementProtocolIds = measurements)
        if (method == null) return offer(listOf("Le protocole, la version ou les conditions sous-maximales ne correspondent pas."))
        val protocol = facts.pack.tests.singleOrNull { it.id == ID && supports(it) }
            ?: return offer(listOf("Ce repère sous-maximal et sa version explicite ne sont pas disponibles dans le catalogue."))
        if (!facts.understandingConfirmed) return offer(listOf("Confirme d'abord ce que j'ai compris."))
        val input = facts.journal.input
        if (input.declined || input.live || input.sessions.any { it.finished == null })
            return offer(listOf("Repos choisi ou séance en cours : aucune séance supplémentaire."))
        val zone = input.settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: return offer(listOf("Le fuseau de préparation n'est pas disponible."))
        val conditions = requirement.selection.conditions
        val context = ManualProtocolConditions(ID, variant = conditions["variant"], amplitude = conditions["amplitude"], margin = conditions["margin"])
        val relevant = facts.journal.tests.filter { it.protocol == ID }
        if (relevant.groupBy { it.id }.values.any { it.distinct().size > 1 })
            return offer(listOf("Des versions contradictoires de ce relevé doivent être résolues."))
        val references = relevant.filter { qualified(facts.pack, it, facts.at) == context }.distinctBy { it.id }
        val reference = references.maxByOrNull { it.at } ?: return offer(
            listOf("Aucun relevé sous-maximal de cette version dans les mêmes conditions ; aucun maximum n'est déduit."),
            measurements = setOf(protocol.id))
        if (references.filter { it.at == reference.at }.map { it.value }.distinct().size > 1)
            return offer(listOf("Les derniers relevés de même date se contredisent ; aucun n'est choisi arbitrairement."))
        val target = requirement.target?.let { value -> value.value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it % 1.0 == 0.0 &&
            value.kind == Magnitude.Kind.REPS && value.unit in setOf("reps", "répétitions") } }
        if (requirement.target != null && target == null) return offer(listOf("La cible doit rester un nombre de répétitions sous-maximales, sans conversion."), unavailable = true)
        val goal = Goal("path-${requirement.id}", protocol.name, null, protocol.metric, target, "répétitions", 1.0,
            null, GoalStatus.ACTIVE, facts.at, facts.at, exerciseTarget = ExerciseGoalSpec("pushup", GoalMeasure.REPS))
        val scoped = input.copy(goals = listOf(goal), settings = input.settings.copy(coachGoalIds = setOf(goal.id)))
        // Pass the original tests unchanged. In particular, never rewrite this result as a MAX_REPS reference.
        val report = Coach.build(facts.pack, scoped, facts.journal.tests, facts.at, zone = zone)
        val plans = report.candidates.filter { Coach.serves(facts.pack, it, goal) }
        val doseActivities = if (plans.isEmpty()) emptyList() else input.activities.filter { activity ->
            activity.at <= facts.at && ActivityFacts.isCompleted(activity) && ActivityFacts.isTrainingInput(activity) &&
                activity.sets.any { it.exercise == "pushup" && it.block == Block.MAIN && it.at <= facts.at }
        }
        // Preserve the identities of the actual test inputs read by Coach as well. A separate
        // maximum can retain its own safety role without ever relabelling this manual count.
        val sources = facts.journal.tests.filter { it.at in 0..facts.at }.map { test -> SourceRef("test", test.id,
            facts.journal.entries.singleOrNull { it.kind == "test" && it.entity == test.id && !it.deleted }?.id, test.at) } +
            doseActivities.flatMap { activity -> listOf(SourceRef("activity", activity.id, null, activity.at)) +
                activity.sets.filter { it.exercise == "pushup" && it.block == Block.MAIN && it.at <= facts.at }
                    .map { SourceRef("set", it.id, null, it.at) } } +
            input.sessions.filter { session -> plans.any { it.id == "repeat-${session.id}" } }
                .map { SourceRef("session", it.id, null, it.started) }
        return offer(if (plans.isEmpty()) report.notices + "Aucun plan entier du Coach n'est disponible pour ce geste." else emptyList(),
            plans, sources.distinct(), goal)
    }
}
