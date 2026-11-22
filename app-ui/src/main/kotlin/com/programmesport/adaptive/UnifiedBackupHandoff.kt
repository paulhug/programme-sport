package com.programmesport.adaptive

import android.net.Uri
import android.os.SystemClock
import java.io.Closeable
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Volatile handoff across the app lock. It owns ciphertext and routing metadata only:
 * never a password, a decoded review, a health inventory or a saved-state payload. */
internal class UnifiedBackupHandoff: Closeable {
    enum class Step { EXPORT_READY, EXPORT_CHOOSING, EXPORT_TARGET, RESTORE_CHOOSING, RESTORE_PICKED, RESTORE_SOURCE, RESTORE_REVIEWED, WORKING }
    data class Ticket internal constructor(val operation:String,val generation:Long,val digest:String,val destination:Uri?,val export:Boolean) {
        override fun toString()="UnifiedBackupHandoff.Ticket(REDACTED)"
    }
    data class Proof internal constructor(val ticket:Ticket,val at:Long,val lockGeneration:Long) {
        override fun toString()="UnifiedBackupHandoff.Proof(REDACTED)"
    }
    data class State internal constructor(
        val operation:String,val generation:Long,val step:Step,
        val prepared:UnifiedPreparedExport?=null,val source:UnifiedBackupSource?=null,
        val sourceDigest:String?=null,val needsPassword:Boolean=true,
        val uri:Uri?=null,val proof:Proof?=null,val authenticating:Boolean=false,val authAttempted:Boolean=false,
    ) {
        override fun toString()="UnifiedBackupHandoff.State(REDACTED)"
    }
    private val mutable=MutableStateFlow<State?>(null)
    val state=mutable.asStateFlow()
    private var generation=0L
    private fun newOperation()=UUID.randomUUID().toString()
    fun prepared(value:UnifiedPreparedExport) {
        close()
        mutable.value=State(newOperation(),++generation,Step.EXPORT_READY,prepared=value)
    }
    fun exportChoosing(operation:String):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.step==Step.EXPORT_READY} ?: return false
        mutable.value=current.copy(step=Step.EXPORT_CHOOSING)
        return true
    }
    fun exportDestination(operation:String,uri:Uri):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.step==Step.EXPORT_CHOOSING} ?: return false
        mutable.value=current.copy(generation=++generation,step=Step.EXPORT_TARGET,uri=uri,proof=null)
        return true
    }
    fun beginRestorePicker():String {
        close()
        val operation=newOperation()
        mutable.value=State(operation,++generation,Step.RESTORE_CHOOSING)
        return operation
    }
    fun pickedRestore(operation:String,uri:Uri):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.step==Step.RESTORE_CHOOSING} ?: return false
        mutable.value=current.copy(generation=++generation,step=Step.RESTORE_PICKED,uri=uri)
        return true
    }
    fun captured(operation:String,source:UnifiedBackupSource):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.step==Step.RESTORE_PICKED} ?: return false
        mutable.value=current.copy(generation=++generation,step=Step.RESTORE_SOURCE,
            source=source.takeIf {it.needsPassword},sourceDigest=source.digest,needsPassword=source.needsPassword,proof=null)
        return true
    }
    fun recaptured(operation:String,source:UnifiedBackupSource):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.sourceDigest==source.digest} ?: return false
        mutable.value=current.copy(source=source.takeIf {it.needsPassword})
        return true
    }
    fun reviewed(operation:String):Boolean {
        val current=mutable.value?.takeIf {it.operation==operation && it.sourceDigest!=null} ?: return false
        mutable.value=current.copy(step=Step.RESTORE_REVIEWED)
        return true
    }
    fun requestTicket():Ticket? {
        val current=mutable.value ?: return null
        val export=current.step==Step.EXPORT_TARGET
        if(!export && current.step!=Step.RESTORE_REVIEWED)return null
        val digest=if(export)current.prepared?.digest else current.sourceDigest
        if(digest==null || (export && current.uri==null))return null
        val next=current.copy(generation=++generation,proof=null,authenticating=true,authAttempted=true)
        mutable.value=next
        return Ticket(next.operation,next.generation,digest,next.uri,export)
    }
    fun matches(ticket:Ticket):Boolean {
        val current=mutable.value ?: return false
        return current.operation==ticket.operation && current.generation==ticket.generation &&
            current.uri==ticket.destination && (if(ticket.export)current.prepared?.digest else current.sourceDigest)==ticket.digest &&
            current.step==(if(ticket.export)Step.EXPORT_TARGET else Step.RESTORE_REVIEWED)
    }
    fun authorized(ticket:Ticket,lockGeneration:Long,now:Long=SystemClock.elapsedRealtime()):Boolean {
        if(!matches(ticket))return false
        mutable.value=mutable.value!!.copy(proof=Proof(ticket,now,lockGeneration),authenticating=false)
        return true
    }
    fun hasProof(lockGeneration:Long,now:Long=SystemClock.elapsedRealtime()):Boolean {
        val proof=mutable.value?.proof ?: return false
        val limit=if(proof.ticket.export)5_000L else 60_000L
        return matches(proof.ticket) && proof.lockGeneration==lockGeneration && now-proof.at in 0L..limit
    }
    fun consumeProof(lockGeneration:Long,now:Long=SystemClock.elapsedRealtime()):State? {
        if(!hasProof(lockGeneration,now)) {invalidateProof();return null}
        val current=mutable.value ?: return null
        mutable.value=current.copy(generation=++generation,proof=null,authenticating=false,step=Step.WORKING)
        return current
    }
    fun invalidateProof() {
        mutable.value?.let {mutable.value=it.copy(generation=++generation,proof=null,authenticating=false)}
    }
    fun stopped() {
        // A native challenge has not produced a proof yet. Its host owns that pending nonce;
        // an already delivered proof must never survive another background transition.
        if(mutable.value?.proof!=null)invalidateProof()
    }
    fun retry(operation:String) {
        val current=mutable.value?.takeIf {it.operation==operation} ?: return
        mutable.value=current.copy(generation=++generation,proof=null,authenticating=false,
            step=when {
                current.prepared!=null -> Step.EXPORT_TARGET
                current.sourceDigest==null -> Step.RESTORE_PICKED
                else -> Step.RESTORE_SOURCE
            })
    }
    fun clearIf(operation:String) {if(mutable.value?.operation==operation)close()}
    /** A completed IO operation still owns its files until its finally block. */
    fun completed(operation:String) {
        if(mutable.value?.operation==operation) {mutable.value=null;generation++}
    }
    override fun close() {
        val previous=mutable.value
        mutable.value=null;generation++
        try {previous?.prepared?.close()}
        finally {previous?.source?.close()}
    }
}
