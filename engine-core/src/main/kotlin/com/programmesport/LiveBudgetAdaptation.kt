package com.programmesport

enum class LiveBudgetBasis { TOTAL, REMAINING }

/** Proposition éphémère : seul l'edit canonique confirmé peut devenir une action du journal. */
data class LiveBudgetProposal(val edit: PlanEdit? = null, val factsFr: List<String> = emptyList(),
    val unavailableFr: String? = null, val estimatedRemainingSeconds: Long? = null, val observedMillis: Long? = null,
    val edits: List<PlanEdit> = listOfNotNull(edit), val finalPlan: Plan? = null, val source: Session? = null)

/** Autorité de revue uniquement en RAM ; les faits persistés restent les actions d'édition existantes. */
data class LiveBudgetReview(val source: Session, val minutes: Int, val basis: LiveBudgetBasis,
    val requestedAt: BenchmarkClock, val edits: List<PlanEdit>, val finalPlan: Plan, val factsFr: List<String>)

object LiveBudgetAdaptation {
    const val MAX_EDITS = 8
    fun validMinutes(minutes: Int) = minutes in 1..1440

    fun propose(pack: Pack, input: Input, session: Session, minutes: Int, basis: LiveBudgetBasis,
        clock: BenchmarkClock, requestedAt: BenchmarkClock = clock): LiveBudgetProposal =
        prepare(pack, input, session, minutes, basis, clock, requestedAt, MAX_EDITS).copy(source = session)

    private fun prepare(pack: Pack, input: Input, session: Session, minutes: Int, basis: LiveBudgetBasis,
        clock: BenchmarkClock, requestedAt: BenchmarkClock, remainingEdits: Int): LiveBudgetProposal {
        var observed: Long? = null
        fun unavailable(message: String, estimate: Long? = null) = LiveBudgetProposal(
            unavailableFr = message, estimatedRemainingSeconds = estimate, observedMillis = observed)
        if (!validMinutes(minutes)) return unavailable("Indique un budget de 1 à 1 440 minutes.")
        if (session.finished != null || session.stage in setOf(Stage.COMPLETE, Stage.ABORTED) || !SessionTime.validClock(clock))
            return unavailable("Ouvre une séance active et relis son horloge avant d'adapter la suite.")
        val duration = runCatching { SessionTime.reading(session, clock) }.getOrNull()
        observed = duration?.exactMillis
        if (basis == LiveBudgetBasis.TOTAL && observed == null)
            return unavailable("La durée totale observée est inconnue. Choisis explicitement un budget restant.")
        val usedMillis = if (basis == LiveBudgetBasis.TOTAL) requireNotNull(observed) else {
            if (SessionTime.issue(requestedAt, clock) != null)
                return unavailable("L'origine de la demande a changé : confirme à nouveau le budget restant.")
            clock.mono - requestedAt.mono
        }
        val availableMillis = minutes * 60_000L - usedMillis
        if (availableMillis <= 0) return unavailable("Le budget demandé est déjà écoulé. Aucune série ni fin de séance n'a été validée automatiquement.")
        val active = session.plan.steps.filter { it.id !in session.done + session.skipped + session.retired }
        val projected = active.mapNotNull { step ->
            val left = step.sets - session.actual.count { it.step == step.id }
            step.copy(sets = left).takeIf { left > 0 }
        }
        if (projected.any { step ->
            step.sets !in 1..20 || step.rest < 0 || step.reps?.let { it <= 0 } == true ||
                step.seconds?.let { it <= 0 } == true || step.distanceM?.let { !it.isFinite() || it <= 0 } == true ||
                (step.seconds == null && step.distanceM == null && step.reps == null) ||
                (step.distanceM != null && step.seconds == null && (step.paceHigh == null || step.paceHigh!! <= 0))
        }) return unavailable("Une durée ou une allure manque dans la suite prescrite : le budget ne peut pas être estimé sans l'inventer.")
        val inRest = session.stage == Stage.REST || session.stage == Stage.PAUSED && session.previous == Stage.REST
        val restMillis = if (inRest) {
            val timer = session.timer ?: return unavailable("Le repos actuel est libre : sa durée restante est inconnue.")
            SessionTime.remaining(timer, clock).millis ?: return unavailable("L'origine du repos a changé : sa durée restante est inconnue.")
        } else 0L
        fun estimate(steps: List<Step>): Long = restMillis + if (steps.isEmpty()) 0L
            else Coach.estimateMinutes(session.plan.copy(steps = steps)) * 60_000L
        fun fits(value: Long) = ((value + 999) / 1000) * 1000 < availableMillis
        val before = estimate(projected)
        val facts = listOf(
            if (basis == LiveBudgetBasis.TOTAL) "Budget demandé : $minutes min au total, depuis le début, pauses comprises."
                else "Budget demandé : $minutes min restant depuis ta demande ; le temps de revue est déduit.",
            observed?.let { "Durée mesurée depuis le début : ${HumanDuration.seconds(it / 1000)} (pauses comprises)." }
                ?: "Durée depuis le début inconnue : aucun total n'est déduit.",
            "Estimation Coach arrondie à la minute, avec repos interséries prescrits ; le repos actuel est mesuré séparément. Le rythme réel et les transitions peuvent varier. Une estimation égale à la limite ne suffit pas : la proposition reste strictement en dessous.",
            "Pour les répétitions, Coach estime 4 secondes par répétition : ce n'est pas ton tempo mesuré. Les distances n'utilisent qu'une allure déjà prescrite.",
            "Les étapes remises à plus tard restent incluses dans l'estimation ; aucune étape n'est déclarée passée pour tenir le budget.",
            "La dose complète de l'étape en cours reste estimée : un minuteur écoulé ne prouve pas sa réalisation.")
        if (fits(before)) return LiveBudgetProposal(factsFr = facts +
            "La suite prévue tient déjà dans ce budget estimé : aucune réduction n'est proposée.",
            estimatedRemainingSeconds = (before + 999) / 1000, observedMillis = observed)

        data class Choice(val edit: PlanEdit, val estimate: Long, val review: List<String>)
        val choices = mutableListOf<Choice>()
        val partialChoices = mutableListOf<Choice>()
        for (target in active) {
            if (target.id == session.current || target.id in session.pending || session.actual.any { it.step == target.id } ||
                target.block !in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) || target.prepares != null ||
                session.plan.steps.any { it.prepares == target.id && it.id !in session.done } ||
                active.any { target.id in it.dependsOn }) continue
            val used = session.plan.steps.map { it.id }.toSet()
            var suffix = 1
            while ("${target.id}-court-$suffix" in used) suffix++
            fun changed(step: Step) = step.copy(id = "${target.id}-court-$suffix",
                dependsOn = SpecificWarmup.remainingPrerequisites(session, target), adjustment = null, suggestion = null)
            fun estimateWith(step: Step) = estimate(projected.map { if (it.id == target.id) step else it })
            val doseFields = listOfNotNull(target.reps, target.seconds, target.distanceM).size
            val minimum = when {
                doseFields != 1 -> target.copy(sets = 1)
                target.seconds != null -> target.copy(sets = 1, seconds = 1)
                target.reps != null -> target.copy(sets = 1, reps = 1)
                else -> target.copy(sets = 1) // Distance conservée : aucune précision de mesure inventée.
            }
            var reduced: Step? = null
            for (sets in target.sets - 1 downTo 1) {
                val trial = target.copy(sets = sets)
                if (fits(estimateWith(trial))) { reduced = trial; break }
            }
            if (reduced == null) {
                if (minimum != target && fits(estimateWith(minimum)) && doseFields == 1 && (target.seconds != null || target.reps != null)) {
                    var low = 1
                    var high = target.seconds ?: requireNotNull(target.reps)
                    while (low < high) {
                        val middle = low + (high - low + 1) / 2
                        val trial = if (target.seconds != null) target.copy(sets = 1, seconds = middle)
                            else target.copy(sets = 1, reps = middle)
                        if (fits(estimateWith(trial))) low = middle else high = middle - 1
                    }
                    reduced = if (target.seconds != null) target.copy(sets = 1, seconds = low)
                        else target.copy(sets = 1, reps = low)
                }
            }
            val step = reduced?.let(::changed)
            if (step == null) {
                if (remainingEdits > 1 && minimum != target && estimateWith(minimum) < before) {
                    val edit = PlanEdit(PlanEditKind.REPLACE, target.id, changed(minimum))
                    val review = runCatching { LiveSessionEditing.review(pack, input, session, edit, clock.wall) }.getOrNull()
                    if (review != null) partialChoices += Choice(edit, estimateWith(minimum), review)
                }
                continue
            }
            val edit = PlanEdit(PlanEditKind.REPLACE, target.id, step)
            val review = runCatching { LiveSessionEditing.review(pack, input, session, edit, clock.wall) }.getOrNull() ?: continue
            choices += Choice(edit, estimateWith(step), review)
        }
        val best = choices.maxByOrNull { it.estimate }
        if (best == null) {
            val first = partialChoices.minByOrNull { it.estimate }
            if (first != null) {
                val next = simulate(session, first.edit, clock)
                val tail = prepare(pack, input, next, minutes, basis, clock, requestedAt, remainingEdits - 1)
                if (tail.edits.isNotEmpty() && tail.finalPlan != null && tail.unavailableFr == null) {
                    val old = session.plan.steps.single { it.id == first.edit.target }
                    return LiveBudgetProposal(factsFr = (facts + listOf("Avant : ${old.label()}.",
                        "Après : ${requireNotNull(first.edit.step).label()}.") + first.review + tail.factsFr +
                        "Les ${tail.edits.size + 1} changements forment une seule proposition à confirmer intégralement.").distinct(),
                        estimatedRemainingSeconds = tail.estimatedRemainingSeconds, observedMillis = observed,
                        edits = listOf(first.edit) + tail.edits, finalPlan = tail.finalPlan)
                }
            }
            return LiveBudgetProposal(factsFr = facts, unavailableFr =
                "Le moteur n'a pas établi de réduction valide sous ce budget, en au plus $MAX_EDITS changements, avec l'étape en cours, les faits et les prérequis conservés. Choisis un budget plus large ou arrête explicitement la séance.",
                estimatedRemainingSeconds = (before + 999) / 1000, observedMillis = observed)
        }
        val old = session.plan.steps.single { it.id == best.edit.target }
        return LiveBudgetProposal(best.edit, facts + listOf(
            "Avant : ${old.label()}.", "Après : ${requireNotNull(best.edit.step).label()}.",
            "Suite estimée : ${HumanDuration.seconds((best.estimate + 999) / 1000)} au lieu de ${HumanDuration.seconds((before + 999) / 1000)}.",
            "Seules des étapes futures non commencées sont réduites. Les charges, repos, consignes et séries déjà enregistrées restent conservés.") + best.review,
            estimatedRemainingSeconds = (best.estimate + 999) / 1000, observedMillis = observed,
            finalPlan = simulate(session, best.edit, clock).plan)
    }

    private fun simulate(source: Session, edit: PlanEdit, clock: BenchmarkClock): Session {
        var index = 1
        while ("budget-preview-$index" in source.actions) index++
        return SessionReducer.apply(source, Action("budget-preview-$index", source.id, ActionKind.EDIT_PLAN,
            clock.wall, clock.mono, clock.boot, edit = edit))
    }

    fun review(pack: Pack, input: Input, source: Session, shown: LiveBudgetProposal, minutes: Int, basis: LiveBudgetBasis,
        clock: BenchmarkClock, requestedAt: BenchmarkClock): LiveBudgetReview {
        require(shown.source == source) { "La séance présentée a changé. Relis sa proposition actuelle." }
        val fresh = propose(pack, input, source, minutes, basis, clock, requestedAt)
        require(fresh.unavailableFr == null && fresh.edits.isNotEmpty() && fresh.edits == shown.edits && fresh.finalPlan == shown.finalPlan) {
            fresh.unavailableFr ?: "Le temps ou la proposition a changé. Relis le plan final avant de confirmer."
        }
        return LiveBudgetReview(source, minutes, basis, requestedAt, fresh.edits.toList(), requireNotNull(fresh.finalPlan), fresh.factsFr)
    }

    /** Rejoué dans la transaction du dépôt, avant son unique écriture de séance. */
    fun replay(pack: Pack, input: Input, review: LiveBudgetReview, clock: BenchmarkClock, actionIds: List<String>,
        current: Session = review.source): Session {
        require(current == review.source) { "La séance a changé après sa revue." }
        require(review.edits.size in 1..MAX_EDITS && actionIds.size == review.edits.size && actionIds.distinct().size == actionIds.size &&
            actionIds.all { it.isNotBlank() && it.length <= 200 && it !in review.source.actions }) { "Identités d'édition invalides." }
        val fresh = propose(pack, input, review.source, review.minutes, review.basis, clock, review.requestedAt)
        require(fresh.unavailableFr == null && fresh.edits == review.edits && fresh.finalPlan == review.finalPlan) {
            fresh.unavailableFr ?: "Le budget ou le plan final a changé. Vérifie à nouveau la réduction."
        }
        var result = review.source
        review.edits.forEachIndexed { index, edit ->
            LiveSessionEditing.review(pack, input, result, edit, clock.wall)
            result = SessionReducer.apply(result, Action(actionIds[index], result.id, ActionKind.EDIT_PLAN,
                clock.wall, clock.mono, clock.boot, edit = edit))
            require(result.actual == review.source.actual && result.current == review.source.current &&
                result.stage == review.source.stage && result.previous == review.source.previous && result.done == review.source.done &&
                result.timer == review.source.timer && result.workTimer == review.source.workTimer && result.finished == review.source.finished) {
                "Le réalisé, l'étape en cours et ses minuteurs doivent rester conservés."
            }
        }
        require(result.plan == review.finalPlan) { "Le plan final diffère de celui présenté." }
        val source = review.source
        result = result.copy(planUndo = PlanEditUndo(actionIds.last(), result.actions.size, source.plan, source.current,
            source.stage, source.previous, source.pending, source.skipped, source.timer, source.workTimer,
            source.resumeWorkTimer, source.retired, source.plannedReference))
        require(LiveSessionEditing.validUndo(result)) { "L'annulation de cette adaptation ne peut pas être garantie." }
        return result
    }
}
