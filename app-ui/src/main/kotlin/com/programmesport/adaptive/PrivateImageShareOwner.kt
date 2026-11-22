package com.programmesport.adaptive

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** RAM ownership of one image preparation/chooser. Never a durable permission or file receipt. */
internal class PrivateImageShareOwner {
    class Gesture internal constructor(internal val owner:PrivateImageShareOwner,internal val epoch:Long)
    class Ticket internal constructor(internal val owner:PrivateImageShareOwner) {
        internal var file:String?=null
        internal var launched=false
        override fun toString()="PrivateImageShareTicket(REDACTED)"
    }
    data class Retired(val ticket:Ticket,val file:String?)
    private val mutableRevision=MutableStateFlow(0L)
    val revision=mutableRevision.asStateFlow()
    private var active:Ticket?=null
    private var closed=false
    @Synchronized fun capture():Gesture?=if(closed)null else Gesture(this,mutableRevision.value)
    @Synchronized fun begin(gesture:Gesture?):Ticket? {
        if(closed || active!=null || gesture==null || gesture.owner!==this || gesture.epoch!=mutableRevision.value)return null
        return Ticket(this).also {active=it}
    }
    @Synchronized fun current(ticket:Ticket)=!closed && active===ticket && ticket.owner===this
    @Synchronized fun prepared(ticket:Ticket,name:String):Boolean {
        if(!current(ticket))return false
        ticket.file=name;return true
    }
    @Synchronized fun launch(ticket:Ticket):Boolean {
        if(!current(ticket) || ticket.file==null || ticket.launched)return false
        ticket.launched=true;return true
    }
    /** A system chooser may pause the host after launch; a not-yet-launched preparation retires. */
    @Synchronized fun pause():Retired? {
        mutableRevision.value++
        val old=active?.takeUnless {it.launched} ?: return null
        active=null;return Retired(old,old.file)
    }
    @Synchronized fun finish(ticket:Ticket):String? {
        if(!current(ticket))return null
        active=null;return ticket.file
    }
    @Synchronized fun close():String? {
        closed=true;mutableRevision.value++
        val file=active?.file;active=null;return file
    }
}
