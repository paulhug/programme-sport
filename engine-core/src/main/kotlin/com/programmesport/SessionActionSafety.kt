package com.programmesport

/** Existing application restrictions, shared by screen and notification at commit time. */
object SessionActionSafety {
    enum class Reason(val publicSentence: String) {
        ACTIVE_ALERT("Effort interrompu : signal d’alerte actif. En urgence : 15 ou 112."),
        ACTIVE_RESTRICTION("Restriction active : passer cette étape ou terminer la séance."),
    }

    /** Only these fixed safety sentences are suitable for presentation to the person. */
    class Refusal(val reason: Reason) : IllegalArgumentException(reason.publicSentence)

    fun check(s: Session, a: Action, pains: List<Pain>, pack: Pack) {
        val pain = pains.filter { it.status != "resolved" && (it.until == null || it.until!! > a.at) }
        if (a.kind in setOf(ActionKind.RESUME, ActionKind.READY, ActionKind.VALIDATE))
            if (pain.any { it.redFlag }) throw Refusal(Reason.ACTIVE_ALERT)
        if (a.kind == ActionKind.VALIDATE) {
            val step = s.plan.steps.first { it.id == s.current }
            val e = pack.exercises.first { it.id == step.exercise }
            if (pain.any { p ->
                ("zone" in p.rules && BodyLocation.affects(p.zone, e.zones)) ||
                ("no_run" in p.rules && e.type == "run") || ("no_impact" in p.rules && e.impact) ||
                ("no_heavy" in p.rules && step.hard) || ("no_overhead" in p.rules && e.overhead) ||
                ("no_deep_squat" in p.rules && RestrictionGate.isDeepSquat(e.id))
            }) throw Refusal(Reason.ACTIVE_RESTRICTION)
        }
    }
}
