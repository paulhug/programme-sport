package com.programmesport.adaptive

internal data class HealthPermissionImportSelection(val choice:HealthConnectImportChoice,val history:Boolean)

/** One system-dialog request, held in RAM. A returned grant is not a durable read consent. */
internal class HealthPermissionRequestOwner<T> {
    class Ticket<T> internal constructor(internal val owner:HealthPermissionRequestOwner<T>,
        internal val source:Any,internal val sourceEpoch:Long,val selection:T?,val permissions:Set<String>) {
        internal var returned=false
        internal var claimed=false
        internal var retired=false
        override fun toString()="HealthPermissionRequest(REDACTED)"
    }
    enum class Claim { WAITING, STALE, REFRESH, IMPORT }
    private var active:Ticket<T>?=null
    private var closed=false
    @Synchronized fun begin(source:Any,sourceEpoch:Long,selection:T?,permissions:Set<String>):Ticket<T>? {
        if(closed || active!=null)return null
        return Ticket(this,source,sourceEpoch,selection,permissions.toSet()).also {active=it}
    }
    @Synchronized fun returned(ticket:Ticket<T>):Boolean {
        if(closed || active!==ticket || ticket.returned)return false
        ticket.returned=true;return true
    }
    @Synchronized fun current(ticket:Ticket<T>,source:Any?,sourceEpoch:Long,selection:T?):Boolean =
        !closed && active===ticket && !ticket.retired && ticket.owner===this && source===ticket.source && sourceEpoch==ticket.sourceEpoch &&
            (ticket.selection==null || ticket.selection==selection)
    @Synchronized fun claim(ticket:Ticket<T>,source:Any?,sourceEpoch:Long,selection:T?,resumed:Boolean):Claim {
        if(closed || active!==ticket || !ticket.returned || ticket.claimed || !resumed)return Claim.WAITING
        ticket.claimed=true
        if(!current(ticket,source,sourceEpoch,selection))return Claim.STALE
        return if(ticket.selection==null)Claim.REFRESH else Claim.IMPORT
    }
    @Synchronized fun retire() {active?.retired=true}
    @Synchronized fun finish(ticket:Ticket<T>) {if(active===ticket)active=null}
    @Synchronized fun close() {closed=true;active=null}
}
