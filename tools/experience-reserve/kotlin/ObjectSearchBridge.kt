package com.programmesport.production

typealias ObjectKind = com.programmesport.ObjectKind
typealias ObjectSearchInputs = com.programmesport.ObjectSearchInputs
typealias ObjectHit = com.programmesport.ObjectHit
typealias ObjectSearchSlice = com.programmesport.ObjectSearchSlice

/** Historical reserve entry point; matching now lives once in the production engine. */
object ObjectSearchBridge {
    val privateKinds get()=com.programmesport.ObjectSearch.privateKinds
    fun find(query:String,input:ObjectSearchInputs,privateScopes:Set<ObjectKind> = emptySet(),
        kinds:Set<ObjectKind> = ObjectKind.entries.toSet(),limit:Int=50)=
        com.programmesport.ObjectSearch.find(query,input,privateScopes,kinds,limit)
}
