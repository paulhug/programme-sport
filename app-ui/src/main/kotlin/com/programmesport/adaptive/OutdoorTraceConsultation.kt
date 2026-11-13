package com.programmesport.adaptive

import com.programmesport.outing.OutingMetadata
import kotlinx.coroutines.CancellationException

/** Navigation receipt only. IO returning to Main is not proof that its source is still selected. */
internal class OutdoorTraceConsultation {
    private var pending:Any?=null
    fun retire() {pending=null}
    suspend fun open(runtime:OutdoorRecordingRuntime,metadata:OutingMetadata,ownerCurrent:()->Boolean,
        onOpen:(String)->Unit,onFailure:(Throwable)->Unit={},expected:OutdoorRecordedView=runtime.state.value,
        ticket:String?=runtime.commandTicket()) :Boolean {
        val request=Any();pending=request
        val capturedTicket=ticket ?: run {pending=null;return false}
        fun owns()=pending===request && ownerCurrent() && runtime.commandTicket()==capturedTicket
        try {
            if(!owns() || runtime.history.value.none {it==metadata})return false
            val receipt=runtime.inspectIfCurrent(metadata.id,expected,capturedTicket) ?: return false
            if(!owns() || runtime.state.value!==receipt || receipt.metadata!=metadata)return false
            onOpen(metadata.id)
            return true
        } catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Exception) {if(owns() && runtime.state.value===expected)onFailure(error);return false}
        finally {if(pending===request)pending=null}
    }
}
