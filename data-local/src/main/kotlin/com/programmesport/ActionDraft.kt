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
) {
    val objectFr: String = if(week!=null) "Semaine proposée" else if(settingsBefore!=null) "Temps disponibles" else goal?.name ?: activity?.let {
        "${it.sport} · ${java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.of(it.zone)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))}"
    }.orEmpty()
    val keptFr: String = if(week!=null) "Les activités réalisées, leurs corrections, les objectifs et les engagements sont conservés. Ces séances seront prévues, jamais réalisées." else if(settingsBefore!=null) "Tous les autres réglages et consentements sont conservés." else if(goal!=null) "Les autres champs de l’objectif sont conservés." else "Date, unités, sources et contenu conservés."
    fun changes(zone:java.time.ZoneId):List<ActionFieldChange> {
        fun date(at:Long?)=at?.let {java.time.Instant.ofEpochMilli(it).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))} ?: "absente"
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
            .let { if (practiceReview == null) it else it + practiceReview }.toString().toByteArray()),DataSensitivity.PERSONAL)
}
data class ActionReceipt(val capability:String,val entity:String,val revision:String,val message:String,val undo:JournalUndo)
