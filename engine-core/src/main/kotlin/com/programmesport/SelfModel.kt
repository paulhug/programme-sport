package com.programmesport

import java.security.MessageDigest
import java.nio.charset.StandardCharsets
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Mémoire analytique en lecture seule. Couche de synthèse au-dessus des moteurs
 * existants (Coach.build, Engine.contribution, ObservationAnalytics, AnatomicalLoad
 * via le Coach, CoachInsights, CoachCoverage, CoachPeriodization, SportPlanner,
 * Deduplication). Aucune écriture, aucune notification, aucun score de forme.
 *
 * Une association n'est jamais une cause. Une observation isolée n'est pas une habitude.
 * Un inconnu reste absent : il n'est pas remplacé par zéro.
 */
object SelfModel {
    const val PERSISTED = false
    const val WRITES = false
    const val SCHEDULED = false

    /** Read-only C3 projection for explicit structured demands; no runtime registration. */
    fun readCandidateCapacities(
        pack: Pack, journal: SelfJournal, registry: CandidateCapacityRegistry,
        selections: List<CapacitySelection>, context: CapacityReadContext,
    ): CandidateCapacityReport = CandidateCapacityReader.read(pack, journal, registry, selections, context)

    /**
     * Lecture mise en cache en mémoire seulement. La clé est l'empreinte complète des entrées.
     * Aucune persistance. [readUncached] recalcule toujours.
     */
    fun read(pack: Pack, journal: SelfJournal, now: Long): SelfReport {
        val key = SelfMemory.key(pack, journal, now)
        val held = SelfMemory.slot(key)
        if (held != null && now >= held.anchor && now < held.until) {
            if (now == held.report.at) {
                SelfMemory.noteHit()
                return held.report
            }
            val refreshed = SelfInstant.refresh(pack, journal, now, held)
            if (refreshed != null) {
                SelfMemory.noteHit()
                return refreshed
            }
        }
        SelfMemory.noteMiss()
        val report = readUncached(pack, journal, now)
        val until = SelfHorizon.exclusiveUntil(journal, now)
        val hot = report.contracts.fatigue.mapNotNull { reading ->
            if ((reading.softwareIndex ?: -1.0) >= 1.0) reading.zone else null
        }.toSet()
        return SelfMemory.put(key, report, now, until, hot)
    }

    internal fun readUncached(pack: Pack, journal: SelfJournal, now: Long): SelfReport {
        val prepared = SelfCompute.prepare(pack, journal, now)
        val findings = SelfCompute.findings(prepared).sortedBy { it.id }
        val built = SelfContractMaps.from(prepared, findings)
        val proposals = SelfContractMaps.proposals(findings, built)
        val contracts = built.copy(
            handoffs = proposals.map {
                ProposalHandoff(it.id, it.family, it.findingIds, executes = false, authority = it.authority)
            },
        )
        return SelfReport(
            at = now,
            zoneId = prepared.zone.id.id,
            zoneFellBackToUtc = prepared.zone.fellBackToUtc,
            inventory = prepared.inventory,
            findings = findings,
            dependencies = SelfDiff.graph(findings),
            contracts = contracts,
            proposals = proposals,
            duplicates = prepared.duplicates,
            withheldHealth = prepared.withheldHealth,
            limits = prepared.limits,
            persisted = PERSISTED,
            writes = WRITES,
            suggestions = contracts.proposedActions,
        )
    }

    fun debrief(pack: Pack, journal: SelfJournal, now: Long, activityId: String): SelfReview =
        SelfCompute.debrief(pack, journal, now, activityId)

    fun week(pack: Pack, journal: SelfJournal, now: Long): SelfReview =
        SelfCompute.week(pack, journal, now)

    fun longReview(
        pack: Pack,
        journal: SelfJournal,
        now: Long,
        from: Long,
        until: Long,
        earlier: SelfJournal? = null,
    ): SelfReview = SelfCompute.longReview(pack, journal, now, from, until, earlier)

    fun revise(pack: Pack, before: SelfJournal, after: SelfJournal, now: Long): SelfRevision =
        SelfDiff.diff(pack, before, after, now)

    fun chain(pack: Pack, revisions: List<SelfJournal>, now: Long): List<SelfRevision> =
        revisions.zipWithNext { previous, next -> revise(pack, previous, next, now) }

    /**
     * Historique de transitions calculé à la demande à partir d'instantanés du journal.
     * Aucune mémoire durable n'est tenue à côté du journal canonique.
     */
    fun chronicle(pack: Pack, snapshots: List<SelfJournal>, now: Long): KnowledgeChronicle =
        SelfLife.chronicle(pack, snapshots, now)

    /**
     * [lastConsultedAt] est un paramètre d'appel. Il n'est pas stocké.
     */
    fun dayBrief(pack: Pack, journal: SelfJournal, now: Long, lastConsultedAt: Long): DayBrief =
        SelfLife.dayBrief(pack, journal, now, lastConsultedAt)

    fun sundayReview(pack: Pack, journal: SelfJournal, now: Long): SundayReview =
        SelfLife.sundayReview(pack, journal, now)

    /**
     * Chapitre du dimanche. Préparé à l'appel, à partir de la date locale.
     * Aucune écriture, aucune notification, aucun travail en arrière-plan.
     */
    fun sundayChapter(pack: Pack, journal: SelfJournal, now: Long): SundayChapterReport =
        SundayChapter.prepare(pack, journal, now)

    /** Lectures typées de la semaine. Les chiffres sont dans [WeekReading.figures]. */
    fun weekIntelligence(pack: Pack, journal: SelfJournal, now: Long): WeekIntelligenceReport =
        WeekIntelligence.read(pack, journal, now)

    /** Mois civils qui ont une source. Les mois vides ne sont pas produits. */
    fun bodyYears(pack: Pack, journal: SelfJournal, now: Long): BodyYears =
        JournalNovelties.bodyYears(pack, journal, now)

    /** Projection des mois vers les fenêtres DigitalBody lues sur #165, #207 et #209. Aucune scène. */
    fun digitalBodyPeriods(pack: Pack, journal: SelfJournal, now: Long): List<DigitalBodyWindowSlot> =
        DigitalBodyPeriods.adapt(bodyYears(pack, journal, now))

    /** Inventaire déterministe. Un premier repère n'est pas un record battu. */
    fun recordsWall(pack: Pack, journal: SelfJournal, now: Long): RecordsWall =
        JournalNovelties.recordsWall(pack, journal, now)

    /** Prochaine intention datée. Vide si le planning n'en a pas. */
    fun tomorrowPreview(pack: Pack, journal: SelfJournal, now: Long): TomorrowPreview =
        JournalNovelties.tomorrow(pack, journal, now)

    fun comparePeriods(left: ObservedPeriod, right: ObservedPeriod): ComparisonVerdict =
        SelfLife.comparePeriods(left, right)

    /**
     * Appel explicite du simulateur P6, en lecture seule. Aucune adoption, aucune date inventée
     * sur une proposition du Coach. N'est pas appelé par [read].
     */
    fun compareHypotheses(
        pack: Pack,
        journal: SelfJournal,
        now: Long,
        hypotheses: List<TrajectoryHypothesis>,
        horizonDays: Int = 7,
    ): HypothesisComparison = SelfLife.compareHypotheses(pack, journal, now, hypotheses, horizonDays)
}

/** Seuils nommés. Ce ne sont pas un score. */
object SelfCriteria {
    const val TREND_MIN_COMPARABLE = 3
    const val CONSTAT_MIN_COMPARABLE = 4
    const val CONSTAT_MIN_SPAN_DAYS = 21
    /** Stagnation : au moins autant de points et de jours qu'un constat, protocole comparable, amplitude relative dans cette bande. */
    const val STAGNATION_MIN_COMPARABLE = CONSTAT_MIN_COMPARABLE
    const val STAGNATION_MIN_SPAN_DAYS = CONSTAT_MIN_SPAN_DAYS
    const val STAGNATION_RELATIVE_BAND = 0.025
    const val FRESH_DAYS = 28
    const val HABIT_MIN_WEEKS = 3
    const val INTERRUPTION_GAP_DAYS = 14
    const val DISTANCE_COMPATIBLE_RATIO = 1.15
    /** Points exigés dans chacune des deux périodes pour une comparaison solide. */
    const val SOLID_MIN_POINTS = CONSTAT_MIN_COMPARABLE
    /** Rapport maximal des durées de deux périodes comparables (5/4 = 1,25). */
    const val SOLID_SPAN_RATIO = 1.25

    fun rank(status: EvidenceStatus): Int = when (status) {
        EvidenceStatus.INSUFFISANT -> 0
        EvidenceStatus.HYPOTHESE -> 1
        EvidenceStatus.TENDANCE_CONDITIONNELLE -> 2
        EvidenceStatus.CONSTAT -> 3
    }
    /** Même fenêtre que [Deduplication.candidates] : 120 secondes d'écart de début. */
    const val DEDUP_START_MS = 120_000L
    /** Même tolérance de durée que [Deduplication.candidates], en secondes. */
    const val DEDUP_DURATION_SECONDS = 120L

    fun repetition(comparable: Int): RepetitionLevel = when {
        comparable <= 0 -> RepetitionLevel.NONE
        comparable == 1 -> RepetitionLevel.ISOLATED
        else -> RepetitionLevel.REPEATED
    }

    fun judge(
        comparable: Int,
        spanDays: Long?,
        fresh: Boolean,
        coherent: Boolean,
        comparability: ComparabilityLevel,
        missingRequired: Boolean,
    ): EvidenceStatus {
        if (missingRequired || comparable <= 0) return EvidenceStatus.INSUFFISANT
        if (!coherent || comparability == ComparabilityLevel.NOT_COMPARABLE) return EvidenceStatus.HYPOTHESE
        if (comparable == 1) return EvidenceStatus.HYPOTHESE
        val span = spanDays ?: -1
        val constat = comparable >= CONSTAT_MIN_COMPARABLE &&
            span >= CONSTAT_MIN_SPAN_DAYS &&
            fresh &&
            comparability == ComparabilityLevel.SAME_PROTOCOL
        if (constat) return EvidenceStatus.CONSTAT
        if (comparable >= TREND_MIN_COMPARABLE && comparability != ComparabilityLevel.NOT_COMPARABLE)
            return EvidenceStatus.TENDANCE_CONDITIONNELLE
        return EvidenceStatus.HYPOTHESE
    }
}

enum class EvidenceStatus { CONSTAT, TENDANCE_CONDITIONNELLE, HYPOTHESE, INSUFFISANT }

/**
 * Nature épistémique d'une valeur ou d'un constat.
 * Une estimation ne comble jamais un inconnu : l'absence reste absente.
 */
enum class EpistemicNature { DECLARATION, MEASUREMENT, ESTIMATION, DEDUCTION }

enum class CoverageLevel { ABSENT, PARTIAL, COMPLETE }

enum class RepetitionLevel { NONE, ISOLATED, REPEATED, HABIT }

enum class FreshnessLevel { UNKNOWN, DATED, FRESH }

enum class ComparabilityLevel { NOT_COMPARABLE, MIXED, SAME_PROTOCOL }

enum class CoherenceLevel { UNKNOWN, CONTRADICTORY, COHERENT }

/**
 * Fenêtre de lecture Santé. Absente ou révoquée : aucune mesure Santé n'est lue.
 * `fromInclusive` inclus, `untilExclusive` exclus. Une fenêtre ouverte sans bornes
 * n'autorise rien.
 */
data class HealthReadGrant(
    val granted: Boolean,
    val fromInclusive: Long?,
    val untilExclusive: Long?,
) {
    fun admits(at: Long): Boolean =
        granted && fromInclusive != null && untilExclusive != null && at >= fromInclusive && at < untilExclusive

    companion object {
        fun absent() = HealthReadGrant(false, null, null)
        fun revoked() = HealthReadGrant(false, null, null)
        fun window(fromInclusive: Long, untilExclusive: Long) = HealthReadGrant(true, fromInclusive, untilExclusive)
    }
}

data class SelfJournal(
    val input: Input,
    val observations: List<Observation> = emptyList(),
    val tests: List<TestResult> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val engagements: List<SportEngagement> = emptyList(),
    val health: HealthReadGrant = HealthReadGrant.absent(),
    val admittedGuides: Set<String>? = null,
)

data class UsedValue(
    val code: String,
    val amount: Double?,
    val unit: String,
    val eventId: String?,
    val nature: EpistemicNature = EpistemicNature.DEDUCTION,
)

data class SourceRef(val kind: String, val id: String, val revision: String?, val at: Long?)

data class SampleQuality(
    val observations: Int,
    val comparable: Int,
    val coverage: CoverageLevel,
    val repetition: RepetitionLevel,
    val freshness: FreshnessLevel,
    val comparability: ComparabilityLevel,
    val coherence: CoherenceLevel,
)

data class SelfFinding(
    val id: String,
    val method: String,
    val subject: String,
    val periodFrom: Long,
    val periodUntil: Long,
    val zoneId: String,
    val values: List<UsedValue>,
    val sources: List<SourceRef>,
    val sample: SampleQuality,
    val limits: List<String>,
    val status: EvidenceStatus,
    val whyFr: String,
    val engine: String,
    val nature: EpistemicNature = EpistemicNature.DEDUCTION,
) {
    val valueKey: String
        get() = valueKeyOf(values)
}

data class MissingInformation(val code: String, val subject: String, val count: Int)

data class UsableObservation(val kind: String, val count: Int, val fields: List<String>)

data class SelfInventory(val usable: List<UsableObservation>, val missing: List<MissingInformation>)

data class DuplicateRecord(val keptId: String, val droppedIds: List<String>, val rule: String)

data class SelfReport(
    val at: Long,
    val zoneId: String,
    val zoneFellBackToUtc: Boolean,
    val inventory: SelfInventory,
    val findings: List<SelfFinding>,
    val dependencies: List<FindingDependency>,
    val contracts: SelfContracts,
    val proposals: List<SelfProposal>,
    val duplicates: List<DuplicateRecord>,
    val withheldHealth: Int,
    val limits: List<String>,
    val persisted: Boolean,
    val writes: Boolean,
    val suggestions: List<SelfSuggestion> = emptyList(),
)

data class SelfReview(
    val kind: String,
    val periodFrom: Long,
    val periodUntil: Long,
    val civilFrom: String,
    val civilUntil: String,
    val zoneId: String,
    val findings: List<SelfFinding>,
    val cautious: Boolean,
    val refused: Boolean,
    val whyFr: String,
    val scheduled: Boolean = SelfModel.SCHEDULED,
    val transitions: List<KnowledgeTransition> = emptyList(),
)

data class FindingDependency(val sourceId: String, val findingIds: List<String>)

data class SelfRevision(
    val beforeFingerprint: String,
    val afterFingerprint: String,
    val validProofs: List<String>,
    val modified: List<String>,
    val disappeared: List<String>,
    val appeared: List<String>,
    val recalculate: List<String>,
    val unsupportedTrends: List<String>,
    val dependencies: List<FindingDependency>,
    val withheldHealthChanged: Boolean,
)

data class SelfProposal(
    val id: String,
    val family: String,
    val findingIds: List<String>,
    val constraints: List<String>,
    val confirmation: String,
    val executes: Boolean,
    val authority: String,
)

data class SelfQuestion(val id: String, val subject: String, val promptFr: String, val findingId: String?)

data class QualityContract(
    val qualityId: String,
    val activities: Int,
    val status: EvidenceStatus,
    val whyFr: String,
    val findingId: String,
)

data class ExerciseContract(
    val exerciseId: String,
    val loadKind: String,
    val reps: Int?,
    val first: Double?,
    val last: Double?,
    val unit: String,
    val status: EvidenceStatus,
    val comparedEventIds: List<String>,
    val whyFr: String,
    val findingId: String,
)

data class FrequencyContract(
    val activities: Int,
    val families: List<String>,
    val interruptions: Int,
    val status: EvidenceStatus,
    val whyFr: String,
    val findingId: String,
)

data class GoalContract(
    val goalId: String,
    val activityIds: List<String>,
    val phase: String?,
    val daysToDeadline: Long?,
    val coverage: String?,
    val status: EvidenceStatus,
    val whyFr: String,
    val findingId: String,
)

data class PeriodContract(val fromCivil: String, val untilCivil: String, val zoneId: String, val whyFr: String)

data class RegionContract(
    val zone: String,
    val journalActivityIds: List<String>,
    val physiologicalMeasurement: Double?,
    val softwareIndex: Double?,
    val modelStatus: String?,
    val whyFr: String,
)

data class TrendContract(
    val findingId: String,
    val method: String,
    val status: EvidenceStatus,
    val whyFr: String,
)

data class ProvenanceContract(val findingId: String, val engine: String, val sourceIds: List<String>, val limits: List<String>)

data class SelfContracts(
    val qualities: List<QualityContract>,
    val exercises: List<ExerciseContract>,
    val frequencies: List<FrequencyContract>,
    val goals: List<GoalContract>,
    val periods: List<PeriodContract>,
    val regions: List<RegionContract>,
    val trends: List<TrendContract>,
    val reserves: List<String>,
    val provenance: List<ProvenanceContract>,
    val questions: List<SelfQuestion>,
    val evolution: List<EvolutionContract> = emptyList(),
    val contradictions: List<ContradictionContract> = emptyList(),
    val freshness: List<FreshnessContract> = emptyList(),
    val declaredLoads: List<DeclaredLoadContract> = emptyList(),
    val preferences: List<PreferenceContract> = emptyList(),
    val proposedActions: List<SelfSuggestion> = emptyList(),
    /** Lectures des moteurs déjà calculés. Aucune n'écrit, aucune ne rappelle TrajectorySimulator. */
    val progress: List<ProgressReading> = emptyList(),
    val coverage: List<CoverageReading> = emptyList(),
    val fatigue: List<FatigueReading> = emptyList(),
    val arbitrationReadings: List<ArbitrationReading> = emptyList(),
    val handoffs: List<ProposalHandoff> = emptyList(),
    val receptions: List<EngineReception> = emptyList(),
    val conclusions: List<ConclusionReading> = emptyList(),
)

enum class TransitionKind {
    APPEARED,
    REINFORCED,
    WEAKENED,
    CONTRADICTED,
    RECALCULATED,
    BECAME_INSUFFICIENT,
    UNCHANGED,
}

data class KnowledgeTransition(
    val step: Int,
    val method: String,
    val subject: String,
    val kind: TransitionKind,
    val beforeId: String?,
    val afterId: String?,
    val beforeStatus: EvidenceStatus?,
    val afterStatus: EvidenceStatus?,
    val beforeComparable: Int,
    val afterComparable: Int,
    val motivatedBy: List<String>,
    val evidenceIds: List<String>,
    val explanationFr: String,
)

data class KnowledgeChronicle(
    val transitions: List<KnowledgeTransition>,
    val dataChanged: Boolean,
    val reorderOnly: Boolean,
    val beforeFingerprint: String,
    val afterFingerprint: String,
    val persisted: Boolean,
)

data class ObservedPeriod(
    val label: String,
    val from: Long,
    val until: Long,
    val protocol: String,
    val unit: String,
    val zoneId: String,
    val confounders: Set<String>,
    val points: Int,
    val organizationFr: String,
)

data class ComparisonVerdict(
    val solid: Boolean,
    val status: EvidenceStatus,
    val limits: List<String>,
    val sentenceFr: String,
    val criteriaFr: List<String>,
)

data class DayBrief(
    val since: Long,
    val until: Long,
    val zoneId: String,
    val changed: List<SelfFinding>,
    val decisions: List<SelfSuggestion>,
    val short: Boolean,
    val whyFr: String,
    val persisted: Boolean,
    val writes: Boolean,
    val scheduled: Boolean,
)

data class SundayReview(
    val periodFrom: Long,
    val periodUntil: Long,
    val previousFrom: Long,
    val previousUntil: Long,
    val civilFrom: String,
    val civilUntil: String,
    val zoneId: String,
    val comparableToPrevious: Boolean,
    val recordedActivities: Int,
    val previousActivities: Int,
    val qualities: List<String>,
    val goalIds: List<String>,
    val availability: List<UsedValue>,
    val findings: List<SelfFinding>,
    val whyFr: String,
    val persisted: Boolean,
    val writes: Boolean,
    val scheduled: Boolean,
)

enum class HypothesisRequestRefusal { HORIZON_OUT_OF_RANGE, SIMULATOR_UNAVAILABLE }

data class HypothesisComparison(
    val hypothesisIds: List<String>,
    val acceptedIds: List<String>,
    val refusedIds: List<String>,
    val comparisonCount: Int,
    val executes: Boolean,
    val persisted: Boolean,
    val writes: Boolean,
    val engine: String,
    val whyFr: String,
    /** Faux lorsque l'horizon est illisible : le simulateur n'est pas appelé. */
    val simulatorCalled: Boolean = true,
    val refusal: HypothesisRequestRefusal? = null,
    val differences: List<ComparisonDifference> = emptyList(),
    val uncertainties: List<String> = emptyList(),
)

data class ComparisonDifference(
    val beforeId: String,
    val afterId: String,
    val refused: String?,
    val minuteDelta: Int,
    val sessionDelta: Int,
)

enum class ConclusionKind { PROGRESSION_OBSERVED, STAGNATION, INSUFFICIENT }

/**
 * Lecture d'une série déjà calculée. La progression constatée est un écart de valeurs,
 * pas une cause. La stagnation exige des critères nommés. L'insuffisance reste dite.
 */
data class ConclusionReading(
    val findingId: String,
    val kind: ConclusionKind,
    val nature: EpistemicNature,
    val comparable: Int,
    val spanDays: Long,
    val protocol: ComparabilityLevel,
    val relativeBand: Double,
    val whyFr: String,
)

/** Lecture d'un constat de série, de test ou de lien d'objectif. Pas une nouvelle mesure. */
data class ProgressReading(
    val findingId: String,
    val method: String,
    val nature: EpistemicNature,
    val status: EvidenceStatus,
    val engine: String,
)

/** Lecture de [CoachCoverage] déjà produit par Coach.build. */
data class CoverageReading(
    val goalId: String,
    val status: String,
    val compatiblePlans: Int,
    val engine: String,
)

/**
 * Fatigue ou récupération. L'indice logiciel vient d'AnatomicalLoad.
 * Une restriction déclarée reste une déclaration. Aucune mesure physiologique n'est inventée.
 */
data class FatigueReading(
    val zone: String,
    val softwareIndex: Double?,
    val physiologicalMeasurement: Double?,
    val declaredRestrictionIds: List<String>,
    val nature: EpistemicNature,
    val engine: String,
)

/** Lecture d'un arbitrage déjà produit par CoachPeriodization. */
data class ArbitrationReading(
    val findingId: String,
    val subject: String,
    val engine: String,
    val whyFr: String,
)

/** Carte à transmettre à P4. Elle ne modifie ni le planning ni le journal. */
data class ProposalHandoff(
    val proposalId: String,
    val family: String,
    val findingIds: List<String>,
    val executes: Boolean,
    val authority: String,
)

/** Point de réception : le moteur nommé a été lu, ou explicitement non appelé. */
data class EngineReception(
    val engine: String,
    val used: Boolean,
    val noteFr: String,
)

data class SelfSuggestion(
    val id: String,
    val family: String,
    val motiveFr: String,
    val sources: List<String>,
    val limits: List<String>,
    val recheckFr: String,
    val actionFamily: String,
    val confirmation: String,
    val executes: Boolean,
    val authority: String,
)

data class EvolutionContract(
    val step: Int,
    val method: String,
    val subject: String,
    val kind: String,
    val motivatedBy: List<String>,
    val explanationFr: String,
)

data class ContradictionContract(
    val findingId: String,
    val subject: String,
    val kept: Boolean,
    val whyFr: String,
)

data class FreshnessContract(
    val findingId: String,
    val freshness: FreshnessLevel,
    val status: EvidenceStatus,
)

/** Charge déclarée par exercice et par semaine civile. `kilograms` absent n'est pas zéro. */
data class DeclaredLoadContract(
    val exerciseId: String,
    val weekCivil: String,
    val loadKind: String,
    val kilograms: Double?,
    val reps: Int?,
    val activityId: String,
)

data class PreferenceContract(
    val planId: String?,
    val qualityId: String?,
    val declaredAt: Long?,
    val observedHabit: Boolean,
    val whyFr: String,
)

internal data class DeclaredZone(val id: ZoneId, val fellBackToUtc: Boolean)

internal fun declaredZone(settings: Settings): DeclaredZone {
    val raw = settings.timeZoneId
    // Audit C : rien de déclaré = fuseau de l'appareil (Settings.civilZone). Seul un fuseau
    // déclaré illisible retombe sur UTC, signalé (ZONE_DEFAUT_UTC).
    if (raw.isNullOrBlank()) return DeclaredZone(ZoneId.systemDefault(), false)
    return try {
        DeclaredZone(ZoneId.of(raw), false)
    } catch (_: DateTimeException) {
        DeclaredZone(ZoneOffset.UTC, true)
    }
}

internal fun civilDate(at: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()

internal fun weekCivil(at: Long, zone: ZoneId): String {
    val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    return date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString()
}

internal fun canonicalNumber(value: Double): String =
    if (value.isFinite() && value % 1.0 == 0.0) value.toLong().toString() else value.toString()

internal fun sha256(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

internal fun findingId(
    method: String,
    subject: String,
    from: Long,
    until: Long,
    sources: List<String>,
    valueKey: String,
): String {
    val raw = listOf(method, subject, from.toString(), until.toString(), sources.sorted().joinToString(","), valueKey)
        .joinToString("|")
    return "sf-" + sha256(raw).take(16)
}

internal fun valueKeyOf(values: List<UsedValue>): String =
    values.joinToString(";") {
        "${it.code}=${it.amount?.let(::canonicalNumber) ?: "absent"}:${it.unit}:${it.eventId ?: ""}:${it.nature}"
    }

private val MEASUREMENT_CODES = setOf(
    "first", "last", "load_kg", "reps", "distance_m", "duration_s", "pace_s_per_km", "test",
)
private val DECLARATION_CODES = setOf(
    "rule", "baseline_declared", "deadline", "planned", "observed_habit", "availability",
)

internal fun valueNature(method: String, value: UsedValue): EpistemicNature = when {
    method == "HEALTH_OBSERVATION" || method == "SLEEP_RECORDED" -> EpistemicNature.MEASUREMENT
    value.code in MEASUREMENT_CODES -> EpistemicNature.MEASUREMENT
    value.code in DECLARATION_CODES -> EpistemicNature.DECLARATION
    value.code == "quality" && method == "PREFERENCE_DECLARED" -> EpistemicNature.DECLARATION
    value.code == "plan" && method == "PREFERENCE_DECLARED" -> EpistemicNature.DECLARATION
    else -> EpistemicNature.DEDUCTION
}

internal fun findingNature(method: String): EpistemicNature = when (method) {
    "CONSTRAINT_DECLARED", "PREFERENCE_DECLARED", "SESSION_RESTRICTION" -> EpistemicNature.DECLARATION
    "HEALTH_OBSERVATION", "SLEEP_RECORDED", "SESSION_DEBRIEF" -> EpistemicNature.MEASUREMENT
    else -> EpistemicNature.DEDUCTION
}

internal fun finding(
    method: String,
    subject: String,
    from: Long,
    until: Long,
    zoneId: String,
    values: List<UsedValue>,
    sources: List<SourceRef>,
    sample: SampleQuality,
    limits: List<String>,
    status: EvidenceStatus,
    whyFr: String,
    engine: String,
): SelfFinding {
    val orderedValues = values
        .map { it.copy(nature = valueNature(method, it)) }
        .sortedWith(compareBy({ it.code }, { it.eventId ?: "" }, { it.unit }))
    val orderedSources = sources.sortedWith(compareBy({ it.kind }, { it.id }))
    val id = findingId(method, subject, from, until, orderedSources.map { it.id }, valueKeyOf(orderedValues))
    return SelfFinding(
        id, method, subject, from, until, zoneId, orderedValues, orderedSources, sample,
        limits.distinct().sorted(), status, whyFr, engine, findingNature(method),
    )
}

internal const val NOT_A_CAUSE = "Association temporelle seulement : ceci n'est pas une cause."

internal fun monotonic(values: List<Double>): Boolean {
    if (values.size < 2) return true
    val up = values.zipWithNext().all { (a, b) -> b + 1e-9 >= a }
    val down = values.zipWithNext().all { (a, b) -> a + 1e-9 >= b }
    return up || down
}

/** Seul endroit qui décide si une mesure Santé est lisible. Le reste du moteur ne reçoit que la partie admise. */
internal object HealthGate {
    fun isHealth(source: Source): Boolean =
        source.dataDomain == SourceDataDomain.HEALTH ||
            (source.dataDomain == null && source.origin in setOf(Origin.IMPORTED, Origin.MEASURED))

    fun isHealth(activity: Activity): Boolean {
        // A hand-entered activity keeps only its own "manual:" observation and no health provenance:
        // it is sport the person declared, not health data (the coarse privacy API stays deliberately strict).
        val manualOnly = activity.rawObservationIds.isNotEmpty() && activity.rawObservationIds.all { it.startsWith("manual:") } &&
            (activity.sources + activity.fieldSources.values).none { it.dataDomain == SourceDataDomain.HEALTH ||
                it.origin in setOf(Origin.IMPORTED, Origin.MEASURED) }
        return !manualOnly && AssistantModelPrivacy.containsHealth(activity)
    }

    fun admits(settings: Settings, grant: HealthReadGrant, at: Long): Boolean =
        settings.assistantHealthAccess && grant.admits(at)

    fun gate(journal: SelfJournal): GateResult {
        var withheld = 0
        val activities = journal.input.activities.filter { activity ->
            if (!isHealth(activity)) true
            else if (admits(journal.input.settings, journal.health, activity.at)) true
            else {
                withheld += 1
                false
            }
        }
        val observations = journal.observations.filter { observation ->
            val health = isHealth(observation.source)
            if (!health) true
            else if (admits(journal.input.settings, journal.health, observation.at)) true
            else {
                withheld += 1
                false
            }
        }
        return GateResult(activities, observations, withheld)
    }
}

internal data class GateResult(
    val activities: List<Activity>,
    val observations: List<Observation>,
    val withheldHealth: Int,
)
