package com.programmesport.experience.planning

/*
 * Objectifs, programme et planning (décision §A.7). L'agenda dit à quoi sert une séance proposée et pour quels objectifs
 * le Coach place ses séances, avec seulement ce que le moteur expose : la liste `Coach.focusedGoals` que
 * `SportPlanner.plan` parcourt, les objectifs servis de chaque proposition (`goalsServed`), le programme de chaque
 * objectif (`Goal.programId` → `GoalProgram`). Rien n'est lu dans les phrases du moteur ; aucune priorité n'est dite,
 * parce que le planificateur n'en applique pas (il parcourt les objectifs dans l'ordre de leurs identifiants) ; l'objectif
 * visé par un créneau n'est dit que lorsque le moteur l'expose (`placedForGoalId`, relais CW-PLANNING-002).
 */

/** Un objectif de la bande « Pour tes objectifs ». */
data class GoalLine(
    val goalId: String,
    val titleFr: String,
    /** « 1 séance proposée utile », « Aucune séance proposée utile sur 14 jours » ; null quand le moteur ne le dit pas. */
    val detailFr: String?,
    /** Nombre de séances proposées utiles ; null = inconnu (une proposition sans `goalsServed`). */
    val served: Int?,
)

/** Un programme et ses objectifs, ou les objectifs hors programme ; [titleFr] nul quand aucun programme n'est en jeu. */
data class GoalGroup(val titleFr: String?, val goals: List<GoalLine>)

/** « Pour tes objectifs » : sous les jours, au-dessus des séances non placées. */
data class GoalsBand(
    val titleFr: String,
    /** « Tous tes objectifs actifs » / « Les objectifs choisis pour le Coach ». */
    val subtitleFr: String?,
    val groups: List<GoalGroup>,
    /** Aucun objectif suivi : la phrase remplace les groupes. */
    val emptyFr: String?,
    val chooseFr: String,
)

/** Une séance proposée utile à l'objectif, avec son jour (« Demain », « lun. 26 oct. »). */
data class GoalSession(val dayFr: String, val row: ProposedRow)

/** La feuille d'un objectif touché : ses séances proposées utiles, ou la phrase et le chemin vers les raisons. */
data class GoalSheet(
    val goalId: String,
    val overlineFr: String,
    val titleFr: String,
    val programFr: String?,
    val proposals: List<GoalSession>,
    val noneFr: String?,
    /** Pourquoi aucune séance (refus typé, PR #127) ; null : il en a une, ou aucune cause n'est établie. */
    val whyFr: String? = null,
    /** Les jours écartés en chemin (« Le mar. 27 oct., tes 20 min déclarées ne suffisaient pas… »). */
    val skippedFr: List<String> = emptyList(),
    /** « Voir les séances non placées », quand il y en a et que l'objectif n'a pas de séance utile (ou qu'on l'ignore). */
    val seeUnplacedFr: String?,
    val openGoalFr: String,
    val chooseFr: String,
    val noteFr: String,
)

object PlanningGoals {
    const val TITLE = "Pour tes objectifs"
    const val ALL_ACTIVE = "Tous tes objectifs actifs"
    const val CHOSEN = "Les objectifs choisis pour le Coach"
    const val CHOOSE = "Choisir les objectifs du Coach"
    const val NONE_ACTIVE = "Aucun objectif actif : le Coach ne propose pas de séance complémentaire."
    const val NONE_CHOSEN = "Aucun objectif choisi pour le Coach : il ne propose pas de séance complémentaire."
    const val WITHOUT_PROGRAM = "Sans programme"
    const val OPEN_GOAL = "Voir l'objectif"
    const val SEE_UNPLACED = "Voir les séances non placées"
    const val OVERLINE = "Objectif"
    const val NOTE = "Le Coach place tes séances autour de tes cours, une par jour au plus. Une séance sans créneau n'est pas placée : sa raison est dite sous l'agenda."

    /** La bande, ou null tant que l'hôte ne transmet pas les objectifs ([PlanningInput2027.goals]). */
    fun band(input: PlanningInput2027): GoalsBand? {
        val goals = input.goals ?: return null
        val subtitle = when (input.goalSelection) {
            GoalSelection2027.ALL_ACTIVE -> ALL_ACTIVE
            GoalSelection2027.CHOSEN -> CHOSEN
            null -> null
        }
        if (goals.isEmpty()) return GoalsBand(TITLE, null, emptyList(),
            if (input.goalSelection == GoalSelection2027.CHOSEN) NONE_CHOSEN else NONE_ACTIVE, CHOOSE)
        val lines = goals.associate { g -> g.id to line(g, input) }
        val programs = input.programs.associateBy { it.id }
        val inProgram = goals.filter { it.programId != null && it.programId in programs }
        if (inProgram.isEmpty()) return GoalsBand(TITLE, subtitle, listOf(GoalGroup(null, goals.map { lines.getValue(it.id) })), null, CHOOSE)
        val groups = inProgram.groupBy { it.programId!! }.map { (id, members) ->
            val p = programs.getValue(id)
            val order = p.goalOrder.withIndex().associate { it.value to it.index }
            p to members.sortedBy { order[it.id] ?: Int.MAX_VALUE }
        }.sortedBy { it.first.titleFr }.map { (p, members) -> GoalGroup(programFr(p), members.map { lines.getValue(it.id) }) }
        val loose = goals.filter { it !in inProgram }
        return GoalsBand(TITLE, subtitle, groups + listOfNotNull(loose.takeIf { it.isNotEmpty() }?.let { l ->
            GoalGroup(WITHOUT_PROGRAM, l.map { lines.getValue(it.id) })
        }), null, CHOOSE)
    }

    /**
     * La ligne d'une séance proposée : « Utile à : 10 km en 50 min · Tractions » (`goalsServed`) ; quand le moteur dit
     * pour quel objectif il a cherché le créneau, « Pour : 10 km en 50 min · utile aussi à : Tractions ». Rien quand les
     * objectifs ne sont pas transmis ou qu'aucun n'est servi.
     */
    fun servesFr(p: ProposedSession2027, input: PlanningInput2027): String? {
        val names = input.goals?.associate { it.id to it.nameFr } ?: return null
        val placed = p.placedForGoalId?.let(names::get)
        val served = p.proposal.goalsServed.orEmpty().filter { it != p.placedForGoalId }.mapNotNull(names::get).distinct()
        return when {
            placed != null -> "Pour : $placed" + if (served.isEmpty()) "" else " · utile aussi à : " + served.joinToString(" · ")
            served.isNotEmpty() -> "Utile à : " + served.joinToString(" · ")
            else -> null
        }
    }

    /** « Programme Prépa printemps » / « Programmes A · B » pour ces objectifs ; null si aucun n'appartient à un programme. */
    fun programsFr(goalIds: List<String>, input: PlanningInput2027): String? {
        val goals = input.goals?.associateBy { it.id } ?: return null
        val programs = input.programs.associateBy { it.id }
        val titles = goalIds.mapNotNull { goals[it]?.programId?.let(programs::get)?.titleFr }.distinct()
        return when (titles.size) {
            0 -> null
            1 -> "Programme ${titles.single()}"
            else -> "Programmes " + titles.joinToString(" · ")
        }
    }

    fun sheet(goalId: String, scene: PlanningScene, input: PlanningInput2027): GoalSheet? {
        val goal = input.goals?.firstOrNull { it.id == goalId } ?: return null
        val known = countsKnown(input)
        val proposals = if (!known) emptyList() else scene.days.flatMap { d ->
            d.rows.filterIsInstance<ProposedRow>().filter { r -> r.placedForGoalId == goalId || goalId in r.goalIds.orEmpty() }
                .map { GoalSession(d.titleFr, it) }
        }
        val none = known && proposals.isEmpty()
        val why = PlanningRefusals.explain(input).firstOrNull { it.goalId == goalId }
        return GoalSheet(
            goalId = goalId,
            overlineFr = OVERLINE,
            titleFr = goal.nameFr,
            programFr = goal.programId?.let { id -> input.programs.firstOrNull { it.id == id } }?.let(::programFr),
            proposals = proposals,
            noneFr = if (none) noneFr(input.horizonDays) else null,
            // Même quand la séance d'un autre objectif lui sert : pourquoi aucune séance n'a été cherchée pour lui.
            whyFr = why?.whyNoneFr,
            skippedFr = why?.skippedFr.orEmpty(),
            seeUnplacedFr = if ((none || !known) && scene.unplaced != null) SEE_UNPLACED else null,
            openGoalFr = OPEN_GOAL,
            chooseFr = CHOOSE,
            noteFr = NOTE,
        )
    }

    private fun line(g: PlanningGoal2027, input: PlanningInput2027): GoalLine {
        if (!countsKnown(input)) return GoalLine(g.id, g.nameFr, null, null)
        // Le moteur dit pour quel objectif il a cherché chaque séance (PR #127) : « pour lui » d'abord, puis « utile aussi ».
        if (input.proposals.any { it.placedForGoalId != null } || input.refusals.isNotEmpty()) {
            val e = PlanningRefusals.explain(input).first { it.goalId == g.id }
            fun s(n: Int) = if (n > 1) "$n séances" else "$n séance"
            fun also(n: Int) = "${s(n)} d'un autre objectif lui ${if (n > 1) "servent" else "sert"} aussi"
            val detail = when {
                e.placedFor > 0 -> s(e.placedFor) + " pour cet objectif" + if (e.alsoServedBy > 0) " · ${also(e.alsoServedBy)}" else ""
                e.alsoServedBy > 0 -> "Pas de séance pour cet objectif · ${also(e.alsoServedBy)}"
                else -> e.whyNoneFr ?: noneFr(input.horizonDays)
            }
            return GoalLine(g.id, g.nameFr, detail, e.placedFor + e.alsoServedBy)
        }
        val n = input.proposals.count { p -> p.placedForGoalId == g.id || g.id in p.proposal.goalsServed.orEmpty() }
        val detail = when (n) {
            0 -> noneFr(input.horizonDays)
            1 -> "1 séance proposée utile"
            else -> "$n séances proposées utiles"
        }
        return GoalLine(g.id, g.nameFr, detail, n)
    }

    /** Le compte n'est dit que si chaque proposition porte ses objectifs servis : sinon il serait faux par omission. */
    private fun countsKnown(input: PlanningInput2027) = input.proposals.all { it.proposal.goalsServed != null }

    private fun noneFr(days: Int) = "Aucune séance proposée utile sur $days jours"

    private fun programFr(p: PlanningProgram2027): String = "Programme ${p.titleFr}" + when (p.status) {
        PlanningProgram2027.Status.ACTIVE -> ""
        PlanningProgram2027.Status.PAUSED -> " · en pause"
        PlanningProgram2027.Status.COMPLETE -> " · terminé"
        PlanningProgram2027.Status.ARCHIVED -> " · archivé"
    }
}
