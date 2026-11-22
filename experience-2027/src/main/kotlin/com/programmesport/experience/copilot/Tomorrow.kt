package com.programmesport.experience.copilot

import com.programmesport.Block
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineRef
import java.time.Instant

/**
 * La séance de demain, la veille au soir (DIRECTION-CLAUDE §8.5). Seulement une intention réellement présente au planning
 * (prévue, ou proposée par le Coach) ; rien n'est créé ni programmé ici. Ce que le planning ne dit pas est dit comme
 * manquant, jamais complété.
 */
data class TomorrowPreview(
    val titleFr: String,
    val whenFr: String,
    val natureFr: String,
    val sourceFr: String,
    val exercisesFr: List<String>,
    val equipmentFr: List<String>,
    /** Réserves et informations manquantes, chacune en une phrase. */
    val reservesFr: List<String>,
    val action: AskAction,
    val actionFr: String,
    val loads: List<com.programmesport.TomorrowLoad> = emptyList(),
    val durationFr: String? = null,
    val equipmentKnown: Boolean = false,
) {
    val descriptionFr: String
        get() = buildList {
            add("Demain, $whenFr : $titleFr ($natureFr)")
            if (exercisesFr.isNotEmpty()) add("Exercices : ${exercisesFr.joinToString(", ")}")
            listOfNotNull(if (equipmentKnown && equipmentFr.isEmpty()) "Sans matériel" else equipmentFr.takeIf { it.isNotEmpty() }?.joinToString(", "), durationFr).joinToString(" · ").takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(". ") + "."
}

object Tomorrow {
    /** « La veille au soir » : à partir de cette heure locale. */
    const val EVENING_HOUR = 17
    private const val MAX_EXERCISES = 4

    fun isEvening(w: SelfWorld): Boolean = Instant.ofEpochMilli(w.now).atZone(w.zone).hour >= EVENING_HOUR

    /** L'intention de demain ; [eveningOnly] : null avant [EVENING_HOUR]. */
    fun preview(w: SelfWorld, eveningOnly: Boolean = true): TomorrowPreview? {
        if (eveningOnly && !isEvening(w)) return null
        val tomorrow = w.today.plusDays(1)
        val e = w.future.filter { it.day == tomorrow && (it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED) }
            .sortedWith(compareBy({ if (it.nature == Nature.PLANNED) 0 else 1 }, { it.at })).firstOrNull() ?: return null
        val planId = when(val ref=e.ref) {
            is TimelineRef.ProposalRef -> ref.planId
            is TimelineRef.ActivityRef -> ref.id
            else -> null
        }
        val plan = planId?.let { w.plans[it] }
        val steps = plan?.steps.orEmpty()
        val main = (steps.filter { it.block == Block.MAIN } + steps).map { it.exercise }.distinct()
        val exercises = main.take(MAX_EXERCISES).map(w::exerciseFr)
        val equipment = steps.flatMap { s -> w.pack?.exercises?.firstOrNull { it.id == s.exercise }?.equipment.orEmpty() }.distinct()
            .map { id -> w.pack?.equipment?.firstOrNull { it.id == id }?.name ?: id.replace('_', ' ').replaceFirstChar { it.uppercase() } }
        val loads = com.programmesport.JournalNovelties.loadReadings(steps,w.pack,w.pains,w.now,
            if(e.ref is TimelineRef.ActivityRef) "PLANNED_TARGET" else "COACH_STEP")
        val reserves = buildList {
            if (plan == null) add("Le planning ne détaille pas encore son contenu")
            else if (main.size > MAX_EXERCISES) add("Et ${main.size - MAX_EXERCISES} autre${if (main.size - MAX_EXERCISES > 1) "s" else ""} exercice${if (main.size - MAX_EXERCISES > 1) "s" else ""}")
            w.activePains().forEach { add("Douleur déclarée (${it.zone}) : le Coach en tient compte") }
            loads.flatMap {it.incompatibleRules}.distinct().forEach { add("Restriction déclarée : $it. Cette étape doit être revue.") }
            if(com.programmesport.RestrictionGate.redFlag(w.pains,w.now)) add("Un signal d’alerte déclaré empêche la validation de l’effort.")
            if (e.nature == Nature.PROPOSED) add("Proposée, pas engagée : rien n'est programmé sans ton choix")
        }
        val action = planId?.takeIf { plan != null }?.let { AskAction.PreviewPlan(it) } ?: AskAction.OpenPlanning
        val time = Instant.ofEpochMilli(e.at).atZone(w.zone)
        val whenFr = "${time.hour} h" + if (time.minute == 0) "" else " ${time.minute.toString().padStart(2, '0')}"
        val duration = plan?.takeIf { it.steps.isNotEmpty() }?.let { com.programmesport.HumanDuration.minutes(com.programmesport.PlanDurationPresentation.minutes(it).toLong()) }
            ?: e.seconds?.takeIf { it > 0 }?.let { com.programmesport.HumanDuration.seconds(it) }
        val equipmentKnown = steps.isNotEmpty() && w.pack != null && steps.all { step -> w.pack.exercises.any { it.id == step.exercise } }
        return TomorrowPreview(com.programmesport.SessionTitlePresentation.title(e.titleFr), whenFr, if (e.nature == Nature.PROPOSED) "proposé par le Coach" else "prévu", e.sourceFr,
            exercises, equipment, reserves, action, if (action is AskAction.PreviewPlan) "Voir la séance" else "Voir le planning", loads, duration, equipmentKnown)
    }

    /** Le planning connaît un avenir (14 jours) mais rien aujourd'hui : un vrai jour de repos, sans pression. */
    fun restDay(w: SelfWorld): Boolean {
        val today = w.today
        val upcoming = w.future.filter { (it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED) && !it.day.isBefore(today) && it.day.isBefore(today.plusDays(15)) }
        return upcoming.isNotEmpty() && upcoming.none { it.day == today }
    }
}
