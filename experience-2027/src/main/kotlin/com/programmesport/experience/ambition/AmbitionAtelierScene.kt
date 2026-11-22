package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId

/** Presentation only: the host retains the draft, confirms it and requests the existing P4 preview. */
enum class AtelierStep(val labelFr: String) {
    UNDERSTOOD("Compris"), DEMANDS("Exigé"), KNOWN("Connu"), PATH("Chemin")
}

enum class CoverageSeal(val labelFr: String) {
    BUILT("Séances prêtes"), ADAPTED("Adapté"), ACCOMPANIED("Accompagné"), OUT_OF_SCOPE("Pas encore de séances"), REFUSED("Refus motivé")
}

data class UnderstandingScene(val titleFr: String, val outcomeFr: String, val horizonFr: String,
    val targetFr: String?, val magnitudesFr: List<String>, val toClarifyFr: List<String>,
    val canConfirm: Boolean, val confirmed: Boolean, val confirmLabelFr: String = "C'est ça")

data class DemandRow(val id: String, val capacityId: String, val labelFr: String,
    val importanceFr: String, val demandFr: String, val facets: Map<String, String>, val scopeId: String?)
data class DemandsScene(val rows: List<DemandRow>, val sourceFr: String)

/** Source timestamps are the canonical instants, not estimated dates or review dates. */
data class ProofSource(val kind: String, val id: String, val at: Long?, val dateFr: String?, val revision: String? = null) {
    val labelFr: String get() = (when (kind) {
        "test" -> "Test enregistré"
        "activity" -> "Activité enregistrée"
        "set" -> "Série enregistrée"
        "observation" -> "Observation enregistrée"
        else -> "Source enregistrée"
    }) + (dateFr?.let { " le $it" } ?: " · date non fournie")
}
data class ProofRow(val id: String, val labelFr: String, val nature: CapacityNature,
    val natureFr: String, val valueFr: String?, val observedAt: Long?, val sources: List<ProofSource>,
    val messageFr: String, val freshnessFr: String, val comparisonFr: String,
    val gapFr: String = "Écart à la cible non évalué")
data class QuestionScene(val id: String, val promptFr: String, val whyFr: String,
    val consequenceFr: String, val answers: List<CapacityAnswer>)
data class StateScene(val rows: List<ProofRow>, val questions: List<QuestionScene>,
    val measurementsFr: List<String>, val restrictionsFr: List<String>, val emptyFr: String?)

data class CoverageRow(val requirementId: String, val labelFr: String, val seal: CoverageSeal,
    val methodIds: List<String>, val reasonsFr: List<String>) {
    val methodLabelFr: String get() = if (seal == CoverageSeal.BUILT) "Méthode disponible" else seal.labelFr
}
data class ChapterBand(val id: String, val titleFr: String, val entryCriteriaFr: List<String>,
    val exitCriteriaFr: List<String>, val conditional: Boolean)
data class Milestone(val id: String, val criterionFr: String, val sources: List<ProofSource>)
data class SessionScene(val candidate: PathSessionCandidate, val titleFr: String,
    val sources: List<ProofSource>, val timingFr: String, val carriedFr: String? = null)
data class RefusalScene(val titleFr: String, val reasonFr: String, val safeWayFr: String, val sourceFr: String = "Par sécurité")
data class PathScene(val seal: CoverageSeal?, val sealExplanationFr: String, val sealProvenanceFr: String?,
    val coverage: List<CoverageRow>, val chapters: List<ChapterBand>, val milestones: List<Milestone>,
    val sessions: List<SessionScene>, val notPreparedFr: List<String>, val reasonsFr: List<String>,
    val unknownsFr: List<String>, val limitsFr: List<String>, val canRequestAdoption: Boolean,
    val waitingFr: String?, val registryVersion: String? = null, val canonicalRevision: String? = null,
    /** Current canonical candidate reading only; never stored in the adopted document. */
    val componentPreparation: List<com.programmesport.programme.ProgramPreparationCoverage.Row> = emptyList()) {
    /** Current proposal only; callers showing the historical adopted document keep its seal label. */
    val currentPreparationLabelFr: String? get() = if (seal == CoverageSeal.BUILT && sessions.isEmpty())
        com.programmesport.programme.ProgramPreparationCoverage.NO_SESSIONS_LABEL else seal?.labelFr
}

data class AmbitionAtelierScene(val phrase: String, val currentStep: AtelierStep,
    val understanding: UnderstandingScene, val demands: DemandsScene, val state: StateScene,
    val path: PathScene, val refusal: RefusalScene?, val steps: List<AtelierStep> = AtelierStep.entries) {
    val writes: Boolean get() = false
}

object AmbitionScenes {
    /** A previous phrase's path is never reused. A confirmed draft is still not an adopted ambition. */
    fun atelier(spec: AmbitionSpec, project: PathProject? = null,
        currentStep: AtelierStep = AtelierStep.UNDERSTOOD,
        understandingConfirmed: Boolean = false, protocolNames: Map<String, String> = emptyMap(),
        preparation: com.programmesport.programme.ProgramPreparationCoverage.Reading? = null): AmbitionAtelierScene {
        val confirmed = understandingConfirmed && spec.phrase.isNotBlank() && spec.qualification.proceeds
        val matching = project?.takeIf { spec in it.ambitions }
        val available = matching?.takeIf { confirmed }
        val refusal = when {
            spec.qualification.disposition == Qualification.Disposition.REFUSE -> RefusalScene(
                "Je ne vais pas te préparer de cette façon.",
                spec.qualification.reasonFr ?: "Je ne propose pas ça, par sécurité.",
                "Tu peux reformuler en tenant compte de ces précautions.")
            matching?.seal == PathSeal.REFUSED -> RefusalScene("Je ne vais pas te préparer de cette façon.",
                matching.reasonsFr.joinToString(" ").ifBlank { "Je ne propose pas ça, par sécurité." },
                "Tu peux reformuler en tenant compte de ces précautions.")
            else -> null
        }
        val requirements = available?.requirements.orEmpty()
        val demands = if (requirements.isEmpty()) spec.capacities.map { raw ->
            val capacity = raw.substringBefore('[')
            DemandRow("a0/$raw", capacity, capacityName(capacity), "Déterminante",
                "Capacité reconnue dans ta phrase ; exigence précise à confirmer.", facets(raw), null)
        } else requirements.map { r -> DemandRow(r.id, r.selection.capacityId, capacityName(r.selection.capacityId),
            importance(r.importance), words(r.reasonFr), r.selection.facets, r.selection.scopeId) }
        val zone = available?.capacities?.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.of("UTC")
        val stateRows = demands.map { demand ->
            val requirement = requirements.firstOrNull { it.id == demand.id }
            val state = available?.capacities?.states?.firstOrNull { it.selection == requirement?.selection }
            proof(demand, state, zone)
        }
        val questions = available?.capacities?.questions.orEmpty().filter { it.status == CapacityQuestionStatus.USEFUL }.take(3).map {
            QuestionScene(it.id, words(it.promptFr), words(it.whyFr), words(it.possibleConsequenceFr),
                (it.answers + CapacityAnswer.I_DO_NOT_KNOW).distinct())
        }
        val understanding = UnderstandingScene(spec.phrase.ifBlank { "Quelle est ton ambition ?" },
            outcome(spec.outcome), spec.horizon?.text ?: "Sans échéance déclarée", spec.target?.raw,
            spec.magnitudes.map { it.raw }.distinct(), spec.ambiguitiesFr,
            spec.phrase.isNotBlank() && spec.qualification.proceeds, confirmed)
        return AmbitionAtelierScene(spec.phrase,
            if (confirmed) currentStep else AtelierStep.UNDERSTOOD, understanding,
            DemandsScene(demands, "J'ai reconnu ce que ça demande. Je n'ai pas de fiche pour ce défi précis."),
            StateScene(stateRows, questions, available?.capacities?.measurements.orEmpty().map {
                "Pour savoir où tu en es en ${capacityName(it.selection.capacityId)} : ${protocolNames[it.protocolId] ?: "un test"}."
            }.distinct(), available?.capacities?.restrictions.orEmpty().map { words(it.whyFr) },
                if (stateRows.all { it.nature == CapacityNature.UNKNOWN })
                    "Je ne connais pas encore ces capacités. Les mesures utiles restent à réaliser." else null),
            path(available, confirmed, refusal, zone, preparation?.takeIf { it.ambition == spec }), refusal)
    }

    private fun path(project: PathProject?, confirmed: Boolean, refusal: RefusalScene?, zone: ZoneId,
        preparation: com.programmesport.programme.ProgramPreparationCoverage.Reading?): PathScene {
        val p = project?.takeIf { refusal == null }
        val coverageSeal = if (refusal != null) CoverageSeal.REFUSED else p?.seal?.let(::seal)
        return PathScene(coverageSeal, when (coverageSeal) {
            CoverageSeal.BUILT -> com.programmesport.programme.ProgramPreparationCoverage.availability(p).explanationFr
            CoverageSeal.ADAPTED -> "Préparation générale : ses limites sont indiquées."
            CoverageSeal.ACCOMPANIED -> "La pratique ou la sécurité demande un encadrement humain."
            CoverageSeal.OUT_OF_SCOPE -> "Je ne sais pas préparer toutes les exigences de cette ambition de façon fiable."
            CoverageSeal.REFUSED -> refusal!!.reasonFr
            null -> "Le chemin n'est pas encore prêt."
        }, p?.let { "Calculé le ${date(it.at, zone)}" },
            p?.coverage.orEmpty().map { CoverageRow(it.requirement.id, capacityName(it.requirement.selection.capacityId),
                seal(it.seal), it.methodIds, it.reasonsFr.map(::words)) },
            p?.chapters.orEmpty().map { ChapterBand(it.id, words(it.titleFr), it.entryCriteriaFr.map(::words), it.exitCriteriaFr.map(::words), it.conditional) },
            p?.milestones.orEmpty().map { Milestone(it.id, words(it.criterionFr), sources(it.sources, zone)) },
            p?.sessions.orEmpty().map { SessionScene(it, it.plan.name, sources(it.sources, zone),
                it.startAt?.let { at -> "Proposition du ${date(at, zone)}" }
                    ?: it.envelope?.let { e -> "Option pour le ${e.civilDay} · ${e.estimatedMinutes} min estimées ; horaire à confirmer" }
                    ?: "Séance proposée, sans date confirmée", carriedWeightFr(it.carriedKg)) },
            p?.coverage.orEmpty().filter { it.seal in setOf(PathSeal.OUT_OF_SCOPE, PathSeal.ACCOMPANIED) }
                .map { "${capacityName(it.requirement.selection.capacityId)} : ${seal(it.seal).labelFr}. ${it.reasonsFr.joinToString(" ", transform = ::words)}" },
            p?.reasonsFr.orEmpty().map(::words), p?.unknownsFr.orEmpty().map(::words),
            (p?.limitsFr.orEmpty().filterNot {
                it == "Candidat sans écriture ni adoption. Aucune réussite future n'alimente le journal."
            }.map(::words) + "Le sceau décrit ce que le chemin sait préparer, pas ton niveau actuel.").distinct(),
            confirmed && refusal == null && p != null,
            when {
                refusal != null -> "Je ne propose pas ça, par sécurité."
                !confirmed -> "Confirme d'abord ce que j'ai compris."
                p == null -> "Le chemin n'est pas encore prêt."
                p.sessions.isEmpty() -> "Tu peux enregistrer cette ambition avec ses limites et ses inconnues."
                else -> null
            }, p?.capacities?.registryVersion, p?.canonicalRevision).let { path ->
            val bound = preparation?.takeIf { reading -> confirmed && refusal == null && reading.project == p &&
                (p == null || reading.canonicalRevision == p.canonicalRevision && reading.at == p.at) }
            path.copy(componentPreparation = bound?.rows.orEmpty())
        }
    }

    private fun proof(row: DemandRow, state: CandidateCapacityState?, zone: ZoneId): ProofRow {
        val value = state?.value
        val nature = if (value == null) CapacityNature.UNKNOWN else state.nature
        return ProofRow(row.id, row.labelFr, nature, when (nature) {
            CapacityNature.MEASUREMENT -> "Mesuré"
            CapacityNature.ESTIMATION -> "Estimé"
            CapacityNature.DECLARATION -> "Déclaré"
            CapacityNature.UNKNOWN -> "Inconnu"
        }, value?.let { "${BigDecimal.valueOf(it.value).stripTrailingZeros().toPlainString()} ${it.unit}" },
            state?.observedAt, sources(state?.sources.orEmpty(), zone),
            if (value == null) "Pas assez de mesures comparables pour le dire."
            else if (nature == CapacityNature.MEASUREMENT) "Mesure notée. Elle ne dit pas ton niveau."
            else "Repère noté. Il ne dit pas ton niveau.",
            when (state?.freshness) {
                CapacityFreshness.CURRENT_BY_RULE -> if (nature == CapacityNature.MEASUREMENT) "Mesure récente." else "Repère récent."
                CapacityFreshness.HISTORICAL_BY_RULE -> if (nature == CapacityNature.MEASUREMENT) "Mesure ancienne, gardée en repère." else "Repère ancien, gardé en référence."
                else -> "Validité non établie."
            }, when (state?.comparison) {
                CapacityComparison.EXACT -> "Comparable."
                CapacityComparison.DIFFERENT -> "Faite dans d'autres conditions."
                else -> "Pas sûr que ce soit comparable."
            })
    }

    private fun sources(refs: List<SourceRef>, zone: ZoneId) = refs.map { ProofSource(it.kind, it.id, it.at, it.at?.let { at -> date(at, zone) }, it.revision) }
    private fun date(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()
    private fun seal(value: PathSeal) = CoverageSeal.valueOf(value.name)
    private fun importance(value: RequirementImportance) = when (value) {
        RequirementImportance.DETERMINING -> "Déterminante"
        RequirementImportance.IMPORTANT -> "Importante"
        RequirementImportance.USEFUL -> "Utile"
    }
    private fun outcome(value: AmbitionOutcome?) = when (value) {
        AmbitionOutcome.TIME -> "Chrono"
        AmbitionOutcome.FINISH -> "Terminer"
        AmbitionOutcome.CAPACITY_THRESHOLD -> "Seuil de capacité"
        AmbitionOutcome.HABIT -> "Habitude"
        AmbitionOutcome.EXPLORE -> "Découvrir"
        AmbitionOutcome.BODY_COMPOSITION -> "Composition corporelle"
        AmbitionOutcome.RANK -> "Classement"
        null -> "Résultat à préciser"
    }

    private fun facets(raw: String): Map<String, String> = raw.substringAfter('[', "").substringBeforeLast(']', "")
        .split(',').filter { '=' in it }.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
    private fun words(text: String): String = AmbitionDisplayText.text(text)

    /** Exact physical field; neither a plan name nor an explanatory note supplies carried mass. */
    fun carriedWeightFr(kilograms: Double?): String? = kilograms?.takeIf { it.isFinite() && it > 0 }?.let {
        "Sac : ${BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')} kg"
    }

    fun capacityName(id: String): String = names[id] ?: "Capacité à préciser"
    private val names = mapOf(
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
        "skill.hybrid_transitions" to "Transitions hybrides", "skill.unmapped:kitesurf" to "Technique du kitesurf")
}
