package com.programmesport

enum class LiveBudgetBasis { TOTAL, REMAINING }

/** Proposition éphémère : seul l'edit canonique confirmé peut devenir une action du journal. */
data class LiveBudgetProposal(val edit: PlanEdit? = null, val factsFr: List<String> = emptyList(),
    val unavailableFr: String? = null, val estimatedRemainingSeconds: Long? = null, val observedMillis: Long? = null)

object LiveBudgetAdaptation {
    fun validMinutes(minutes: Int) = minutes in 1..1440

    fun propose(pack: Pack, input: Input, session: Session, minutes: Int, basis: LiveBudgetBasis,
        clock: BenchmarkClock, requestedAt: BenchmarkClock = clock): LiveBudgetProposal {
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
        if (before < availableMillis) return LiveBudgetProposal(factsFr = facts +
            "La suite prévue tient déjà dans ce budget estimé : aucune réduction n'est proposée.",
            estimatedRemainingSeconds = (before + 999) / 1000, observedMillis = observed)

        data class Choice(val edit: PlanEdit, val estimate: Long, val review: List<String>)
        val choices = mutableListOf<Choice>()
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
            var reduced: Step? = null
            for (sets in target.sets - 1 downTo 1) {
                val trial = target.copy(sets = sets)
                if (estimateWith(trial) < availableMillis) { reduced = trial; break }
            }
            if (reduced == null) {
                val doseFields = listOfNotNull(target.reps, target.seconds, target.distanceM).size
                val minimum = when {
                    doseFields != 1 -> null // Ne pas désolidariser une durée et une distance/répétition liées.
                    target.seconds != null -> target.copy(sets = 1, seconds = 1)
                    target.reps != null -> target.copy(sets = 1, reps = 1)
                    // Distance seule : conserver unités/allure et ne jamais inventer une précision de mesure.
                    else -> null
                }
                if (minimum != null && estimateWith(minimum) < availableMillis) {
                    var low = 1
                    var high = target.seconds ?: requireNotNull(target.reps)
                    while (low < high) {
                        val middle = low + (high - low + 1) / 2
                        val trial = if (target.seconds != null) target.copy(sets = 1, seconds = middle)
                            else target.copy(sets = 1, reps = middle)
                        if (estimateWith(trial) < availableMillis) low = middle else high = middle - 1
                    }
                    reduced = if (target.seconds != null) target.copy(sets = 1, seconds = low)
                        else target.copy(sets = 1, reps = low)
                }
            }
            val step = reduced?.let(::changed) ?: continue
            val edit = PlanEdit(PlanEditKind.REPLACE, target.id, step)
            val review = runCatching { LiveSessionEditing.review(pack, input, session, edit, clock.wall) }.getOrNull() ?: continue
            choices += Choice(edit, estimateWith(step), review)
        }
        val best = choices.maxByOrNull { it.estimate }
            ?: return LiveBudgetProposal(factsFr = facts, unavailableFr =
                "Ce budget n'est pas atteignable par une adaptation unique sûre de la suite. L'étape en cours, les prérequis, l'échauffement et le retour au calme restent conservés. Choisis un budget plus large ou arrête explicitement la séance.",
                estimatedRemainingSeconds = (before + 999) / 1000, observedMillis = observed)
        val old = session.plan.steps.single { it.id == best.edit.target }
        return LiveBudgetProposal(best.edit, facts + listOf(
            "Avant : ${old.label()}.", "Après : ${requireNotNull(best.edit.step).label()}.",
            "Suite estimée : ${HumanDuration.seconds((best.estimate + 999) / 1000)} au lieu de ${HumanDuration.seconds((before + 999) / 1000)}.",
            "Seule une étape future non commencée est réduite. Les charges, repos, consignes et séries déjà enregistrées restent conservés.") + best.review,
            estimatedRemainingSeconds = (best.estimate + 999) / 1000, observedMillis = observed)
    }
}
