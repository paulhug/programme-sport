package com.programmesport.adaptive

import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.WeakHashMap

/**
 * RAM only, never a Bundle: the last result of each named calculation, owned by a long-lived holder
 * (the screen's AppModel). Exactly the same keys give back exactly the same result; any other key
 * misses and recalculates. One entry per slot, so the memory stays bounded.
 */
internal class RetainedComputations {
    private val entries = HashMap<String, Pair<List<Any?>, Any?>>()
    @Synchronized fun <T> get(slot: String, keys: List<Any?>): T? =
        entries[slot]?.takeIf { it.first == keys }?.second?.let { @Suppress("UNCHECKED_CAST") (it as T) }
    @Synchronized fun put(slot: String, keys: List<Any?>, value: Any?) { entries[slot] = keys to value }
    companion object {
        private val owners = WeakHashMap<Any, RetainedComputations>()
        fun of(owner: Any): RetainedComputations = synchronized(owners) { owners.getOrPut(owner) { RetainedComputations() } }
    }
}

/**
 * Like [computed], but a recreated composition (rotation, restoration) whose keys are unchanged reads the
 * result of the previous composition synchronously instead of passing through « Calcul… » for a few frames.
 * Without it, every sheet and selection restored after recreation is absent until a background calculation
 * finishes, at a moment no frame or idle signal can observe.
 */
@Composable
internal fun <T> retainedComputed(owner: Any, slot: String, vararg keys: Any?, calculate: suspend () -> T): Computed<T> {
    val memory = remember(owner) { RetainedComputations.of(owner) }
    val keyList = keys.toList()
    var result by remember(*keys) { mutableStateOf(memory.get<T>(slot, keyList)?.let { Computed<T>(it) } ?: Computed<T>()) }
    LaunchedEffect(*keys) {
        if (result.value != null) return@LaunchedEffect
        withContext(Dispatchers.Main.immediate) {
            try {
                val value = withContext(Dispatchers.Default) { calculate() }
                memory.put(slot, keyList, value)
                result = Computed(value)
            }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { result = Computed(error = "Calcul indisponible. Tes données sont conservées ; reviens dans cette vue pour réessayer.") }
        }
    }
    return result
}
