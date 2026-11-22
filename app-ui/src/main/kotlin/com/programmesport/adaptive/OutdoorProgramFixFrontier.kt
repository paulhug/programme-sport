package com.programmesport.adaptive

/** Receiver chronology only, never a timer or measured distance. Holds do not make old receipts new. */
internal class OutdoorProgramFixFrontier {
    private var bound=false
    private var recordingId:String?=null
    private var lastTimeMs:Long?=null
    fun bind(id:String?,preserveIfSame:Boolean=true) {
        if(!bound || !preserveIfSame || recordingId!=id) {recordingId=id;lastTimeMs=null}
        bound=true
    }
    fun admit(id:String?,timeMs:Long):Boolean {
        if(!bound)bind(id) else if(recordingId!=id)return false
        if(lastTimeMs?.let {timeMs<=it}==true)return false
        lastTimeMs=timeMs
        return true
    }
    fun reset() {bound=false;recordingId=null;lastTimeMs=null}
}
