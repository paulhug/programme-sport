package com.programmesport.experience.progress

import com.programmesport.*
import com.programmesport.chemin.c4.AmbitionCapacityReadBinding
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.HeldPathCodec
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Presentation only: C3 owns evidence admission, comparison, validity and complete selection. */
object AmbitionCapacityFacts {

    /** Une ambition détenue, telle que la personne l'a confirmée. */
    data class HeldAmbition(
        val goalId: String,
        val phrase: String,
        val adoptedAt: Long,
        val requirementCount: Int,
        val coverageSealFr: String?,
    ) {
        override fun toString() = "HeldAmbition(REDACTED)"
    }

    enum class FactNature { MEASURED, DECLARED, ESTIMATED }

    enum class FactComparability {
        COMPARABLE, DIFFERENT_VERSION, DIFFERENT_CONDITIONS, NOT_RESPECTED, UNCOMPARABLE,
    }

    /** Un fait daté et sourcé sur le contrat d'une exigence. */
    data class CapacityFact(
        val id: String,
        val at: Long,
        val value: Double,
        val unit: String,
        val metric: String,
        val nature: FactNature,
        val comparability: FactComparability,
        /** Pourquoi ce fait reste hors série ; null pour un fait comparable. */
        val reasonFr: String?,
        val sourceFr: String,
        val version: String?,
        val conditionsFr: String?,
        val sources: List<SourceRef> = emptyList(),
        val freshness: CapacityFreshness = CapacityFreshness.POLICY_UNDECIDED,
    ) {
        override fun toString() = "CapacityFact(REDACTED)"
    }

    /** L'état d'une exigence de l'ambition, avec son historique exact. */
    data class RequirementRead(
        val requirementId: String,
        val capacityId: String,
        val facetsFr: String,
        val descriptionFr: String,
        val targetFr: String?,
        /** Le fait comparable le plus récent ; null quand la capacité reste inconnue. */
        val current: CapacityFact?,
        /** Historique borné fourni par C3, sans seconde qualification. */
        val facts: List<CapacityFact>,
        val unknownFr: String?,
        /** Nature C3 relevée à l'adoption du chemin, référence du projet confirmé. */
        val adoptedStateFr: String?,
        val labelFr: String = "Capacité à préciser",
        val lowerIsBetter: Boolean? = null,
        val selection: CapacitySelection? = null,
    ) {
        override fun toString() = "RequirementRead(REDACTED)"
    }

    data class AmbitionRead(
        val goalId: String,
        val phrase: String,
        val adoptedAt: Long,
        val requirements: List<RequirementRead>,
        val summaryFr: String,
        val limitsFr: List<String>,
    ) {
        override fun toString() = "AmbitionRead(REDACTED)"
    }

    /** Les ambitions détenues, sans jamais recomposer un chemin ni lire un candidat. */
    fun heldAmbitions(goals: List<Goal>): List<HeldAmbition> =
        goals.filter { AmbitionAdoption.isAmbition(it) && it.heldPath != null }.mapNotNull { goal ->
            val project = runCatching { HeldPathCodec.readProject(goal.heldPath!!) }.getOrNull() ?: return@mapNotNull null
            val index = project.ambitions.indexOfFirst { it.phrase == goal.name }
            if (index < 0) return@mapNotNull null
            HeldAmbition(goal.id, goal.name, goal.heldPath!!.adoptedAt,
                project.requirements.count { it.ambitionIndex == index },
                project.seal.name)
        }.sortedByDescending { it.adoptedAt }

    /** Compatibility for callers holding typed current facts. Product hosts pass actual canonical entries. */
    fun read(pack: Pack, goal: Goal, tests: List<TestResult>, observations: List<Observation>,
             now: Long, zone: ZoneId): AmbitionRead? {
        // Typed-only callers cannot supply a canonical revision: C3 leaves SourceRef.revision absent.
        // Never invent an event ID from a test ID. Product hosts use read(PathFacts, ...) below.
        val journal = SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), observations, tests)
        return read(PathFacts(pack, journal, now, "typed-values-without-canonical-revisions", false), goal, now, zone)
    }

    fun read(facts: PathFacts, goal: Goal, now: Long, zone: ZoneId): AmbitionRead? {
        val held = goal.heldPath ?: return null
        if (!AmbitionAdoption.isAmbition(goal)) return null
        val project = runCatching { HeldPathCodec.readProject(held) }.getOrNull() ?: return null
        val index = project.ambitions.indexOfFirst { it.phrase == goal.name }
        if (index < 0) return null
        val requirements = project.requirements.filter { it.ambitionIndex == index }
        val context = CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(now), zone), zone,
            CapacityReadWindow(Long.MIN_VALUE, if (now == Long.MAX_VALUE) now else now + 1), facts.canonicalRevision)
        val report = AmbitionCapacityReadBinding.read(facts, requirements.map { it.selection }, context)
        val reads = requirements.map { requirement ->
            val selection = requirement.selection
            val state = report.states.single { it.selection == selection }
            val history = state.evidence.flatMap { reading ->
                reading.evidence.data.filter { it.metric == selection.metric }.mapNotNull { datum ->
                    val sources = reading.evidence.sources
                    val at = sources.firstOrNull()?.at ?: return@mapNotNull null
                    val source = sources.firstOrNull() ?: return@mapNotNull null
                    CapacityFact(source.id, at, datum.value, datum.unit, datum.metric,
                        when (reading.evidence.nature) {
                            CapacityNature.MEASUREMENT -> FactNature.MEASURED
                            CapacityNature.ESTIMATION -> FactNature.ESTIMATED
                            else -> FactNature.DECLARED
                        }, when (reading.comparison) {
                            CapacityComparison.EXACT -> FactComparability.COMPARABLE
                            CapacityComparison.DIFFERENT -> if ("DIFFERENT_CONDITION:protocol_version" in reading.reasons)
                                FactComparability.DIFFERENT_VERSION else FactComparability.DIFFERENT_CONDITIONS
                            else -> if ("TEST_CONDITIONS_OR_VERSION_UNMET" in reading.evidence.limits)
                                FactComparability.NOT_RESPECTED else FactComparability.UNCOMPARABLE
                        }, when (reading.comparison) {
                            CapacityComparison.EXACT -> null
                            CapacityComparison.DIFFERENT -> if ("DIFFERENT_CONDITION:protocol_version" in reading.reasons)
                                "Ancienne version du test : pas comparable." else "Faite dans d’autres conditions."
                            else -> "Pas sûr que ce soit comparable."
                        }, sourceLabel(facts.pack, facts.journal, source, label(selection.capacityId)),
                        null, null, sources, reading.freshness)
                }
            }.distinct().sortedWith(compareBy({ it.at }, { it.id }))
            val current = state.value?.let { value -> history.lastOrNull { fact ->
                fact.metric == value.metric && fact.value == value.value && fact.unit == value.unit &&
                    fact.comparability == FactComparability.COMPARABLE && fact.sources.any { it in state.sources }
            }?.copy(at = state.observedAt ?: return@let null,
                nature = when (state.nature) {
                    CapacityNature.MEASUREMENT -> FactNature.MEASURED
                    CapacityNature.ESTIMATION -> FactNature.ESTIMATED
                    CapacityNature.DECLARATION -> FactNature.DECLARED
                    CapacityNature.UNKNOWN -> return@let null
                }, sources = state.sources.toList(), freshness = state.freshness,
                sourceFr = state.sources.map { sourceLabel(facts.pack, facts.journal, it, label(selection.capacityId)) }
                    .distinct().joinToString(" · ")) }
            val adopted = project.capacities.states.singleOrNull { it.selection == selection }
            RequirementRead(requirement.id, selection.capacityId, "", "Ce que ton chemin demande.",
                requirement.target?.let { "Cible exprimée : ${it.raw}" }, current, history,
                if (current == null) "Pas encore de mesure comparable." else null,
                adopted?.let { "À l’adoption du chemin : ${nature(it.nature)}" +
                    (it.value?.let { value -> " · ${value.value} ${value.unit}" } ?: "") + "." },
                label(selection.capacityId), direction(facts.pack, selection), selection)
        }
        val measured = reads.count { it.current?.nature == FactNature.MEASURED }
        val summary = when {
            reads.isEmpty() -> "Ce chemin n’a pas encore de capacité précisée."
            measured == 0 -> "Rien n’est encore mesuré pour ces ${reads.size} capacités."
            else -> "$measured sur ${reads.size} mesurées. Le reste est à mesurer."
        }
        return AmbitionRead(goal.id, goal.name, held.adoptedAt, reads, summary,
            listOf("Ce que ton chemin demande, et ce que ton journal montre vraiment. Une séance prévue ne compte pas comme faite."))
    }

    private fun sourceLabel(pack: Pack, journal: SelfJournal, source: SourceRef, fallback: String): String = when (source.kind) {
        "test" -> journal.tests.singleOrNull { it.id == source.id }?.let { result ->
            pack.tests.singleOrNull { it.id == result.protocol && it.version == result.version }?.name
        } ?: "Test enregistré"
        "observation" -> fallback
        "activity" -> "Activité enregistrée"
        else -> "Source enregistrée"
    }
    private fun nature(value: CapacityNature) = when (value) {
        CapacityNature.MEASUREMENT -> "mesuré"
        CapacityNature.ESTIMATION -> "estimé"
        CapacityNature.DECLARATION -> "déclaré"
        CapacityNature.UNKNOWN -> "inconnu"
    }
    /** Same closed scoring contracts as RunningBenchmark and ManualBenchmarkController. No unit/name heuristic. */
    private fun direction(pack: Pack, selection: CapacitySelection): Boolean? {
        val protocol = pack.tests.singleOrNull { it.id == selection.conditions["protocol"] &&
            it.version == selection.conditions["protocol_version"] && it.metric == selection.metric } ?: return null
        if (D35ManualProtocols.supports(protocol))
            return protocol.id in setOf("split_longitudinal_gap", "split_straddle_gap")
        return protocol.guided?.let { it.mode == BenchmarkMode.RUN_TIME }
    }
    private fun label(id: String): String = labels[id] ?: "Capacité à préciser"
    private val labels = mapOf(
        "energy.aerobic_base" to "Endurance aérobie", "energy.threshold" to "Seuil", "energy.max_aerobic_power" to "Puissance aérobie maximale",
        "energy.anaerobic_power" to "Puissance anaérobie", "energy.anaerobic_capacity" to "Capacité anaérobie", "energy.ultra_endurance" to "Endurance de très longue durée",
        "energy.cardiac_recovery" to "Récupération cardiaque", "muscle.pull_strength" to "Force de tirage", "muscle.push_strength" to "Force de poussée",
        "muscle.squat_strength" to "Force en squat", "muscle.hinge_strength" to "Force de charnière", "muscle.carry_strength" to "Force de portage",
        "muscle.relative_strength" to "Force relative", "muscle.power" to "Puissance musculaire", "muscle.strength_endurance" to "Endurance de force",
        "muscle.eccentric_tolerance" to "Tolérance excentrique", "muscle.core_stability" to "Gainage", "muscle.grip_strength" to "Force de préhension",
        "muscle.grip_endurance" to "Endurance de préhension", "mechanics.impact_tolerance" to "Tolérance aux impacts", "mechanics.hip_mobility" to "Mobilité de hanche",
        "mechanics.shoulder_mobility" to "Mobilité d'épaule", "mechanics.ankle_mobility" to "Mobilité de cheville", "mechanics.thoracic_mobility" to "Mobilité thoracique",
        "mechanics.joint_stability" to "Stabilité articulaire", "mechanics.balance" to "Équilibre", "mechanics.proprioception" to "Proprioception",
        "terrain.ascent" to "Dénivelé positif", "terrain.technical_descent" to "Descente technique", "terrain.loaded_carry_endurance" to "Endurance de portage chargé",
        "terrain.heat_tolerance" to "Tolérance à la chaleur", "terrain.altitude_tolerance" to "Tolérance à l'altitude", "terrain.night" to "Pratique de nuit",
        "composition_respiration.body_composition" to "Composition corporelle", "composition_respiration.static_dry_apnea" to "Apnée statique à sec",
        "composition_respiration.breath_control" to "Contrôle respiratoire", "skill.running" to "Technique de course", "skill.cycling" to "Technique de vélo",
        "skill.swimming" to "Technique de natation", "skill.climbing" to "Technique d'escalade", "skill.combat" to "Technique de combat",
        "skill.hybrid_transitions" to "Transitions hybrides")
}
