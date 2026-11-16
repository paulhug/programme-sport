package com.programmesport.cerveau

import com.programmesport.Activity
import com.programmesport.Block
import com.programmesport.EffortScale
import com.programmesport.EpistemicNature
import com.programmesport.EvidenceStatus
import com.programmesport.Pack
import com.programmesport.Pain
import com.programmesport.Plan
import com.programmesport.RestrictionGate
import com.programmesport.SourceRef
import com.programmesport.Step
import com.programmesport.UsedValue
import com.programmesport.number
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

/** Ce que le cerveau lit du journal. Rien d'autre n'entre ; rien n'est écrit. */
data class CoachingJournal(val activities: List<Activity>, val pains: List<Pain> = emptyList())

/**
 * Une séance produite par un moteur existant, placée à [dayOffset] jours d'aujourd'hui (0 à 6).
 * Le cerveau ne compose aucune séance : il ne reçoit que des candidates.
 */
data class SessionCandidate(
    val plan: Plan,
    val dayOffset: Int = 0,
    val goalIds: Set<String> = emptySet(),
    val priority: Double = 1.0,
)

/** Du moins au plus restrictif. Le cerveau ne peut que descendre cette échelle. */
enum class Verdict(val labelFr: String) {
    PROGRESSION_ADMISE("progression possible"),
    MAINTENUE("maintenue"),
    INTENSITE_PLAFONNEE("intensité plafonnée"),
    VOLUME_REDUIT("volume réduit"),
    RETIREE("retirée"),
}

/** Identifiants stables des règles (docs/CERVEAU-COACHING.md §6). */
object CoachingRule {
    const val NONE = "none"
    const val PAIN_RED_FLAG = "pain.red_flag"
    const val PAIN_RULE = "pain.rule"
    const val PAIN_REGION = "pain.region"
    const val DEPENDENCY = "dependency.retired"
    const val RETURN_PAUSE = "return.pause"
    const val FATIGUE_LOCAL = "fatigue.local"
    const val LOAD_SPIKE = "load.spike"
    const val LOAD_RISING = "load.rising"
    const val DATA_SPARSE = "data.sparse"
    const val DATA_UNMAPPED = "data.unmapped"
    const val INTERRUPTED_LAST = "interrupted.last"
    const val AMBITIONS_SHARE = "ambitions.share"
    const val RAMP_WEEKLY = "ramp.weekly"
}

/**
 * Une raison : la règle, les valeurs qui ont décidé et les entrées exactes du journal qui les
 * portent. Types de preuve existants (`SourceRef`, `UsedValue`, `EvidenceStatus`) : aucun
 * système parallèle. [whyFr] est construit depuis [values], jamais l'inverse.
 */
data class CoachingReason(
    val rule: String,
    val verdict: Verdict,
    val region: String?,
    val values: List<UsedValue>,
    val sources: List<SourceRef>,
    val status: EvidenceStatus,
    val whyFr: String,
    val limits: List<String> = emptyList(),
    /** Vrai quand aucune entrée du journal ne porte la décision : dit, jamais masqué. */
    val journalEmpty: Boolean = false,
) {
    val nature: EpistemicNature get() = EpistemicNature.ESTIMATION
}

data class CoachingDecision(
    val planId: String,
    val stepId: String,
    val exercise: String,
    val verdict: Verdict,
    val original: Step,
    /** `null` quand l'étape est retirée. Aucune étape de remplacement n'est inventée. */
    val adjusted: Step?,
    val reasons: List<CoachingReason>,
) {
    /** La raison qui porte le verdict final. */
    val primary: CoachingReason get() = reasons.firstOrNull { it.verdict == verdict } ?: reasons.maxBy { it.verdict.ordinal }
    val rule: String get() = primary.rule
    val whyFr: String get() = primary.whyFr
    val sources: List<SourceRef> get() = reasons.flatMap { it.sources }.distinct()
}

data class AdaptedSession(val candidate: SessionCandidate, val plan: Plan, val decisions: List<CoachingDecision>)

/** Une pause de la région : un écart d'au moins 7 jours, terminé depuis 21 jours au plus. */
data class RegionPause(
    val gapDays: Int,
    val before: Exposure,
    val after: Exposure?,
    /** Expositions complètes depuis la fin de la pause. Une séance arrêtée ne confirme rien. */
    val confirmations: Int,
    val long: Boolean,
)

/** Le plafond de dose d'une région sur 7 jours, et ce qui le fonde. */
data class RegionRamp(
    val region: String,
    val cap: Double,
    val bestOfThree: Double,
    val typicalWeek: Double,
    val returnFactor: Double,
    val pause: RegionPause?,
    /** Entrées du journal qui portent le plafond. */
    val sources: List<SourceRef>,
)

data class CoachingProposal(
    val at: Long,
    val zoneId: String,
    val sessions: List<AdaptedSession>,
    val regions: List<RegionState>,
    val ramps: List<RegionRamp>,
    /** Vrai quand un signal d'alerte ouvert suspend toute proposition. */
    val stopped: Boolean,
    val limits: List<String>,
) {
    val decisions: List<CoachingDecision> get() = sessions.flatMap { it.decisions }
}

/** Partage d'un budget entre objectifs concurrents (docs/CERVEAU-COACHING.md §4.7). */
object AmbitionShare {
    data class Demand(val id: String, val priority: Double, val amount: Double)

    /**
     * Remplissage proportionnel à la priorité. La somme rendue ne dépasse pas [budget] ; personne
     * ne reçoit plus que sa demande ; rien n'est gaspillé ; l'ordre des entrées est sans effet.
     */
    fun allocate(budget: Double, demands: List<Demand>): Map<String, Double> {
        val merged = demands.groupBy { it.id }.toSortedMap().map { (id, list) ->
            Demand(id, list.maxOf { it.priority }.takeIf { it.isFinite() && it > 0 } ?: 0.0, list.sortedBy { it.amount }.sumOf { max(0.0, it.amount) })
        }
        val given = merged.associate { it.id to 0.0 }.toSortedMap()
        var remaining = max(0.0, budget)
        // Les priorités positives d'abord ; une priorité nulle ne reçoit que ce qui reste.
        for (tier in listOf(merged.filter { it.priority > 0 }, merged.filter { it.priority <= 0 }.map { it.copy(priority = 1.0) })) {
            var active = tier.filter { it.amount > EPS }
            while (remaining > EPS && active.isNotEmpty()) {
                val weight = active.sumOf { it.priority }
                val full = active.filter { it.amount - given.getValue(it.id) <= remaining * it.priority / weight + EPS }
                if (full.isEmpty()) {
                    active.forEach { given[it.id] = given.getValue(it.id) + remaining * it.priority / weight }
                    remaining = 0.0
                } else {
                    full.forEach { d -> val rest = d.amount - given.getValue(d.id); given[d.id] = d.amount; remaining -= rest }
                    remaining = max(0.0, remaining)
                    active = active - full.toSet()
                }
            }
        }
        return given
    }

    const val EPS = 1e-9
}

/**
 * Le gouverneur (docs/CERVEAU-COACHING.md §4). Il reçoit des séances candidates et ne sait que
 * garder, retenir la progression, plafonner l'intensité, retirer des séries ou retirer une
 * étape. Pur : même journal, mêmes candidates, même instant ⇒ même proposition.
 */
object CoachingBrain {
    /** Plancher de dose par région et par fenêtre de 7 jours : le bas du volume minimal efficace. */
    const val FLOOR_UA = 4.0
    /** +10 % au plus d'une semaine à l'autre. Un pack peut resserrer cette borne, jamais l'élargir. */
    const val MAX_WEEKLY_INCREASE = 0.10
    const val MAX_RETURN_FACTOR = 0.9
    /** Dix jours et non sept : une région travaillée une fois par semaine n'est pas en pause. */
    const val PAUSE_MIN_DAYS = 10
    const val PAUSE_LONG_DAYS = 28
    const val PAUSE_MEMORY_DAYS = 21
    const val RETURN_CONFIRMATIONS = 3
    const val TYPICAL_WEEKS = 15
    const val MIN_TYPICAL_WEEKS = 3
    /** Part à partir de laquelle une étape « sollicite nettement » une région. */
    const val CLEAR_SHARE = 0.5
    const val CAPPED_RIR = 3
    const val MAX_DAY_OFFSET = 6
    private const val EPS = AmbitionShare.EPS
    private val COUNTED = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    private class Work(val candidate: Int, val index: Int, val step: Step, val shares: Map<String, Double>?, val counted: Boolean) {
        var sets = step.sets
        var capped = false
        var held = false
        var retired = false
        val reasons = mutableListOf<CoachingReason>()
        fun add(reason: CoachingReason) { if (reasons.none { it.rule == reason.rule && it.region == reason.region }) reasons += reason }
    }

    fun propose(pack: Pack, journal: CoachingJournal, atlas: RegionAtlas, candidates: List<SessionCandidate>, now: Long, zone: ZoneId): CoachingProposal {
        require(candidates.all { it.dayOffset in 0..MAX_DAY_OFFSET }) { "Une candidate se place entre aujourd'hui et J+$MAX_DAY_OFFSET." }
        val ordered = candidates.sortedWith(compareBy<SessionCandidate>({ it.dayOffset }, { it.plan.id }, { it.plan.toString() }, { it.goalIds.sorted().joinToString(",") }, { it.priority }))
        val ledger = RegionalLoadModel.ledger(journal.activities, atlas, now, zone)
        val regions = atlas.regions.sorted()
        val states = regions.associateWith { RegionalLoadModel.state(ledger, atlas, it) }
        val delta = min(pack.policy.maxLoadJump, MAX_WEEKLY_INCREASE).coerceAtLeast(0.0)
        val ramps = regions.associateWith { ramp(ledger, it, delta) }
        val open = journal.pains.filter { RestrictionGate.isOpen(it, now) }.sortedWith(compareBy({ it.id }, { it.at }, { it.toString() })).distinctBy { it.id }
        val limits = buildList {
            add("Tout est estimé d'après ton journal. Rien n'est mesuré sur ton corps.")
            val missing = ledger.unlocated.count { it.reason == UnlocatedReason.NO_ANATOMY }
            if (missing > 0) add("$missing élément${if (missing > 1) "s" else ""} du journal sans région connue : non compté${if (missing > 1) "s" else ""}.")
            if (ledger.habitualPhiIsDefault) add("Trop peu d'efforts renseignés : effort habituel supposé à 8 sur 10.")
        }
        fun pains(list: List<Pain>) = list.map { SourceRef("pain", it.id, null, it.at) }

        // Signal d'alerte ouvert : aucune proposition, comme le Coach.
        val flags = open.filter { it.redFlag }
        if (flags.isNotEmpty()) {
            val reason = CoachingReason(CoachingRule.PAIN_RED_FLAG, Verdict.RETIREE, null, emptyList(), pains(flags), EvidenceStatus.CONSTAT,
                "Tu as signalé un signal d'alerte. Aucune séance n'est proposée tant qu'il est ouvert.")
            return CoachingProposal(now, zone.id, ordered.map { c ->
                AdaptedSession(c, c.plan.copy(steps = emptyList()), c.plan.steps.map { CoachingDecision(c.plan.id, it.id, it.exercise, Verdict.RETIREE, it, null, listOf(reason)) })
            }, states.values.toList(), ramps.values.toList(), true, limits)
        }

        val work = ordered.mapIndexed { ci, c -> c.plan.steps.mapIndexed { si, s -> Work(ci, si, s, atlas.shares(s.exercise), s.block in COUNTED) } }
        fun perSet(w: Work, region: String): Double {
            val share = w.shares?.get(region) ?: return 0.0
            if (!w.counted || w.retired) return 0.0
            return RegionalLoadModel.volume(w.step.reps, w.step.seconds, w.step.distanceM) *
                RegionalLoadModel.nominalPhi(w.step.hard && !w.capped, ledger.habitualPhi) * share
        }
        fun dose(w: Work, region: String) = perSet(w, region) * w.sets
        fun dose(ci: Int, region: String) = work[ci].sumOf { dose(it, region) }
        fun clear(w: Work, region: String) = w.counted && (w.shares?.get(region) ?: 0.0) >= CLEAR_SHARE
        fun name(region: String) = atlas.nameFr(region).lowercase()

        // 1. Douleur.
        val painByRegion: Map<String, List<Pain>> = regions.associateWith { r -> open.filter { p -> atlas.painRegions(p.zone)?.contains(r) ?: true } }
        work.flatten().forEach { w ->
            val exercise = pack.exercises.firstOrNull { it.id == w.step.exercise }
            val ruled = open.filter { RestrictionGate.matching(w.step, exercise, it, now).isNotEmpty() }
            val touched = atlas.touches(w.step.exercise)?.sorted()
            val near = (if (touched == null) open else touched.flatMap { painByRegion[it].orEmpty() }).distinct()
            if (ruled.isNotEmpty()) {
                w.retired = true
                w.add(CoachingReason(CoachingRule.PAIN_RULE, Verdict.RETIREE, null, emptyList(), pains(ruled), EvidenceStatus.CONSTAT,
                    "Ta restriction en cours écarte cet exercice. Rien ne le remplace d'office."))
            } else if (near.isNotEmpty()) {
                w.capped = true
                val region = touched?.firstOrNull { painByRegion[it].orEmpty().isNotEmpty() }
                w.add(CoachingReason(CoachingRule.PAIN_REGION, Verdict.INTENSITE_PLAFONNEE, region, emptyList(), pains(near), EvidenceStatus.CONSTAT,
                    if (region != null) "Douleur déclarée : ${name(region)}. Pas d'intensité ni de progression ici."
                    else "Douleur déclarée, exercice non localisé. Pas d'intensité ni de progression."))
            }
        }

        // 2. Reprise après pause.
        regions.forEach { r ->
            val ramp = ramps.getValue(r); val pause = ramp.pause ?: return@forEach
            work.flatten().filter { clear(it, r) && !it.retired }.forEach { w ->
                w.capped = true
                w.add(CoachingReason(CoachingRule.RETURN_PAUSE, Verdict.INTENSITE_PLAFONNEE, r,
                    listOf(value("pause.jours", pause.gapDays.toDouble(), "j", pause.before.activityId), value("reprise.coefficient", ramp.returnFactor, "ratio", null),
                        value("reprise.confirmations", pause.confirmations.toDouble(), "séances", pause.after?.activityId)),
                    listOfNotNull(pause.before.source(), pause.after?.source()).distinct(), states.getValue(r).status,
                    "Reprise après ${pause.gapDays} jours sans ${name(r)} : on repart à ${percent(ramp.returnFactor)} % de ta semaine habituelle, sans intensité." +
                        if (pause.long) " Repères à renouveler." else "",
                    listOf("Trois séances terminées closent la reprise. Aucun rattrapage.")))
            }
        }

        // 3. Fatigue régionale, projetée au jour prévu.
        val projected = regions.associateWith { mutableListOf<Pair<Long, Double>>() }
        work.forEachIndexed { ci, steps ->
            val at = now + ordered[ci].dayOffset * RegionalLoadModel.DAY_MS
            regions.forEach { r ->
                val today = states.getValue(r)
                val then = RegionalLoadModel.state(ledger, atlas, r, at, projected.getValue(r))
                val recent = ledger.of(r).filter { it.at > now - 7 * RegionalLoadModel.DAY_MS }.map { it.source() }
                steps.filter { clear(it, r) && !it.retired }.forEach { w ->
                    when (then.recovery) {
                        Recovery.CHARGEE -> { w.capped = true; w.add(fatigue(r, then, Verdict.INTENSITE_PLAFONNEE, recent, "${cap(name(r))} : encore chargé. Séance gardée, sans intensité.", ordered[ci].dayOffset)) }
                        Recovery.EN_RECUPERATION -> { w.held = true; w.add(fatigue(r, then, Verdict.MAINTENUE, recent, "${cap(name(r))} : récupération en cours. On ne monte pas aujourd'hui.", ordered[ci].dayOffset)) }
                        Recovery.DISPONIBLE -> Unit
                    }
                    val ratio = listOfNotNull(today.ratio?.let { value("charge.rapport", it, "ratio", null) })
                    when (today.trend) {
                        LoadTrend.POINTE -> { w.capped = true; w.add(CoachingReason(CoachingRule.LOAD_SPIKE, Verdict.INTENSITE_PLAFONNEE, r, ratio, today.sources, today.status,
                            "${cap(name(r))} : ${number(round1(today.ratio!!))} fois ta charge habituelle sur 7 jours. Sans intensité.", today.limits)) }
                        LoadTrend.EN_HAUSSE -> { w.held = true; w.add(CoachingReason(CoachingRule.LOAD_RISING, Verdict.MAINTENUE, r, ratio, today.sources, today.status,
                            "${cap(name(r))} : charge en hausse cette semaine. On consolide avant de monter.", today.limits)) }
                        LoadTrend.INCONNUE -> { w.held = true; w.add(CoachingReason(CoachingRule.DATA_SPARSE, Verdict.MAINTENUE, r,
                            listOf(value("journal.seances_42j", today.sessions42.toDouble(), "séances", null)), today.sources, today.status,
                            if (today.sources.isEmpty()) "Journal vide pour ${name(r)} : séance gardée, sans progression." else "Trop peu de séances sur ${name(r)} pour monter en confiance.",
                            today.limits, journalEmpty = today.sources.isEmpty())) }
                        LoadTrend.HABITUELLE -> Unit
                    }
                }
            }
            steps.filter { it.counted && it.shares == null && !it.retired }.forEach { w ->
                w.held = true
                w.add(CoachingReason(CoachingRule.DATA_UNMAPPED, Verdict.MAINTENUE, null, emptyList(), emptyList(), EvidenceStatus.INSUFFISANT,
                    "Exercice sans région connue : gardé tel quel, sans progression.", journalEmpty = true))
            }
            regions.forEach { r -> dose(ci, r).takeIf { it > 0 }?.let { projected.getValue(r) += at to it } }
        }

        // 4. Séance interrompue : on ne monte pas sur une séance qui n'a pas été terminée.
        regions.forEach { r ->
            val last = states.getValue(r).lastExposure?.takeIf { it.partial } ?: return@forEach
            work.flatten().filter { clear(it, r) && !it.retired }.forEach { w ->
                w.held = true
                w.add(CoachingReason(CoachingRule.INTERRUPTED_LAST, Verdict.MAINTENUE, r,
                    listOfNotNull(value("seance.series_realisees", last.realizedSets.toDouble(), "séries", last.activityId),
                        last.plannedSets?.let { value("seance.series_prevues", it.toDouble(), "séries", last.activityId) }),
                    listOf(last.source()) + last.setIds.sorted().map { SourceRef("set", it, null, last.at) }, EvidenceStatus.CONSTAT,
                    "Dernière séance arrêtée" + (last.plannedSets?.let { " à ${last.realizedSets} séries sur $it" } ?: "") + " : comptée pour ce qui a été fait. On ne monte pas dessus.",
                    listOf("Le reste n'est pas dû et n'est pas reporté.")))
            }
        }

        fun removeSet(w: Work, reason: CoachingReason) {
            w.sets -= 1
            if (w.sets <= 0) { w.sets = 0; w.retired = true }
            w.add(reason)
        }
        val lastDay = ordered.maxOfOrNull { it.dayOffset } ?: 0
        fun realized(region: String, dayOffset: Int) = ledger.windowDose(region, ledger.today.plusDays(dayOffset - 6L), ledger.today)
        fun rampValues(region: String, ramp: RegionRamp, done: Double) = listOf(
            value("plafond.7j", ramp.cap, "UA", null), value("meilleure_semaine.3", ramp.bestOfThree, "UA", null),
            value("semaine_habituelle", ramp.typicalWeek, "UA", null), value("reprise.coefficient", ramp.returnFactor, "ratio", null),
            value("realise.7j", done, "UA", null))

        // 5. Objectifs concurrents : le budget d'une région se partage selon la priorité.
        val groups = ordered.map { it.goalIds.sorted().joinToString("+") }
        if (groups.distinct().size > 1) regions.forEach { r ->
            val ramp = ramps.getValue(r); val done = realized(r, lastDay)
            val budget = max(0.0, ramp.cap - done)
            val demands = groups.distinct().sorted().map { g -> AmbitionShare.Demand(g, ordered.indices.filter { groups[it] == g }.maxOf { ordered[it].priority }, ordered.indices.filter { groups[it] == g }.sumOf { dose(it, r) }) }
            if (demands.count { it.amount > EPS } < 2 || demands.sumOf { it.amount } <= budget + EPS) return@forEach
            val allotted = AmbitionShare.allocate(budget, demands)
            demands.forEach { d ->
                val members = ordered.indices.filter { groups[it] == d.id }
                val reason = CoachingReason(CoachingRule.AMBITIONS_SHARE, Verdict.VOLUME_REDUIT, r,
                    rampValues(r, ramp, done) + value("partage.attribue", allotted.getValue(d.id), "UA", null) + value("partage.demande", d.amount, "UA", null),
                    (ramp.sources + ordered.flatMap { it.goalIds }.distinct().sorted().map { SourceRef("goal", it, null, null) }).distinct(), states.getValue(r).status,
                    "${cap(name(r))} : tes objectifs se partagent l'équivalent de ${number(round1(budget))} séries dures cette semaine, selon leur priorité.",
                    journalEmpty = ramp.sources.isEmpty())
                while (members.sumOf { dose(it, r) } > allotted.getValue(d.id) + EPS) {
                    val target = members.flatMap { work[it] }.filter { dose(it, r) > EPS }
                        .maxWithOrNull(compareBy<Work>({ dose(it, r) }, { it.candidate }, { it.index })) ?: break
                    removeSet(target, reason)
                }
            }
        }

        // 6. Rampe hebdomadaire : elle a le dernier mot sur le volume.
        while (true) {
            data class Excess(val day: Int, val region: String, val over: Double)
            val worst = ordered.map { it.dayOffset }.distinct().sorted().flatMap { d ->
                regions.mapNotNull { r ->
                    val proposed = ordered.indices.filter { ordered[it].dayOffset <= d }.sumOf { dose(it, r) }
                    val over = realized(r, d) + proposed - ramps.getValue(r).cap
                    if (proposed > EPS && over > EPS) Excess(d, r, over) else null
                }
            }.maxWithOrNull(compareBy<Excess>({ it.over }, { -it.day }, { it.region })) ?: break
            val ramp = ramps.getValue(worst.region)
            val target = ordered.indices.filter { ordered[it].dayOffset <= worst.day }.flatMap { work[it] }.filter { dose(it, worst.region) > EPS }
                .maxWithOrNull(compareBy<Work>({ dose(it, worst.region) }, { -ordered[it.candidate].priority }, { it.candidate }, { it.index })) ?: break
            val done = realized(worst.region, worst.day)
            removeSet(target, CoachingReason(CoachingRule.RAMP_WEEKLY, Verdict.VOLUME_REDUIT, worst.region, rampValues(worst.region, ramp, done),
                ramp.sources, states.getValue(worst.region).status,
                "${cap(name(worst.region))} : pas plus de l'équivalent de ${number(round1(ramp.cap))} séries dures sur 7 jours" +
                    (when {
                        ramp.cap <= FLOOR_UA + EPS -> ", le volume de départ."
                        ramp.returnFactor * ramp.typicalWeek > (1 + delta) * ramp.bestOfThree -> ", ${percent(ramp.returnFactor)} % de ta semaine habituelle."
                        else -> ", ${percent(delta)} % de plus que ta meilleure semaine récente."
                    }),
                listOf("Une série dure sur un muscle principal compte pour 1 ; une série facile ou secondaire, pour moins."), journalEmpty = ramp.sources.isEmpty()))
        }

        // Une étape dont le prérequis est retiré ne peut pas être lancée : elle part avec lui.
        work.forEach { steps ->
            var changed = true
            while (changed) {
                changed = false
                val gone = steps.filter { it.retired }.map { it.step.id }.toSet()
                steps.filter { !it.retired && it.step.dependsOn.any { id -> id in gone } }.forEach { w ->
                    val cause = steps.first { it.retired && it.step.id in w.step.dependsOn }
                    w.retired = true; changed = true
                    w.add(CoachingReason(CoachingRule.DEPENDENCY, Verdict.RETIREE, null, emptyList(), cause.reasons.flatMap { it.sources }.distinct(),
                        cause.reasons.first().status, "Sa préparation a été retirée : cette étape l'est aussi.", journalEmpty = cause.reasons.all { it.journalEmpty }))
                }
            }
        }

        val sessions = ordered.mapIndexed { ci, c ->
            val decisions = work[ci].map { w ->
                val verdict = when {
                    w.retired -> Verdict.RETIREE
                    w.sets < w.step.sets -> Verdict.VOLUME_REDUIT
                    w.capped -> Verdict.INTENSITE_PLAFONNEE
                    w.held -> Verdict.MAINTENUE
                    else -> Verdict.PROGRESSION_ADMISE
                }
                val adjusted = if (w.retired) null else w.step.copy(sets = w.sets,
                    hard = w.step.hard && !w.capped,
                    rir = when {
                        !w.capped -> w.step.rir
                        EffortScale.rirApplies(w.step.reps) -> max(w.step.rir ?: CAPPED_RIR, CAPPED_RIR)
                        else -> w.step.rir?.let { max(it, CAPPED_RIR) }
                    })
                if (verdict == Verdict.PROGRESSION_ADMISE) {
                    val used = w.shares?.keys?.sorted().orEmpty().filter { (w.shares?.get(it) ?: 0.0) >= CLEAR_SHARE }
                    w.add(CoachingReason(CoachingRule.NONE, verdict, used.firstOrNull(), emptyList(), used.flatMap { states.getValue(it).sources }.distinct(),
                        used.map { states.getValue(it).status }.maxByOrNull { it.ordinal } ?: EvidenceStatus.INSUFFISANT,
                        if (w.counted) "Région disponible, charge habituelle : une progression est possible." else "Étape gardée telle quelle."))
                }
                // Ordre de la cascade ; pour une même règle, la région la plus sollicitée d'abord.
                val stage = w.reasons.map { it.rule }.distinct()
                val reasons = w.reasons.sortedWith(compareBy<CoachingReason>({ stage.indexOf(it.rule) }, { -(it.region?.let { r -> w.shares?.get(r) } ?: 1.0) }, { it.region.orEmpty() }))
                CoachingDecision(c.plan.id, w.step.id, w.step.exercise, verdict, w.step, adjusted, reasons)
            }
            AdaptedSession(c, c.plan.copy(steps = decisions.mapNotNull { it.adjusted }), decisions)
        }
        return CoachingProposal(now, zone.id, sessions, states.values.toList(), ramps.values.toList(), false, limits)
    }

    /** Plafond de la région : `max(plancher ; (1 + δ) × meilleure semaine des 21 derniers jours ; ρ × semaine habituelle)`. */
    fun ramp(ledger: LoadLedger, region: String, delta: Double = MAX_WEEKLY_INCREASE): RegionRamp {
        val today = ledger.today
        fun window(j: Int): Pair<LocalDate, LocalDate> = today.minusDays(7L * j) to today.minusDays(7L * j - 6)
        val weeks = (1..TYPICAL_WEEKS).map { j -> window(j).let { (from, to) -> ledger.windowDose(region, from, to) } }
        // Meilleure fenêtre glissante de 7 jours contenue dans les 21 derniers jours : un rythme
        // « tous les trois jours » n'est pas sous-estimé par le hasard d'un découpage.
        val best = (1..15).maxOf { e -> ledger.windowDose(region, today.minusDays(e + 6L), today.minusDays(e.toLong())) }
        val nonZero = weeks.filter { it > 0.0 }
        val typical = if (nonZero.size >= MIN_TYPICAL_WEEKS) RegionalLoadModel.median(nonZero) else 0.0
        val pause = pause(ledger, region)
        val factor = when {
            pause == null -> MAX_RETURN_FACTOR
            else -> min(MAX_RETURN_FACTOR, (if (pause.long) 0.5 else 0.7) + 0.1 * pause.confirmations)
        }
        val fromBest = (1 + min(delta, MAX_WEEKLY_INCREASE)) * best
        val fromTypical = factor * typical
        val cap = max(FLOOR_UA, max(fromBest, fromTypical))
        val sources = when {
            cap <= FLOOR_UA -> ledger.between(region, today.minusDays(21), today)
            fromTypical > fromBest -> ledger.between(region, today.minusDays(7L * TYPICAL_WEEKS), today)
            else -> ledger.between(region, today.minusDays(21), today)
        }.map { it.source() }.distinct()
        return RegionRamp(region, cap, best, typical, factor, pause, sources)
    }

    /** La pause en cours, ou la plus récente dont la reprise n'est pas encore confirmée. */
    fun pause(ledger: LoadLedger, region: String): RegionPause? {
        val exposures = ledger.of(region)
        val last = exposures.lastOrNull() ?: return null
        val today = ledger.today
        val running = ChronoUnit.DAYS.between(last.day, today).toInt()
        if (running >= PAUSE_MIN_DAYS) return RegionPause(running, last, null, 0, running >= PAUSE_LONG_DAYS)
        val index = (exposures.size - 1 downTo 1).firstOrNull { i ->
            ChronoUnit.DAYS.between(exposures[i - 1].day, exposures[i].day) >= PAUSE_MIN_DAYS
        } ?: return null
        val after = exposures[index]
        if (ChronoUnit.DAYS.between(after.day, today) > PAUSE_MEMORY_DAYS) return null
        val gap = ChronoUnit.DAYS.between(exposures[index - 1].day, after.day).toInt()
        val confirmations = exposures.drop(index).count { !it.partial }
        if (confirmations >= RETURN_CONFIRMATIONS) return null
        return RegionPause(gap, exposures[index - 1], after, confirmations, gap >= PAUSE_LONG_DAYS)
    }

    private fun fatigue(region: String, state: RegionState, verdict: Verdict, sources: List<SourceRef>, whyFr: String, dayOffset: Int) =
        CoachingReason(CoachingRule.FATIGUE_LOCAL, verdict, region,
            listOf(value("fatigue.locale", state.acute.high, "UA", state.lastExposure?.activityId), value("seance.typique", state.typicalSession, "UA", null),
                value("fatigue.rapport", state.acuteRatio, "ratio", null), value("jour.prevu", dayOffset.toDouble(), "j", null)),
            sources, state.status, whyFr, state.limits, journalEmpty = sources.isEmpty())

    private fun value(code: String, amount: Double, unit: String, eventId: String?) = UsedValue(code, amount, unit, eventId, EpistemicNature.ESTIMATION)
    private fun round1(v: Double) = Math.round(v * 10) / 10.0
    private fun percent(v: Double) = Math.round(v * 100).toInt()
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
}
