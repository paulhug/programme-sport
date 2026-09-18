package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.min

/** Deterministic, read-only suggestions. No inference of a load from another exercise. */
class LiveSuggestions(private val pack: Pack, private val now: Long) {
    private val blocks = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    fun propose(
        input: Input,
        session: Session,
        kind: PlanEditKind,
        exerciseId: String,
        targetId: String? = null,
        block: Block = Block.MAIN,
    ): LiveSuggestion {
        fun unavailable(message: String) = LiveSuggestion(explanation = listOf(message))
        if (kind !in setOf(PlanEditKind.ADD, PlanEditKind.REPLACE) || session.finished != null)
            return unavailable(
                "Les valeurs sont proposées pour un ajout ou un remplacement en cours de séance."
            )
        val e =
            pack.exercises.find { it.id == exerciseId }
                ?: return unavailable("Choisissez un exercice de la bibliothèque.")
        val target = session.plan.steps.find { it.id == targetId }
        if (
            kind == PlanEditKind.REPLACE &&
                (target == null ||
                    target.block !in blocks ||
                    target.id in session.done + session.skipped)
        )
            return unavailable("Choisissez une étape de travail encore à effectuer.")
        val desiredBlock = if (kind == PlanEditKind.REPLACE) target!!.block else block
        if (desiredBlock !in blocks)
            return unavailable("Choisissez un bloc de travail, tronc ou mobilité.")
        if (
            session.plan.steps.any {
                it.block == Block.COOLDOWN &&
                    (it.id in session.done || session.actual.any { r -> r.step == it.id })
            }
        )
            return unavailable(
                "Le retour au calme a commencé : terminez cette séance avant d’ajouter du travail."
            )
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val fatigueInput =
            if (session.actual.isEmpty()) input
            else
                input.copy(
                    activities =
                        input.activities.filterNot { it.id == session.id } +
                            SessionReducer.activity(session.copy(finished = now), "UTC")
                )
        val state = engine.replay(fatigueInput)
        if (e.transfers.keys.any { (state[it]?.fatigue ?: 0.0) >= pack.policy.maxFatigue })
            return unavailable(
                "Fatigue estimée élevée sur les qualités de ce mouvement : aucune dose supplémentaire proposée."
            )
        val difficult =
            session.actual.filter { r ->
                val previous = pack.exercises.find { it.id == r.exercise }
                r.block in blocks &&
                    previous?.zones.orEmpty().intersect(e.zones).isNotEmpty() &&
                    (r.techniqueOk == false ||
                        r.context in setOf("pain", "illness") ||
                        r.rir?.let { it <= 1 } == true ||
                        r.rpe?.let { it >= 9 } == true)
            }
        if (difficult.isNotEmpty())
            return unavailable(
                "Une série sur ces zones signale une technique dégradée, une douleur ou un effort très proche de la limite. Réévaluez la suite avant de fixer une nouvelle dose."
            )

        val notes = mutableListOf<String>()
        val missing = mutableListOf<String>()
        val history =
            ExerciseProgress.exposures(
                input.activities.filterNot { it.id == session.id },
                e.id,
                now,
            )
        val latest = history.lastOrNull()
        val known = latest?.takeIf {
            now - it.at < 28L * 86400000 && WorkReference.issues(it).isEmpty()
        }
        val current = target?.takeIf { kind == PlanEditKind.REPLACE && it.exercise == e.id }
        var basis: String
        var sources: List<String>
        var referenceSets: Int
        var base: Step
        var knownLoad = true
        when {
            current != null -> {
                base = current
                basis = "current-plan"
                sources = listOf(session.id, current.id)
                referenceSets =
                    session.plannedReference?.get(e.id)
                        ?: session.plan.steps
                            .filter { it.exercise == e.id && it.block in blocks }
                            .sumOf { it.sets }
                notes +=
                    "Prescription de l’exercice déjà prévu dans cette séance ; seules les séries restantes sont proposées."
            }
            known?.target != null -> {
                base = known.target
                basis = "recorded-reference"
                sources = listOf(known.activity)
                val prepared =
                    PrescriptionPlanning(pack, now)
                        .prepare(
                            Plan(
                                "live-reference",
                                "Référence du mouvement",
                                session.plan.sport,
                                listOf(base.copy(block = Block.MAIN, suggestion = null)),
                                calibration = true,
                            ),
                            input,
                        )
                base = prepared.plan.steps.single()
                referenceSets = base.sets
                notes +=
                    "Repère du ${Instant.ofEpochMilli(known.at).atZone(ZoneOffset.UTC).toLocalDate()} : même exercice, matériel, technique et marge renseignés."
                notes += prepared.plan.reasons
                notes += "Charge du repère conservée ; aucune hausse automatique pendant la séance."
            }
            else -> {
                if (latest != null)
                    notes +=
                        "Le dernier résultat de cet exercice ne fournit pas un repère actuel complet ; ses valeurs ne sont pas reprises comme capacité du jour."
                val template =
                    pack.templates
                        .filter { it.calibration }
                        .flatMap { p ->
                            p.steps
                                .filter { it.exercise == e.id && it.block in blocks }
                                .map { p.id to it }
                        }
                        .firstOrNull()
                if (template != null) {
                    base = template.second
                    basis = "embedded-protocol"
                    sources = listOf(pack.version, template.first, base.id)
                    notes +=
                        "Dose de prise de repères issue du modèle embarqué « ${pack.templates.first { it.id == template.first }.name} » ; elle reste à confirmer aujourd’hui."
                } else if (e.id in CalibrationPlanning(pack).exerciseIds) {
                    base =
                        Step(
                            "reference-protocol",
                            e.id,
                            desiredBlock,
                            2,
                            reps = 6,
                            rest = 90,
                            tempo = "2 / 1 / 2",
                            rir = 4,
                            instruction = e.technique.execution,
                            purpose = CalibrationPlanning.REASON,
                        )
                    basis = "calibration-protocol"
                    sources = listOf("calibration-2x6-rir4", pack.version)
                    notes +=
                        "Valeurs du parcours de prise de repères de ce mouvement : 2 séries de 6 répétitions, marge 4, repos 90 s. Ce sont des cibles de repérage, pas une performance supposée."
                } else
                    return LiveSuggestion(
                        explanation =
                            notes +
                                "Aucun repère complet ni protocole de dose disponible pour ce mouvement. Une dose automatique ne serait pas suffisamment étayée ; choisissez un exercice disposant de repères ou renseignez une proposition manuelle."
                    )
                referenceSets = base.sets
                knownLoad =
                    e.equipment.none { id ->
                        pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT }
                    }
                if (!knownLoad)
                    missing +=
                        "Choisissez une charge facile à contrôler sur votre matériel confirmé ; aucune charge n’est déduite d’un autre mouvement."
            }
        }
        if (base.perSide != e.unilateral)
            return unavailable(
                "Le repère ne précise pas correctement la dose par côté : vérifiez ce mouvement avant de le réutiliser."
            )
        val counts = session.actual.filter { it.block in blocks }.groupingBy { it.step }.eachCount()
        val allocated =
            session.actual.count { it.exercise == e.id && it.block in blocks } +
                session.plan.steps
                    .filter {
                        it.exercise == e.id &&
                            it.block in blocks &&
                            it.id !in session.done + session.skipped &&
                            !(kind == PlanEditKind.REPLACE && it.id == targetId)
                    }
                    .sumOf { (it.sets - (counts[it.id] ?: 0)).coerceAtLeast(0) }
        val available = referenceSets - allocated
        val remaining =
            target?.let { (it.sets - (counts[it.id] ?: 0)).coerceAtLeast(0) } ?: base.sets
        val sets =
            min(
                base.sets,
                min(available, if (kind == PlanEditKind.REPLACE) remaining else base.sets),
            )
        if (sets <= 0)
            return LiveSuggestion(
                explanation =
                    notes +
                        "La dose de référence de cet exercice est déjà réalisée ou prévue dans cette séance. Aucun volume supplémentaire n’est proposé ; vous pouvez réordonner ou remplacer une étape existante."
            )
        if (sets != base.sets)
            notes +=
                "Séries proposées : $sets au lieu de ${base.sets}, compte tenu du travail déjà effectué ou prévu et du remplacement demandé."
        var rest = base.rest
        if (kind == PlanEditKind.REPLACE && target != null && rest < target.rest) {
            rest = target.rest
            notes +=
                "Repos conservé à ${rest} s pour ne pas raccourcir la récupération prévue lors du remplacement."
        }
        val sourceExercise = target?.let { t -> pack.exercises.find { it.id == t.exercise } }
        if (kind == PlanEditKind.REPLACE && sourceExercise != null && sourceExercise.id != e.id) {
            val shared = sourceExercise.transfers.keys.intersect(e.transfers.keys)
            val names = shared.mapNotNull { id -> pack.qualities.find { it.id == id }?.name }
            notes +=
                if (names.isEmpty())
                    "Ce remplacement change les qualités travaillées ; il n’est pas équivalent à l’exercice initial."
                else
                    "Qualités communes : ${names.joinToString()}. Le nombre de séries ne représente pas une équivalence entre les deux mouvements."
        }
        if (kind == PlanEditKind.ADD)
            notes +=
                "Ajout de $sets série(s), en plus du programme restant. Aucun travail effectué n’est créé par cette proposition."
        val goalNames =
            input.goals
                .filter { it.status == GoalStatus.ACTIVE && it.quality in e.transfers }
                .map { it.name }
                .distinct()
        if (goalNames.isNotEmpty()) notes += "Objectifs concernés : ${goalNames.joinToString()}."
        val low = if (e.type == "run") base.paceLow ?: input.settings.easyPace else null
        val high = if (e.type == "run") base.paceHigh ?: low else null
        if (e.type == "run" && low == null)
            missing += "Renseignez votre allure facile en minutes/km ; elle est inconnue."
        if (e.type == "run" && base.paceLow == null && low != null)
            notes +=
                "Allure facile déclarée dans vos préférences ; aucune vitesse calculée à partir d’un ancien record."
        var load = if (knownLoad) base.load else null
        if (
            load != null &&
                load.kind != LoadKind.BODYWEIGHT &&
                input.equipment.none { it.allows(load!!) }
        ) {
            load = null
            missing +=
                "La charge du repère n’est pas confirmée sur le matériel disponible ; choisissez-la explicitement."
        }
        val equipmentMissing =
            e.equipment.filter { id -> input.equipment.none { it.id == id && it.confirmed } }
        if (equipmentMissing.isNotEmpty())
            missing += "Matériel à confirmer dans Exercices → Matériel."
        val candidate =
            base.copy(
                id = "suggested-live-step",
                exercise = e.id,
                block = desiredBlock,
                sets = sets,
                rest = rest,
                paceLow = low,
                paceHigh = high,
                adjustment = null,
                suggestion = null,
                instruction = e.technique.execution,
                dependsOn = if (kind == PlanEditKind.REPLACE) target!!.dependsOn else emptySet(),
                hard = LiveSessionEditing.demanding(e, base.rir, low, input.settings.easyPace),
            )
        val safety = engine.stepSafetyErrors(candidate, input, session.plan.calibration, state)
        if (safety.isNotEmpty()) return LiveSuggestion(explanation = notes + safety.distinct())
        val values =
            SuggestedValues(
                sets,
                candidate.reps,
                candidate.seconds,
                candidate.distanceM,
                load,
                rest,
                candidate.tempo,
                candidate.rir,
                low,
                high,
            )
        if (missing.isEmpty()) {
            val proposed = candidate.copy(load = requireNotNull(load))
            try {
                LiveSessionEditing.review(
                    pack,
                    input,
                    session,
                    PlanEdit(kind, if (kind == PlanEditKind.REPLACE) targetId else null, proposed),
                    now,
                )
            } catch (error: IllegalArgumentException) {
                return LiveSuggestion(
                    explanation = notes + (error.message ?: "Proposition à réévaluer.")
                )
            }
        }
        return LiveSuggestion(
            SuggestionTrace(now, e.id, basis, sources, values, notes),
            notes,
            missing.distinct(),
        )
    }
}

object SuggestionValidation {
    fun valid(step: Step): Boolean {
        val t = step.suggestion ?: return true
        val v = t.proposed
        val low = v.paceLow
        val high = v.paceHigh
        val doses = listOfNotNull(v.reps?.toDouble(), v.seconds?.toDouble(), v.distanceM)
        return t.at >= 0 &&
            t.exercise == step.exercise &&
            t.engine.isNotBlank() &&
            t.basis in
                setOf(
                    "current-plan",
                    "recorded-reference",
                    "embedded-protocol",
                    "calibration-protocol",
                ) &&
            t.sources.isNotEmpty() &&
            t.sources.all { it.isNotBlank() } &&
            t.reasons.isNotEmpty() &&
            v.sets in 1..20 &&
            doses.size == 1 &&
            doses.all { it.isFinite() && it > 0 } &&
            v.load?.valid() != false &&
            TempoInput.valid(v.tempo) &&
            v.rest in 0..86400 &&
            (v.rir == null || v.rir in 0..10) &&
            ((low == null && high == null) ||
                (low != null && low > 0 && high != null && high >= low))
    }
}
