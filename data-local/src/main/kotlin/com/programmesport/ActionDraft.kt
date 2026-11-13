package com.programmesport

/** Ephemeral review state. Recreation requires a fresh review; neither draft nor permit is backup data. */
data class ActionFieldChange(val labelFr:String,val beforeFr:String,val afterFr:String)

class ActionDraft internal constructor(
    val capability: String,
    val entity: String,
    val before: String,
    val after: String,
    val provenance: String,
    internal val head: String,
    internal val guards: Map<String,String>,
    internal val goal: Goal? = null,
    internal val activity: Activity? = null,
    internal val turn: EventRow? = null,
    internal val goalAfter: Goal? = null,
    internal val week: WeekAdoption? = null,
    internal val pack: Pack? = null,
    internal val settingsBefore: Settings? = null,
    internal val weeklyMinutesAfter: Map<Int,Int>? = null,
    /** The actual placement review is volatile; it is never a permit or backup payload. */
    internal val practiceReview: com.programmesport.chemin.c6.PathPlacement.Review? = null,
    internal val plannedMove: PlannedActivityMove? = null,
    internal val decisionAfter: Decision? = null,
    internal val decisionZone: String? = null,
    internal val reviewFactsFr: List<String> = emptyList(),
    internal val compositeTargetReview: com.programmesport.programme.CompositeTargetRevision.Review? = null,
    internal val program: GoalProgram? = null,
    internal val programAfter: GoalProgram? = null,
    internal val programGoals: List<Goal> = emptyList(),
    internal val programZone: String? = null,
    internal val programSource: JournalUndoSource.Lease? = null,
    internal val programRequestToken: String? = null,
) {
    val objectFr: String = if(program!=null) program.title else if(decisionAfter!=null) "Repos du jour" else if(week!=null) "Semaine proposée" else if(settingsBefore!=null) "Temps disponibles" else goal?.name ?: activity?.let {
        "${it.sport} · ${java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.of(it.zone)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))}"
    }.orEmpty()
    val keptFr: String = if(program!=null) (reviewFactsFr + "Les objectifs, leurs états propres, les activités et les autres champs du programme sont conservés.").joinToString("\n") else if(decisionAfter!=null) "Aucune activité créée ni annulée. Le réalisé, les objectifs et la possibilité d’une séance libre sont conservés." else if(plannedMove!=null) "Seuls la date et le fuseau changent. Prescription, sources, contenu et état prévu sont conservés." else if(week!=null) "Les activités réalisées, leurs corrections, les objectifs et les engagements sont conservés. Ces séances seront prévues, jamais réalisées." else if(settingsBefore!=null) "Tous les autres réglages et consentements sont conservés." else if(goal!=null) (reviewFactsFr + "Les autres champs de l’objectif sont conservés.").joinToString("\n") else "Date, unités, sources et contenu conservés."
    fun changes(zone:java.time.ZoneId):List<ActionFieldChange> {
        compositeTargetReview?.let { review -> return review.before.goals.zip(review.after.goals).map { (before, after) ->
            ActionFieldChange("Cible du programme", com.programmesport.programme.ProgramSheet.lineFr(before),
                com.programmesport.programme.ProgramSheet.lineFr(after))
        } }
        val displayZone = programZone?.let(java.time.ZoneId::of) ?: zone
        fun date(at:Long?)=at?.let {java.time.Instant.ofEpochMilli(it).atZone(displayZone).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))} ?: "absente"
        if(program!=null) {
            val next=requireNotNull(programAfter)
            fun state(value:GoalProgramStatus)=when(value) {GoalProgramStatus.ACTIVE->"en cours";GoalProgramStatus.PAUSED->"en pause";else->"autre état"}
            return listOfNotNull(
                if(program.title!=next.title) ActionFieldChange("Nom",program.title,next.title) else null,
                if(program.description!=next.description) ActionFieldChange("Description",program.description ?: "non renseignée",next.description ?: "non renseignée") else null,
                if(program.defaultPriority!=next.defaultPriority) ActionFieldChange("Priorité par défaut",program.defaultPriority?.toString() ?: "non renseignée",next.defaultPriority?.toString() ?: "non renseignée") else null,
                if(program.defaultDeadline!=next.defaultDeadline) ActionFieldChange("Échéance par défaut",date(program.defaultDeadline),date(next.defaultDeadline)) else null,
                if(program.status!=next.status) ActionFieldChange("État",state(program.status),state(next.status)) else null)
        }
        if(capability in setOf("set_ambition_deadline","extend_goal_deadline") && goal?.inheritProgramDeadline==true) return listOf(
            ActionFieldChange("Échéance propre",date(goal.deadline),date(goalAfter?.deadline)),
            ActionFieldChange("Héritage de l’échéance","Échéance du programme","Désactivé : échéance propre"))
        if(decisionAfter!=null) return listOf(ActionFieldChange("Aujourd’hui", "Propositions habituelles", "Repos choisi, séance libre toujours possible"))
        plannedMove?.let { move ->
            fun localDate(activity: Activity) = java.time.Instant.ofEpochMilli(activity.at)
                .atZone(java.time.ZoneId.of(activity.zone))
                .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", java.util.Locale.FRENCH))
            return listOf(
            ActionFieldChange("Date", localDate(move.before), localDate(move.after)),
            ActionFieldChange("Fuseau", move.before.zone, move.after.zone)) }
        if(capability=="adjust_goal_target") return listOf(ActionFieldChange("Cible",
            "${goal?.target ?: "non renseignée"} ${goal?.unit.orEmpty()}", "${goalAfter?.target} ${goalAfter?.unit.orEmpty()}"))
        if(week!=null) return week.activities.flatMap { activity ->
            listOf(ActionFieldChange("Séance prévue", "non enregistrée",
                "${date(activity.at)} · ${activity.sport} · ${activity.targets.joinToString(" ; ") { it.label() }}")) +
                listOfNotNull(activity.carriedKg?.let { kg ->
                    require(kg.isFinite() && kg >= 0) { "Relis le poids du sac avant de confirmer." }
                    val exact = java.math.BigDecimal.valueOf(kg).stripTrailingZeros().toPlainString().replace('.', ',')
                    ActionFieldChange("Poids du sac", "non enregistré", "$exact kg")
                })
        }
        if(settingsBefore!=null) return (settingsBefore.weeklyMinutes.orEmpty().keys + weeklyMinutesAfter.orEmpty().keys).sorted().map { day ->
            ActionFieldChange(java.time.DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.FRENCH),
                settingsBefore.weeklyMinutes?.get(day)?.let { "$it min" } ?: "non renseigné",
                weeklyMinutesAfter?.get(day)?.let { "$it min" } ?: "non renseigné")
        }
        return listOf(if(capability in setOf("extend_goal_deadline", "set_ambition_deadline")) ActionFieldChange("Échéance",date(goal?.deadline),date(goalAfter?.deadline))
        else ActionFieldChange("État",if(goal!=null) {if(goal.status==GoalStatus.MAINTAIN) "maintien" else "actif"} else "prévue",
            when(capability) {"complete_goal"->"terminé";"pause_goal"->"en pause";else->"annulée"}))
    }
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL,
        AssistantGateway.digest(listOf(capability,entity,head,guards.toSortedMap(),goal,activity,turn?.id,goalAfter,week?.activities,settingsBefore,weeklyMinutesAfter)
            .let { if (practiceReview == null) it else it + practiceReview }
            .let { if (plannedMove == null) it else it + listOf(plannedMove.after, plannedMove.journalRevisions) }
            .let { if (decisionAfter == null) it else it + listOf(decisionAfter, decisionZone) }
            .let { if (compositeTargetReview == null) it else it + listOf(compositeTargetReview.sourceFingerprint,
                compositeTargetReview.packFingerprint, compositeTargetReview.selection, compositeTargetReview.target,
                compositeTargetReview.preparedAt, compositeTargetReview.zoneId) }
            .let { if(program==null) it else it + listOf(program,programAfter,programGoals,programZone,programRequestToken) }
            .toString().toByteArray()),DataSensitivity.PERSONAL)
}
data class ActionReceipt(val capability:String,val entity:String,val revision:String,val message:String,val undo:JournalUndo)
