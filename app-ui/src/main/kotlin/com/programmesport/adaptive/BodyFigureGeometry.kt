package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.Bounds
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicReference

/** Atlas geometry only. No world, consent, period, journal reading or selected region is retained. */
internal data class BodyFigureGeometry(val selections: Map<String, BodySelectionOverlay>, val touches: BodyFigureTouches)

internal fun compileBodyFigureGeometry(taxonomy: AnatomyTaxonomy, viewBox: Bounds): BodyFigureGeometry {
    val selections = compileBodySelectionOverlays(taxonomy, viewBox)
    return BodyFigureGeometry(selections, BodyFigureTouches.compile(taxonomy, viewBox, selections))
}

/** One bounded geometry request survives a brief null-world refresh in this composition.
 * Awaiting a new journal world never cancels/restarts an unchanged public atlas compilation.
 */
internal class BodyFigureGeometryMemory(parent: CoroutineScope,
    private val prepare: (AnatomyTaxonomy, Bounds) -> BodyFigureGeometry = ::compileBodyFigureGeometry) {
    private val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))
    private data class Request(val taxonomy: AnatomyTaxonomy, val viewBox: Bounds, val work: Deferred<BodyFigureGeometry>,
        val ready: AtomicReference<BodyFigureGeometry?>)
    private var current: Request? = null
    fun request(taxonomy: AnatomyTaxonomy, viewBox: Bounds): Deferred<BodyFigureGeometry> {
        val held = current
        if (held != null && held.taxonomy === taxonomy && held.viewBox == viewBox && !held.work.isCancelled) return held.work
        held?.work?.cancel()
        val ready = AtomicReference<BodyFigureGeometry?>()
        val work = scope.async(Dispatchers.Default) {
            ensureActive()
            prepare(taxonomy, viewBox).also { ensureActive(); ready.set(it) }
        }
        current = Request(taxonomy, viewBox, work, ready)
        return work
    }
    fun peek(taxonomy: AnatomyTaxonomy?, viewBox: Bounds?): BodyFigureGeometry? {
        val held = current ?: return null
        return if (held.taxonomy === taxonomy && held.viewBox == viewBox && !held.work.isCancelled) held.ready.get() else null
    }
    fun close() { current?.work?.cancel(); current = null; scope.cancel() }
}

/** Caller state belongs to exact geometry inputs; a late resource cannot publish into another atlas. */
@Composable
internal fun rememberBodyFigureGeometry(memory: BodyFigureGeometryMemory, taxonomy: AnatomyTaxonomy?, viewBox: Bounds?,
    retry: Int = 0): Computed<BodyFigureGeometry> {
    var result by remember(memory, taxonomy, viewBox, retry) { mutableStateOf(Computed(memory.peek(taxonomy, viewBox))) }
    LaunchedEffect(memory, taxonomy, viewBox, retry) {
        if (taxonomy == null || viewBox == null) return@LaunchedEffect
        try {
            val ready = memory.request(taxonomy, viewBox).await()
            ensureActive()
            result = Computed(ready)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { result = Computed(error = "Zones tactiles indisponibles. La lecture du journal reste affichée.") }
    }
    return result
}
