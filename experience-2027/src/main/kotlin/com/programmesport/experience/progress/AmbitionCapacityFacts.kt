package com.programmesport.experience.progress

import com.programmesport.BenchmarkConditions
import com.programmesport.BenchmarkReducer
import com.programmesport.CapacitySelection
import com.programmesport.Goal
import com.programmesport.Observation
import com.programmesport.Pack
import com.programmesport.RunningGoals
import com.programmesport.SelfJournal
import com.programmesport.TestResult
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.HeldPathCodec
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Le Chemin — lecture factuelle des capacités au service des ambitions (Progrès 2027).
 *
 * Projection Kotlin pure, historisée, depuis les objets canoniques existants uniquement :
 * l'ambition détenue ([Goal.heldPath], relue par [HeldPathCodec] sans jamais recomposer), ses
 * exigences explicitement établies et confirmées à l'adoption ([com.programmesport.chemin.c4.PathRequirement]
 * du chemin relu), et les faits du journal — tests standardisés, observations déclarées.
 *
 * Chaque fait porte sa nature (MESURÉ pour un test standardisé comparable, DÉCLARÉ pour une
 * observation, ESTIMÉ), sa comparabilité au contrat de l'exigence (même version de protocole,
 * conditions respectées, échauffement fait, mêmes conditions typées), sa date exacte et sa source.
 * Une révision, une suppression, un doublon, un test non comparable, une absence de technique ou
 * de charge connue ne crée jamais une capacité ni ne fait progresser une courbe : le fait disparaît
 * ou devient un point creux avec sa raison. Un [com.programmesport.chemin.c4.PathProject] candidat,
 * une séance PLANNED ou une proposition C7 ne sont jamais des preuves d'entraînement.
 */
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
        /** Historique daté complet du contrat, comparable en premier. */
        val facts: List<CapacityFact>,
        val unknownFr: String?,
        /** Nature C3 relevée à l'adoption du chemin, référence du projet confirmé. */
        val adoptedStateFr: String?,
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

    /**
     * Lecture factuelle d'une ambition détenue. Les exigences viennent exclusivement du chemin
     * confirmé à l'adoption ; les faits viennent exclusivement du journal réel.
     */
    fun read(pack: Pack, goal: Goal, tests: List<TestResult>, observations: List<Observation>,
             now: Long, zone: ZoneId): AmbitionRead? {
        val held = goal.heldPath ?: return null
        val project = runCatching { HeldPathCodec.readProject(held) }.getOrNull() ?: return null
        val index = project.ambitions.indexOfFirst { it.phrase == goal.name }
        if (index < 0) return null
        val requirements = project.requirements.filter { it.ambitionIndex == index }
        val adoptedStates = project.capacities.states
        val reads = requirements.map { requirement ->
            val selection = requirement.selection
            val facts = factsFor(pack, selection, tests, observations, now)
            val current = facts.filter { it.comparability == FactComparability.COMPARABLE }.maxByOrNull { it.at }
            val adopted = adoptedStates.firstOrNull { state ->
                state.selection.capacityId == selection.capacityId && state.selection.scopeId == selection.scopeId
            }
            RequirementRead(
                requirement.id,
                selection.capacityId,
                selection.facets.entries.joinToString(" · ") { (k, v) -> "$k : $v" },
                requirement.reasonFr,
                requirement.target?.let { "cible exprimée : ${it.raw}" },
                current,
                facts,
                current?.let { null } ?: "Aucune mesure comparable reçue sur ce contrat : la capacité reste inconnue, jamais estimée par défaut.",
                adopted?.let { state ->
                    "À l'adoption du chemin : ${state.nature.name.lowercase(Locale.FRANCE)}" +
                        (state.value?.let { " · ${it.value} ${it.unit}" } ?: "") + "."
                },
            )
        }
        val measured = reads.count { it.current != null }
        val summary = when {
            reads.isEmpty() -> "Cette ambition n'a aucune exigence de capacité établie dans son chemin confirmé."
            measured == 0 -> "Aucune des ${reads.size} capacités exigées n'a encore de mesure comparable : tout reste à mesurer."
            else -> "$measured capacité${if (measured > 1) "s" else ""} sur ${reads.size} avec une mesure comparable ; le reste reste inconnu, jamais inventé."
        }
        return AmbitionRead(goal.id, goal.name, held.adoptedAt, reads, summary, listOf(
            "Les exigences viennent du chemin confirmé à l'adoption ; les faits viennent du journal réel. Un chemin candidat, une séance prévue ou une proposition de révision ne sont jamais des preuves d'entraînement.",
            "Une correction ou un retrait retire le fait correspondant : la courbe ne garde aucune conclusion devenue injustifiée.",
        ))
    }

    /**
     * Faits d'un contrat de sélection : tests du protocole désigné (MESURÉ, comparabilité par les
     * règles documentées des solveurs : version identique, conditions typées, échauffement fait,
     * protocole respecté, tentative identifiée), puis observations du journal uniquement quand le
     * contrat désigne explicitement leur métrique (DÉCLARÉ/ESTIMÉ).
     */
    private fun factsFor(pack: Pack, selection: CapacitySelection, tests: List<TestResult>,
                         observations: List<Observation>, now: Long): List<CapacityFact> {
        val facts = ArrayList<CapacityFact>()
        val protocolId = selection.conditions["protocol"]
        val expectedVersion = selection.conditions["protocol_version"]
        if (protocolId != null) {
            val protocol = pack.tests.firstOrNull { it.id == protocolId }
            tests.filter { it.protocol == protocolId }.forEach { test ->
                val versionOk = expectedVersion == null || test.version == expectedVersion
                val grip = selection.conditions["grip"]
                val conditionsOk = grip?.let { test.conditions?.description == it } ?: (test.conditions?.description?.isNotBlank() == true || test.conditions == null)
                val respected = test.respected && test.warmupDone && test.deviations.isEmpty() &&
                    (test.attempt == null || test.attempt == test.id)
                // Règle des solveurs existants : la course exige RunningGoals.eligible (parcours mesuré
                // et plat, tentative identifiée) ; la suspension exige les conditions typées ci-dessus.
                val runScoped = protocol?.guided?.mode == com.programmesport.BenchmarkMode.RUN_TIME
                val comparable = versionOk && conditionsOk && respected &&
                    (!runScoped || (protocol != null && RunningGoals.eligible(protocol, test, now)))
                facts += CapacityFact(
                    id = test.attempt ?: test.id,
                    at = test.at,
                    value = test.value,
                    unit = protocol?.unit ?: "",
                    metric = selection.metric ?: protocol?.metric ?: protocolId,
                    nature = FactNature.MEASURED,
                    comparability = when {
                        comparable -> FactComparability.COMPARABLE
                        !versionOk -> FactComparability.DIFFERENT_VERSION
                        !conditionsOk -> FactComparability.DIFFERENT_CONDITIONS
                        else -> FactComparability.NOT_RESPECTED
                    },
                    reasonFr = when {
                        comparable -> null
                        !versionOk -> "version ${test.version} du protocole, le contrat demande la version $expectedVersion"
                        !conditionsOk -> grip?.let { "conditions différentes de la prise déclarée : $it" } ?: "conditions différentes du contrat"
                        else -> "échauffement, respect du protocole ou tentative non identifiable"
                    },
                    sourceFr = "Test $protocolId${test.version?.let { " v$it" } ?: ""} · ${test.context ?: "saisi"}",
                    version = test.version,
                    conditionsFr = test.conditions?.description,
                )
            }
        }
        // Observations : associées seulement quand le contrat désigne leur métrique exacte.
        val metric = selection.metric
        if (metric != null) observations.filter { it.metric == metric }.forEach { observation ->
            facts += CapacityFact(
                id = observation.id, at = observation.at, value = observation.value, unit = observation.unit,
                metric = observation.metric,
                nature = if (observation.source.origin == com.programmesport.Origin.ESTIMATED) FactNature.ESTIMATED else FactNature.DECLARED,
                comparability = FactComparability.UNCOMPARABLE,
                reasonFr = "mesure déclarée, pas un test standardisé du contrat",
                sourceFr = "Observation ${observation.metric} · ${observation.source.name}",
                version = null, conditionsFr = observation.context,
            )
        }
        return facts.sortedWith(compareBy({ it.at }, { it.id }))
    }
}
