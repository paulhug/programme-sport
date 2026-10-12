package com.programmesport

/**
 * One family of training programme, as the 0.37 recette named them.
 *
 * ## What the audit found before any term was changed
 *
 * The recette observed that "Programmes" and "Programmes d'objectifs" look redundant while the
 * underlying concepts may not be. Reading the code settles it: they are **not** redundant, and
 * neither is a duplicate of the other — but neither is named for what it does, and a third usage
 * exists without ever being called a programme at all.
 *
 *  * `programs` opens `RunningProgramsScreen`, whose own title is *"Programme de course
 *    adaptatif"*: it derives the next running sessions from the active running goal. It is not a
 *    library of programmes, which is what its "Plus" subtitle ("Séances construites et modèles")
 *    led one to expect.
 *  * `goal-projects` opens `GoalProgramsScreen`: a `GoalProgram` groups several `Goal`s and lends
 *    them a shared priority and deadline. That is a container, not a plan.
 *  * `Coach.build` produces the multisport trajectory from level, history, recovery, constraints
 *    and availability — precisely usage A of the recette — and is never presented as a programme.
 *  * `builder` ("Composer une séance") is usage C, likewise never presented as one.
 *
 * So the defect is taxonomy and navigation, not the data model: **no schema changes here.** The
 * three usages already exist, scattered across destinations named after their implementation.
 * This module names them once, as data, so the UI stops deciding the taxonomy screen by screen —
 * which is how the two "Programmes" came to look alike in the first place.
 */
enum class ProgramFamily(val title: String, val explanation: String) {
    /**
     * Built from level, history, recovery, constraints, availability and the sports actually
     * practised — without requiring a dated target.
     */
    ADAPTIVE_PLAN(
        "Plan adaptatif",
        "Construit à partir de votre niveau, de votre historique, de votre récupération, de vos " +
            "contraintes et de vos disponibilités. Aucune échéance n'est nécessaire.",
    ),

    /** Tied to a precise result: 5 km en 18 min, palier 13 au Luc Léger, une sélection, une date. */
    GOAL_PLAN(
        "Plan d'objectif",
        "Associé à un résultat précis et, le plus souvent, à une échéance. C'est lui qui produit " +
            "des phases, des jalons et des temps de passage.",
    ),

    /** A session the person wants now, outside any plan. */
    FREE_SESSION(
        "Séance libre",
        "Une séance que vous composez ou demandez ponctuellement, en dehors de tout plan.",
    ),
}

/**
 * One line of the Programmes hub. [destination] is an existing navigation identifier: this
 * module reorganises what the application already offers, it does not invent screens.
 */
data class ProgramEntry(
    val family: ProgramFamily,
    val id: String,
    val title: String,
    val subtitle: String,
    val destination: String,
    /** Optional identifier to open within [destination] (a goal, a programme). */
    val destinationId: String? = null,
)

object TrainingPrograms {

    /** Statuses that mean the goal is being trained for right now. */
    private val LIVE = setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)

    /** Running metrics of the content pack share this prefix (`run_5k_seconds`, `run_10k_…`). */
    private const val RUNNING_METRIC_PREFIX = "run_"

    /**
     * A goal produces a *plan d'objectif* once it names a result to reach. Without a target it
     * is a direction, which is what the adaptive plan already serves — so it is deliberately not
     * duplicated into both families.
     */
    fun isGoalPlan(goal: Goal): Boolean = goal.status in LIVE && (goal.target != null || goal.deadline != null)

    fun overview(
        goals: List<Goal>,
        programs: List<GoalProgram>,
        now: Long,
        activitiesRecorded: Int = 0,
        activities:List<Activity> = emptyList(),
    ): List<ProgramEntry> {
        val entries = mutableListOf<ProgramEntry>()

        entries += ProgramEntry(
            family = ProgramFamily.ADAPTIVE_PLAN,
            id = "adaptive",
            title = "Ma progression générale",
            subtitle = if (activitiesRecorded == 0)
                "Se construira dès vos premières séances ou vos premiers repères."
            else "Séances proposées au jour le jour selon votre forme et vos contraintes.",
            destination = "coach",
        )

        // Le programme de course adaptatif dérive les prochaines séances de l'objectif de course
        // actif : c'est un plan adaptatif, spécialisé. Il n'était atteignable que par
        // « Plus → Programmes » avant ce cycle ; l'inscrire ici le garde à un tap au lieu de le
        // laisser derrière les seuls Tests guidés.
        if (goals.any { it.status in LIVE && it.metric.startsWith(RUNNING_METRIC_PREFIX) }) {
            entries += ProgramEntry(
                family = ProgramFamily.ADAPTIVE_PLAN,
                id = "running",
                title = "Prochaines séances de course",
                subtitle = "Endurance, spécifique, appuis et mobilité, dérivés de votre objectif de course.",
                destination = "running-program",
            )
        }

        val livePrograms = programs.filter { it.status == GoalProgramStatus.ACTIVE }
        livePrograms.sortedBy { it.title }.forEach { program ->
            val children = goals.filter { it.programId == program.id && it.status in LIVE }
            entries += ProgramEntry(
                family = ProgramFamily.GOAL_PLAN,
                id = program.id,
                title = program.title,
                subtitle = subtitleForProgram(children.size, program.defaultDeadline, now),
                destination = "goal-projects",
                destinationId = program.id,
            )
        }

        if(programs.any { it.status!=GoalProgramStatus.ACTIVE })entries+=ProgramEntry(
            ProgramFamily.GOAL_PLAN,"saved-programs","Programmes en pause ou archivés",
            "Tous vos programmes enregistrés restent consultables.","goal-projects")

        // A goal already carried by a programme is shown once, through that programme: listing
        // it twice is exactly the duplication the recette asked to remove.
        val grouped = livePrograms.map { it.id }.toSet()
        goals.filter { isGoalPlan(it) && it.programId !in grouped }
            .sortedWith(compareByDescending<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.name })
            .forEach { goal ->
                entries += ProgramEntry(
                    family = ProgramFamily.GOAL_PLAN,
                    id = goal.id,
                    title = goal.name,
                    subtitle = subtitleForGoal(goal, now),
                    destination = "roadmap",
                    destinationId = goal.id,
                )
            }

        val planned=activities.filter { it.state==ActivityState.PLANNED }.sortedBy { it.at }
        planned.take(20).forEach { activity->entries+=ProgramEntry(
            ProgramFamily.FREE_SESSION,"planned:${activity.id}",
            "Séance prévue · "+when(activity.sport) { "run"->"Course";"bike"->"Vélo";"walk"->"Marche";"strength"->"Musculation";else->activity.sport },
            java.time.Instant.ofEpochMilli(activity.at).atZone(java.time.ZoneId.of(activity.zone)).toLocalDateTime().toString().replace('T',' '),
            "activity",activity.id)
        }
        if(planned.size>20)entries+=ProgramEntry(ProgramFamily.FREE_SESSION,"all-sessions","Toutes les séances enregistrées",
            "20 séances prévues affichées ici ; toutes restent dans le journal.","progress")

        entries += ProgramEntry(
            family = ProgramFamily.FREE_SESSION,
            id = "builder",
            title = "Composer une séance",
            subtitle = "Choisir les exercices, les séries et les charges vous-même.",
            destination = "builder",
        )
        entries += ProgramEntry(
            family = ProgramFamily.FREE_SESSION,
            id = "ask",
            title = "Demander une séance",
            subtitle = "Décrire ce que vous voulez faire aujourd'hui, ou ce qui vous en empêche.",
            destination = "assistant",
        )

        return entries
    }

    fun byFamily(entries: List<ProgramEntry>): Map<ProgramFamily, List<ProgramEntry>> =
        ProgramFamily.entries.associateWith { family -> entries.filter { it.family == family } }

    private fun subtitleForProgram(children: Int, deadline: Long?, now: Long): String {
        val goalsPart = when (children) {
            0 -> "Aucun objectif actif pour l'instant"
            1 -> "1 objectif"
            else -> "$children objectifs"
        }
        return goalsPart + (deadlinePart(deadline, now)?.let { " · $it" } ?: "")
    }

    private fun subtitleForGoal(goal: Goal, now: Long): String {
        val target = goal.target?.let { value ->
            val rendered = if (value == value.toLong().toDouble()) value.toLong().toString()
            else value.toString().replace('.', ',')
            "Cible $rendered ${goal.unit}".trim()
        }
        return listOfNotNull(target, deadlinePart(goal.deadline, now)).joinToString(" · ")
            .ifBlank { "Objectif suivi sans cible chiffrée" }
    }

    /** Never a fabricated forecast: only the distance to a date the person set themselves. */
    private fun deadlinePart(deadline: Long?, now: Long): String? {
        if (deadline == null) return null
        val days = GoalDates.days(deadline, now)
        return when {
            days < 0 -> "échéance dépassée"
            days == 0L -> "échéance aujourd'hui"
            days == 1L -> "dans 1 jour"
            days < 21 -> "dans $days jours"
            else -> "dans ${days / 7} semaines"
        }
    }
}
