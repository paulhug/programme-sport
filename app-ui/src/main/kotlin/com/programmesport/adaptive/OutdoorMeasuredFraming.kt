package com.programmesport.adaptive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/** A measured read may finish late. Its geometry has no authority to supersede a newer explicit viewport. */
internal class OutdoorMeasuredFraming {
    var revision by mutableLongStateOf(0L)
        private set
    private var active=false
    private var source:String?=null
    private var superseded=false
    private fun observe(enabled:Boolean,sourceId:String?) {
        if(enabled && (!active || source!=sourceId))superseded=false
        active=enabled;source=sourceId
    }
    fun explicitViewport(enabled:Boolean,sourceId:String?) {
        observe(enabled,sourceId);supersede()
    }
    fun supersede() {if(!superseded){superseded=true;revision++}}
    fun consult(sourceId:String) {active=true;source=sourceId;superseded=false;revision++}
    fun canFrame(enabled:Boolean,sourceId:String?):Boolean {
        observe(enabled,sourceId)
        return enabled && !superseded
    }
}
