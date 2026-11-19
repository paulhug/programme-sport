package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.programmesport.GeoPoint
import kotlin.math.cos
import kotlin.math.max

/**
 * Le dessin d'un tracé mesuré, sans carte : chaque segment projeté (longitude corrigée par la latitude), cadré dans un
 * carré unitaire, centré. Calcul pur, fait une fois par trace ; rien n'est interpolé, un trou entre segments reste un trou.
 */
internal object TraceShape {
    data class Shape(val segments: List<List<Pair<Float, Float>>>, val start: Pair<Float, Float>, val end: Pair<Float, Float>)

    fun of(segments: List<List<GeoPoint>>): Shape? {
        val points = segments.flatten().filter { it.valid() }
        if (points.size < 2) return null
        val k = cos(Math.toRadians(points.map { it.lat }.average()))
        val xs = points.map { it.lon * k }; val ys = points.map { it.lat }
        val minX = xs.min(); val minY = ys.min()
        val span = max(xs.max() - minX, ys.max() - minY).takeIf { it > 0 } ?: return null
        val offX = (1 - (xs.max() - minX) / span) / 2; val offY = (1 - (ys.max() - minY) / span) / 2
        fun project(p: GeoPoint) = ((p.lon * k - minX) / span + offX).toFloat() to (1 - ((p.lat - minY) / span + offY)).toFloat()
        val projected = segments.map { s -> s.filter { it.valid() }.map(::project) }.filter { it.size >= 2 }
        if (projected.isEmpty()) return null
        return Shape(projected, projected.first().first(), projected.last().last())
    }
}

/** La mini-carte d'une sortie : le tracé sur une surface calme, départ en vert, arrivée en couleur du tracé. */
@Composable
internal fun TraceThumb2027(segments: List<List<GeoPoint>>, color: Color, modifier: Modifier = Modifier, height: Dp = 140.dp,
    onOpen: (() -> Unit)? = null) {
    val shape = remember(segments) { TraceShape.of(segments) } ?: return
    val ground = MaterialTheme.colorScheme.surfaceContainer
    Canvas(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).background(ground)
        .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = "Voir la trace", onClick = onOpen) else Modifier)
        .semantics { contentDescription = "Tracé de la sortie" + if (onOpen != null) ", toucher pour l'ouvrir sur la carte" else "" }
        .testTag("trace-thumb")) {
        val pad = 14.dp.toPx(); val side = minOf(size.width, size.height) - 2 * pad
        val left = (size.width - side) / 2; val top = (size.height - side) / 2
        fun at(p: Pair<Float, Float>) = Offset(left + p.first * side, top + p.second * side)
        shape.segments.forEach { s ->
            val path = Path().apply { s.forEachIndexed { i, p -> val o = at(p); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
            drawPath(path, Color.White, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, color, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawCircle(Color.White, 6.dp.toPx(), at(shape.start)); drawCircle(Color(0xFF2E7A28), 4.5.dp.toPx(), at(shape.start))
        drawCircle(Color.White, 6.dp.toPx(), at(shape.end)); drawCircle(color, 4.5.dp.toPx(), at(shape.end))
    }
}

/**
 * Les vignettes du journal : tracés réduits (200 points au plus), lus hors du fil principal et gardés en mémoire pour les
 * 40 dernières sorties affichées. Une trace illisible ou absente ne laisse aucune vignette.
 */
internal object TraceThumbCache {
    private const val MAX_POINTS = 200
    private val cache = object : LinkedHashMap<String, List<List<GeoPoint>>>(48, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<List<GeoPoint>>>?) = size > 40
    }
    @Synchronized fun cached(id: String): List<List<GeoPoint>>? = cache[id]
    @Synchronized fun put(id: String, segments: List<List<GeoPoint>>) { cache[id] = segments }

    /** Une réduction régulière (un point sur n) qui garde les extrémités de chaque segment. */
    fun reduce(segments: List<List<GeoPoint>>): List<List<GeoPoint>> {
        val total = segments.sumOf { it.size }.coerceAtLeast(1)
        val step = (total / MAX_POINTS).coerceAtLeast(1)
        return segments.map { s -> if (s.size <= 2) s else s.filterIndexed { i, _ -> i % step == 0 || i == s.lastIndex } }
    }
}

/** La vignette d'une sortie dans une ligne du journal (56 dp) ; rien tant que la trace n'est pas lue. */
@Composable
internal fun TraceRowThumb2027(outingId: String, color: Color, fallback: @Composable () -> Unit) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as? SportApplication ?: return fallback()
    val segments = androidx.compose.runtime.produceState(TraceThumbCache.cached(outingId), outingId) {
        if (value != null) return@produceState
        value = try {
            if (!app.outdoorRecording.hasTrace(outingId)) null
            else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                TraceThumbCache.reduce(app.outdoorRecording.measuredReading(outingId).segments)
            }.also { TraceThumbCache.put(outingId, it) }
        } catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (_: Exception) { null }
    }.value ?: return fallback()
    if (TraceShape.of(segments) == null) return fallback()
    TraceThumb2027(segments, color, Modifier.size(56.dp), height = 56.dp)
}
