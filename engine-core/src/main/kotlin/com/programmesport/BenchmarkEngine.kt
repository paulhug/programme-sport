package com.programmesport

import java.time.Clock

/** CDC §9/43 internal protocols. Scores describe an observation, never today's capacity. */
class BenchmarkPlanning(private val pack: Pack, private val now: Long) {
    fun reference(protocol: TestProtocol, input: Input): ExerciseExposure? =
        referenceIssues(protocol, input).retained

    /** Pourquoi [reference] retient ou écarte le dernier passage au poids du corps. */
    fun referenceIssues(protocol: TestProtocol, input: Input): MarkerReading {
        val window = 7L * 86400000
        val guided = protocol.guided ?: return MarkerReading(null, null, null, window, MarkerGap.NO_GUIDANCE, emptyList(), null, null)
        val exposures = ExerciseProgress.exposures(input.activities, guided.exercise, now)
        val bodyweight = exposures.filter { it.key == ExerciseLoad(Load(LoadKind.BODYWEIGHT), false) }
        val examined = bodyweight.lastOrNull()
        if (examined == null) {
            val gap = if (exposures.isEmpty()) MarkerGap.NO_EXPOSURE else MarkerGap.NOT_BODYWEIGHT
            return MarkerReading(null, null, null, window, gap, emptyList(), null, null)
        }
        val age = now - examined.at
        val issues = WorkReference.codedIssues(examined, effortReference = 6.0)
        val repsKnown = examined.sets.all { it.reps != null }
        val secondsKnown = examined.sets.all { it.seconds != null }
        val doseKnown = if (guided.mode == BenchmarkMode.HOLD) secondsKnown else repsKnown
        val contextOk = examined.activityContext in setOf("normal", "calibration") &&
            examined.sets.all { it.context in setOf("normal", "calibration") }
        val gap = when {
            age !in 0 until window -> MarkerGap.OUTSIDE_WINDOW
            !contextOk -> MarkerGap.CONTEXT
            issues.isNotEmpty() -> MarkerGap.WORK_REFERENCE
            !doseKnown -> MarkerGap.DOSE_UNKNOWN
            else -> null
        }
        return MarkerReading(
            retained = if (gap == null) examined else null,
            examined = examined,
            ageMs = age,
            windowMs = window,
            gap = gap,
            issues = issues,
            repsKnown = repsKnown,
            secondsKnown = secondsKnown,
        )
    }

    fun suggestedDose(protocol: TestProtocol, input: Input): Int? {
        val e = reference(protocol, input) ?: return null
        return if (protocol.guided!!.mode == BenchmarkMode.HOLD)
            (e.sets.minOf { it.seconds!! } / 2).coerceIn(1, 10)
        else (e.sets.minOf { it.reps!! } / 2).coerceIn(1, 4)
    }

    fun errors(
        protocol: TestProtocol,
        input: Input,
        runs: List<BenchmarkRun>,
        ownId: String? = null,
    ): List<String> = causes(protocol, input, runs, ownId).map { it.engineText }.distinct()

    fun causes(
        protocol: TestProtocol,
        input: Input,
        runs: List<BenchmarkRun>,
        ownId: String? = null,
    ): List<BatteryCause> {
        val p = protocol.guided ?: return listOf(
            BatteryCause(BatteryCauseCode.NO_GUIDANCE, "Ce protocole n’a pas encore de guidage dédié.", BatteryCauseFacts(protocolId = protocol.id))
        )
        val e = pack.exercises.find { it.id == p.exercise } ?: return listOf(
            BatteryCause(BatteryCauseCode.EXERCISE_SHEET_MISSING, "Fiche absente.", BatteryCauseFacts(protocolId = protocol.id))
        )
        val causes = mutableListOf<BatteryCause>()
        val running = p.mode.isRun
        if (input.live) causes += BatteryCause(
            BatteryCauseCode.SESSION_OPEN,
            "Termine la séance ou le test en cours.",
            BatteryCauseFacts(protocolId = protocol.id, openSessionIds = input.sessions.filter { it.finished == null }.map { it.id }),
        )
        val discipline = if (running) "run" else "strength"
        val availability = input.settings.availability[discipline]
        if (availability?.let { it != "active" } == true)
            causes += BatteryCause(
                BatteryCauseCode.DISCIPLINE_PAUSED,
                "La discipline est indisponible dans tes réglages.",
                BatteryCauseFacts(protocolId = protocol.id, disciplineId = discipline, availability = availability),
            )
        if (running) {
            if (RunningBenchmark.reference(protocol, input, now) == null) {
                val miss = RunningBenchmark.miss(protocol, input, now)
                causes += BatteryCause(
                    BatteryCauseCode.RUN_REFERENCE_MISSING,
                    "Une course continue facile de moins de 28 jours, avec durée, distance et RPE connus, est nécessaire : au moins ${RunningBenchmark.minimumReferenceDistance(protocol).toInt()} mètres pour ce profil.",
                    BatteryCauseFacts(
                        protocolId = protocol.id,
                        minimumDistanceM = miss?.minimumDistanceM ?: RunningBenchmark.minimumReferenceDistance(protocol),
                        observedDistanceM = miss?.observedDistanceM,
                        referenceAt = miss?.observedAt,
                        referenceWindowMs = miss?.windowMs ?: 28L * 86400000,
                        referenceAgeMs = miss?.ageMs,
                        runReferenceKind = miss?.kind ?: RunReferenceKind.ABSENT,
                    ),
                )
            }
            if (input.settings.easyPace == null)
                causes += BatteryCause(
                    BatteryCauseCode.EASY_PACE_MISSING,
                    "Renseigne une allure facile actuelle dans tes préférences de course.",
                    BatteryCauseFacts(protocolId = protocol.id),
                )
        } else if (reference(protocol, input) == null) {
            val reading = referenceIssues(protocol, input)
            causes += BatteryCause(
                BatteryCauseCode.EASY_MARKER_MISSING,
                "Un repère facile complet de moins de 7 jours est nécessaire sur ce mouvement exact, avec technique et marge connues. Commence par une prise de repères ou une séance facile.",
                BatteryCauseFacts(
                    protocolId = protocol.id,
                    markerGap = reading.gap,
                    markerAt = reading.examined?.at,
                    markerAgeMs = reading.ageMs,
                    markerWindowMs = reading.windowMs,
                    workIssues = reading.issues.map { it.code },
                ),
            )
        }
        val safety =
            Step(
                "test-safety",
                e.id,
                Block.MAIN,
                1,
                reps = 1,
                rest = 0,
                instruction = "Contrôle de disponibilité",
                purpose = "Test",
                hard = true,
            )
        val safetyEngine =
            Engine(pack, Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        causes += safetyEngine.stepSafetyCauses(safety, input, calibration = true)
        (if (running) listOf("run", "ankle", "hip90", "walk")
            else warmup(protocol, 1).mapNotNull { it.exercise })
            .distinct()
            .forEach { exercise ->
                causes += safetyEngine.stepSafetyCauses(
                    safety.copy(exercise = exercise, block = Block.WARMUP, hard = false),
                    input,
                    calibration = true,
                )
            }
        input.pain
            .filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
            .filter { BodyLocation.affects(it.zone, e.zones) || it.redFlag }
            .forEach {
                causes += BatteryCause(
                    BatteryCauseCode.ACTIVE_PAIN,
                    "Douleur active : test maximal reporté (${BodyLocation.label(it)}).",
                    BatteryCauseFacts(protocolId = protocol.id, painIds = listOf(it.id), painZone = it.zone, painSide = it.side),
                )
            }
        val missingEquipment = e.equipment.filter { id -> input.equipment.none { it.id == id && it.confirmed } }
        if (missingEquipment.isNotEmpty())
            causes += BatteryCause(
                BatteryCauseCode.EQUIPMENT_UNCONFIRMED,
                "Matériel à confirmer dans Exercices → Matériel.",
                BatteryCauseFacts(protocolId = protocol.id, equipmentIds = missingEquipment),
            )
        val previous = runs.filter {
            it.id != ownId && it.effortClock?.wall?.let { t -> t <= now } == true
        }
        val same =
            previous
                .filter { it.protocol.guided?.family == p.family && it.result != null }
                .maxByOrNull { it.effortClock!!.wall }
        val spacing = maxOf(p.minimumDays, same?.protocol?.guided?.minimumDays ?: 0)
        if (same != null && now - same.effortClock!!.wall < spacing * 86400000L) {
            val eligible = same.effortClock!!.wall + spacing * 86400000L
            causes += BatteryCause(
                BatteryCauseCode.FAMILY_SPACING,
                "Le prochain test de cette famille sera réexaminé à partir du ${java.time.Instant.ofEpochMilli(eligible).atZone(java.time.ZoneOffset.UTC).toLocalDate()}. Aucune séance à rattraper.",
                BatteryCauseFacts(
                    protocolId = protocol.id,
                    family = p.family,
                    spacingDays = spacing,
                    previousAttemptAt = same.effortClock!!.wall,
                    previousProtocolId = same.protocol.id,
                    eligibleAt = eligible,
                ),
            )
        }
        val affected = e.transfers.keys
        val recent = previous.firstOrNull { run ->
            val other = pack.exercises.find { it.id == run.protocol.guided?.exercise }
            val shared = affected.intersect(other?.transfers?.keys.orEmpty())
            val hours = pack.qualities.filter { it.id in shared }.maxOfOrNull { it.hardHours } ?: 0.0
            now - run.effortClock!!.wall < hours * 3600000L
        }
        if (recent != null) {
            val other = pack.exercises.find { it.id == recent.protocol.guided?.exercise }
            val shared = affected.intersect(other?.transfers?.keys.orEmpty())
            val qualities = pack.qualities.filter { it.id in shared }
            val hours = qualities.maxOfOrNull { it.hardHours } ?: 0.0
            causes += BatteryCause(
                BatteryCauseCode.QUALITY_RECOVERY,
                "Un test récent sollicite les mêmes qualités : préserver la récupération.",
                BatteryCauseFacts(
                    protocolId = protocol.id,
                    previousAttemptAt = recent.effortClock!!.wall,
                    previousProtocolId = recent.protocol.id,
                    qualityIds = qualities.map { it.id },
                    qualityId = qualities.filter { it.hardHours == hours }.minByOrNull { it.id }?.id,
                    recoveryHours = hours,
                ),
            )
        }
        return causes.uniqueTexts()
    }

    fun create(
        id: String,
        protocol: TestProtocol,
        conditions: BenchmarkConditions,
        input: Input,
        runs: List<BenchmarkRun>,
        clock: BenchmarkClock,
    ): BenchmarkRun {
        require(protocol in pack.tests && protocol.guided != null)
        val problems = errors(protocol, input, runs)
        require(problems.isEmpty()) { problems.joinToString("\n") }
        require(conditions.description.isNotBlank() && conditions.description.length <= 500)
        val course = conditions.course
        val runReference =
            if (protocol.guided!!.mode.isRun) RunningBenchmark.reference(protocol, input, now)
            else null
        val suggested =
            if (runReference != null) 1 else requireNotNull(suggestedDose(protocol, input))
        if (runReference != null) {
            require(course != null && RunningBenchmark.valid(course)) {
                "Vérifie les conditions de course."
            }
            require(course.targetPace in runReference.pace..(runReference.pace + 60)) {
                "L’allure repère doit provenir de la course récente, ou être ralentie de 60 s/km au maximum."
            }
            require(
                course.easyPace ==
                    maxOf(requireNotNull(input.settings.easyPace), course.targetPace + 45)
            )
        } else require(course == null)
        require(conditions.warmupDose in 1..suggested) {
            "La préparation ne doit pas dépasser la dose facile proposée à partir du repère."
        }
        return BenchmarkRun(
                id,
                protocol,
                conditions,
                clock.wall,
                warmup(protocol, conditions.warmupDose, course),
                runReference?.activity ?: requireNotNull(reference(protocol, input)).activity,
                warmupClock = clock,
            )
            .also { require(BenchmarkReducer.valid(it)) }
    }

    companion object {
        fun warmup(
            protocol: TestProtocol,
            dose: Int,
            course: BenchmarkCourse? = null,
        ): List<BenchmarkWarmup> {
            if (protocol.guided!!.mode == BenchmarkMode.SHUTTLE)
                return ShuttleBenchmark.warmup(requireNotNull(course))
            if (protocol.guided!!.mode.isRun) return RunningBenchmark.warmup(requireNotNull(course))
            val p = requireNotNull(protocol.guided)
            fun specific(n: Int) =
                BenchmarkWarmup(
                    "specific-$n",
                    p.exercise,
                    "Préparation spécifique · série $n · facile, garder une large marge",
                    if (p.mode != BenchmarkMode.HOLD) dose else null,
                    if (p.mode == BenchmarkMode.HOLD) dose else null,
                    true,
                )
            return listOf(
                BenchmarkWarmup("walk", "walk", "Marcher à une allure confortable", seconds = 240),
                BenchmarkWarmup(
                    "wall",
                    "wall_slide",
                    "Mobiliser les épaules au mur · lentement, sans forcer",
                    reps = 8,
                ),
                BenchmarkWarmup(
                    "activation",
                    "wall_pushup",
                    "Activer en douceur avec des pompes au mur",
                    reps = 5,
                ),
                BenchmarkWarmup("rest-1", null, "Repos et installation", seconds = 60),
                specific(1),
                BenchmarkWarmup("rest-2", null, "Repos", seconds = 60),
                specific(2),
                BenchmarkWarmup("rest-3", null, "Repos avant le test", seconds = 90),
            )
        }
    }
}

object BenchmarkReducer {
    fun elapsed(clock: BenchmarkClock, now: BenchmarkClock): Long? =
        if (
            clock.boot.isNotBlank() &&
                clock.boot != "unknown" &&
                clock.boot == now.boot &&
                now.mono >= clock.mono
        )
            now.mono - clock.mono
        else null

    fun apply(run: BenchmarkRun, action: BenchmarkAction): BenchmarkRun {
        require(action.run == run.id && action.id.isNotBlank() && valid(run))
        if (action.id in run.actions) return run
        require(
            run.finished == null ||
                action.kind in setOf(BenchmarkActionKind.CORRECT, BenchmarkActionKind.AUDIO_FAILED)
        ) {
            "Ce test est déjà terminé."
        }
        val now = action.clock
        val next =
            when (action.kind) {
                BenchmarkActionKind.AUDIO_STARTED -> {
                    require(
                        run.protocol.guided!!.mode == BenchmarkMode.SHUTTLE &&
                            run.stage == BenchmarkStage.RUNNING &&
                            run.audioClock == null &&
                            !run.interrupted
                    )
                    require(
                        run.effortClock?.let { elapsed(it, now) }?.let { it in 0..5000 } == true
                    )
                    run.copy(audioClock = now)
                }
                BenchmarkActionKind.AUDIO_FAILED -> {
                    require(
                        run.protocol.guided!!.mode == BenchmarkMode.SHUTTLE &&
                            run.effortClock != null
                    )
                    require(
                        run.stage in
                            setOf(
                                BenchmarkStage.RUNNING,
                                BenchmarkStage.REVIEW,
                                BenchmarkStage.FINISHED,
                            )
                    )
                    val duration =
                        if (run.stage == BenchmarkStage.RUNNING) elapsed(run.effortClock!!, now)
                        else run.elapsedMs
                    val failed =
                        run.copy(
                            interrupted = true,
                            interruptionReason =
                                action.note?.take(500) ?: "Cadence sonore interrompue.",
                            stage =
                                if (run.stage == BenchmarkStage.RUNNING) BenchmarkStage.REVIEW
                                else run.stage,
                            elapsedMs = duration,
                            clockReliable = run.clockReliable && duration != null,
                        )
                    if (run.result == null) failed
                    else failed.copy(result = score(failed, recordedScoreAction(run)))
                }
                BenchmarkActionKind.UNDO_WARMUP -> {
                    require(
                        run.stage in setOf(BenchmarkStage.WARMUP, BenchmarkStage.READY) &&
                            run.warmupFacts.isNotEmpty()
                    )
                    run.copy(
                        warmupFacts = run.warmupFacts.dropLast(1),
                        stage = BenchmarkStage.WARMUP,
                        stageClock = now,
                    )
                }
                BenchmarkActionKind.WARMUP_DONE -> {
                    require(run.stage == BenchmarkStage.WARMUP)
                    val step = run.warmup[run.warmupFacts.size]
                    val fact = requireNotNull(action.warmup)
                    require(fact.step == step.id && validFact(step, fact)) {
                        "Renseigne le réalisé, en répétitions, secondes ou mètres selon l’étape."
                    }
                    val facts = run.warmupFacts + fact
                    run.copy(
                        warmupFacts = facts,
                        stageClock = now,
                        stage =
                            if (facts.size == run.warmup.size) BenchmarkStage.READY else run.stage,
                    )
                }
                BenchmarkActionKind.BEGIN -> {
                    require(run.stage == BenchmarkStage.READY)
                    require(run.warmupFacts.all { it.easy }) {
                        "La préparation n’était pas facile : reporte le test maximal."
                    }
                    val duration = elapsed(run.warmupClock, now)
                    run.copy(
                        stage = BenchmarkStage.RUNNING,
                        effortClock = now,
                        warmupElapsedMs = duration,
                        clockReliable = duration != null,
                    )
                }
                BenchmarkActionKind.STOP,
                BenchmarkActionKind.INTERRUPT -> {
                    require(run.stage !in setOf(BenchmarkStage.FINISHED, BenchmarkStage.ABORTED))
                    val duration = run.effortClock?.let { elapsed(it, now) }
                    run.copy(
                        stage = BenchmarkStage.REVIEW,
                        elapsedMs = duration,
                        effortEndClock = run.effortClock?.let { now },
                        clockReliable =
                            run.clockReliable && (run.effortClock == null || duration != null),
                        interrupted =
                            run.interrupted ||
                                action.kind == BenchmarkActionKind.INTERRUPT ||
                                run.effortClock == null,
                        interruptionReason = action.note?.take(500) ?: run.interruptionReason,
                    )
                }
                BenchmarkActionKind.SAVE,
                BenchmarkActionKind.CORRECT -> {
                    require(
                        run.stage ==
                            if (action.kind == BenchmarkActionKind.CORRECT) BenchmarkStage.FINISHED
                            else BenchmarkStage.REVIEW
                    )
                    if (action.kind == BenchmarkActionKind.CORRECT)
                        require(
                            !action.correctionReason.isNullOrBlank() &&
                                action.correctionReason!!.length <= 500
                        ) {
                            "Précise la correction de saisie."
                        }
                    val result = score(run, action)
                    run.copy(
                        stage = BenchmarkStage.FINISHED,
                        finished = run.finished ?: now.wall,
                        result = result,
                        scoreNote = action.note,
                        corrections = run.corrections + listOfNotNull(action.correctionReason),
                    )
                }
                BenchmarkActionKind.DISCARD ->
                    run.copy(
                        stage = BenchmarkStage.ABORTED,
                        finished = now.wall,
                        interrupted = true,
                    )
            }
        return next.copy(actions = run.actions + action.id).also {
            require(valid(it)) { "État de test incohérent." }
        }
    }

    private fun score(run: BenchmarkRun, a: BenchmarkAction): TestResult {
        require(run.effortClock != null) {
            "L’effort n’a pas commencé. Conserve uniquement la préparation réalisée."
        }
        val p = requireNotNull(run.protocol.guided)
        if (p.mode == BenchmarkMode.SHUTTLE) return ShuttleBenchmark.score(run, a)
        if (p.mode.isRun) return RunningBenchmark.score(run, a)
        require(a.distanceM == null && a.heartRate == null)
        val value = requireNotNull(a.value) { "Le résultat réellement relevé est nécessaire." }
        require(
            value.isFinite() &&
                value >= 0 &&
                value <= if (p.mode == BenchmarkMode.HOLD) 86400.0 else 10000.0
        ) {
            "Résultat hors limites : utilise une valeur positive ou nulle réellement relevée."
        }
        require(p.mode == BenchmarkMode.HOLD || value % 1.0 == 0.0) {
            "Le nombre de répétitions doit être entier."
        }
        val seconds = if (p.mode == BenchmarkMode.HOLD) value else a.seconds
        require(seconds == null || seconds.isFinite() && seconds in 0.0..86400.0) {
            "Durée invalide : indique des secondes, entre 0 et 86 400."
        }
        require(a.rpe == null || a.rpe!!.isFinite() && a.rpe!! in 0.0..10.0) {
            "Le RPE doit être compris entre 0 et 10, ou rester vide."
        }
        require(
            a.reps60 == null ||
                p.mode == BenchmarkMode.FIXED_REPS && a.reps60!! >= 0 && a.reps60!! <= value
        ) {
            "Le comptage à 60 secondes doit être positif ou nul et ne peut pas dépasser le total final."
        }
        require((a.note?.length ?: 0) <= 500) {
            "Limite la description de l’écart à 500 caractères."
        }
        val deviations = mutableListOf<String>()
        val warmDone =
            run.warmupFacts.size == run.warmup.size &&
                run.warmup.zip(run.warmupFacts).all { (s, f) ->
                    s.reps == f.reps &&
                        s.seconds == f.seconds &&
                        s.distanceM == f.distanceM &&
                        f.easy
                }
        if (!warmDone) deviations += "Échauffement modifié ou incomplet."
        if (run.warmupElapsedMs?.let { it in 480000..720000 } != true)
            deviations += "Durée de préparation de 8 à 12 minutes non confirmée par le chronomètre."
        if (!a.respected) deviations += "Critères d’exécution non confirmés."
        if (run.interrupted) deviations += "Test interrompu."
        if (!run.clockReliable)
            deviations += "Chronométrage interrompu par un redémarrage ou indisponible."
        if (
            p.mode == BenchmarkMode.FIXED_REPS &&
                (seconds != p.capSeconds?.toDouble() ||
                    run.elapsedMs?.let { it >= p.capSeconds!! * 1000L } != true)
        )
            deviations += "Les 120 secondes continues ne sont pas confirmées."
        if (p.mode == BenchmarkMode.FIXED_REPS && a.reps60 == null)
            deviations += "Comptage à 60 secondes non relevé."
        if (p.mode == BenchmarkMode.HOLD && p.capSeconds != null && value > p.capSeconds!!)
            deviations += "Plafond du protocole dépassé."
        if (
            p.mode != BenchmarkMode.FIXED_REPS &&
                seconds != null &&
                run.elapsedMs != null &&
                seconds * 1000 > run.elapsedMs!! + 1500
        )
            deviations += "Durée déclarée supérieure au chronométrage de l’effort."
        if (!a.note.isNullOrBlank()) deviations += "Écart déclaré : ${a.note}"
        return TestResult(
            run.id,
            run.protocol.id,
            value,
            run.effortClock!!.wall,
            warmDone,
            a.respected,
            context = if (deviations.isEmpty()) "standardized" else "free",
            version = run.protocol.version,
            attempt = run.id,
            conditions = run.conditions,
            seconds = seconds,
            reps60 = a.reps60,
            rpe = a.rpe,
            deviations = deviations,
        )
    }

    fun validFact(step: BenchmarkWarmup, f: BenchmarkWarmupFact): Boolean =
        f.step == step.id &&
            f.at >= 0 &&
            when {
                step.reps != null ->
                    f.reps != null && f.reps in 1..10000 && f.seconds == null && f.distanceM == null
                step.distanceM != null ->
                    f.distanceM?.let { it.isFinite() && it > 0 && it <= 10000 } == true &&
                        f.seconds == null &&
                        f.reps == null
                else ->
                    f.seconds != null &&
                        f.seconds in 1..86400 &&
                        f.reps == null &&
                        f.distanceM == null
            }

    fun validResult(t: TestResult): Boolean =
        t.id.isNotBlank() &&
            t.value.isFinite() &&
            (t.attempt == null ||
                t.attempt == t.id &&
                    t.value >= 0 &&
                    t.conditions != null &&
                    validConditions(t.conditions!!) &&
                    t.seconds?.let { it.isFinite() && it in 0.0..86400.0 } != false &&
                    t.reps60?.let { it >= 0 && it <= t.value } != false &&
                    t.rpe?.let { it.isFinite() && it in 0.0..10.0 } != false &&
                    t.distanceM?.let {
                        it.isFinite() && it in 0.0..RunningBenchmark.MAX_DISTANCE
                    } != false &&
                    t.heartRate?.let { it in 30..260 } != false &&
                    t.shuttle?.let { s ->
                        s.total in 0..ShuttleBenchmark.legs.size &&
                            s == ShuttleBenchmark.result(s.total) &&
                            t.value == s.total.toDouble() &&
                            t.distanceM == s.total * 20.0 &&
                            t.audio == ShuttleBenchmark.VERSION &&
                            !t.lowerIsBetter
                    } != false &&
                    t.deviations.size <= 20 &&
                    t.deviations.all { it.length <= 600 } &&
                    t.context in setOf("standardized", "free") &&
                    (t.context != "standardized" ||
                        t.warmupDone && t.respected && t.deviations.isEmpty()))

    private fun validConditions(c: BenchmarkConditions) =
        c.description.isNotBlank() &&
            c.description.length <= 500 &&
            c.warmupDose in 1..10 &&
            c.course?.let { RunningBenchmark.valid(it) } != false &&
            (c.audioVersion == null || c.audioVersion == ShuttleBenchmark.VERSION) &&
            c.bodyWeight?.let { it.kg.isFinite() && it.kg in 1.0..500.0 && it.observedAt >= 0 } !=
                false

    fun valid(r: BenchmarkRun): Boolean {
        val p = r.protocol.guided ?: return false
        return r.id.isNotBlank() &&
            r.created >= 0 &&
            r.reference.isNotBlank() &&
            validConditions(r.conditions) &&
            p.exercise.isNotBlank() &&
            p.minimumDays in 1..365 &&
            p.windowDays >= p.minimumDays &&
            (p.capSeconds == null || p.capSeconds in 1..86400) &&
            (p.mode != BenchmarkMode.FIXED_REPS || p.capSeconds == 120) &&
            (p.mode != BenchmarkMode.RUN_DISTANCE || p.capSeconds == 720 && p.distanceM == null) &&
            (p.mode != BenchmarkMode.RUN_TIME ||
                p.capSeconds == null && p.distanceM in RunningBenchmark.distances) &&
            (if (p.mode == BenchmarkMode.SHUTTLE)
                r.protocol.version == ShuttleBenchmark.VERSION &&
                    p.distanceM == null &&
                    p.capSeconds == null &&
                    r.conditions.sound &&
                    r.conditions.audioVersion == ShuttleBenchmark.VERSION &&
                    r.conditions.course?.surface != "treadmill"
            else r.conditions.audioVersion == null && r.audioClock == null) &&
            (r.audioClock == null ||
                r.effortClock?.let { elapsed(it, r.audioClock!!) }?.let { it in 0..5000 } ==
                    true) &&
            (p.mode.isRun == (r.conditions.course != null)) &&
            r.warmup ==
                BenchmarkPlanning.warmup(
                    r.protocol,
                    r.conditions.warmupDose,
                    r.conditions.course,
                ) &&
            r.warmupFacts.size <= r.warmup.size &&
            r.warmupFacts.map { it.step }.distinct().size == r.warmupFacts.size &&
            r.warmup.zip(r.warmupFacts).all { (s, f) -> validFact(s, f) } &&
            listOfNotNull(r.warmupClock, r.stageClock, r.effortClock, r.audioClock, r.effortEndClock).all {
                it.wall >= 0 && it.mono >= 0 && it.boot.length <= 100
            } &&
            listOfNotNull(r.elapsedMs, r.warmupElapsedMs).all { it >= 0 } &&
            (r.finished != null) ==
                (r.stage in setOf(BenchmarkStage.FINISHED, BenchmarkStage.ABORTED)) &&
            (r.stage != BenchmarkStage.WARMUP || r.warmupFacts.size < r.warmup.size) &&
            (r.stage !in setOf(BenchmarkStage.READY, BenchmarkStage.RUNNING) ||
                r.warmupFacts.size == r.warmup.size) &&
            (r.stage != BenchmarkStage.RUNNING || r.effortClock != null) &&
            (r.result == null ||
                r.stage == BenchmarkStage.FINISHED &&
                    r.result!!.id == r.id &&
                    r.result!!.protocol == r.protocol.id &&
                    r.result!!.version == r.protocol.version &&
                    r.result!!.conditions == r.conditions &&
                    validResult(r.result!!) &&
                    scoreMatches(r)) &&
            (r.stage != BenchmarkStage.FINISHED || r.result != null) &&
            (r.interruptionReason?.length ?: 0) <= 500 &&
            (r.result == null || r.effortClock?.wall == r.result!!.at) &&
            (r.scoreNote?.length ?: 0) <= 500 &&
            r.corrections.size <= 1000 &&
            r.corrections.all { it.isNotBlank() && it.length <= 500 }
    }

    private fun scoreMatches(r: BenchmarkRun): Boolean =
        try {
            r.result == score(r, recordedScoreAction(r))
        } catch (_: IllegalArgumentException) {
            false
        }

    private fun recordedScoreAction(r: BenchmarkRun): BenchmarkAction {
        val t = requireNotNull(r.result)
        return BenchmarkAction(
            "inspect",
            r.id,
            BenchmarkActionKind.SAVE,
            r.warmupClock,
            value = t.value,
            seconds = t.seconds,
            reps60 = t.reps60,
            rpe = t.rpe,
            respected = t.respected,
            note = r.scoreNote,
            distanceM = t.distanceM,
            heartRate = t.heartRate,
        )
    }

    /** Whole-backup checks, separate from validation of one append operation. */
    fun journalIssues(entries: List<Entry>): List<String> =
        try {
            val visible = Journal.visible(entries)
            // Keep only indices; activities/sessions can contain large historical payloads.
            val byKind = HashMap<String, MutableMap<String, Int>>()
            visible.forEachIndexed { index, entry ->
                byKind.getOrPut(entry.kind) { HashMap() }[entry.entity] = index
            }
            fun <T> decode(index: Int, serializer: kotlinx.serialization.KSerializer<T>): T =
                Codec.json.decodeFromString(serializer, visible[index].payload)
            var active = 0
            val problems = mutableListOf<String>()
            byKind["session"].orEmpty().values.forEach { index ->
                if (decode(index, Session.serializer()).finished == null) active++
            }
            byKind["benchmark"].orEmpty().values.forEach { index ->
                val run = decode(index, BenchmarkRun.serializer())
                if (run.finished == null) active++
                else {
                    val actual = byKind["activity"]?.get(run.id)?.let { decode(it, Activity.serializer()) }
                    val score = byKind["test"]?.get(run.id)?.let { decode(it, TestResult.serializer()) }
                    if (actual == null || actual != activity(run, actual.zone) || score != run.result)
                        problems += "Le score et l’activité du test ${run.id.take(12)} ne correspondent pas."
                }
            }
            if (active > 1) problems.add(0, "Plusieurs séances ou tests actifs dans la sauvegarde.")
            if (byKind["test"].orEmpty().values.any { index ->
                    val score = decode(index, TestResult.serializer())
                    score.attempt != null && byKind["benchmark"]?.get(score.attempt)
                        ?.let { decode(it, BenchmarkRun.serializer()).result == score } != true
                }) problems += "Score de test sans tentative associée."
            problems
        } catch (error: Exception) {
            if (error is java.util.concurrent.CancellationException) throw error
            listOf("Données de test incohérentes.")
        }

    /** One activity per attempt. TestResult is a score, not a second activity contribution. */
    fun activity(r: BenchmarkRun, zone: String): Activity {
        require(valid(r) && r.finished != null)
        if (r.protocol.guided!!.mode.isRun) return RunningBenchmark.activity(r, zone)
        val sets =
            r.warmup
                .zip(r.warmupFacts)
                .mapNotNull { (s, f) ->
                    s.exercise?.let {
                        SetResult(
                            "${r.id}-${s.id}",
                            s.id,
                            it,
                            Block.WARMUP,
                            1,
                            f.at,
                            Load(LoadKind.BODYWEIGHT),
                            reps = f.reps,
                            seconds = f.seconds,
                            context = "test",
                        )
                    }
                }
                .toMutableList()
        r.result
            ?.takeIf { it.value > 0 }
            ?.let { t ->
                val hold = r.protocol.guided!!.mode == BenchmarkMode.HOLD
                // Holds below one second remain in the raw test score, without rounding up
                // workload.
                if (!hold || t.value >= 1)
                    sets +=
                        SetResult(
                            "${r.id}-score",
                            "score",
                            r.protocol.guided!!.exercise,
                            Block.MAIN,
                            1,
                            t.at,
                            Load(LoadKind.BODYWEIGHT),
                            reps = if (!hold) t.value.toInt() else null,
                            seconds =
                                if (hold) t.value.toInt()
                                else t.seconds?.toInt()?.takeIf { it > 0 },
                            rpe = t.rpe,
                            techniqueOk = t.respected,
                            context = "test",
                        )
            }
        return Activity(
            r.id,
            "strength",
            r.created,
            zone,
            sources = listOf(Source(Origin.MANUAL, "test guidé", r.id, r.created)),
            sets = sets,
            planned = mapOf(r.protocol.guided!!.exercise to 1),
            context = "test",
            notes =
                "${r.protocol.name} · ${r.result?.context ?: "arrêt sans score"}. Préparation et score conservés séparément.",
        )
    }
}

data class BenchmarkComparison(
    val latest: TestResult?,
    val best: TestResult?,
    val median: Double?,
    val count: Int,
    val delta: Double?,
)

object BenchmarkReview {
    fun compare(results: List<TestResult>, latestId: String, now: Long): BenchmarkComparison {
        val history =
            results
                .filter { it.at <= now && BenchmarkReducer.validResult(it) }
                .distinctBy { it.id }
                .sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
        val last =
            history.find { it.id == latestId }
                ?: return BenchmarkComparison(null, null, null, 0, null)
        if (PersonalBenchmarkRecords.excludes(last.protocol)) return BenchmarkComparison(last, null, null, 0, null)
        val c = last.conditions
        if (last.context != "standardized" || c == null || (c.course == null && !knownWeight(last)))
            return BenchmarkComparison(last, null, null, 0, null)
        val comparable = comparable(history, last)
        val recent = comparable.filter { now - it.at <= 180L * 86400000 }.takeLast(5)
        return BenchmarkComparison(
            last,
            if (last.lowerIsBetter) comparable.minByOrNull { it.value }
            else comparable.maxByOrNull { it.value },
            if (recent.size >= 3) Analytics.median(recent.map { it.value }) else null,
            recent.size,
            if (recent.size >= 3) recent.last().value - recent.first().value else null,
        )
    }

    fun comparable(history: List<TestResult>, last: TestResult): List<TestResult> {
        if (PersonalBenchmarkRecords.excludes(last.protocol)) return emptyList()
        val c = last.conditions ?: return emptyList()
        return history.filter {
            it.context == "standardized" &&
                (it.conditions?.course != null || knownWeight(it)) &&
                it.lowerIsBetter == last.lowerIsBetter &&
                it.protocol == last.protocol &&
                it.version == last.version &&
                it.conditions?.let { x ->
                    x.description == c.description &&
                        x.warmupDose == c.warmupDose &&
                        x.audioVersion == c.audioVersion &&
                        x.course?.copy(weather = null) == c.course?.copy(weather = null) &&
                        x.bodyWeight?.kg == c.bodyWeight?.kg &&
                        x.bodyWeight?.estimated == c.bodyWeight?.estimated
                } == true &&
                it.at <= last.at
        }
    }

    private fun knownWeight(r: TestResult): Boolean =
        r.conditions?.bodyWeight?.let {
            !it.estimated && r.at - it.observedAt in 0..86400000L
        } == true
}
