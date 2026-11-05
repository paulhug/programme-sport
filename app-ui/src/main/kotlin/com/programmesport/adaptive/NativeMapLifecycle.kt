package com.programmesport.adaptive

import androidx.lifecycle.Lifecycle

/** Native lifecycle calls only. No camera, route or product interaction policy. */
internal class NativeMapLifecycle {
    private data class Calls(val start:()->Unit,val resume:()->Unit,val pause:()->Unit,val stop:()->Unit,val destroy:()->Unit,val memory:()->Unit)
    private var calls:Calls?=null
    private var started=false
    private var resumed=false
    @Volatile var alive=true;private set
    private var destroyed=false
    /** App teardown completed (success is acknowledged separately); not GPU release evidence. */
    internal val destructionFinished:Boolean get()=destroyed && calls==null
    /** Refuse old callbacks immediately; destroy still owns the required native teardown. */
    fun retire() {alive=false}
    fun bind(start:()->Unit,resume:()->Unit,pause:()->Unit,stop:()->Unit,destroy:()->Unit,memory:()->Unit) {
        check(alive && calls==null);calls=Calls(start,resume,pause,stop,destroy,memory)
    }
    private fun pause() {if(resumed) {calls!!.pause();resumed=false}}
    private fun stop() {
        try {pause()} finally {if(started){calls!!.stop();started=false}}
    }
    fun event(event:Lifecycle.Event) {
        if(!alive)return
        when(event) {
            Lifecycle.Event.ON_START->if(!started){calls!!.start();started=true}
            Lifecycle.Event.ON_RESUME->if(!resumed){calls!!.resume();resumed=true}
            Lifecycle.Event.ON_PAUSE->pause()
            Lifecycle.Event.ON_STOP->stop()
            Lifecycle.Event.ON_DESTROY->destroy()
            else->Unit
        }
    }
    fun lowMemory() {if(alive)calls?.memory?.invoke()}
    /** SDK resource retirement may throw after publishing; the native view must still be destroyed. */
    fun disposeOwnedResources(retire:()->Unit,detachOwner:()->Unit) {
        try {retire()} finally {
            try {detachOwner()} finally {destroy()}
        }
    }
    fun destroy() {
        if(destroyed)return
        destroyed=true
        try {stop()} finally {
            alive=false
            try {calls?.destroy?.invoke()} finally {calls=null}
        }
    }
}

/** Each owned Java listener must be offered retirement even if another removal fails. */
internal fun detachNativeMapOwner(vararg actions: () -> Unit) {
    var first: Exception? = null
    for (action in actions) {
        try { action() } catch (error: Exception) {
            val previous = first
            if (previous == null) first = error else if (previous !== error) previous.addSuppressed(error)
        }
    }
    first?.let { throw it }
}
