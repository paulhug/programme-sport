package com.programmesport.cerveau

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.EffortScale
import com.programmesport.EpistemicNature
import com.programmesport.EvidenceStatus
import com.programmesport.ReviewState
import com.programmesport.SourceRef
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Une estimation et son intervalle. `mid` est la valeur centrale ; `low` et `high` rejouent le
 * modèle avec l'effort le plus bas et le plus haut plausibles pour les séries sans effort
 * renseigné. Une dose n'est jamais une mesure.
 */
data class Band(val low: Double, val mid: Double, val high: Double) {
    operator fun plus(o: Band) = Band(low + o.low, mid + o.mid, high + o.high)
    operator fun times(k: Double) = Band(low * k, mid * k, high * k)

    companion object {
        val ZERO = Band(0.0, 0.0, 0.0)
        fun exact(v: Double) = Band(v, v, v)
    }
}

/** Une séance du journal, vue par une région. */
data class Exposure(
    val region: String,
    val activityId: String,
    val at: Long,
    val day: LocalDate,
    val dose: Band,
    /** Séries comptées pour cette région, et celles dont l'effort n'était pas renseigné. */
    val sets: Int,
    val unknownEffortSets: Int,
    val setIds: List<String>,
    /** Séance arrêtée : seul le réalisé est compté (décision du propriétaire). */
    val partial: Boolean,
    /** Séries prévues et réalisées de la séance entière (blocs comptés) ; `null` si inconnu. */
    val plannedSets: Int?,
    val realizedSets: Int,
) {
    fun source() = SourceRef("activity", activityId, null, at)
}

enum class UnlocatedReason { NO_ANATOMY, NO_MEASURE }

/** Ce qui n'a pu être rattaché à aucune région : dit, jamais réparti au hasard. */
data class Unlocated(val activityId: String, val subject: String, val at: Long, val reason: UnlocatedReason)

/** Le journal relu en doses par région. Immuable ; ne lit ni horloge ni stockage. */
class LoadLedger internal constructor(
    val now: Long,
    val zone: ZoneId,
    val exposures: List<Exposure>,
    val unlocated: List<Unlocated>,
    /** Première activité retenue du journal, toutes régions confondues. */
    val firstAt: Long?,
    /** Effort habituel de la personne (facteur φ), et s'il vient de ses séries ou du défaut. */
    val habitualPhi: Double,
    val habitualPhiIsDefault: Boolean,
) {
    val today: LocalDate = day(now)
    private val byRegion: Map<String, List<Exposure>> = exposures.groupBy { it.region }

    fun day(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    fun of(region: String): List<Exposure> = byRegion[region].orEmpty()

    /** Expositions des jours civils `from`..`to`, bornes incluses. */
    fun between(region: String, from: LocalDate, to: LocalDate): List<Exposure> =
        of(region).filter { !it.day.isBefore(from) && !it.day.isAfter(to) }

    /** Dose centrale réalisée sur les jours civils `from`..`to`, bornes incluses. */
    fun windowDose(region: String, from: LocalDate, to: LocalDate): Double =
        between(region, from, to).sumOf { it.dose.mid }
}

enum class Recovery(val labelFr: String) {
    DISPONIBLE("disponible"), EN_RECUPERATION("en récupération"), CHARGEE("chargée")
}

enum class LoadTrend(val labelFr: String) {
    INCONNUE("inconnue"), HABITUELLE("habituelle"), EN_HAUSSE("en hausse"), POINTE("en pointe")
}

/** L'état estimé d'une région à un instant. Tout est une estimation, jamais une mesure. */
data class RegionState(
    val region: String,
    val nameFr: String,
    val at: Long,
    /** Fatigue locale (UA), demi-vie 36 h. */
    val acute: Band,
    /** Fatigue de charge (UA/jour), constante de temps 7 j. */
    val fatigue: Band,
    /** Charge habituellement supportée (UA/jour), constante de temps 42 j. */
    val fitness: Band,
    /** Rapport charge récente / charge habituelle, à hypothèse d'effort constante. */
    val ratio: Double?,
    val typicalSession: Double,
    val typicalSessionIsPrior: Boolean,
    /** Fatigue locale rapportée à une séance typique, sur l'hypothèse la plus prudente. */
    val acuteRatio: Double,
    val recovery: Recovery,
    val trend: LoadTrend,
    val status: EvidenceStatus,
    val sessions42: Int,
    val historyDays: Int,
    val unknownEffortSets: Int,
    val lastExposure: Exposure?,
    val sources: List<SourceRef>,
    val limits: List<String>,
) {
    val nature: EpistemicNature get() = EpistemicNature.ESTIMATION
}

/**
 * Lot 1 du cerveau de coaching (docs/CERVEAU-COACHING.md §3) : dose par région, dynamique
 * fatigue / aptitude, incertitude explicite. Pur et déterministe.
 */
object RegionalLoadModel {
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 86_400_000L

    /** Demi-vie de la fatigue locale : récupération fonctionnelle en 48 à 96 h. */
    const val ACUTE_HALF_LIFE_HOURS = 36.0
    /** Constantes de temps du modèle à deux composantes (Banister ; Busso). */
    const val TAU_FATIGUE_DAYS = 7.0
    const val TAU_FITNESS_DAYS = 42.0
    const val HISTORY_WINDOW_DAYS = 42L

    /** Dose de séance a priori, tant que la personne a moins de trois séances sur la région. */
    const val PRIOR_SESSION_UA = 6.0
    const val MIN_SESSIONS_FOR_TYPICAL = 3
    const val MIN_KNOWN_EFFORT_SETS = 5

    const val RECOVERY_LOADED = 0.5
    const val RECOVERY_RECOVERING = 0.25
    const val RATIO_RISING = 1.3
    const val RATIO_SPIKE = 1.5

    private val COUNTED_BLOCKS = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    /** Facteur d'effort : RPE 9 → 1 ; RPE 6 → 0,5 ; borné à [0,15 ; 1,15]. */
    fun phi(rpe: Double): Double = ((rpe - 3.0) / 6.0).coerceIn(0.15, 1.15)

    val PHI_LOW = phi(5.0)
    val PHI_HIGH = phi(10.0)
    val PHI_DEFAULT = phi(8.0)
    val PHI_HARD = phi(9.0)

    /** Volume d'une série : 1 en répétitions ; minutes / 6 en durée ou en distance. */
    fun volume(reps: Int?, seconds: Int?, distanceM: Double?): Double = when {
        reps != null && reps > 0 -> 1.0
        seconds != null && seconds > 0 -> (seconds / 60.0 / 6.0).coerceIn(0.25, 10.0)
        distanceM != null && distanceM.isFinite() && distanceM > 0 -> (distanceM / 1000.0).coerceIn(0.25, 10.0)
        else -> 1.0
    }

    /**
     * Effort nominal d'une étape prévue, et d'une série réalisée sans effort renseigné : l'effort
     * habituel de la personne, RPE 9 au moins pour une étape dure. La même règle sert aux deux
     * côtés de la comparaison prévu / réalisé : aucun biais ne fait dériver le plafond.
     */
    fun nominalPhi(hard: Boolean, habitual: Double): Double = if (hard) max(habitual, PHI_HARD) else habitual

    fun admitted(activities: List<Activity>, now: Long): List<Activity> =
        activities.asSequence()
            .filter { it.at <= now && ActivityFacts.isTrainingInput(it) && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }
            .sortedWith(compareBy<Activity>({ it.at }, { it.id }, { it.toString() }))
            .distinctBy { it.id }
            .toList()

    fun ledger(activities: List<Activity>, atlas: RegionAtlas, now: Long, zone: ZoneId): LoadLedger {
        val kept = admitted(activities, now)
        fun day(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

        val knownPhi = kept.filter { it.at > now - HISTORY_WINDOW_DAYS * DAY_MS }.flatMap { a ->
            a.sets.filter { it.at <= now && it.block in COUNTED_BLOCKS }.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.map(::phi)
        }
        val habitualIsDefault = knownPhi.size < MIN_KNOWN_EFFORT_SETS
        val habitual = if (habitualIsDefault) PHI_DEFAULT else median(knownPhi)
        fun unknownBand(mid: Double) = Band(min(PHI_LOW, mid), mid, max(PHI_HIGH, mid))

        val exposures = mutableListOf<Exposure>()
        val unlocated = mutableListOf<Unlocated>()
        kept.forEach { a ->
            data class Acc(var dose: Band = Band.ZERO, var sets: Int = 0, var unknown: Int = 0, val ids: MutableList<String> = mutableListOf())
            val acc = sortedMapOf<String, Acc>()
            val counted = a.sets.filter { it.at <= now && it.block in COUNTED_BLOCKS }.sortedWith(compareBy({ it.id }, { it.at }))
            val missing = sortedSetOf<String>()
            counted.forEach { set ->
                val shares = atlas.shares(set.exercise)
                if (shares == null) { missing += set.exercise; return@forEach }
                val effort = EffortScale.effort(set.rpe, set.rir)
                val band = if (effort != null) Band.exact(phi(effort))
                else unknownBand(nominalPhi(a.targets.firstOrNull { it.id == set.step }?.hard == true, habitual))
                val v = volume(set.reps, set.seconds, set.distanceM)
                shares.toSortedMap().forEach { (region, share) ->
                    val slot = acc.getOrPut(region) { Acc() }
                    slot.dose = slot.dose + band * (v * share)
                    slot.sets += 1
                    if (effort == null) slot.unknown += 1
                    slot.ids += set.id
                }
            }
            missing.forEach { unlocated += Unlocated(a.id, it, a.at, UnlocatedReason.NO_ANATOMY) }
            if (a.sets.isEmpty()) {
                val minutes = (a.activeDuration ?: a.duration)?.takeIf { it > 0 }?.let { it / 60.0 }
                    ?: a.distanceM?.takeIf { it.isFinite() && it > 0 }?.let { it / 1000.0 * 6.0 }
                val shares = atlas.shares(a.sport)
                when {
                    minutes == null -> unlocated += Unlocated(a.id, a.sport, a.at, UnlocatedReason.NO_MEASURE)
                    shares == null -> unlocated += Unlocated(a.id, a.sport, a.at, UnlocatedReason.NO_ANATOMY)
                    else -> {
                        val effort = a.rpe?.takeIf { it.isFinite() && it in EffortScale.MIN..EffortScale.MAX }
                        val band = if (effort != null) Band.exact(phi(effort)) else unknownBand(habitual)
                        val v = (minutes / 6.0).coerceIn(0.25, 30.0)
                        shares.toSortedMap().forEach { (region, share) ->
                            val slot = acc.getOrPut(region) { Acc() }
                            slot.dose = slot.dose + band * (v * share)
                            slot.sets += 1
                            if (effort == null) slot.unknown += 1
                        }
                    }
                }
            }
            val planned = a.planned.values.sum().takeIf { a.planned.isNotEmpty() && it > 0 }
            acc.forEach { (region, slot) ->
                exposures += Exposure(region, a.id, a.at, day(a.at), slot.dose, slot.sets, slot.unknown, slot.ids.toList(),
                    a.state == ActivityState.PARTIAL, planned, counted.size)
            }
        }
        return LoadLedger(now, zone, exposures.sortedWith(compareBy({ it.at }, { it.activityId }, { it.region })),
            unlocated.sortedWith(compareBy({ it.at }, { it.activityId }, { it.subject })), kept.firstOrNull()?.at, habitual, habitualIsDefault)
    }

    fun states(ledger: LoadLedger, atlas: RegionAtlas): List<RegionState> =
        atlas.regions.sorted().map { state(ledger, atlas, it) }

    /**
     * État d'une région à l'instant [at]. [projected] ajoute des doses prévues (instant, UA) à la
     * seule fatigue locale : c'est ainsi qu'on lit la récupération d'un jour à venir.
     */
    fun state(ledger: LoadLedger, atlas: RegionAtlas, region: String, at: Long = ledger.now,
        projected: List<Pair<Long, Double>> = emptyList()): RegionState {
        val past = ledger.of(region).filter { it.at <= at }
        val historyDays = ledger.firstAt?.let { ((at - it) / DAY_MS).toInt().coerceAtLeast(0) } ?: 0
        val recent = past.filter { it.at > at - HISTORY_WINDOW_DAYS * DAY_MS }

        fun sum(weight: (Double) -> Double): Band = past.fold(Band.ZERO) { total, e -> total + e.dose * weight((at - e.at).toDouble() / DAY_MS) }
        val extra = projected.filter { it.first <= at }.sortedWith(compareBy({ it.first }, { it.second }))
            .sumOf { (t, dose) -> dose * 0.5.pow((at - t).toDouble() / HOUR_MS / ACUTE_HALF_LIFE_HOURS) }
        val acute = sum { days -> 0.5.pow(days * 24.0 / ACUTE_HALF_LIFE_HOURS) } + Band.exact(extra)
        // Moyennes exponentielles corrigées du démarrage : un journal jeune ne fabrique pas une pointe.
        val span = max(1.0, ledger.firstAt?.let { (at - it).toDouble() / DAY_MS } ?: 1.0)
        fun average(tau: Double): Band = sum { days -> exp(-days / tau) } * (1.0 / (tau * (1.0 - exp(-span / tau))))
        val fatigue = average(TAU_FATIGUE_DAYS)
        val fitness = average(TAU_FITNESS_DAYS)
        val ratio = listOf(fatigue.low to fitness.low, fatigue.mid to fitness.mid, fatigue.high to fitness.high)
            .filter { it.second > 0.0 }.maxOfOrNull { it.first / it.second }

        val typicalIsPrior = recent.size < MIN_SESSIONS_FOR_TYPICAL
        val typical = if (typicalIsPrior) Band.exact(PRIOR_SESSION_UA)
        else Band(median(recent.map { it.dose.low }), median(recent.map { it.dose.mid }), median(recent.map { it.dose.high }))
        val acuteRatio = listOf(acute.low to typical.low, acute.mid to typical.mid, acute.high to typical.high)
            .maxOf { (a, s) -> if (s > 0.0) a / s else if (a > 0.0) Double.MAX_VALUE else 0.0 }
        val recovery = when {
            acuteRatio >= RECOVERY_LOADED -> Recovery.CHARGEE
            acuteRatio >= RECOVERY_RECOVERING -> Recovery.EN_RECUPERATION
            else -> Recovery.DISPONIBLE
        }
        val status = when {
            recent.size < 3 || historyDays < 14 -> EvidenceStatus.INSUFFISANT
            recent.size >= 6 && historyDays >= 28 -> EvidenceStatus.TENDANCE_CONDITIONNELLE
            else -> EvidenceStatus.HYPOTHESE
        }
        val trend = when {
            status == EvidenceStatus.INSUFFISANT || ratio == null -> LoadTrend.INCONNUE
            ratio > RATIO_SPIKE -> LoadTrend.POINTE
            ratio > RATIO_RISING -> LoadTrend.EN_HAUSSE
            else -> LoadTrend.HABITUELLE
        }
        val unknown = recent.sumOf { it.unknownEffortSets }
        val limits = buildList {
            add("Estimé d'après tes séances. Ce n'est pas une mesure de ton corps.")
            if (recent.isEmpty()) add("Aucune séance sur cette région depuis 42 jours.")
            else if (status == EvidenceStatus.INSUFFISANT) add("Trop peu de séances pour connaître ta charge habituelle.")
            if (unknown > 0) add("$unknown série${if (unknown > 1) "s" else ""} sans effort renseigné : l'intervalle est plus large.")
            if (typicalIsPrior) add("Séance typique supposée, faute de trois séances sur cette région.")
        }
        return RegionState(region, atlas.nameFr(region), at, acute, fatigue, fitness, ratio, typical.mid, typicalIsPrior,
            acuteRatio, recovery, trend, status, recent.size, historyDays, unknown, past.lastOrNull(),
            recent.map { it.source() }, limits)
    }

    /** Temps (heures) pour que la fatigue locale d'aujourd'hui repasse sous le seuil « disponible ». */
    fun hoursUntilAvailable(state: RegionState): Double =
        if (state.acuteRatio < RECOVERY_RECOVERING) 0.0
        else ACUTE_HALF_LIFE_HOURS * ln(state.acuteRatio / RECOVERY_RECOVERING) / ln(2.0)

    internal fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
