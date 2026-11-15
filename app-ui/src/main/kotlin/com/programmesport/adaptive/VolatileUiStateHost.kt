package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** No Saver is registered for this holder: its snapshots never enter an Android Bundle. */
internal class VolatileUiStateMemory {
    private var snapshot: Map<String, List<Any?>> = emptyMap()
    private var active: Pair<SaveableStateRegistry, Int>? = null
    var revision by mutableIntStateOf(0)
        private set
    fun restored(): Map<String, List<Any?>> = snapshot
    fun capture(registry: SaveableStateRegistry, owner: Int) {
        if (owner == revision) {
            val captured = registry.performSave()
            // A departing composition may already have released its providers. Explicit clear()
            // owns erasure; an empty disposal read cannot erase the snapshot taken before removal.
            if (captured.isNotEmpty() || snapshot.isEmpty()) snapshot = captured
        }
    }
    fun attach(registry: SaveableStateRegistry, owner: Int) { if (owner == revision) active = registry to owner }
    fun captureCurrent() { active?.let { (registry, owner) -> capture(registry, owner) } }
    fun detach(registry: SaveableStateRegistry) { if (active?.first === registry) active = null }
    fun clear() { snapshot = emptyMap(); active = null; revision++ }
}

/** Retains unsubmitted fields through Activity recreation in RAM, including nested saveable forms. */
@Composable
internal fun VolatileUiStateHost(memory: VolatileUiStateMemory, content: @Composable () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val owner = memory.revision
    val registry = remember(memory, owner) { SaveableStateRegistry(memory.restored()) { true } }
    // The enclosing save (Activity onSaveInstanceState, an outer VolatileUiStateHost, a restoration)
    // first snapshots THIS registry while every descendant provider is still attached. The provider
    // returns null, so nothing of the draft enters the enclosing registry or an Android Bundle.
    // snapshotFlow alone misses providers registered later without a state read changing (e.g. a
    // nested SaveableStateHolder child re-entering), and the disposal read may already be empty.
    val parentRegistry = LocalSaveableStateRegistry.current
    val captureKey = "volatile-ui-capture:" + currentCompositeKeyHash.toString(36)
    DisposableEffect(parentRegistry, memory, registry, captureKey) {
        val entry = parentRegistry?.registerProvider(captureKey) { memory.capture(registry, owner); null }
        onDispose { entry?.unregister() }
    }
    key(memory, owner) {
        CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content)
    }
    // Register cleanup after the descendant holders, before they release their providers.
    DisposableEffect(lifecycle, memory, registry) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) memory.capture(registry, owner)
        }
        lifecycle.addObserver(observer)
        onDispose {
            memory.capture(registry, owner)
            memory.detach(registry)
            lifecycle.removeObserver(observer)
        }
    }
    SideEffect {
        memory.attach(registry, owner)
        memory.capture(registry, owner)
    }
    // Follow every edit while mounted: on disposal the providers may already be released, so the
    // retained snapshot must already hold the latest unsubmitted values.
    // A change read here may itself mount new saveable fields (an editor opening, a nested holder
    // re-entering). They compose on the next frame, after this read: re-read once after that frame so
    // the new fields are both captured and observed.
    // performSave() is never equal to itself across reads (mutableStateSaver wraps each value in a new
    // MutableState), so the re-read must not schedule another one: one re-read per change, never a
    // frame loop (a loop keeps Compose busy forever: AppNotIdle, and a frame every vsync in production).
    val structure = remember(memory, registry) { mutableIntStateOf(0) }
    LaunchedEffect(memory, registry, owner) {
        var reread = -1
        snapshotFlow { structure.intValue to registry.performSave() }.collect { (tick, _) ->
            memory.capture(registry, owner)
            if (tick == reread) { reread = -1; return@collect }
            withFrameNanos { }
            reread = tick + 1
            structure.intValue = reread
        }
    }
}
