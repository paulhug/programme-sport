package com.programmesport.adaptive

import com.programmesport.Plan
import com.programmesport.Step

internal data class OutdoorProgramPrescription(val planId:String,val sport:String,val segments:List<OutdoorPaceSegment>,val steps:List<Step>)

/** Proposal identity is a RAM nonce. It never authorises a session result or turns old GPS into a new dose. */
internal class OutdoorProgramRevision(val plan:Plan?,val sourceSessionId:String?,val segments:List<OutdoorPaceSegment>,
    val canApply:Boolean,val whyNotFr:String?,val sourceIndex:Int=0)
