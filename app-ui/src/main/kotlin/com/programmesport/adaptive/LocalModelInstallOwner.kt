package com.programmesport.adaptive

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive

/** Process RAM fence for file-transfer UI evidence, independent from native inference
 * ownership. Uses the runtime's existing generation; it never closes an inference engine. */
internal class LocalModelInstallOwner(private val generation:()->Long,private val model:()->String,
    private val gate:Any) {
    internal class Ticket(val owner:LocalModelInstallOwner,val generation:Long,val model:String,val job:Job?) {
        override fun toString()="LocalModelInstallTicket(REDACTED)"
    }
    fun capture(selected:String,job:Job?):Ticket=synchronized(gate) {Ticket(this,generation(),selected,job)}
    private fun active(ticket:Ticket)=ticket.owner===this && generation()==ticket.generation && model()==ticket.model && ticket.job?.isActive!=false
    fun requireCurrent(ticket:Ticket)=synchronized(gate) {
        ticket.job?.ensureActive()
        if(!active(ticket))throw CancellationException("Model installation retired")
    }
    fun <T> current(ticket:Ticket,action:()->T):T=synchronized(gate) {requireCurrent(ticket);action()}
    fun ifCurrent(ticket:Ticket,action:()->Unit):Boolean=synchronized(gate) {
        if(!active(ticket))false else {action();true}
    }
}
