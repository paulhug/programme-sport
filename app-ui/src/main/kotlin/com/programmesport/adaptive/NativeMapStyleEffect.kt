package com.programmesport.adaptive

import androidx.compose.runtime.*
import kotlinx.coroutines.CoroutineScope

/** SDK ownership is referential even for ports whose styles have structural equality. */
internal class NativeMapIdentityKey(private val owner: Any?) {
    override fun equals(other: Any?): Boolean = other is NativeMapIdentityKey && owner === other.owner
    override fun hashCode(): Int = System.identityHashCode(owner)
}

/** Reinstall style-local content even if a cached style completed between two Compose frames.
 * Non-skippable: Compose compares a stable style parameter with equals(), so an equivalent
 * replacement instance would skip this call and never re-evaluate its referential effect key. */
@Composable
@NonSkippableComposable
internal fun <S:Any,D> NativeMapStyleEffect(
    style:S?, admitted:Boolean, foreground:NativeMapForeground, input:D,
    allowed:()->Boolean, currentStyle:()->S?, effect:suspend CoroutineScope.(S)->Unit,
) {
    val permit=rememberUpdatedState(allowed)
    val current=rememberUpdatedState(currentStyle)
    val action=rememberUpdatedState(effect)
    LaunchedEffect(foreground,NativeMapIdentityKey(style),admitted,foreground.active,foreground.generation,input) {
        val expected=style ?: return@LaunchedEffect
        if(admitted && foreground.active && permit.value() && current.value() === expected)action.value(this,expected)
    }
}
