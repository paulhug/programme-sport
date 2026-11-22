package com.programmesport.adaptive

/** RAM-only intent receipt. The existing reset ticket still authorises the command. */
internal class OutdoorRecordingStartRequest(val id:String,val ticket:String,val expected:OutdoorRecordedView)
internal class OutdoorRecordingStartReceipt(val requestId:String,val ticket:String,val recordingId:String)

/** Dispatch acceptance is never a recording acknowledgement. No ID-difference or planned-dose inference. */
internal class OutdoorStartReception(private val runtime:OutdoorRecordingRuntime) {
    private var request:OutdoorRecordingStartRequest?=null
    fun prepare(expected:OutdoorRecordedView):OutdoorRecordingStartRequest? {
        retire()
        return runtime.prepareStartRequest(expected)?.also {request=it}
    }
    fun accept(receipt:OutdoorRecordingStartReceipt?,view:OutdoorRecordedView):Boolean {
        val pending=request ?: return false
        if(receipt==null || receipt.requestId!=pending.id || receipt.ticket!=pending.ticket ||
            runtime.commandTicket()!=pending.ticket || runtime.startReceipt.value!==receipt ||
            runtime.state.value.metadata?.id!=receipt.recordingId || view.metadata?.id!=receipt.recordingId)return false
        request=null
        return true
    }
    fun retire() {request?.let(runtime::retireStartRequest);request=null}
}
