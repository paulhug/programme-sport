package com.programmesport

/** Ephemeral review state. Recreation requires a fresh review; neither draft nor permit is backup data. */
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
    val request = GatewayRequest(AssistantOperation.WRITE_LOCAL,
        AssistantGateway.digest(listOf(capability,entity,head,guards.toSortedMap(),goal,activity,turn?.id,goalAfter).toString().toByteArray()),DataSensitivity.PERSONAL)
}
data class ActionReceipt(val capability:String,val entity:String,val revision:String,val message:String,val undo:JournalUndo)
