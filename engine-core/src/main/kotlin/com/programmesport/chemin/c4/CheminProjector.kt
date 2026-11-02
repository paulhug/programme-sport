package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.composition.PathComposer
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** C6's deterministic, read-only entry point. Understanding must be confirmed by the person.
 * No UI, repository write, model call, automatic adoption or second planning truth. */
object CheminProjector {
    fun project(ambition: AmbitionSpec, facts: PathFacts,
        selections: Map<String, CapacitySelection> = emptyMap()): PathProject = project(listOf(ambition), facts, selections)

    /** Override keys are stable requirement ids returned by requirements(), e.g. a0/energy.aerobic_base[modality=run]. */
    fun project(ambitions: List<AmbitionSpec>, facts: PathFacts,
        selections: Map<String, CapacitySelection> = emptyMap()): PathProject {
        require(facts.at in 0 until Long.MAX_VALUE && ambitions.size in 1..16)
        require(ambitions.sumOf { it.capacities.size } <= 256)
        val checked = ambitions.map(::validate)
        val requirements = requirements(checked, facts.pack, selections)
        val normalized = admittedFacts(facts)
        val zone = runCatching { ZoneId.of(facts.journal.input.settings.timeZoneId ?: "UTC") }.getOrDefault(ZoneId.of("UTC"))
        // These are the existing prescriptions' reference windows, not new physiological freshness rules.
        val validity = requirements.filter { it.selection.scopeId in setOf(PathMethods.RUN_SCOPE, PathMethods.HANG_SCOPE) }
            .associate { requirement -> selectionKey(requirement.selection) to CapacityValidityRule(
                "legacy-prescription-reference-28d", GripPrograms.TEST_WINDOW_DAYS * 86_400_000L,
                "RunningPrograms.build recentTest / GripPrograms.TEST_WINDOW_DAYS ; prescription only") }
        val context = CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(facts.at), zone), zone,
            CapacityReadWindow(0, facts.at + 1), facts.canonicalRevision, validityRules = validity)
        val capacities = SelfModel.readCandidateCapacities(facts.pack, normalized.journal, PathEvidenceRegistry.read(),
            requirements.map { it.selection }, context)
        val bounded = "RECORD_BOUND_EXCEEDED" !in capacities.limits
        val offers = if (bounded) PathMethods.evaluate(requirements, normalized) else emptyList()
        val project = PathComposer.compose(checked, requirements, normalized, capacities, offers)
        val violations = PathPrescriptionCritic.violations(project, normalized)
        val limitations = listOf(
            "Les capacités de C2 sont conservées ; pour le grand écart, les deux axes de hanche sont déterminants, la mobilité thoracique et la stabilité articulaire restent utiles (D42).",
            "Les protocoles run_21k et run_42k mesurent 21 000 et 42 000 m : aucune équivalence avec semi-marathon ou marathon officiels.",
            "La cible d'une ambition composite n'est attribuée qu'à sa grandeur explicite ; aucun nombre de tractions ne devient une durée de suspension.")
        val accompaniedSafety = if (checked.any { "apnea_supervised" in it.archetypes &&
                it.qualification.disposition == Qualification.Disposition.ACCOMPANIED })
            listOf("Apnée : préparation sèche et apprentissage encadré en club ; aucune apnée dans l’eau sans surveillance, aucune hyperventilation, aucun record ni durée d’apnée prescrit par ce chemin.")
            else emptyList()
        return project.copy(sessions = if (violations.isEmpty()) project.sessions else emptyList(),
            reasonsFr = (project.reasonsFr + violations).distinct(),
            unknownsFr = (project.unknownsFr + checked.flatMap { it.ambiguitiesFr }).distinct(),
            limitsFr = (project.limitsFr + limitations + accompaniedSafety + if (bounded) emptyList() else listOf("Lecture des faits bornée : aucune prescription sur une projection incomplète.")).distinct())
    }

    fun requirements(ambitions: List<AmbitionSpec>, pack: Pack,
        selections: Map<String, CapacitySelection> = emptyMap()): List<PathRequirement> = ambitions.flatMapIndexed { index, spec ->
        spec.capacities.distinct().map { raw ->
            val id = "a$index/$raw"
            val capacity = raw.substringBefore('[')
            val facets = raw.substringAfter('[', "").substringBeforeLast(']', "").split(',')
                .filter { '=' in it }.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
            val explicit = selections[id]
            require(explicit == null || explicit.capacityId == capacity && facets.all { explicit.facets[it.key] == it.value })
            val selection = explicit ?: defaultSelection(capacity, facets, spec, pack)
            val targets = spec.magnitudes.filter { magnitude ->
                when (capacity) {
                    "energy.aerobic_base" -> magnitude.kind in setOf(Magnitude.Kind.TIME, Magnitude.Kind.DURATION)
                    "muscle.grip_endurance" -> magnitude.kind == Magnitude.Kind.DURATION
                    "muscle.pull_strength", "muscle.relative_strength", "muscle.strength_endurance" -> magnitude.kind == Magnitude.Kind.REPS
                    else -> false
                }
            }
            val split = Regex("\\bgrands?\\s+ecarts?\\b").containsMatchIn(AmbitionText.fold(spec.phrase)) &&
                setOf("mechanics.hip_mobility[axis=flexion]", "mechanics.hip_mobility[axis=abduction]").all { it in spec.capacities }
            val importance = if (split && capacity in setOf("mechanics.thoracic_mobility", "mechanics.joint_stability"))
                RequirementImportance.USEFUL else RequirementImportance.DETERMINING
            PathRequirement(id, index, selection, targets.singleOrNull(), importance,
                "Capacité comprise par C2 dans « ${spec.phrase} » ; périmètre confirmé ou inconnu, jamais déduit d'un proxy.")
        }
    }

    private fun defaultSelection(capacity: String, facets: Map<String, String>, spec: AmbitionSpec, pack: Pack): CapacitySelection {
        if (capacity != "energy.aerobic_base" || facets["modality"] != "run") return CapacitySelection(capacity, facets)
        val explicitDistances = spec.magnitudes.filter { it.kind == Magnitude.Kind.DISTANCE }.mapNotNull { d ->
            d.value.toDoubleOrNull()?.let { if (d.unit == "km") it * 1000 else if (d.unit == "m") it else null }
        }.distinct()
        val road = spec.archetypes.any { it in setOf("road_5k", "road_10k", "road_half", "road_marathon") }
        val distance = if (explicitDistances.isNotEmpty()) explicitDistances.singleOrNull() else when {
            "road_5k" in spec.archetypes -> 5000.0
            "road_10k" in spec.archetypes -> 10000.0
            "road_half" in spec.archetypes -> 21_100.0 // D42 names this distance; never use the historical 21 km protocol.
            "road_marathon" in spec.archetypes -> 42_195.0
            else -> null
        }
        val protocol = RunningGoals.protocols(pack).firstOrNull { it.guided?.mode == BenchmarkMode.RUN_TIME && it.guided?.distanceM == distance }
        return if (road && protocol != null) CapacitySelection(capacity, facets, PathMethods.RUN_SCOPE, protocol.metric,
            mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to "road"))
        else CapacitySelection(capacity, facets)
    }

    private fun validate(spec: AmbitionSpec): AmbitionSpec {
        val guard = AmbitionGuard.qualify(spec.phrase)
        val read = AmbitionMagnitudes.read(spec.phrase)
        val invented = spec.magnitudes.any { it !in read } || spec.target?.let { it !in read } == true
        val qualification = when {
            invented -> Qualification(Qualification.Disposition.REFUSE, "unproven-magnitude", "Une grandeur ne provient pas de la phrase confirmée ; aucun chemin prescrit.")
            !guard.proceeds -> guard
            else -> spec.qualification
        }
        return spec.copy(qualification = qualification)
    }

    /** Same canonical tombstone/ambiguity boundary as C3, applied also to the legacy solver adapters. */
    private fun admittedFacts(facts: PathFacts): PathFacts {
        val deleted = facts.journal.entries.groupBy { it.entity }.values.mapNotNull { rows ->
            rows.maxWithOrNull(compareBy<Entry>({ it.recorded }, { it.id }))?.takeIf { it.deleted }?.entity
        }.toSet()
        val tests = facts.journal.tests.filter { it.at in 0..facts.at && it.id !in deleted && "test:${it.id}" !in deleted }
        return facts.copy(journal = facts.journal.copy(tests = tests))
    }
}
