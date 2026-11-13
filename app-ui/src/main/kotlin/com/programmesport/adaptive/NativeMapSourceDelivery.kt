package com.programmesport.adaptive

import androidx.compose.runtime.*
import kotlinx.coroutines.*

/** Shared production boundary for private source preparation. Restart on actual resume, publish only to its actual style. */
@Composable
internal fun <S:Any,D> NativeMapSourceDelivery(
    style:S?, admitted:Boolean, foreground:NativeMapForeground, input:D,
    allowed:()->Boolean, currentStyle:()->S?,
    prepare:suspend(D)->Map<String,String>, publish:(S,Map<String,String>)->Unit,
) {
    val permit=rememberUpdatedState(allowed)
    val current=rememberUpdatedState(currentStyle)
    val delivery=rememberUpdatedState(publish)
    LaunchedEffect(foreground,style,admitted,foreground.active,foreground.generation,input) {
        if(!admitted || !foreground.active || !permit.value())return@LaunchedEffect
        val expected=style ?: return@LaunchedEffect
        val prepared=withContext(Dispatchers.Default) {prepare(input)}
        withContext(Dispatchers.Main.immediate) {
            ensureActive()
            if(foreground.active && permit.value() && current.value() === expected)delivery.value(expected,prepared)
        }
    }
}
