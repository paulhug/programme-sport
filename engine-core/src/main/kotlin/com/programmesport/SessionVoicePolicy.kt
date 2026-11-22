package com.programmesport

/** Observes the canonical session; never advances a timer or validates a result. */
class SessionVoicePolicy {
    data class Update(val invalidate: Boolean, val text: String? = null)
    private var previous: Session? = null
    private var announcedTimer: Timer? = null

    fun clear() { previous = null; announcedTimer = null }

    fun update(s: Session, now: BenchmarkClock, name: (String) -> String, explicit: Boolean = false, detailed: Boolean = explicit): Update {
        val old = previous
        previous = s
        val changed = old != s
        if (s.finished != null) return Update(changed || explicit)
        // Une relecture demandée pendant la pause doit dire l'état. Sinon le bouton
        // « Relire » coupe la voix et ne dit rien. L'annonce automatique de la pause
        // reste silencieuse : la personne vient de la demander à l'écran.
        if (s.stage == Stage.PAUSED) {
            return if (explicit) Update(true, "Séance en pause. Reprends quand tu veux.")
            else Update(changed)
        }
        val timer = s.timer ?: s.workTimer
        if (explicit) {
            // Explicit replay may read today's state, but must not replay an expired deadline later.
            if (timer != null && SessionTime.remaining(timer, now).millis == 0L) announcedTimer = timer
            return Update(true, words(s, now, name, detailed))
        }
        // A service/recreated observer first establishes its baseline, without replaying old instructions.
        if (old == null || old.id != s.id) { announcedTimer = timer; return Update(true) }
        if (changed) {
            if (timer != (old.timer ?: old.workTimer)) announcedTimer = null
            val correction = s.timelineActions.lastOrNull()?.kind in setOf(
                ActionKind.EDIT_RESULT, ActionKind.UNDO_LAST, ActionKind.RESET_STEP,
                ActionKind.RESET_SESSION, ActionKind.EDIT_PLAN, ActionKind.UNDO_PLAN_EDIT,
            )
            if (correction) {
                // Retire past/unknown deadlines, while preserving the legitimate future end of an unchanged timer.
                val future = timer?.let { SessionTime.remaining(it, now).millis?.let { remaining -> remaining > 0 } } == true
                announcedTimer = if (future) null else timer
                return Update(true)
            }
            if (old.current != s.current || old.stage != s.stage)
                return Update(true, words(s, now, name, false))
            return Update(true)
        }
        if (timer != null && timer != announcedTimer && timer.frozen == null &&
            SessionTime.remaining(timer, now).millis == 0L) {
            announcedTimer = timer
            val lateBy = now.mono - timer.mono - (timer.durationMillis ?: timer.seconds.toLong() * 1000)
            if (lateBy in 0..5000)
                return Update(true, if (s.stage == Stage.REST) "Temps de repos prévu écoulé. Reprends quand tu veux."
                    else "Durée prévue écoulée. Confirme uniquement l’effort réellement effectué.")
        }
        return Update(false)
    }

    private fun words(s: Session, now: BenchmarkClock, name: (String) -> String, detailed: Boolean): String {
        if (s.stage == Stage.REST) {
            val remaining = s.timer?.let { SessionTime.remaining(it, now).millis }
            return when {
                remaining == null -> "Repos. Le temps restant est inconnu. Reprends quand tu veux."
                remaining == 0L -> "Temps de repos prévu écoulé. Reprends quand tu veux."
                else -> "Repos. Temps restant : ${SpokenPrescription.duration(((remaining + 999) / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())}."
            }
        }
        val current = s.plan.steps.firstOrNull { it.id == s.current }
        val step = if (s.stage == Stage.TRANSITION) {
            fun available(step: Step) = step.id !in s.done + s.pending + s.skipped && s.done.containsAll(step.dependsOn)
            current?.takeIf(::available) ?: s.plan.steps.firstOrNull(::available)
        } else current
        if (step == null) return "Consulte la séance à l’écran pour choisir la suite ou terminer."
        val intro = if (s.stage == Stage.TRANSITION) "Prochaine étape." else when (step.block) {
            Block.WARMUP -> "Échauffement."
            Block.COOLDOWN -> "Retour au calme."
            else -> "Exercice."
        }
        val ordinal = s.actual.count { it.step == step.id } + 1
        val context = step.presentation?.takeIf { it.exercise == step.exercise && it.block == step.block }?.titleFr
            ?.takeIf { it != name(step.exercise) }?.removePrefix("${name(step.exercise)} · ")?.let { "$it. " }.orEmpty()
        val dose = if (detailed) SpokenPrescription.detailed(step) else SpokenPrescription.short(step)
        val unit = if (step.exercise == CombatTraining.EXERCISE) "Round" else "Série"
        val timerWords = if (s.stage != Stage.TRANSITION) s.workTimer?.let { work ->
            val remaining = SessionTime.remaining(work, now).millis
            val paused = if (work.frozen != null) "Chronomètre du travail en pause. " else ""
            paused + when {
                remaining == null -> "Temps restant du chronomètre inconnu. Confirme uniquement ce qui a réellement été effectué."
                remaining == 0L -> "Durée prévue écoulée. Confirme uniquement l’effort réellement effectué."
                else -> "Temps restant du chronomètre : ${SpokenPrescription.duration((1 + (remaining - 1) / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())}."
            }
        }.orEmpty() else ""
        return listOf("$intro ${name(step.exercise)}. ${context}$unit $ordinal sur ${step.sets}.",
            timerWords, "Travail prévu : $dose").filter { it.isNotBlank() }.joinToString(" ").take(1400)
    }
}
