package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.Magnitude

/** Minimal, versioned projection of D-12 §§2.1/2.7. Historical C0 proposals stay dormant.
 * No transfer, physiological proxy, or inverse capacity -> legacy quality mapping.
 */
object PathMethods {
    const val VERSION = "d35-c5-v1"
    const val RUN_SCOPE = "energy.aerobic_base:flat_running_performance:modality_run"
    const val HANG_SCOPE = "muscle.grip_endurance:bodyweight_dead_hang"
    private const val AUTHORITY = "docs/le-chemin/DECISION-CLAUDE-M4-C1.md §§2.1,2.7 (D-12)"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/chemin/c4/methods/PathMethodsTest.kt"
    private val runProtocols = setOf("run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k")
    private val officialRoadProtocols = setOf("run_half_marathon_21097p5", "run_marathon_42195")
    private fun protocolVersion(id: String) = when (id) {
        "hang_max" -> "cdc-1.9.1-internal-1"
        "run_5k" -> "cdc-1.9.1-running-1"
        in runProtocols -> "ps-running-distances-1"
        in officialRoadProtocols -> "ps-running-official-d43-1"
        else -> null
    }
    private const val WINDOW = 28L * 86_400_000L

    /** Pure admission check: every field must equal the versioned authorized descriptor. */
    fun admits(method: PathMethod): Boolean = descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.GripMeasurementPreparation.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.V11GeneralMethods.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D35Methods.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D35LegacyMethods.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D35PushupSubmax.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D35Downhill.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D35CanonicalDeclarations.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D37PracticeDeclaration.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D38LoadedMethods.descriptor(method.selection) == method ||
        com.programmesport.chemin.c5.D41UltraMethods.descriptor(method.selection) == method

    /** TEST admission remains catalogue-backed. Only named D35 descriptors may use actual canonical declarations. */
    fun inputsAdmitted(method: PathMethod, facts: PathFacts): Boolean = admits(method) &&
        (com.programmesport.chemin.c5.V11GeneralMethods.handles(method.selection) && com.programmesport.chemin.c5.V11GeneralMethods.inputsAdmitted(method, facts) ||
        com.programmesport.chemin.c5.GripMeasurementPreparation.handles(method.selection) &&
            com.programmesport.chemin.c5.GripMeasurementPreparation.inputsAdmitted(method, facts) ||
        !com.programmesport.chemin.c5.V11GeneralMethods.handles(method.selection) &&
            !com.programmesport.chemin.c5.GripMeasurementPreparation.handles(method.selection) && when (method.basis) {
        MethodBasis.TEST -> method.declarationKind == null && method.protocolIds.isNotEmpty() &&
            method.protocolIds.all { id -> facts.pack.tests.any { it.id == id } }
        MethodBasis.CANONICAL_DECLARATION -> method.protocolIds.isEmpty() && method.declarationKind != null &&
            (com.programmesport.chemin.c5.D35CanonicalDeclarations.inputsAdmitted(method, facts) ||
                com.programmesport.chemin.c5.D37PracticeDeclaration.inputsAdmitted(method, facts) ||
                com.programmesport.chemin.c5.D38LoadedMethods.inputsAdmitted(method, facts) ||
                com.programmesport.chemin.c5.D41UltraMethods.inputsAdmitted(method, facts))
    })

    private fun descriptor(s: CapacitySelection): PathMethod? {
        val running = s.capacityId == "energy.aerobic_base" && s.scopeId == RUN_SCOPE && s.facets == mapOf("modality" to "run")
        val hang = s.capacityId == "muscle.grip_endurance" && s.scopeId == HANG_SCOPE && s.facets.isEmpty()
        if (!running && !hang) return null
        val keys = if (running) setOf("protocol", "protocol_version", "terrain") else setOf("protocol", "protocol_version", "grip", "load")
        if (s.conditions.keys != keys) return null
        val id = s.conditions["protocol"] ?: return null
        if ((running && id !in runProtocols && id !in officialRoadProtocols) || (hang && id != "hang_max")) return null
        if (s.conditions["protocol_version"] != protocolVersion(id) || s.metric != if (running) "${id}_seconds" else "hang_max") return null
        if (running && s.conditions["terrain"] !in setOf("road", "flat")) return null
        if (hang && (s.conditions["load"] != "bodyweight" || s.conditions["grip"].isNullOrBlank())) return null
        val official = id in officialRoadProtocols
        return PathMethod(if (running) "running-flat" else "grip-dead-hang", if (official) "d43-official-road-v1" else VERSION,
            if (running) "RunningPrograms" else "GripPrograms", s, setOf(id), MethodSupport.QUALIFIED_SCOPED,
            listOf(if (official) "engine-core/src/test/kotlin/com/programmesport/chemin/c4/D42CoverageRoutingTest.kt#officialRoadOffersExactlyReuseTheExistingSolverAndNeverAnotherDistanceReference"
                else "$TEST#${if (running) "flatRunningAllSixProtocolsExactlyMatchDirectSolver" else "hangMaxExactlyMatchesDirectSolverWithDeclaredComparableGrip"}"),
            if (official) "docs/le-chemin/DECISION-CLAUDE-D43-ARBITRAGES.md §§2,4" else AUTHORITY,
            if (running) listOf("Course plate seulement, distance et version identiques ; aucun transfert trail ou Cooper.")
            else listOf("Endurance de suspension seulement, jamais force de préhension ni nombre de tractions.",
                "Prise comparée au texte exact de conditions.description ; aucun type de prise n’est déduit."))
    }

    fun evaluate(requirements: List<PathRequirement>, facts: PathFacts): List<MethodOffer> =
        requirements.map { evaluate(it, facts) }

    /** Rechecked at the actual explicit placement, including canonical future PLANNED activities. */
    fun placementBlockers(candidate: PathSessionCandidate, facts: PathFacts, startAt: Long): List<String> =
        com.programmesport.chemin.c5.D38LoadedMethods.placementBlockers(candidate, facts, startAt) +
        com.programmesport.chemin.c5.D37PracticeProjection.placementBlockers(candidate, facts, startAt) + if (candidate.methodId in setOf("hip-rom-split-flexion", "hip-rom-split-abduction")) {
            if (candidate.methodVersion != VERSION) listOf("La version de la méthode D35 a changé ; relire la séance.")
            else com.programmesport.chemin.c5.D35HipRom.placementBlockers(candidate.plan, facts.journal, facts.at, startAt)
        } else if (candidate.methodId == "eccentric-downhill-run") {
            if (candidate.methodVersion != VERSION) listOf("La version de la descente D35 a changé ; relire la sortie.")
            else com.programmesport.chemin.c5.D35Downhill.placementBlockers(candidate.plan, facts.journal, facts.at, startAt)
        } else if (candidate.methodId == UltraRunning.METHOD) {
            com.programmesport.chemin.c5.D41UltraMethods.placementBlockers(candidate, facts, startAt)
        } else emptyList()

    private fun evaluate(r: PathRequirement, f: PathFacts): MethodOffer {
        val s = r.selection
        if (com.programmesport.chemin.c5.GripMeasurementPreparation.handles(s)) return com.programmesport.chemin.c5.GripMeasurementPreparation.evaluate(r, f)
        if (com.programmesport.chemin.c5.V11GeneralMethods.handles(s)) return com.programmesport.chemin.c5.V11GeneralMethods.evaluate(r, f)
        if (com.programmesport.chemin.c5.D38LoadedMethods.handles(s)) return com.programmesport.chemin.c5.D38LoadedMethods.evaluate(r, f)
        if (com.programmesport.chemin.c5.D41UltraMethods.handles(s)) return com.programmesport.chemin.c5.D41UltraMethods.evaluate(r, f)
        if (com.programmesport.chemin.c5.D37PracticeDeclaration.handles(s)) return com.programmesport.chemin.c5.D37PracticeDeclaration.evaluate(r, f)
        if (com.programmesport.chemin.c5.D35Methods.handles(s)) return com.programmesport.chemin.c5.D35Methods.evaluate(r, f)
        if (com.programmesport.chemin.c5.D35PushupSubmax.handles(s)) return com.programmesport.chemin.c5.D35PushupSubmax.evaluate(r, f)
        if (com.programmesport.chemin.c5.D35LegacyMethods.handles(s)) return com.programmesport.chemin.c5.D35LegacyMethods.evaluate(r, f)
        if (com.programmesport.chemin.c5.D35Downhill.handles(s)) return com.programmesport.chemin.c5.D35Downhill.evaluate(r, f)
        if (com.programmesport.chemin.c5.D35CanonicalDeclarations.handles(s)) return com.programmesport.chemin.c5.D35CanonicalDeclarations.evaluate(r, f)
        fun absent(reason: String, measurement: String? = null, method: PathMethod? = null, goal: Goal? = null,
            measurementProtocols: Set<String> = emptySet()) =
            MethodOffer(setOf(r.id), method, if (method == null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT,
                emptyList(), goal, emptyList(), listOf(reason), listOfNotNull(measurement), measurementProtocolIds = measurementProtocols)
        val method = descriptor(s) ?: return absent("Capacité, facette, protocole/version, métrique ou conditions hors du registre qualifié $VERSION. Aucun transfert implicite ; terrain, charge et prise ne sont pas déduits.")
        val running = method.solverId == "RunningPrograms"
        val hang = !running
        val p = f.pack.tests.firstOrNull { it.id == method.protocolIds.single() }
            ?: return absent("Le protocole déclaré est absent de ce catalogue.")
        if (s.conditions["protocol_version"] != p.version || s.metric != p.metric ||
            p.guided?.mode != if (running) BenchmarkMode.RUN_TIME else BenchmarkMode.HOLD)
            return absent("La métrique, la version et le mode du catalogue doivent être identiques au protocole qualifié.")
        val grip = s.conditions["grip"]
        val target = targetSeconds(r.target)
        if (r.target != null && target == null) return absent("La cible doit être une durée positive explicite, sans conversion depuis des répétitions.")
        // Each adapter explicitly builds its own protocol-specific legacy Goal. Never infer a quality.
        val goal = if (running) Goal("path-${r.id}", p.name, "run", p.metric, target, "s", 1.0, null,
            GoalStatus.ACTIVE, f.at, f.at, lowerIsBetter = true)
        else Goal("path-${r.id}", p.name, null, p.metric, target, "s", 1.0, null,
            GoalStatus.ACTIVE, f.at, f.at, exerciseTarget = ExerciseGoalSpec("dead_hang", GoalMeasure.SECONDS))
        if (!f.understandingConfirmed) return absent("La compréhension doit être confirmée avant de proposer des séances.", method = method, goal = goal)
        if (f.journal.input.declined) return absent("Repos choisi. Aucune séance à rattraper.", method = method, goal = goal)
        if (f.journal.tests.groupBy { it.id }.values.any { rows ->
                rows.any { it.protocol == p.id } && rows.distinct().size > 1
            }) return absent("Des versions contradictoires du même résultat doivent être résolues avant toute dose.", method = method, goal = goal)
        val tests = f.journal.tests.filter { t ->
            t.protocol == p.id && t.version == p.version && t.at in 0..f.at && f.at - t.at < WINDOW &&
                if (running) RunningGoals.eligible(p, t, f.at) else
                    BenchmarkReducer.validResult(t) && t.context == "standardized" && t.warmupDone && t.respected &&
                        t.deviations.isEmpty() && (t.attempt == null || t.attempt == t.id) &&
                        t.seconds?.let { it.isFinite() && it > 0 && it == t.value } == true && t.conditions?.description == grip
        }.distinctBy { it.id }
        if (tests.isEmpty()) {
            // D49 admits only the solver's existing general preparation. The marathon
            // measurement remains unknown: no other distance becomes its reference or pace.
            if (running && p.id == "run_marathon_42195") {
                val recentRuns = f.journal.input.activities.filter { a ->
                    ActivityFacts.isObserved(a) && a.sport == "run" && a.at in (f.at - WINDOW + 1)..f.at &&
                        a.context == "normal" && a.rpe?.let { it in 1.0..6.0 } == true &&
                        a.carriedKg == null && a.sets.isEmpty() && a.targets.isEmpty() &&
                        a.duration?.let { it in 60..86400 } == true
                }
                val tenKilometres = f.pack.tests.singleOrNull { it.id == "run_10k" }?.let { ten ->
                    f.journal.tests.filter { t -> t.at in (f.at - WINDOW + 1)..f.at && RunningGoals.eligible(ten, t, f.at) }
                }.orEmpty()
                fun source(kind: String, id: String, at: Long) = SourceRef(kind, id,
                    f.journal.entries.singleOrNull { it.kind == kind && it.entity == id && !it.deleted }?.id, at)
                val sources = recentRuns.map { source("activity", it.id, it.at) } +
                    tenKilometres.map { source("test", it.id, it.at) }
                if (sources.isNotEmpty()) {
                    val zone = runCatching { java.time.ZoneId.of(f.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrNull()
                        ?: return absent("Fuseau horaire non reconnu : vérifie tes réglages avant de préparer des séances.", method = method, goal = goal)
                    val result = RunningPrograms.build(f.pack, f.journal.input.copy(goals = listOf(goal)),
                        emptyList(), f.at, goal.id)
                    // Explicit allowlist: never admit specific work through this reference-free branch.
                    val base = result.plans.filter { it.id.startsWith("custom-running-easy-") ||
                        it.id.startsWith("custom-running-support-") }
                    val latestTen = tenKilometres.maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id })
                    val date = latestTen?.let { java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.FRENCH)
                        .format(java.time.Instant.ofEpochMilli(it.at).atZone(zone)) }
                    val provenance = "D’après tes sorties des dernières semaines" +
                        (date?.let { ", dont ton 10 km du $it." } ?: ".")
                    return MethodOffer(setOf(r.id), method, PathSeal.BUILT, base, goal, sources,
                        if (base.isEmpty()) result.blockers else emptyList(), emptyList(),
                        declarationCriteriaFr = listOf(provenance,
                            "Les séances à allure marathon viendront avec une mesure : un semi ou une sortie test."),
                        measurementProtocolIds = setOf("run_10k"))
                }
            }
            // D43: start by measuring ten kilometres, never require a marathon merely to begin preparing one.
            val firstProtocol = if (running && p.id in officialRoadProtocols) "run_10k" else p.id
            val first = f.pack.tests.firstOrNull { it.id == firstProtocol }
            return absent("Aucune référence standardisée récente, comparable et de version identique ; aucune dose inventée.",
                first?.let { "Mesurer ${it.id} v${it.version}${if (hang) " avec la prise déclarée : $grip" else " sur sa distance exacte, terrain plat mesuré"}." },
                method, goal, first?.let { setOf(it.id) }.orEmpty())
        }
        val input = f.journal.input.copy(goals = listOf(goal))
        val reference = tests.maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id })!!
        if (tests.filter { it.at == reference.at }.map { it.value }.distinct().size > 1)
            return absent("Les derniers repères comparables de même date se contredisent ; aucun n’est choisi arbitrairement.", method = method, goal = goal)
        val sources = listOf(SourceRef("test", reference.id, null, reference.at))
        return if (running) {
            val result = RunningPrograms.build(f.pack, input, tests, f.at, goal.id)
            MethodOffer(setOf(r.id), method, PathSeal.BUILT, result.plans, goal, sources, result.blockers, emptyList())
        } else {
            val result = GripPrograms.build(f.pack, input, tests, f.at, goal.id)
            MethodOffer(setOf(r.id), method, PathSeal.BUILT, listOfNotNull(result.plan), goal, sources, result.blockers, emptyList())
        }
    }

    private fun targetSeconds(t: Magnitude?): Double? {
        if (t == null || t.kind !in setOf(Magnitude.Kind.TIME, Magnitude.Kind.DURATION)) return null
        val value = when (t.unit) {
            "hms" -> RunningBenchmark.parseTime(t.value)
            "s", "secondes" -> if (t.value.contains(':')) RunningBenchmark.parseTime(t.value) else t.value.toDoubleOrNull()
            "min" -> t.value.toDoubleOrNull()?.times(60)
            "h" -> t.value.toDoubleOrNull()?.times(3600)
            else -> null
        }
        return value?.takeIf { it.isFinite() && it > 0 && it <= 86400 }
    }
}
