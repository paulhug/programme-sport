package com.programmesport

/** Pure transitions. A timer never validates a set or finishes a session. */
object SessionReducer {
    fun minutesLabel(seconds: Int): String {
        val value = seconds.coerceAtLeast(0)
        return HumanDuration.seconds(value.toLong(), HumanDuration.Precision.SECONDS)
    }

    fun remaining(t: Timer, wall: Long, mono: Long, boot: String): Int {
        return requireNotNull(SessionTime.remaining(t, BenchmarkClock(wall, mono, boot)).seconds) {
            "Origine du minuteur inconnue : aucun temps n’a été estimé"
        }
    }

    private fun stage(s: Step?) =
        when (s?.block) {
            Block.WARMUP -> Stage.WARMUP
            Block.COOLDOWN -> Stage.COOLDOWN
            else -> Stage.WORK
        }

    private fun choose(s: Session): Step? =
        s.plan.steps.firstOrNull {
            it.id !in s.done + s.pending + s.skipped && s.done.containsAll(it.dependsOn)
        }

    fun start(id: String, p: Plan, at: Long, clock: BenchmarkClock? = null): Session {
        require(clock == null || clock.wall == at && SessionTime.validClock(clock))
        val initial = Session(id, p, at, current = null, stage = Stage.TRANSITION, initialPlan = p,
            timing = clock?.let { SessionTiming(it, issue = if (it.boot == "unknown") SessionClockIssue.UNKNOWN_ORIGIN else null) })
        // Même éligibilité qu'après READY : l'ordre du plan ne dispense jamais d'un prérequis.
        val first = choose(initial)
        return initial.copy(current = first?.id, stage = if (first == null) Stage.TRANSITION else stage(first))
    }

    fun apply(s: Session, a: Action): Session {
        require(a.session == s.id) { "Mauvaise séance" }
        if (a.id in s.actions) return s
        require(a.id.isNotBlank() && SessionTime.validClock(BenchmarkClock(a.at, a.mono, a.boot)))
        require(
            s.finished == null ||
                a.kind in
                    setOf(ActionKind.RESET_STEP, ActionKind.RESET_SESSION, ActionKind.EDIT_RESULT)
        ) {
            "Séance déjà terminée"
        }
        val current = s.plan.steps.find { it.id == s.current }
        fun timer(seconds: Int) = Timer(a.at, a.mono, a.boot, seconds)
        val next =
            when (a.kind) {
                ActionKind.EDIT_PLAN -> LiveSessionEditing.apply(s, a)
                ActionKind.UNDO_PLAN_EDIT -> LiveSessionEditing.undo(s, a)
                ActionKind.VALIDATE -> {
                    require(
                        s.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) &&
                            current != null
                    ) {
                        "Étape inactive"
                    }
                    val r = requireNotNull(a.result) { "Réalisé requis" }
                    require(ResultValidation.valid(r)) { "Réalisé invalide" }
                    require(
                        r.id !in s.actual.map { it.id } &&
                            r.step == current.id &&
                            r.exercise == current.exercise &&
                            r.block == current.block
                    )
                    require(
                        r.ordinal == s.actual.count { it.step == current.id } + 1 &&
                            r.ordinal <= current.sets
                    )
                    require(r.load.valid() && r.perSide == current.perSide)
                    require(r.rir == null || r.rir in 0..10)
                    require(r.rpe == null || r.rpe!!.isFinite() && r.rpe!! in 0.0..10.0)
                    val dose = listOfNotNull(r.reps?.toDouble(), r.seconds?.toDouble(), r.distanceM)
                    require(dose.isNotEmpty() && dose.all { it.isFinite() && it > 0 }) {
                        "Saisir le réalisé"
                    }
                    s.copy(
                        actual = s.actual + r,
                        done = if (r.ordinal == current.sets) s.done + current.id else s.done,
                        stage = if (current.rest > 0) Stage.REST else Stage.TRANSITION,
                        timer = if (current.rest > 0) timer(current.rest) else null,
                        workTimer = null,
                    )
                }
                ActionKind.READY -> {
                    require(s.stage in setOf(Stage.REST, Stage.TRANSITION))
                    val step =
                        if (
                            current != null &&
                                current.id !in s.done + s.skipped + s.pending &&
                                s.done.containsAll(current.dependsOn)
                        )
                            current
                        else choose(s)
                    s.copy(
                        current = step?.id,
                        stage = if (step == null) Stage.TRANSITION else stage(step),
                        timer = null,
                        workTimer = null,
                    )
                }
                ActionKind.EXTEND -> {
                    require(s.stage == Stage.REST && s.timer != null)
                    s.copy(timer = SessionTime.extend(s.timer!!, BenchmarkClock(a.at, a.mono, a.boot)))
                }
                ActionKind.PAUSE -> {
                    require(s.stage != Stage.PAUSED)
                    s.copy(
                        previous = s.stage,
                        resumeWorkTimer = s.workTimer != null && s.workTimer?.frozen == null,
                        stage = Stage.PAUSED,
                        timer =
                            s.timer?.let { SessionTime.freeze(it, BenchmarkClock(a.at, a.mono, a.boot)) },
                        workTimer =
                            s.workTimer?.let {
                                SessionTime.freeze(it, BenchmarkClock(a.at, a.mono, a.boot))
                            },
                    )
                }
                ActionKind.RESUME -> {
                    require(s.stage == Stage.PAUSED)
                    s.copy(
                        stage = s.previous ?: stage(current),
                        previous = null,
                        timer = s.timer?.let { SessionTime.resume(it, BenchmarkClock(a.at, a.mono, a.boot)) },
                        workTimer =
                            if (s.resumeWorkTimer)
                                s.workTimer?.let { SessionTime.resume(it, BenchmarkClock(a.at, a.mono, a.boot)) }
                            else s.workTimer,
                        resumeWorkTimer = false,
                    )
                }
                ActionKind.OCCUPIED,
                ActionKind.SKIP -> {
                    require(s.stage != Stage.PAUSED && current != null && current.id !in s.done)
                    val updated =
                        if (a.kind == ActionKind.OCCUPIED) s.copy(pending = s.pending + current.id)
                        else
                            s.copy(
                                skipped = s.skipped + current.id,
                                pending = s.pending - current.id,
                            )
                    updated.copy(
                        current = choose(updated)?.id,
                        stage = Stage.TRANSITION,
                        timer = null,
                        workTimer = null,
                    )
                }
                ActionKind.RETURN -> {
                    require(s.stage != Stage.PAUSED)
                    val target = s.plan.steps.firstOrNull { it.id == a.target }
                    require(
                        target != null &&
                            target.id in s.pending &&
                            s.done.containsAll(target.dependsOn)
                    )
                    val pending =
                        s.pending - target.id +
                            if (current != null && current.id !in s.done + s.skipped)
                                setOf(current.id)
                            else emptySet()
                    s.copy(
                        current = target.id,
                        pending = pending,
                        stage = Stage.TRANSITION,
                        timer = null,
                        workTimer = null,
                    )
                }
                ActionKind.START_TIMER -> {
                    require(
                        s.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) &&
                            current?.seconds != null
                    )
                    require(s.workTimer == null || s.workTimer?.frozen != null)
                    require(s.workTimer?.clockIssue == null) { "Réinitialise explicitement le minuteur dont l’origine est inconnue" }
                    s.copy(workTimer = s.workTimer?.let { SessionTime.resume(it, BenchmarkClock(a.at, a.mono, a.boot)) }
                        ?: timer(current!!.seconds!!))
                }
                ActionKind.PAUSE_TIMER -> {
                    require(
                        s.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) &&
                            s.workTimer != null
                    )
                    s.copy(
                        workTimer =
                            SessionTime.freeze(s.workTimer!!, BenchmarkClock(a.at, a.mono, a.boot))
                    )
                }
                ActionKind.RESET_TIMER -> {
                    require(s.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN))
                    s.copy(workTimer = null)
                }
                ActionKind.EDIT_RESULT -> {
                    val old =
                        requireNotNull(s.actual.find { it.id == a.target }) {
                            "Résultat introuvable"
                        }
                    val revised = requireNotNull(a.result) { "Correction requise" }
                    require(ResultValidation.valid(revised)) { "Vérifie les valeurs corrigées" }
                    require(
                        revised.id == old.id &&
                            revised.step == old.step &&
                            revised.exercise == old.exercise &&
                            revised.block == old.block &&
                            revised.ordinal == old.ordinal &&
                            revised.at == old.at &&
                            revised.perSide == old.perSide &&
                            (revised.load.copy(kg = old.load.kg) == old.load ||
                                (old.load.kind == LoadKind.BAND && old.load.valid() &&
                                    revised.load.copy(band = old.load.band) == old.load))
                    ) {
                        "La correction doit conserver l’identité, l’instant et la convention de cette série"
                    }
                    s.copy(
                        actual = s.actual.map { if (it.id == old.id) revised else it },
                        corrections =
                            s.corrections + SessionCorrection(a.id, a.kind.name, a.at, old.id),
                    )
                }
                ActionKind.UNDO_LAST,
                ActionKind.RESET_STEP -> {
                    val last =
                        if (a.kind == ActionKind.UNDO_LAST)
                            requireNotNull(s.actual.lastOrNull()) { "Aucune validation à annuler" }
                        else null
                    val target =
                        requireNotNull(s.plan.steps.find { it.id == (last?.step ?: a.target) }) {
                            "Exercice introuvable"
                        }
                    require(target.id !in s.retired) {
                        "Cette étape a été remplacée ou retirée. Corrige ses séries, ou annule d’abord l’adaptation si elle est encore réversible."
                    }
                    require(
                        s.actual.any { it.step == target.id } ||
                            target.id in s.done + s.skipped + s.pending
                    ) {
                        "Cet exercice n’a pas encore de résultat"
                    }
                    val actual =
                        if (last != null) s.actual.filterNot { it.id == last.id }
                        else s.actual.filterNot { it.step == target.id }
                    val updated =
                        s.copy(
                            actual = actual,
                            done = s.done - target.id,
                            pending = s.pending - target.id,
                            skipped = s.skipped - target.id,
                            retired = s.retired - target.id,
                            timer = null,
                            workTimer = null,
                            resumeWorkTimer = false,
                            corrections =
                                s.corrections +
                                    SessionCorrection(
                                        a.id,
                                        a.kind.name,
                                        a.at,
                                        last?.id ?: target.id,
                                    ),
                        )
                    if (s.finished != null) updated.copy(stage = Stage.ABORTED)
                    else
                        updated.copy(
                            current =
                                if (updated.done.containsAll(target.dependsOn)) target.id
                                else choose(updated)?.id,
                            stage = if (s.stage == Stage.PAUSED) Stage.PAUSED else Stage.TRANSITION,
                            previous = if (s.stage == Stage.PAUSED) Stage.TRANSITION else null,
                        )
                }
                ActionKind.RESET_SESSION ->
                    start(
                            s.id,
                            s.plan.copy(
                                steps =
                                    s.plan.steps.filterNot {
                                        it.id in s.retired || it.prepares in s.retired
                                    }
                            ),
                            a.at,
                            BenchmarkClock(a.at, a.mono, a.boot),
                        )
                        .let { restarted -> restarted.copy(
                            stage = Stage.PAUSED,
                            previous = restarted.stage,
                            actions = s.actions,
                            corrections =
                                s.corrections + SessionCorrection(a.id, a.kind.name, a.at),
                        ) }
                ActionKind.ABORT ->
                    s.copy(stage = Stage.ABORTED, finished = a.at, timer = null, workTimer = null)
                ActionKind.FINISH ->
                    s.copy(stage = Stage.COMPLETE, finished = a.at, timer = null, workTimer = null)
            }
        return next.copy(
            actions = next.actions + a.id,
            initialPlan = s.initialPlan ?: s.plan,
            timelineActions = s.timelineActions + SessionActionStamp(a.id,a.kind,a.at,
                a.result?.step ?: a.target ?: s.current,a.result,
                if(a.kind in setOf(ActionKind.EDIT_PLAN,ActionKind.UNDO_PLAN_EDIT))next.plan else null),
            interruptions = s.interruptions,
            planUndo = if (a.kind == ActionKind.EDIT_PLAN) next.planUndo else null,
            timing = if (a.kind == ActionKind.RESET_SESSION) next.timing else SessionTime.advance(s, BenchmarkClock(a.at, a.mono, a.boot)),
        )
    }

    fun activity(s: Session, zone: String): Activity {
        require(s.finished != null)
        val time = s.timing?.let { SessionTime.reading(s, it.anchor) }
        return Activity(
            id = s.id,
            sport = s.plan.sport,
            at = s.started,
            zone = zone,
            // Activity's contract is positive whole seconds. Keep subsecond facts in Session.
            duration = time?.exactMillis?.div(1000)?.takeIf { seconds -> seconds > 0 },
            // Décision du propriétaire (18/11) : le journal, les totaux et la charge lisent le temps d'effort,
            // pauses exclues, comme le bilan ; le temps écoulé reste dans `duration`.
            activeDuration = time?.exactMillis?.let { (it - (time.byStageMillis[Stage.PAUSED] ?: 0)) / 1000 }?.takeIf { it > 0 },
            sources = listOf(Source(Origin.MANUAL, "séance guidée", s.id, s.finished!!)),
            sets = s.actual,
            planned =
                s.plannedReference
                    ?: s.plan.steps
                        .filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
                        .groupBy { it.exercise }
                        .mapValues { (_, v) -> v.sumOf { it.sets } },
            context =
                if (s.plan.steps.any { it.adjustment?.kind == "return" }) "return"
                else if (s.plan.calibration) "calibration" else "normal",
            notes = if (s.stage == Stage.ABORTED) "Arrêtée : seul le réalisé est compté." else null,
            state =
                when {
                    s.stage == Stage.ABORTED && s.actual.isNotEmpty() -> ActivityState.PARTIAL
                    s.stage == Stage.ABORTED -> ActivityState.ABANDONED
                    else -> ActivityState.COMPLETED
                },
            corrected = s.corrections.isNotEmpty(),
            targets = s.plan.steps,
        )
    }
}
