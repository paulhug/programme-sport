package com.programmesport

import kotlinx.serialization.Serializable

/** An explicit, removable choice for one message. It grants no permission and writes nothing. */
@Serializable
data class AssistantContextSelection(val kind:String, val id:String?=null, val from:Long?=null, val until:Long?=null) {
    init {
        require(kind in setOf("goal","activity","period"))
        require(id==null || id.length in 1..200)
        require(kind=="period" && from!=null && until!=null && from<=until || kind!="period" && id!=null)
    }
}
