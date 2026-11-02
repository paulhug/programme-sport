package com.programmesport

import com.programmesport.SportReasons.Action
import com.programmesport.SportReasons.Alternative
import com.programmesport.SportReasons.Code
import com.programmesport.SportReasons.Facts
import com.programmesport.SportReasons.Reason
import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.Intent
import com.programmesport.StepPrescriptions.LoadBasis
import com.programmesport.StepPrescriptions.PaceBasis
import com.programmesport.StepPrescriptions.Role
import com.programmesport.StepPrescriptions.WorkType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Séances hybrides (qualité `hybrid`, sport `hyrox` du catalogue) pour un objectif actif dont la
 * qualité est couverte par ce sport — le format du cross-training hybride : une course courte,
 * puis des stations de force en alternance, puis une course de retour. Modèle calqué sur
 * [RunningPrograms] : mêmes garde-fous, même honnêteté.
 *
 * Règles de vérité (contrats TRAINING-2027 §2, PROGRAMS-2027) :
 * - l'allure de course vient de l'`easyPace` déclaré (aucune extrapolation d'un test d'une
 *   autre distance) ; sans allure, la séance est **refusée** avec la raison, jamais inventée ;
 * - chaque station porte une charge **avec sa convention** (`Load.label()` : « 2 × 12 kg
 *   (12 kg/main) », « poids du corps », « 16 kg affichés sur la machine ») — le moteur ne
 *   présélectionne une charge que depuis un matériel confirmé portant une valeur unique
 *   exploitable, sinon poids du corps ou refus ;
 * - les stations difficiles (`hard`) exigent une référence d'exercice datée (même règle que
 *   `Engine.stepSafetyErrors`) ; à défaut, stations faciles (RIR ≥ 4) ou refus ;
 * - échauffement, mobilité et retour au calme détaillés ; aucune séance à rattraper ; une
 *   reprise après interruption plafonne le volume via [CoachRecovery] ;
 * - les restrictions actives (douleur, red flag, `no_run`/`no_impact`) bloquent, comme partout.
 *
 * Pur : aucune horloge interne (l'instant est reçu), aucun réseau, aucun journal écrit.
 */
object HyroxPrograms {
    private const val DAY = 86_400_000L

    /** Stations candidates : (exercice, charge par défaut si le catalogue la fixe, zones évitées si douleur). */
    data class Station(
        val exercise: String,
        val bodyweight: Boolean,
        val equipmentId: String? = null,
        val load: Load? = null,
        val fixedLoad: Boolean = false,
    )

    /** Stations au poids du corps, toujours prescriptibles (pas de matériel, pas de référence de charge). */
    private val bodyweightStations = listOf(
        Station("burpee", bodyweight = true),
        Station("reverse_lunge", bodyweight = true),
        Station("pushup", bodyweight = true),
        Station("step_up", bodyweight = true, equipmentId = "box"),
    )

    /** Stations chargées : la charge ne vient QUE d'un matériel confirmé à valeur unique. */
    private val loadedStations = listOf(
        Station("wall_ball", bodyweight = false, equipmentId = "wallball"),
        Station("kb_swing", bodyweight = false, equipmentId = "kettlebell"),
        Station("farmer", bodyweight = false, equipmentId = "dumbbells"),
        Station("sled_push", bodyweight = false, equipmentId = "sled"),
    )

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val blockers: List<String>,
        val notes: List<String>,
    )

    /** CW-ENGINES-002 — le même rapport, ses causes typées (une par chaîne, même ordre) et les intentions par étape. */
    data class Explained(
        val report: Report,
        val refusals: List<Reason>,
        val notices: List<Reason>,
        val intents: Map<String, Intent>,
        /** Objectif retenu et pourquoi il ouvre (ou non) le format hybride. */
        val eligibility: Eligibility,
    ) {
        val prescriptions: List<StepPrescriptions.Prescription>
            get() = report.plan?.let { StepPrescriptions.of(it, intents) }.orEmpty()
    }

    /**
     * CW-ENGINES-002 (CV-MOTEURS-1 §5) — quand une séance hybride à la demande est-elle possible ?
     * Règle EXISTANTE, exposée telle quelle : il faut un objectif ACTIF dont la qualité est
     * transférée par le sport `hyrox` du pack (qualités > 0 : aujourd'hui `hybrid`, `aerobic`,
     * `legs`), ou l'objectif explicitement demandé s'il est actif. Un objectif de qualité
     * `hybrid` n'est donc PAS le seul à ouvrir le format : [hybridGoal] le dit.
     */
    data class Eligibility(
        val eligible: Boolean,
        val goalId: String?,
        val goalQuality: String?,
        /** `true` seulement si l'objectif retenu est de qualité `hybrid` (un objectif HYROX proprement dit). */
        val hybridGoal: Boolean,
        /** Qualités transférées par le sport `hyrox` du pack (vide si le pack n'a pas ce sport). */
        val qualitiesOpeningFormat: Set<String>,
        val requestedGoalId: String?,
    )

    private fun selectGoal(pack: Pack, input: Input, goalId: String?): Goal? {
        val sport = pack.sports.firstOrNull { it.id == "hyrox" }
        return when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { Coach.active(it) && it.quality != null && ((sport?.qualities?.get(it.quality) ?: 0.0) > 0.0) }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
    }

    fun eligibility(pack: Pack, input: Input, goalId: String? = null): Eligibility {
        val sport = pack.sports.firstOrNull { it.id == "hyrox" }
        val goal = selectGoal(pack, input, goalId)
        return Eligibility(
            eligible = sport != null && goal != null,
            goalId = goal?.id,
            goalQuality = goal?.quality,
            hybridGoal = goal?.quality == "hybrid",
            qualitiesOpeningFormat = sport?.qualities?.filterValues { it > 0.0 }?.keys.orEmpty(),
            requestedGoalId = goalId,
        )
    }

    /**
     * Construit la séance hybride pour l'objectif actif de qualité `hybrid` (ou null pour le
     * premier objectif actif dont la qualité est transférée par le sport `hyrox`).
     */
    @JvmOverloads
    fun build(
        pack: Pack,
        input: Input,
        now: Long,
        goalId: String? = null,
        sequence: List<String>? = null,
    ): Report = explain(pack, input, now, goalId, sequence).report

    /** [build] avec ses causes typées et les intentions par étape : mêmes décisions, mêmes chaînes. */
    @JvmOverloads
    fun explain(
        pack: Pack,
        input: Input,
        now: Long,
        goalId: String? = null,
        sequence: List<String>? = null,
    ): Explained {
        val E = SportReasons.Engine.HYROX_PROGRAMS
        fun reason(code: Code, text: String, facts: Facts = Facts(), alt: Alternative? = null) = Reason(E, code, text, facts, alt)
        val eligibility = eligibility(pack, input, goalId)
        fun done(goal: Goal?, plan: Plan?, b: List<Reason>, n: List<Reason>, intents: Map<String, Intent> = emptyMap()) =
            Explained(Report(goal, plan, b.map { it.legacyText }, n.map { it.legacyText }), b, n, if (plan == null) emptyMap() else intents, eligibility)

        val sport = pack.sports.firstOrNull { it.id == "hyrox" }
        val goal = selectGoal(pack, input, goalId)
        val blockers = SportReasons.Trace()
        if (sport == null || goal == null) {
            blockers.add(reason(Code.HYROX_GOAL_REQUIRED, "Définis un objectif actif de qualité hybride (course + force alternées).",
                Facts(sport = "hyrox", goalIds = listOfNotNull(goalId)), Alternative(Action.CREATE_HYROX_GOAL)))
            return done(goal, null, blockers.reasons.toList(), emptyList())
        }
        val gf = listOf(goal.id)
        if (input.settings.availability["hyrox"]?.let { it != "active" } == true)
            blockers.add(reason(Code.DISCIPLINE_PAUSED, "Le cross-training hybride est en pause ou indisponible dans tes préférences.",
                Facts(sport = "hyrox", goalIds = gf), Alternative(Action.REACTIVATE_DISCIPLINE, sport = "hyrox")))
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers.add(reason(Code.DISCIPLINE_PAUSED, "La course est en pause ou indisponible : le format hybride alterne course et force.",
                Facts(sport = "run", goalIds = gf), Alternative(Action.REACTIVATE_DISCIPLINE, sport = "run")))
        if (input.live) blockers.add(reason(Code.SESSION_ALREADY_ACTIVE, "Termine ou interromps explicitement la s\u00e9ance en cours avant d\u2019en pr\u00e9parer une autre.",
            alt = Alternative(Action.RESUME_OR_STOP_SESSION)))
        val easy = input.settings.easyPace
        if (easy == null) blockers.add(reason(Code.EASY_PACE_MISSING, "Renseigne une allure facile actuelle dans Paramètres → Préférences et disponibilités : l\u2019alternance course-force part de l\u2019endurance.",
            Facts(sport = "hyrox", goalIds = gf), Alternative(Action.SET_EASY_PACE)))
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers.add(reason(Code.RED_FLAG_PAIN, "Un signal d\u2019alerte actif interdit toute proposition d\u2019effort.",
            Facts(painIds = activePain.filter { it.redFlag }.map { it.id }), Alternative(Action.CONSULT_PROFESSIONAL)))
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers.add(reason(Code.RESTRICTION_NO_RUN_OR_IMPACT, "Une restriction active concerne la course ou les impacts : le format hybride alterné n\u2019est pas proposable tel quel.",
                Facts(sport = "hyrox", painIds = activePain.filter { "no_run" in it.rules || "no_impact" in it.rules }.map { it.id })))
        if (blockers.isNotEmpty()) return done(goal, null, blockers.distinct(), emptyList())

        val recovery = CoachRecovery.review(pack, input, goal, now)
        val returnPercent = recovery.volumePercent ?: 100
        val recoveryFacts = Facts(goalIds = gf, percent = recovery.volumePercent, gapDays = recovery.gapDays, recoveryStage = recovery.stage)
        if (recovery.blocksHardWork && returnPercent < 100)
            blockers.add(reason(Code.RECOVERY_REDUCES_HYBRID, "${recovery.stage} : s\u00e9ance hybride réduite, sans station difficile ni sprint.", recoveryFacts))
        if (recovery.blocksHardWork && returnPercent < 70)
            return done(goal, null, blockers.distinct(), listOf(reason(Code.RECOVERY_EXPLANATION, recovery.explanation, recoveryFacts)))

        // Stations : au poids du corps d'abord ; chargées seulement si le matériel est confirmé
        // avec une valeur unique exploitable (une plage non confirmée n'est pas une charge).
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val validator = Validator(pack)
        val stations = mutableListOf<Step>()
        val notes = SportReasons.Trace()
        val stationBasis = mutableMapOf<String, LoadBasis>()
        notes.add(reason(Code.HYBRID_FORMAT, "Format hybride : course et stations de force altern\u00e9es, comme l\u2019épreuve ; les distances, charges et standards officiels ne sont PAS extrapolés ici.",
            Facts(sport = "hyrox", goalIds = gf)))
        notes.add(when {
            recovery.blocksHardWork && recovery.volumePercent == null ->
                reason(Code.HYBRID_RECOVERY_NO_LOADED_STATION, "${recovery.stage} : s\u00e9ance r\u00e9duite sans station charg\u00e9e ni sprint, aucune s\u00e9ance \u00e0 rattraper ; " + recovery.explanation, recoveryFacts)
            recovery.blocksHardWork ->
                reason(Code.HYBRID_VOLUME_CAPPED, "${recovery.stage} : volume plafonn\u00e9 \u00e0 $returnPercent % de la derni\u00e8re exposition pertinente ; aucune s\u00e9ance \u00e0 rattraper.", recoveryFacts)
            else -> reason(Code.HYBRID_NO_REDUCTION, "Volume sans r\u00e9duction : aucune interruption d\u00e9tect\u00e9e sur l\u2019objectif ; aucune s\u00e9ance \u00e0 rattraper.", recoveryFacts)
        })

        val personalSequence = sequence?.toList()
        if (personalSequence != null) {
            val invalid = sequenceError(pack, personalSequence)
            if (invalid != null)
                return done(goal, null, listOf(reason(Code.PLAN_INVALID, "Chaîne personnelle refusée : $invalid.")), notes.distinct())
        }
        val requestedStations = personalSequence?.filter { it != "run" }
        val stationOccurrences = personalSequence.orEmpty().mapIndexedNotNull { index, exercise ->
            if (exercise == "run") null else index to exercise
        }
        val chosen = selectStations(pack, input, now, recovery.blocksHardWork, requestedStations)
        if (requestedStations != null) {
            val selectedExercises = chosen.map { it.first.exercise }.toSet()
            val missing = requestedStations.distinct().filter { it !in selectedExercises }
            if (missing.isNotEmpty()) {
                val reasons = missing.map { exercise ->
                    reason(Code.NO_STATION_COMPATIBLE, "Chaîne personnelle refusée : ${unavailableStationReason(exercise, input, recovery.blocksHardWork)}.",
                        Facts(sport = "hyrox", exerciseId = exercise, goalIds = gf))
                }
                return done(goal, null, reasons, notes.distinct())
            }
        }
        val personalPlanId = "custom-hyrox-${goal.id}"
        chosen.forEachIndexed { stationIndex, (station, load) ->
            val exercise = pack.exercises.first { it.id == station.exercise }
            val id = if (personalSequence == null) "hyrox-station-${station.exercise}"
                else "$personalPlanId-station-${stationOccurrences[stationIndex].first + 1}-${station.exercise}"
            val load2 = load ?: if (station.bodyweight) Load(LoadKind.BODYWEIGHT) else null
            if (load2 == null) return@forEachIndexed
            // Dose : reprise de la dernière exposition fiable du même exercice, même charge et
            // convention ; sinon dose facile par défaut — la raison est dite.
            // Exposition complète au sens de WorkReference la plus récente ; les saisies sans
            // prescription d'origine ou incomplètes ne deviennent jamais une dose.
            val exposure = ExerciseProgress.exposures(input.activities, station.exercise, now)
                .filter {
                    it.usual && it.techniqueKnown && it.key == ExerciseLoad(load2, exercise.unilateral) &&
                        WorkReference.issues(it).isEmpty()
                }
                .maxWithOrNull(compareBy<ExerciseExposure> { it.at }.thenBy { it.activity })
            val proven = exposure != null
            // La dose réalisée ne devient une dose prescrite QUE si l'exposition est complète
            // (référence de prescription présente, toutes les séries faites, technique confirmée).
            // Une exposition partielle ou sans prescription d'origine reste une dose facile par défaut.
            val doneReps = if (proven) exposure?.sets?.maxOfOrNull { it.reps ?: 0 }?.takeIf { it > 0 } else null
            val doneSeconds = if (proven) exposure?.sets?.maxOfOrNull { it.seconds ?: 0 }?.takeIf { it > 0 } else null
            val step = Step(
                id = id,
                exercise = station.exercise,
                block = Block.MAIN,
                sets = if (recovery.blocksHardWork) 2 else 3,
                reps = if (exercise.type == "carry") null else (doneReps ?: 10),
                seconds = if (exercise.type == "carry") (doneSeconds ?: 45) else null,
                distanceM = null,
                load = load2,
                rest = 75,
                tempo = "2 / 1 / 2",
                rir = 4,
                perSide = exercise.unilateral,
                paceLow = null,
                paceHigh = null,
                instruction = exercise.technique.execution + " Enchaîner après la course sans pause longue.",
                purpose = "Station de force hybride ${exercise.fr} ; dose facile (RIR au moins 4), pas un test.",
                hard = false,
            )
            var station = step
            var basis = if (load2.kind == LoadKind.BODYWEIGHT) LoadBasis.NOT_APPLICABLE else LoadBasis.CONFIRMED_EQUIPMENT
            val sf = Facts(exerciseId = exercise.id, stepId = id, goalIds = gf)
            val errors = engine.stepSafetyErrors(station, input, false) + validator.stepErrors(station, input.equipment)
            if (errors.isEmpty()) {
                // Progression de charge : UN seul palier, uniquement depuis deux séances comparables
                // réussies (Progression.advise — la même règle que le reste du moteur), jamais depuis
                // une exposition isolée ; au poids du corps, la charge ne change pas (les répétitions
                // se suivent séparément, dit par la règle elle-même).
                if (station.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BODYWEIGHT_PLUS, LoadKind.BAND)) {
                    val inventory = input.equipment.firstOrNull { it.id == station.load.equipment }
                    val restricted = input.pain.any { pain ->
                        pain.status != "resolved" && (pain.until == null || pain.until!! > now) && (
                            pain.redFlag ||
                                BodyLocation.affects(pain.zone, exercise.zones) ||
                                "no_heavy" in pain.rules ||
                                ("no_overhead" in pain.rules && exercise.overhead)
                            )
                    }
                    val advice = Progression.advise(station, input.activities, inventory, now, restricted, pack.policy)
                    if (advice.changed) {
                        val kind = if (advice.load.kg!! > station.load.kg!!) "increase" else "decrease"
                        val before = station.load
                        station = station.copy(
                            load = advice.load,
                            adjustment = PrescriptionAdjustment(
                                kind,
                                "${station.load.label()} → ${advice.load.label()}. ${advice.reason}",
                                advice.evidence,
                                PrescriptionPlanning.dose(station),
                            ),
                        )
                        basis = LoadBasis.PROGRESSION
                        notes.add(reason(Code.STATION_LOAD_PROGRESSION, "${exercise.fr} : ${station.load.label()} — ${advice.reason}",
                            sf.copy(load = station.load, previousLoad = before, evidenceIds = advice.evidence)))
                    }
                }
                // Au poids du corps, la charge ne change pas ; les RÉPÉTITIONS suivent la même
                // discipline que Progression : deux expositions complètes comparables où la cible
                // a été atteinte avec la marge prévue ouvrent UN pas borné (+2 répétitions) ;
                // sinon la cible est conservée. Jamais de pas depuis une séance isolée.
                if (station.load.kind == LoadKind.BODYWEIGHT && station.reps != null && !recovery.blocksHardWork) {
                    val comparable = ExerciseProgress.exposures(input.activities, station.exercise, now)
                        .filter {
                            it.usual && it.techniqueKnown && it.key == ExerciseLoad(station.load, station.perSide) &&
                                WorkReference.issues(it).isEmpty()
                        }
                        .sortedBy { it.at }
                    val lastTwo = comparable.takeLast(2)
                    val succeeded = lastTwo.size == 2 &&
                        lastTwo.all { e ->
                            e.sets.all { it.reps != null && it.reps!! >= (doneReps ?: 10) && it.rir != null && it.rir!! >= 4 }
                        }
                    if (succeeded && lastTwo.map { it.activity }.distinct().size == 2) {
                        station = station.copy(
                            reps = station.reps!! + 2,
                            adjustment = PrescriptionAdjustment(
                                "increase",
                                "Deux séances complètes à la cible avec marge : +2 répétitions sur cette station, une seule variable à la fois.",
                                lastTwo.map { it.activity },
                                PrescriptionPlanning.dose(station),
                            ),
                        )
                        notes.add(reason(Code.STATION_REPS_PROGRESSION, "${exercise.fr} : +2 répétitions après deux séances complètes réussies (poids du corps).",
                            sf.copy(reps = station.reps, load = station.load, evidenceIds = lastTwo.map { it.activity })))
                    }
                }
                stations += station
                if (proven && exposure != null && basis != LoadBasis.PROGRESSION && station.load.kind != LoadKind.BODYWEIGHT) basis = LoadBasis.REFERENCE_EXPOSURE
                stationBasis[station.id] = basis
                notes.add(if (proven && exposure != null)
                    reason(Code.STATION_DOSE_FROM_REFERENCE, "${exercise.fr} : dose reprise de la dernière exposition complète du ${dayLabel(exposure.at)} (${station.load.label()}).",
                        sf.copy(load = station.load, reps = station.reps, workSeconds = station.seconds,
                            reference = SportReasons.Reference(SportReasons.ReferenceKind.EXERCISE_EXPOSURE, exposure.activity, exposure.at)))
                else
                    reason(Code.STATION_DOSE_DEFAULT, "${exercise.fr} : dose facile par défaut, aucune référence de travail complète récente à cette charge.",
                        sf.copy(load = station.load, reps = station.reps, workSeconds = station.seconds, rir = station.rir,
                            reference = SportReasons.Reference(SportReasons.ReferenceKind.CATALOGUE_DEFAULT))))
            } else {
                notes.add(reason(Code.STATION_EXCLUDED, "${exercise.fr} : station écartée (${errors.first()}).", sf.copy(detail = errors.first())))
                if (personalSequence != null)
                    blockers.add(reason(Code.NO_STATION_COMPATIBLE,
                        "Chaîne personnelle refusée : la station ${station.exercise} n\u2019est pas compatible avec tes restrictions ou sa prescription est incomplète (${errors.first()}).",
                        sf.copy(detail = errors.first())))
            }
        }

        if (personalSequence != null && blockers.isNotEmpty())
            return done(goal, null, blockers.distinct(), notes.distinct())

        if (stations.isEmpty()) {
            blockers.add(reason(Code.NO_STATION_COMPATIBLE, "Aucune station de force compatible avec tes restrictions et ton mat\u00e9riel ; complète le mat\u00e9riel confirmé ou choisis des exercices au poids du corps.",
                Facts(sport = "hyrox", goalIds = gf), Alternative(Action.WIDEN_EQUIPMENT)))
            return done(goal, null, blockers.distinct(), notes.reasons.toList())
        }

        val id = personalPlanId
        val runCount = personalSequence?.count { it == "run" } ?: 3
        val runSteps = runSegments(id, easy!!, returnPercent, stations.size, runCount)
        // CW-ENGINES-002 (défaut de sécurité corrigé) : seules les stations passaient la règle
        // de restriction (Engine.stepSafetyErrors) ; les segments de course, l'échauffement et
        // le retour au calme étaient prescrits même quand une douleur « zone » active couvre
        // leurs zones, alors que la course seule est refusée pour la même douleur. Même règle,
        // appliquée à ces étapes : une course touchée rend la séance hybride non proposable
        // (refus dit) ; une étape d'échauffement ou de retour au calme touchée est retirée,
        // comme dans la séance à la demande (filterPain). Aucun critère physiologique nouveau.
        val warmAll = warmup(id, easy)
        val coolAll = cooldown(id, easy)
        val unsafe = (warmAll + runSteps + coolAll).associateWith { engine.stepSafetyErrors(it, input, false) }.filterValues { it.isNotEmpty() }
        val removable = unsafe.keys.filter { s -> s.exercise != "run" && activePain.any { p -> "zone" in p.rules && BodyLocation.affects(p.zone, pack.exercises.firstOrNull { it.id == s.exercise }?.zones.orEmpty()) } }
        val blocking = unsafe.filterKeys { it !in removable }.values.flatten().distinct()
        if (blocking.isNotEmpty())
            return done(goal, null, blocking.map { reason(Code.PLAN_INVALID, "S\u00e9ance hybride invalide : $it", Facts(sport = "hyrox", goalIds = gf, detail = it)) }, notes.distinct())
        val removedSessionBlock = removable.firstOrNull { it.block != Block.MAIN }
        if (personalSequence != null && removedSessionBlock != null)
            return done(goal, null,
                listOf(reason(Code.PLAN_INVALID,
                    "Chaîne personnelle refusée : une étape d\u2019échauffement ou de retour au calme est incompatible avec une douleur active.",
                    Facts(exerciseId = removedSessionBlock.exercise, stepId = removedSessionBlock.id, block = removedSessionBlock.block, goalIds = gf))),
                notes.distinct())
        removable.forEach { step ->
            val zones = pack.exercises.firstOrNull { it.id == step.exercise }?.zones.orEmpty()
            val causal = activePain.filter { p -> "zone" in p.rules && BodyLocation.affects(p.zone, zones) }
            notes.add(reason(Code.PAIN_STEP_REMOVED, "${step.exercise} (${step.block.name.lowercase()}) : une douleur active couvre une zone de cette étape et aucun remplaçant direct sûr n'est établi dans le catalogue. L'étape est retirée — aucune variante inventée.",
                Facts(exerciseId = step.exercise, stepId = step.id, block = step.block, painIds = causal.map { it.id }, bodyZones = causal.map { it.zone }.distinct())))
        }
        val warm = warmAll - removable.toSet()
        val cool = coolAll - removable.toSet()
        val mainSteps = if (personalSequence == null) interleave(runSteps, stations) else buildList {
            val runs = runSteps.iterator()
            val stationSteps = stations.iterator()
            personalSequence.forEach { exercise -> add(if (exercise == "run") runs.next() else stationSteps.next()) }
        }
        val steps = warm + mainSteps + cool
        val plan = Plan(
            id = id,
            name = "Hybride altern\u00e9 \u00b7 ${goal.name}",
            sport = "hyrox",
            steps = steps,
            reasons = notes.texts.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val declared = PaceBasis.DECLARED_EASY_PACE
        val na = LoadBasis.NOT_APPLICABLE
        val intents = buildMap {
            warm.forEach { s -> put(s.id, Intent(Role.WARMUP, if (s.exercise == "run") Effort.EASY else Effort.VERY_EASY, paceBasis = s.paceLow?.let { declared }, loadBasis = na)) }
            runSteps.forEach { s -> put(s.id, Intent(Role.RUN_SEGMENT, Effort.EASY, WorkType.HYBRID_RUN, paceBasis = declared, loadBasis = na)) }
            stations.forEach { s -> put(s.id, Intent(Role.STATION, Effort.EASY, WorkType.HYBRID_STATION, loadBasis = stationBasis[s.id])) }
            cool.forEach { s ->
                val role = when (s.block) { Block.MOBILITY -> Role.MOBILITY; Block.CORE -> Role.CORE; else -> Role.COOLDOWN }
                put(s.id, Intent(role, if (s.block == Block.CORE) Effort.EASY else Effort.VERY_EASY, paceBasis = s.paceLow?.let { declared }, loadBasis = na))
            }
        }
        val errors = validator.errors(plan, input.equipment)
        return if (errors.isEmpty()) done(goal, plan, emptyList(), notes.distinct(), intents)
        else done(goal, null, errors.map { reason(Code.PLAN_INVALID, "S\u00e9ance hybride invalide : $it", Facts(sport = "hyrox", goalIds = gf, detail = it)) }, notes.distinct())
    }

    /**
     * Stations retenues, **guidées par l’historique d’exposition** : poids du corps toujours ;
     * chargées si matériel confirmé à valeur unique. Les stations dont une référence de travail
     * fiable existe (exposition complète : toutes les séries faites, technique confirmée, dose
     * atteinte — [WorkReference.issues] vide) passent **en tête** et dans l’ordre du réalisé le
     * plus récent ; les autres suivent à dose facile par défaut, la raison est dite.
     */
    private fun selectStations(
        pack: Pack,
        input: Input,
        now: Long,
        blocksHard: Boolean,
        requested: List<String>? = null,
    ): List<Pair<Station, Load?>> {
        val out = mutableListOf<Pair<Station, Load?>>()
        bodyweightStations.forEach { s ->
            if (s.equipmentId == null || input.equipment.any { it.id == s.equipmentId && it.confirmed })
                out += s to null
        }
        if (!blocksHard) loadedStations.forEach { s ->
            val equipment = input.equipment.filter { it.id == s.equipmentId && it.confirmed }
            val eq = if (requested == null) equipment.firstOrNull() else equipment.singleOrNull()
            if (eq != null) {
                val kg = eq.values.singleOrNull() ?: if (requested == null) eq.minKg else null
                if (kg != null && kg > 0) {
                    val load = when (eq.kind) {
                        LoadKind.PAIR -> Load(LoadKind.PAIR, kg, eq.id)
                        LoadKind.OBJECT -> Load(LoadKind.OBJECT, kg, eq.id)
                        LoadKind.ADDED_UNKNOWN_TARE -> Load(LoadKind.ADDED_UNKNOWN_TARE, kg, eq.id)
                        else -> null
                    }
                    if (load != null && load.valid()) out += s to load
                }
            }
        }
        val cap = if (blocksHard) 2 else 4
        // Tri : station avec exposition fiable récente d'abord (réalisé le plus frais), puis ordre stable du catalogue.
        val ranked = out
            .mapIndexed { index, pair ->
                val exposure = ExerciseProgress.exposures(input.activities, pair.first.exercise, now)
                    .filter { it.usual && it.techniqueKnown }
                    .maxWithOrNull(compareBy<ExerciseExposure> { it.at }.thenBy { it.activity })
                val reliable = exposure?.let { WorkReference.issues(it).isEmpty() } == true
                Triple(pair, if (reliable) 0 else 1 + index, exposure?.at ?: 0L)
            }
            .sortedWith(compareBy<Triple<Pair<Station, Load?>, Int, Long>> { it.second }.thenBy { it.third })
            .map { it.first }
        if (requested != null) {
            val available = ranked.associateBy { it.first.exercise }
            return requested.mapNotNull(available::get)
        }
        return anatomicallyInterleaved(pack, ranked.take(cap))
    }

    private fun sequenceError(pack: Pack, sequence: List<String>): String? {
        if (sequence.size < 2) return "la séquence doit contenir au moins une course et une station"
        if (sequence.none { it == "run" }) return "aucun segment de course n\u2019est déclaré"
        if (sequence.all { it == "run" }) return "aucune station n\u2019est déclarée"
        val supported = (bodyweightStations + loadedStations).map { it.exercise }.toSet()
        val unknown = sequence.firstOrNull { stationId ->
            stationId != "run" &&
                (stationId !in supported || pack.exercises.none { exercise -> exercise.id == stationId })
        }
        if (unknown != null) return "la station $unknown n\u2019est pas prise en charge par HyroxPrograms dans le pack actif"
        if (sequence.zipWithNext().any { (a, b) -> a == "run" && b == "run" })
            return "deux segments de course ne peuvent pas être consécutifs"
        return null
    }

    private fun unavailableStationReason(exercise: String, input: Input, blocksHard: Boolean): String {
        val station = (bodyweightStations + loadedStations).firstOrNull { it.exercise == exercise }
            ?: return "la station $exercise n\u2019est pas prise en charge par HyroxPrograms, aucune substitution n\u2019est faite"
        if (blocksHard && !station.bodyweight) return "la station chargée $exercise est indisponible pendant cette reprise"
        val equipmentId = station.equipmentId ?: return "la dose de $exercise n\u2019est pas disponible"
        val confirmed = input.equipment.filter { it.id == equipmentId && it.confirmed }
        if (confirmed.size > 1) return "plusieurs déclarations confirment le matériel $equipmentId ; une seule est requise"
        val equipment = confirmed.singleOrNull()
            ?: return "le matériel confirmé $equipmentId requis pour $exercise est absent"
        if (!station.bodyweight && equipment.values.singleOrNull()?.let { it > 0.0 } != true)
            return "une valeur exacte unique en kg est requise pour le matériel $equipmentId de $exercise"
        return "le matériel $equipmentId ou sa charge exacte n\u2019est pas exploitable pour $exercise"
    }

    /**
     * Réarrangement stable : à dominante anatomique égale, deux stations voisines sont
     * séparées par une station d'une autre dominante quand le pool le permet (haut du
     * corps vs bas du corps). Le tri prioritaire est préservé : un échange n'a lieu que
     * dans le respect de l'ordre déjà établi.
     */
    private fun anatomicallyInterleaved(pack: Pack, ranked: List<Pair<Station, Load?>>): List<Pair<Station, Load?>> {
        fun dominant(pair: Pair<Station, Load?>): String {
            val ex = pack.exercises.firstOrNull { it.id == pair.first.exercise } ?: return "inconnu"
            val z = ex.zones
            return when {
                z.any { it in setOf("hanche", "genou", "cheville", "cuisse", "ischios", "fessiers", "mollet", "tibia") } -> "bas"
                z.any { it in setOf("epaule", "coude", "poignet", "thorax", "dos", "bras", "avant_bras") } -> "haut"
                else -> "inconnu"
            }
        }
        val result = ranked.toMutableList()
        for (i in 0 until result.size - 1) {
            if (dominant(result[i]) == "inconnu" || dominant(result[i]) != dominant(result[i + 1])) continue
            val swap = result.indices.drop(i + 2).firstOrNull { dominant(result[it]) != dominant(result[i]) }
            if (swap != null) {
                val tmp = result[i + 1]
                result[i + 1] = result[swap]
                result[swap] = tmp
            }
        }
        return result
    }

    /** Segments de course de l'alternance, à l'allure facile déclarée. */
    private fun runSegments(id: String, easy: Int, returnPercent: Int, stationCount: Int, runCount: Int = 3): List<Step> {
        val base = (240 + (stationCount - 1).coerceAtLeast(0) * 60) * returnPercent / 100
        fun run(stepId: String, seconds: Int, block: Block, purpose: String) = Step(
            id = stepId, exercise = "run", block = block, sets = 1, seconds = seconds.coerceAtLeast(60), rest = 0,
            paceLow = easy, paceHigh = easy + 20,
            instruction = "Foul\u00e9e naturelle, \u00e9paules d\u00e9tendues ; rester dans la plage affich\u00e9e.",
            purpose = purpose,
        )
        val mid = (base / 3).coerceAtLeast(60)
        if (runCount != 3) {
            val total = 4 * mid
            return (0 until runCount).map { index ->
                val seconds = (total / runCount + if (index < total % runCount) 1 else 0).coerceAtLeast(60)
                run("$id-run-personal-${index + 1}", seconds, Block.MAIN,
                    "Segment de course ${index + 1} de l\u2019enchaînement personnel.")
            }
        }
        return listOf(
            run("$id-run-open", 2 * mid, Block.MAIN, "Course d\u2019ouverture de l\u2019alternance hybride."),
            run("$id-run-mid", mid, Block.MAIN, "Course entre les stations de force."),
            run("$id-run-close", mid, Block.MAIN, "Course de fermeture de l\u2019alternance."),
        )
    }

    private fun dayLabel(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

    private fun interleave(runs: List<Step>, stations: List<Step>): List<Step> =
        buildList {
            if (runs.isNotEmpty()) add(runs[0])
            stations.forEachIndexed { i, s ->
                add(s)
                runs.getOrNull(i + 1)?.let(::add)
            }
        }

    private fun warmup(id: String, easy: Int) = listOf(
        Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
            instruction = "Marcher progressivement, sans charge ajout\u00e9e.", purpose = "\u00c9lever progressivement l\u2019activit\u00e9."),
        Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
            instruction = "Mobiliser chaque cheville sans d\u00e9coller le talon.", purpose = "Pr\u00e9parer chevilles et appuis."),
        Step("$id-jog", "run", Block.WARMUP, 1, seconds = 300, rest = 0, paceLow = easy + 45, paceHigh = easy + 65,
            instruction = "Trottiner en gardant une conversation facile.", purpose = "Pr\u00e9parer la course sans fatigue recherch\u00e9e."),
        Step("$id-wall", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
            instruction = "Mobiliser les \u00e9paules au mur, lentement, sans forcer.", purpose = "Pr\u00e9parer les \u00e9paules des stations."),
    )

    private fun cooldown(id: String, easy: Int) = listOf(
        Step("$id-hip", "hip90", Block.MOBILITY, 1, seconds = 180, rest = 0, perSide = true,
            instruction = "Mobilit\u00e9 douce des hanches et chevilles, sans forcer une amplitude.", purpose = "Conserver la mobilit\u00e9 apr\u00e8s l\u2019effort."),
        Step("$id-core", "dead_bug", Block.CORE, 2, reps = 6, rest = 30, perSide = true, tempo = "3111", rir = 4,
            instruction = "Plaquer doucement le bas du dos et alterner sans pr\u00e9cipitation.", purpose = "Entretenir le contr\u00f4le du tronc."),
        Step("$id-cool", "run", Block.COOLDOWN, 1, seconds = 240, rest = 0, paceLow = easy + 90, paceHigh = easy + 120,
            instruction = "Ralentir progressivement, respiration facile.", purpose = "Faire redescendre l\u2019effort."),
        Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
            instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la s\u00e9ance."),
    )
}
