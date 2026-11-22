package com.programmesport.adaptive

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A volatile explicit CSV intent. Holds no journal payload, URI or durable permission. */
internal class CsvExportRequestOwner(private val epoch:()->Long,private val captureSource:()->Any,
    private val sourceCurrent:(Any)->Boolean,private val allowed:()->Boolean={true}) {
    class Gesture internal constructor(internal val owner:CsvExportRequestOwner,internal val revision:Long,
        internal val epoch:Long,internal val source:Any)
    class Ticket internal constructor(internal val owner:CsvExportRequestOwner,internal val epoch:Long,internal val source:Any) {
        internal var launched=false
        internal var returned=false
        internal var authenticating=false
        internal var writing=false
        override fun toString()="CsvExportTicket(REDACTED)"
    }
    private val mutableRevision=MutableStateFlow(0L)
    val revision=mutableRevision.asStateFlow()
    private var active:Ticket?=null
    private var closed=false
    @Synchronized fun capture():Gesture? {
        if(closed || !allowed())return null
        val expected=epoch();val source=captureSource()
        return Gesture(this,mutableRevision.value,expected,source).takeIf {epoch()==expected && sourceCurrent(source)}
    }
    @Synchronized fun begin(gesture:Gesture?):Ticket? {
        if(closed || active!=null || !allowed() || gesture==null || gesture.owner!==this ||
            gesture.revision!=mutableRevision.value || gesture.epoch!=epoch() || !sourceCurrent(gesture.source))return null
        return Ticket(this,gesture.epoch,gesture.source).also {active=it}
    }
    @Synchronized fun owns(ticket:Ticket)=!closed && active===ticket && ticket.owner===this
    @Synchronized fun current(ticket:Ticket)=owns(ticket) && ticket.epoch==epoch() && sourceCurrent(ticket.source)
    @Synchronized fun launch(ticket:Ticket):Boolean {
        if(!current(ticket) || !allowed() || ticket.launched)return false
        ticket.launched=true;return true
    }
    @Synchronized fun returned(ticket:Ticket):Boolean {
        if(!current(ticket) || !ticket.launched || ticket.returned)return false
        ticket.returned=true;return true
    }
    @Synchronized fun authenticate(ticket:Ticket):Boolean {
        if(!current(ticket) || !allowed() || !ticket.returned || ticket.authenticating)return false
        ticket.authenticating=true;return true
    }
    @Synchronized fun admit(ticket:Ticket):Boolean {
        if(!current(ticket) || !allowed() || !ticket.returned || ticket.writing)return false
        ticket.writing=true;return true
    }
    /** System picker/authentication may pause the screen after the explicit launch. */
    @Synchronized fun pause():Ticket? {
        mutableRevision.value++
        val old=active?.takeUnless {it.launched || it.writing} ?: return null
        active=null;return old
    }
    @Synchronized fun finish(ticket:Ticket):Boolean {
        if(active!==ticket || ticket.owner!==this)return false
        active=null;return true
    }
    @Synchronized fun close() {closed=true;active=null;mutableRevision.value++}
}

internal class CsvExportRetired:kotlinx.coroutines.CancellationException("CSV_EXPORT_SOURCE_RETIRED")

/** BufferedWriter.close must not flush a private buffered suffix after source retirement. */
internal class SourceCheckedCsvOutput(private val destination:java.io.OutputStream,private val checkActive:()->Unit):java.io.OutputStream() {
    override fun write(value:Int) {checkActive();destination.write(value)}
    override fun write(bytes:ByteArray,offset:Int,count:Int) {checkActive();destination.write(bytes,offset,count)}
    override fun flush() {checkActive();destination.flush()}
    // Close the provider handle even after retirement; never add a data write here.
    override fun close() {destination.close()}
}
