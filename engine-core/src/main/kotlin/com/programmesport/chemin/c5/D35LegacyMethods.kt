package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c4.*
import java.time.ZoneId

/** D35 §1 adapters. A protocol reference is not a training template or a capacity -> quality map. */
object D35LegacyMethods {
    const val VERSION = "d35-c5-v1"
    const val FIELD_SCOPE = "energy.max_aerobic_power:field_running_proxy:modality_run"
    const val FIRST_SCOPE = "muscle.pull_strength:first_pullup_assessment"
    private const val AUTHORITY = "docs/le-chemin/DECISION-CLAUDE-C5-V1.md §1 (D-35)"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c5/D35LegacyMethodsTest.kt"
    private const val DAY = 86_400_000L
    data class Binding(val id: String, val capacity: String, val scope: String, val exercise: String?,
        val mode: BenchmarkMode, val unit: String, val version: String, val metric: String,
        val facets: Map<String, String>, val test: String)
    val bindings = listOf(
        Binding("leger_20m", "energy.max_aerobic_power", FIELD_SCOPE, null, BenchmarkMode.SHUTTLE, "navettes",
            "ps-leger20-8p5-nearest60-v1", "leger_20m_shuttles", mapOf("modality" to "run"), "fieldProxyFeedsRunZonesExactly"),
        Binding("cooper_720", "energy.max_aerobic_power", FIELD_SCOPE, null, BenchmarkMode.RUN_DISTANCE, "mètres",
            "cdc-1.9.1-running-1", "cooper_distance_m", mapOf("modality" to "run"), "fieldProxyFeedsRunZonesExactly"),
        strength("plank_120", "muscle.core_stability", "front_plank_hold", "front_plank", BenchmarkMode.HOLD, "secondes", "plankGoalProducesCoachSessions"),
        strength("pushup_max", "muscle.strength_endurance", "pushup_repetitions", "pushup", BenchmarkMode.MAX_REPS, "répétitions", "pushupGoalProducesCoachSessions"),
        strength("pushup_120", "muscle.strength_endurance", "pushup_repetitions", "pushup", BenchmarkMode.FIXED_REPS, "répétitions", "pushupGoalProducesCoachSessions"),
        strength("pullup_max", "muscle.strength_endurance", "pullup_repetitions", "pullup", BenchmarkMode.MAX_REPS, "répétitions", "pullupRepetitionsGoalProducesCoachSessions").copy(facets = mapOf("pattern" to "vertical")),
        strength("dips_max", "muscle.strength_endurance", "dips_repetitions", "dips", BenchmarkMode.MAX_REPS, "répétitions", "dipsGoalProducesCoachSessions"),
        strength("pullup_max", "muscle.pull_strength", "first_pullup_assessment", "pullup", BenchmarkMode.MAX_REPS, "répétitions", "firstPullupAssessmentRunsOnPullupMax").copy(facets = mapOf("pattern" to "vertical")))
    private fun strength(id: String, capacity: String, scope: String, exercise: String, mode: BenchmarkMode, unit: String, test: String) =
        Binding(id, capacity, "$capacity:$scope", exercise, mode, unit, "cdc-1.9.1-internal-1", id, emptyMap(), test)

    fun handles(s: CapacitySelection) = bindings.any { it.capacity == s.capacityId && it.scope == s.scopeId } ||
        s.scopeId == FIELD_SCOPE

    fun supports(p: TestProtocol, b: Binding) = p.id == b.id && p.version == b.version && p.metric == b.metric &&
        p.unit == b.unit && p.guided?.mode == b.mode && (b.exercise == null || p.guided?.exercise == b.exercise) &&
        (b.id != "cooper_720" || p.guided?.capSeconds == 720 && p.guided?.distanceM == null)

    fun descriptor(s: CapacitySelection): PathMethod? {
        val b = bindings.singleOrNull { it.capacity == s.capacityId && it.scope == s.scopeId && it.facets == s.facets &&
            s.metric == it.metric && s.conditions["protocol"] == it.id && s.conditions["protocol_version"] == it.version } ?: return null
        val first = b.scope == FIRST_SCOPE
        val keys = setOf("protocol", "protocol_version") + when {
            first -> setOf("grip_category", "strict", "kipping")
            b.exercise == null -> setOf("terrain")
            else -> setOf("description")
        }
        if (s.conditions.keys != keys) return null
        if (first && (s.conditions["grip_category"] !in FirstAssessment.GripCategory.entries.map { it.name.lowercase() } ||
                s.conditions["strict"] != "true" || s.conditions["kipping"] != "false")) return null
        if (b.exercise == null && s.conditions["terrain"] !in setOf("road", "track")) return null
        if (b.exercise != null && !first && s.conditions["description"].isNullOrBlank()) return null
        return PathMethod("d35-${if (first) "first-pullup" else b.id}", VERSION,
            when { first -> "FirstAssessment"; b.exercise == null -> "RunSessionsOnDemand"; else -> "Coach" }, s,
            setOf(b.id), MethodSupport.QUALIFIED_SCOPED, listOf("$TEST#${b.test}"),
            if (b.id == "cooper_720") "$AUTHORITY ; docs/le-chemin/DECISION-CLAUDE-D44-ARBITRAGES.md §3" else AUTHORITY,
            when {
                first -> listOf("Premiers repères sous-maximaux, seuil première traction seulement ; aucun score maximal, charge maximale ou objectif de 15 tractions.")
                b.exercise == null -> listOf("Indicateur indirect de terrain, jamais des watts ni un seuil de laboratoire ; Léger et Cooper non comparables.",
                    if (b.id == "cooper_720") "Cooper complet, plat, 1 200 à 4 000 m et au plus huit semaines ; VMA distance ÷ 200 arrondie à 0,5 km/h. Allures approximatives, sous-estimées légèrement chez les coureurs entraînés ; aucune douleur active ni source plus récente et plus directe. Un 10 km chronométré les rendra plus justes. Budget et fuseau explicites requis."
                    else "Performance Léger mesurée ; zones dérivées estimées, jamais une mesure physiologique. Budget et fuseau explicites requis.")
                else -> listOf("Protocole et conditions exacts seulement ; aucune force maximale ni relative inférée.",
                    "Plans Coach inchangés, dose provenant du catalogue ou d’une séance réellement enregistrée ; aucun pourcentage du maximum inventé.",
                    if (b.id == "plank_120") "Plafond de 120 s ; aucune extrapolation." else "Les protocoles de répétitions ne sont pas interchangeables.")
            })
    }

    /** Exact protocol validity without assigning a new C3 expiry policy. */
    fun qualified(p: TestProtocol, t: TestResult, now: Long): Boolean {
        val b = bindings.firstOrNull { supports(p, it) } ?: return false
        if (t.protocol != p.id || t.version != p.version || t.at !in 0..now || t.attempt != t.id ||
            t.context != "standardized" || !t.warmupDone || !t.respected || t.deviations.isNotEmpty() ||
            t.conditions == null || !BenchmarkReducer.validResult(t) || t.lowerIsBetter) return false
        return if (b.exercise == null) RunningGoals.eligible(p, t, now) &&
            (b.id != "cooper_720" || t.distanceM?.let { CooperEstimate.trainingVmaKmh(it) } != null)
        else if (b.mode == BenchmarkMode.HOLD) t.value in 0.0..120.0 && t.seconds == t.value
        else t.value.isFinite() && t.value >= 0 && t.value % 1.0 == 0.0
    }

    fun evaluate(r: PathRequirement, f: PathFacts): MethodOffer {
        val method = descriptor(r.selection)
        fun offer(blockers: List<String>, measures: List<String> = emptyList(), plans: List<Plan> = emptyList(),
            sources: List<SourceRef> = emptyList(), goal: Goal? = null,
            measurementProtocols: Set<String> = emptySet()) = MethodOffer(setOf(r.id), method,
            if (method == null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT, plans, goal, sources, blockers, measures,
            measurementProtocolIds = measurementProtocols)
        fun uncovered(reason: String) = MethodOffer(setOf(r.id), null, PathSeal.OUT_OF_SCOPE,
            emptyList(), null, emptyList(), listOf(reason), emptyList())
        if (method == null) return offer(listOf("Périmètre, facettes, conditions ou version hors du raccord D35 exact."))
        val b = bindings.single { it.id in method.protocolIds && it.scope == r.selection.scopeId }
        val p = f.pack.tests.singleOrNull { it.id == b.id && supports(it, b) }
            ?: return offer(listOf("Le catalogue ne contient pas le protocole, la métrique et le mode de version qualifiée."))
        if (!f.understandingConfirmed) return offer(listOf("Confirme d’abord ce que j’ai compris."))
        val input = f.journal.input
        if (input.declined || input.live || input.sessions.any { it.finished == null })
            return offer(listOf("Repos choisi ou séance en cours : aucune nouvelle séance à préparer."))
        val zone = input.settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: return offer(listOf("Déclare le fuseau avant toute proposition datée."))
        if (b.scope == FIRST_SCOPE) {
            if (r.target != null && !(r.target.kind == Magnitude.Kind.REPS && r.target.unit in setOf("reps", "répétitions") && r.target.value.toDoubleOrNull() == 1.0))
                return uncovered("Ce périmètre sert la première traction seulement ; plusieurs répétitions demandent le périmètre d’endurance de force.")
            val c = r.selection.conditions
            val report = FirstAssessment.build(f.pack, input, f.at,
                FirstAssessment.GripWidth(FirstAssessment.GripCategory.valueOf(c.getValue("grip_category").uppercase())),
                FirstAssessment.DeclaredTechnique(strict = true, kipping = false))
            return offer(report.blockers, listOf("La prise de repères n’est pas un test maximal ni une capacité déjà mesurée."),
                listOfNotNull(report.plan), listOf(SourceRef("protocol", p.id, null, null)))
        }
        val rows = f.journal.tests
        if (rows.groupBy { it.id }.values.any { rs -> rs.any { it.protocol == p.id } && rs.distinct().size > 1 })
            return offer(listOf("Résultats contradictoires du même identifiant : résoudre les sources avant toute dose."))
        val tests = rows.filter { qualified(p, it, f.at) &&
            (if (b.id == "cooper_720") f.at - it.at <= RunTrainingZones.COOPER_WINDOW_DAYS * DAY else f.at - it.at < 28 * DAY) &&
            if (b.exercise == null) it.conditions?.course?.surface == r.selection.conditions["terrain"]
            else it.conditions?.description == r.selection.conditions["description"] }.distinctBy { it.id }
        val latest = tests.maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id }) ?: return offer(listOf("Aucune référence récente, standardisée et exactement comparable."),
            listOf("Mesurer ${p.id} v${p.version} dans les conditions déclarées."), measurementProtocols = setOf(p.id))
        if (tests.filter { it.at == latest.at }.map { it.value }.distinct().size > 1)
            return offer(listOf("Les derniers repères de même date se contredisent ; aucun n’est choisi arbitrairement."))
        val sources = listOf(SourceRef("test", latest.id, null, latest.at))
        if (b.exercise == null) {
            if (r.target != null) return uncovered("Ce raccord construit des séances de zones, sans conversion d’une cible de puissance ou de durée.")
            val budget = input.settings.coachMaxMinutes?.takeIf { it > 0 }
                ?: return offer(listOf("Déclare le temps disponible ; aucun budget n’est déduit."), sources = sources)
            // Other protocols remain visible to D-44 arbitration. A scoped method never
            // silently substitutes its declared source with another test's dose.
            val runTests = tests + rows.filter { it.protocol != p.id }
            val selected = RunTrainingZones.select(f.pack, runTests, f.at)
            if (selected.reference == null || selected.test?.id != latest.id)
                return offer(listOf(selected.reason ?: "Une référence plus récente est prioritaire ; aucune dose ne remplace silencieusement le test déclaré."),
                    sources = listOfNotNull(selected.test?.let { SourceRef("test", it.id, null, it.at) }).ifEmpty { sources })
            val reports = listOf(RunSessionsOnDemand.Kind.TEMPO, RunSessionsOnDemand.Kind.THRESHOLD,
                RunSessionsOnDemand.Kind.SHORT_INTERVALS, RunSessionsOnDemand.Kind.LONG_INTERVALS, RunSessionsOnDemand.Kind.VMA)
                .map { RunSessionsOnDemand.build(f.pack, input, runTests, f.at, it, budget) }
            val plans = reports.mapNotNull { it.plan }.filter { Coach.estimateMinutes(it) <= budget }
            return offer(if (plans.isEmpty()) reports.flatMap { it.blockers }.ifEmpty { listOf("Aucune séance entière dans le budget déclaré.") } else emptyList(),
                plans = plans, sources = sources)
        }
        val seconds = b.mode == BenchmarkMode.HOLD
        val target = r.target?.let { t ->
            t.value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && if (seconds)
                t.kind in setOf(Magnitude.Kind.TIME, Magnitude.Kind.DURATION) && t.unit in setOf("s", "secondes") && it <= 120
                else t.kind == Magnitude.Kind.REPS && t.unit in setOf("reps", "répétitions") && it % 1.0 == 0.0 }
        }
        if (r.target != null && target == null) return uncovered("Cible hors unité ou plafond du protocole ; aucune conversion implicite.")
        val goal = Goal("path-${r.id}", p.name, null, p.metric, target, if (seconds) "s" else "répétitions", 1.0,
            null, GoalStatus.ACTIVE, f.at, f.at, exerciseTarget = ExerciseGoalSpec(b.exercise,
                if (seconds) GoalMeasure.SECONDS else GoalMeasure.REPS, windowSeconds = if (b.id == "pushup_120") 120 else null))
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > f.at) }
        if (b.id == "dips_max" && activePain.any { BodyLocation.affects(it.zone, setOf("epaule")) })
            return offer(listOf("Douleur active à l’épaule : dips en pause."), sources = sources, goal = goal)
        val scopedInput = input.copy(goals = listOf(goal), settings = input.settings.copy(coachGoalIds = setOf(goal.id)))
        val report = Coach.build(f.pack, scopedInput, tests, f.at, zone = zone)
        val plans = report.candidates.filter { plan -> Coach.serves(f.pack, plan, goal) &&
            plan.steps.filter { it.block == Block.MAIN && it.exercise == b.exercise }.all { step ->
                step.load.kind == LoadKind.BODYWEIGHT && !step.perSide &&
                    (if (seconds) step.seconds?.toDouble() else step.reps?.toDouble())?.let { it > 0 && it <= latest.value } == true
            } }
        val sessionSources = input.sessions.filter { session -> session.finished?.let { it <= f.at } == true &&
            plans.any { it.id == "repeat-${session.id}" } }.flatMap { session -> listOf(
                SourceRef("session", session.id, null, session.started),
                SourceRef("activity", session.id, null, input.activities.first { it.id == session.id }.at)) }
        // Coach may derive a catalogue candidate's dose from recorded exercise exposures too.
        // Keep these actual sources even when the selected plan is not a repeated session.
        val doseSources = if (plans.isEmpty()) emptyList() else input.activities.filter { a ->
            a.at <= f.at && ActivityFacts.isCompleted(a) && ActivityFacts.isTrainingInput(a) &&
                a.sets.any { it.exercise == b.exercise && it.block == Block.MAIN && it.at <= f.at }
        }.flatMap { a -> listOf(SourceRef("activity", a.id, null, a.at)) + a.sets.filter {
            it.exercise == b.exercise && it.block == Block.MAIN && it.at <= f.at
        }.map { SourceRef("set", it.id, null, it.at) } }
        return offer(if (plans.isEmpty()) report.notices + "Aucun plan entier compatible du solveur, borné par le maximum réellement mesuré." else emptyList(),
            plans = plans, sources = (sources + sessionSources + doseSources).distinct(), goal = goal)
    }
}
