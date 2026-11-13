package com.programmesport.adaptive

/** RAM identity, checked at delivery. Equal content is not the same review or request. */
internal class AssistantPanelCallbacks<T:Any>(private val expected:T,private val current:()->T?,
    private val allowed:()->Boolean={true}) {
    fun isCurrent():Boolean=current()===expected && allowed()
    fun run(action:()->Unit):Boolean {
        if(!isCurrent())return false
        action()
        return true
    }
    fun action(block:()->Unit):()->Unit = {run(block)}
}

/** A new opening owns a new identity even when it displays the same immutable source. */
internal class AssistantPanelItem<T:Any>(val value:T)
