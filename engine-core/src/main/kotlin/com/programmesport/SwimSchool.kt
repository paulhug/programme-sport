package com.programmesport

/** Pedagogical focus from the canonical crawl sheet; never a measured swimming qualification. */
object SwimSchool {
    val focuses = linkedMapOf("ENDURANCE" to "Nage habituelle", "BREATHING" to "Respiration régulière",
        "ALIGNMENT" to "Alignement du corps", "COORDINATION" to "Coordination complète")
    private const val PREFIX = "swim-school:"
    fun prepare(plan: Plan, part: WorkoutGuidedPart, pack: Pack, autonomous: Boolean): Plan {
        if (part.swimFocus == "ENDURANCE") return plan
        require(autonomous) {
            "Cette progression s’adresse aux personnes sachant déjà nager en autonomie. Pour apprendre à flotter ou à nager, demandez un enseignement encadré ; aucun exercice aquatique autonome n’est lancé."
        }
        val length = requireNotNull(part.poolLengthM) { "Renseignez la longueur réelle du bassin." }
        require(length.isFinite() && length in 5.0..100.0)
        val technique = pack.exercises.single { it.id == "swim_freestyle" }.technique
        val focus = when (part.swimFocus) {
            "BREATHING" -> technique.breathing
            "ALIGNMENT" -> technique.checks.joinToString(" ")
            "COORDINATION" -> technique.execution
            else -> error("Objectif pédagogique inconnu.")
        }
        return plan.copy(name = "École de natation · ${focuses.getValue(part.swimFocus)}",
            steps = plan.steps.flatMap { step ->
                if (step.exercise != "swim_freestyle" || step.block != Block.MAIN) listOf(step)
                else {
                    val each = minOf((step.seconds ?: 0) / 3, 60)
                    require(each >= 15) { "Volume disponible insuffisant pour cette progression." }
                    (1..3).map { n -> step.copy(id = "${step.id}-school-$n", sets = 1, seconds = each,
                        rest = if (n < 3) 60 else 0, distanceM = null,
                        presentation = StepPresentation(step.exercise, step.block, "Crawl · ${focuses.getValue(part.swimFocus)} · passage $n sur 3"),
                        instruction = "$focus Nage facile pendant $each secondes au plus ; arrêtez-vous au bord si la respiration ou le geste se dégrade. " +
                            "Le repos se prend au bord, jamais en apnée. Bassin déclaré : ${number(length)} m. Comptez uniquement les longueurs réellement terminées ; aucune distance automatique.",
                        purpose = "$PREFIX${part.swimFocus}. Travail technique déclaré, sans certification de niveau.") }
                }
            })
    }
    data class Progress(val sessions: Int, val confirmed: Int, val lastFocus: String?)
    fun progress(activities: List<Activity>): Progress {
        val school = activities.mapNotNull { activity ->
            val targets = activity.targets.filter { it.purpose.startsWith(PREFIX) }
            val actual = activity.sets.filter { set -> targets.any { it.id == set.step } }
            if (actual.isEmpty()) null else Triple(activity.at, targets, actual)
        }.sortedByDescending { it.first }
        return Progress(school.size, school.count { (_, targets, actual) ->
            targets.all { target -> actual.any { it.step == target.id && it.techniqueOk == true && (it.seconds ?: 0) >= 15 } }
        }, school.firstOrNull()?.second?.firstOrNull()?.purpose?.removePrefix(PREFIX)?.substringBefore('.'))
    }
    /** Three self-reported exposures suggest another focus; this is not a skill test or a dose increase. */
    fun suggestedFocus(activities: List<Activity>): String =
        listOf("BREATHING","ALIGNMENT","COORDINATION").firstOrNull { focus ->
            progress(activities.filter { a -> a.targets.any { it.purpose.startsWith("$PREFIX$focus.") } }).confirmed < 3
        } ?: "COORDINATION"
}
