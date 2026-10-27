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
) {
    val objectFr: String = goal?.name ?: activity?.let {
        "${it.sport} · ${java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.of(it.zone)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))}"
    }.orEmpty()
    val keptFr: String = if(goal!=null) "Les autres champs de l’objectif sont conservés." else "Date, unités, sources et contenu conservés."
    fun changes(zone:java.time.ZoneId):List<ActionFieldChange> {
        fun date(at:Long?)=at?.let {java.time.Instant.ofEpochMilli(it).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm",java.util.Locale.FRENCH))} ?: "absente"
        return listOf(if(capability=="extend_goal_deadline") ActionFieldChange("Échéance",date(goal?.deadline),date(goalAfter?.deadline))
        else ActionFieldChange("État",if(goal!=null) {if(goal.status==GoalStatus.MAINTAIN) "maintien" else "actif"} else "prévue",
            when(capability) {"complete_goal"->"terminé";"pause_goal"->"en pause";else->"annulée"}))
    }
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL,
        AssistantGateway.digest(listOf(capability,entity,head,guards.toSortedMap(),goal,activity,turn?.id,goalAfter).toString().toByteArray()),DataSensitivity.PERSONAL)
}
data class ActionReceipt(val capability:String,val entity:String,val revision:String,val message:String,val undo:JournalUndo)
