package com.programmesport

import java.time.Clock
import kotlin.math.*

data class Input(
    val activities: List<Activity>,
    val goals: List<Goal>,
    val pain: List<Pain>,
    val equipment: List<Equipment>,
    val settings: Settings,
    val decisions: List<Decision> = emptyList(),
    val declined: Boolean = false,
    val live: Boolean = false,
    val sessions: List<Session> = emptyList(),
)

data class Recommendation(
    val qualities: Map<String, QualityState>,
    val plans: List<Plan>,
    val excluded: Map<String, List<String>>,
    val message: String,
)

data class Contribution(
    val stimulus: Map<String, Double>,
    val fatigue: Map<String, Double>,
    val direct: Set<String>,
)

class Engine(val pack: Pack, val clock: Clock) {
    private val qdefs = pack.qualities.associateBy { it.id }
    private val ex = pack.exercises.associateBy { it.id }
    private val day = 86400000.0

    /** The same admission applies to sets, cardio, fatigue and prescription references. */
    private fun admittedActivity(a: Activity): Boolean =
        ActivityFacts.isTrainingInput(a) && a.reviewState == ReviewState.VERIFIED && a.conflicts.isEmpty()

    fun contribution(a: Activity): Contribution = contributionAt(a, clock.millis())

    private fun contributionAt(a: Activity, now: Long): Contribution {
        if (a.at > now || !admittedActivity(a)) return Contribution(emptyMap(), emptyMap(), emptySet())
        val s = mutableMapOf<String, Double>()
        val f = mutableMapOf<String, Double>()
        val direct = mutableSetOf<String>()
        if (a.sets.isNotEmpty() || a.planned.isNotEmpty()) {
            a.sets
                .filter { it.at <= now && it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
                .groupBy { it.exercise }
                .forEach { (id, sets) ->
                    val e = ex[id] ?: return@forEach
                    val planned = a.planned[id]
                    val completed =
                        if (a.targets.isEmpty()) sets.size.toDouble()
                        else
                            sets.sumOf { r ->
                                val target = a.targets.find { it.id == r.step }
                                if (target == null) 0.0
                                else {
                                    val ratios =
                                        listOfNotNull(
                                            target.reps?.let { t -> (r.reps ?: 0).toDouble() / t },
                                            target.seconds?.let { t ->
                                                (r.seconds ?: 0).toDouble() / t
                                            },
                                            target.distanceM?.let { t -> (r.distanceM ?: 0.0) / t },
                                        )
                                    (ratios.minOrNull() ?: 0.0).coerceIn(0.0, 1.0)
                                }
                            }
                    val dose =
                        if (planned == null || planned <= 0) 0.25 else min(1.0, completed / planned)
                    val over = if (planned != null && sets.size > planned * 1.1) 1.3 else 1.0
                    e.transfers.forEach { (q, c) -> s[q] = min(1.0, (s[q] ?: 0.0) + c / 5 * dose) }
                    e.fatigue.forEach { (q, c) ->
                        f[q] = min(2.0, (f[q] ?: 0.0) + c / 5 * dose * over)
                    }
                    if (dose >= 0.5) direct += e.direct
                }
        } else {
            val p = pack.sports.find { it.id == a.sport } ?: return Contribution(s, f, direct)
            val verdict = ActiveDuration.verdict(a)
            val duration = ActiveDuration.admissibleSeconds(a) ?: 0L
            val time = min(1.0, duration / 3600.0)
            val intensity = when {
                a.rpe == null -> 0.25
                a.rpe!! < 4 -> 0.25
                a.rpe!! < 7 -> 0.5
                else -> 0.75
            }
            // Sport 52 : une durée rejetée n'est pas une preuve d'absence d'effort.
            // Seul un ressenti déclaré et un temps écoulé documenté permettent le repli borné.
            val rpe = a.rpe?.takeIf { it.isFinite() && it in 0.0..10.0 }
            val dose = if (verdict.admissibility == ActiveDuration.Admissibility.REJECTED && (a.duration ?: 0) > 0) {
                if (rpe != null) min(0.25, 0.25 * (rpe / 4.0).coerceIn(0.0, 1.0)) else 0.0
            } else time * intensity
            p.qualities.forEach { (q, c) -> s[q] = c / 5 * dose }
            p.fatigue.forEach { (q, c) -> f[q] = c / 5 * dose }
            if (dose >= 0.5) direct += p.direct
        }
        return Contribution(s, f, direct)
    }

    fun replay(i: Input): Map<String, QualityState> {
        val now = clock.millis()
        val states = qdefs.mapValues { QualityState(it.key) }.toMutableMap()
        data class Tick(
            val at: Long,
            val id: String,
            val a: Activity? = null,
            val d: Decision? = null,
        )
        val ticks =
            (i.activities.filter(::admittedActivity).distinctBy { it.id }
                // A future-only result carries no current tick, including no rounding-only decay step.
                .filterNot { a -> a.sets.isNotEmpty() && a.sets.all { it.at > now } }
                .map { Tick(it.at, it.id, a = it) } +
                    i.decisions.filter { it.applied }.map { Tick(it.at, it.id, d = it) })
                .filter { it.at <= now }
                .sortedWith(compareBy<Tick> { it.at }.thenBy { it.id })
        var previous = ticks.firstOrNull()?.at ?: now
        fun decay(to: Long) {
            val dt = (to - previous).coerceAtLeast(0) / day
            states.keys.toList().forEach { id ->
                val old = states.getValue(id)
                val q = qdefs.getValue(id)
                states[id] =
                    old.copy(
                        coverage = old.coverage * 2.0.pow(-dt / q.hc),
                        fatigue = old.fatigue * 2.0.pow(-dt / q.hf),
                    )
            }
            previous = to
        }
        ticks.forEach { tick ->
            decay(tick.at)
            tick.d?.missed?.forEach { id ->
                states[id]?.let { states[id] = it.copy(opportunities = it.opportunities + 1) }
            }
            tick.a?.let { a ->
                val c = contributionAt(a, now)
                c.stimulus.forEach { (id, dose) ->
                    val old = states[id] ?: return@forEach
                    val d = dose.coerceIn(0.0, 1.0)
                    val f = c.fatigue[id] ?: 0.0
                    states[id] =
                        old.copy(
                            coverage =
                                min(
                                    pack.policy.capCoverage,
                                    old.coverage + d * (1 - old.coverage / pack.policy.capCoverage),
                                ),
                            fatigue = min(pack.policy.capFatigue, old.fatigue + f),
                            last = if (d >= 0.5) a.at else old.last,
                            directAt = if (d >= 0.5 && id in c.direct) a.at else old.directAt,
                            hardAt = if (f >= 0.75) a.at else old.hardAt,
                            opportunities =
                                if (
                                    d >= 0.5 &&
                                        (id in c.direct ||
                                            id !in setOf("run", "pull", "push", "ruck"))
                                )
                                    0
                                else old.opportunities,
                        )
                }
            }
        }
        decay(now)
        states.keys.toList().forEach { id ->
            val q = states.getValue(id)
            val p = qdefs.getValue(id)
            val active =
                i.goals.filter {
                    it.quality == id && it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
                }
            val priority = active.maxOfOrNull { it.priority }?.coerceIn(0.5, 1.5) ?: 1.0
            val ratio = q.last?.let { (now - it) / day / p.softDays }
            val bonus =
                when {
                    ratio == null || ratio <= 0.6 -> 0.0
                    ratio <= 1 -> (ratio - 0.6) / 0.4 * 0.25
                    ratio <= 1.5 -> 0.25 + (ratio - 1) * 1.1
                    else -> 0.8
                }
            val specific =
                if (
                    active.isNotEmpty() &&
                        id in setOf("run", "pull", "push", "ruck") &&
                        q.last != null &&
                        (q.directAt == null || (now - q.directAt!!) / day > p.softDays * 1.5)
                )
                    0.8
                else 0.0
            val deadline =
                if (
                    active.any { it.deadline?.let { d -> d >= now && d - now <= 21 * day } == true }
                )
                    0.5
                else 0.0
            states[id] =
                q.copy(
                    urgency =
                        priority * (1 - min(q.coverage, 1.0)) + max(bonus, specific) + deadline
                )
        }
        return states
    }

    fun stepSafetyErrors(
        s: Step,
        i: Input,
        calibration: Boolean,
        state: Map<String, QualityState> = replay(i),
    ): List<String> = stepSafetyCauses(s, i, calibration, state).map { it.engineText }.distinct()

    fun stepSafetyCauses(
        s: Step,
        i: Input,
        calibration: Boolean,
        state: Map<String, QualityState> = replay(i),
    ): List<BatteryCause> {
        val now = clock.millis()
        val pain =
            i.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (pain.any { it.redFlag }) {
            val flagged = pain.filter { it.redFlag }
            return listOf(
                BatteryCause(
                    BatteryCauseCode.RED_FLAG,
                    "Effort interrompu : signal d’alerte actif.",
                    BatteryCauseFacts(painIds = flagged.map { it.id }),
                )
            )
        }
        val e = ex[s.exercise] ?: return listOf(
            BatteryCause(BatteryCauseCode.TECHNICAL_SHEET_MISSING, "Fiche technique absente")
        )
        val causes = mutableListOf<BatteryCause>()
        pain.forEach { r ->
            val rule = when {
                "zone" in r.rules && BodyLocation.affects(r.zone, e.zones) -> "zone"
                "no_run" in r.rules && e.type == "run" -> "no_run"
                "no_impact" in r.rules && e.impact -> "no_impact"
                "no_heavy" in r.rules && s.hard -> "no_heavy"
                "no_overhead" in r.rules && e.overhead -> "no_overhead"
                else -> null
            }
            if (rule != null)
                causes += BatteryCause(
                    BatteryCauseCode.ACTIVE_RESTRICTION,
                    "Restriction active : ${BodyLocation.zones[r.zone] ?: r.zone}",
                    BatteryCauseFacts(painIds = listOf(r.id), painZone = r.zone, painSide = r.side, restrictionRule = rule),
                )
        }
        if (
            s.hard &&
                !calibration &&
                i.activities.none { a ->
                    admittedActivity(a) && a.at <= now &&
                        now - a.at < 28 * day &&
                        a.sets.any { r ->
                            r.exercise == s.exercise &&
                                r.block == Block.MAIN &&
                                r.at <= now &&
                                r.context !in setOf("pain", "light", "illness") &&
                                r.techniqueOk != false
                        }
                }
        )
            causes += BatteryCause(
                BatteryCauseCode.SPECIFIC_REFERENCE_MISSING,
                "Référence spécifique à construire : ${e.fr}",
            )
        if (s.hard)
            e.transfers.keys.forEach { id ->
                val q = state[id]
                val def = qdefs[id]
                if (
                    q != null &&
                        def != null &&
                        (q.fatigue >= pack.policy.maxFatigue ||
                            q.hardAt?.let { now - it < def.hardHours * 3600000 } == true)
                )
                    causes += BatteryCause(
                        BatteryCauseCode.FATIGUE_OR_SPACING,
                        "Espacement ou fatigue : ${def.name}",
                        BatteryCauseFacts(
                            qualityId = def.id,
                            qualityIds = listOf(def.id),
                            recoveryHours = def.hardHours,
                            fatigue = q.fatigue,
                            hardAt = q.hardAt,
                        ),
                    )
            }
        if (s.hard) {
            val due = i.goals.filter { g ->
                g.status == GoalStatus.ACTIVE &&
                    g.quality in e.transfers &&
                    g.deadline?.let { it >= now && it - now <= 3 * day } == true
            }
            if (due.isNotEmpty())
                causes += BatteryCause(
                    BatteryCauseCode.DEADLINE_FRESHNESS,
                    "Échéance proche : préserver la fraîcheur",
                    BatteryCauseFacts(
                        goalIds = due.map { it.id },
                        deadlineAt = due.mapNotNull { it.deadline }.minOrNull(),
                        qualityIds = due.mapNotNull { it.quality }.distinct(),
                    ),
                )
        }
        return causes.uniqueTexts()
    }

    fun recommend(i: Input, preserveRunPrescriptions: Boolean = false): Recommendation {
        val state = replay(i)
        val now = clock.millis()
        val observed = i.copy(activities = i.activities.filter(::admittedActivity))
        val pain =
            i.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (i.live)
            return Recommendation(
                state,
                emptyList(),
                emptyMap(),
                "La séance en cours est conservée.",
            )
        if (i.declined)
            return Recommendation(
                state,
                emptyList(),
                emptyMap(),
                "Repos choisi. Aucune séance à rattraper.",
            )
        if (pain.any { it.redFlag })
            return Recommendation(
                state,
                emptyList(),
                emptyMap(),
                "Interrompre l’effort et demander une évaluation médicale. En urgence : 15 ou 112.",
            )
        val excluded = linkedMapOf<String, List<String>>()
        val planning = PrescriptionPlanning(pack, now)
        val recent =
            i.sessions
                .filter { it.finished?.let { end -> end <= now } == true }
                .sortedWith(compareByDescending<Session> { it.started }.thenBy { it.id })
                .mapNotNull { session ->
                    observed.activities
                        .find {
                            it.id == session.id &&
                                it.at <= now &&
                                it.sets.any { r -> r.block == Block.MAIN }
                        }
                        ?.let { planning.repeat(session, it) }
                }
                .take(3)
        val plans =
            (pack.templates + recent)
                .distinctBy { it.id }
                .mapNotNull { t ->
                    val errors = mutableListOf<String>()
                    if (i.settings.availability[t.sport]?.let { it != "active" } == true)
                        errors += "Discipline indisponible"
                    if (
                        observed.activities.none { a ->
                            a.at <= now && a.sets.any { it.block == Block.MAIN && it.at <= now }
                        } && !t.calibration
                    )
                        errors += "Références actuelles à construire"
                    val steps =
                        t.steps.map { s ->
                            if (ex[s.exercise]?.type == "run" && !preserveRunPrescriptions) {
                                val pace = i.settings.easyPace
                                val off =
                                    when (s.block) {
                                        Block.WARMUP -> 45
                                        Block.COOLDOWN -> 90
                                        else -> 0
                                    }
                                s.copy(paceLow = pace?.plus(off), paceHigh = pace?.plus(off + 20))
                            } else s
                        }
                    val preparation = planning.prepare(t.copy(steps = steps), observed)
                    errors += preparation.errors
                    val p = preparation.plan
                    p.steps.forEach { s -> errors += stepSafetyErrors(s, i, t.calibration, state) }
                    errors += Validator(pack).errors(p, i.equipment)
                    if (errors.isNotEmpty()) {
                        excluded[p.id] = errors.distinct()
                        null
                    } else p
                }
        fun keys(p: Plan) =
            p.steps
                .filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
                .flatMap { ex[it.exercise]?.transfers?.keys ?: emptySet() }
                .toSet()
        val hasReference =
            observed.activities.any {
                it.at <= now && it.sets.any { r -> r.block == Block.MAIN && r.at <= now }
            }
        val ranked =
            plans
                .sortedWith(
                    compareByDescending<Plan> { p ->
                            keys(p).count {
                                state[it]?.let { q ->
                                    q.opportunities >= pack.policy.antiStarvation &&
                                        q.urgency >= pack.policy.urgent
                                } == true
                            }
                        }
                        .thenByDescending { p ->
                            keys(p)
                                .map { id ->
                                    val q = state[id]!!
                                    q.urgency - q.fatigue
                                }
                                .average()
                                .let { if (it.isNaN()) 0.0 else it } -
                                (if (p.calibration && hasReference) 0.15 else 0.0)
                        }
                        .thenBy { it.id }
                )
                .map { p ->
                    p.copy(
                        engine = Versions.ENGINE,
                        parameters = pack.policy.version,
                        pack = pack.version,
                        reasons =
                            p.reasons +
                                keys(p)
                                    .sortedByDescending { state[it]!!.urgency }
                                    .take(3)
                                    .map { id ->
                                        qdefs[id]!!.name +
                                            if (state[id]!!.last == null)
                                                " : référence à construire"
                                            else if (state[id]!!.urgency >= 1)
                                                " : besoin prioritaire"
                                            else " : entretien compatible"
                                    },
                    )
                }
        return Recommendation(
            state,
            ranked,
            excluded,
            if (ranked.isEmpty())
                "Aucune prescription compatible. Compléter les références ou enregistrer librement une activité."
            else "Prochaine séance compatible",
        )
    }
}

class Validator(private val pack: Pack) {
    fun errors(p: Plan, equipment: List<Equipment>): List<String> {
        val errors = mutableListOf<String>()
        if (!SpecificWarmup.validLinks(p.steps))
            errors += "Préparation spécifique mal liée à son exercice"
        val ids = p.steps.map { it.id }
        if (ids.size != ids.toSet().size) errors += "Étapes dupliquées"
        for (b in listOf(Block.WARMUP, Block.MAIN, Block.COOLDOWN)) if (
            p.steps.none { it.block == b }
        )
            errors += "Bloc obligatoire absent : $b"
        p.steps.forEachIndexed { index, s ->
            errors += stepErrors(s, equipment)
            if (!ids.take(index).containsAll(s.dependsOn)) errors += "Dépendance non respectée"
        }
        return errors.distinct()
    }

    fun stepErrors(s: Step, equipment: List<Equipment>): List<String> {
        val errors = mutableListOf<String>()
        val e = pack.exercises.find { it.id == s.exercise }
        if (e == null) errors += "Fiche technique absente"
        if (s.sets < 1 || s.rest < 0 || s.instruction.isBlank() || s.purpose.isBlank())
            errors += "Prescription incomplète"
        if (!AdjustmentValidation.valid(s)) errors += "Adaptation de prescription invalide"
        val doses = listOfNotNull(s.reps?.toDouble(), s.seconds?.toDouble(), s.distanceM)
        if (doses.isEmpty() || doses.any { !it.isFinite() || it <= 0 })
            errors += "Dose absente ou invalide"
        if (
            !s.load.valid() ||
                (s.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.EQUIPMENT_UNKNOWN) && equipment.none { it.allows(s.load) }) ||
                (s.load.kind == LoadKind.EQUIPMENT_UNKNOWN && equipment.none { it.id == s.load.equipment && it.confirmed })
        )
            errors += "Charge inconnue ou indisponible"
        if (e != null && e.equipment.any { id -> equipment.none { it.id == id && it.confirmed } })
            errors += "Matériel non confirmé"
        if (
            e?.type == "run" &&
                (s.paceLow == null ||
                    s.paceHigh == null ||
                    s.paceLow!! <= 0 ||
                    s.paceHigh!! < s.paceLow!!)
        )
            errors += "Allure manquante"
        if (e?.unilateral == true && !s.perSide) errors += "Quantité par côté manquante"
        return errors.distinct()
    }
}
