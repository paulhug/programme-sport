package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.FigurePainter
import com.programmesport.visual.SketchPoints
import com.programmesport.visual.SketchPosture
import com.programmesport.visual.SketchRig2027
import com.programmesport.visual.Vec
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Planche de poses redessinée avec le personnage 2027 (redressement après la bêta 0.46) : même corps, mêmes os, même
 * sol et mêmes teintes de muscles que les cinq guides, pour les exercices dont le décor est converti (sol, tapis,
 * mur). Les autres décors, ou un échec, rendent la main à [fallback] — la planche d'origine —, jamais à une autre pose.
 */
@Composable
internal fun SketchFigure2027(exerciseId: String, nameFr: String, modifier: Modifier, thumbnail: Boolean, focus: Int = 1,
                              fallback: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .2f
    val key = SketchFigureCache.Key(exerciseId, dark, thumbnail, focus, nameFr)
    val figure by produceState(SketchFigureCache.peek(key)?.let { Result.success(it) }, key) {
        if (value == null) value = withContext(Dispatchers.Default) {
            try { SketchFigureCache.get(key)?.let { Result.success(it) } ?: Result.failure(NoSuchElementException(exerciseId)) }
            catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
        }
    }
    val shape = RoundedCornerShape(percent = if (thumbnail) 24 else 8)
    when (val r = figure) {
        null -> Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)))
        else -> r.getOrNull()?.let { t ->
            Canvas(modifier.clip(shape).background(Color(t.background)).semantics { contentDescription = t.descriptionFr }) {
                drawIntoCanvas { t.ops.draw(it.nativeCanvas, size.width, size.height) }
            }
        } ?: fallback()
    }
}

internal fun Offset.vec() = Vec(x, y)
internal fun SketchPose.points() = SketchPoints(head.vec(), shoulder.vec(), hip.vec(), elbow.vec(), hand.vec(), knee.vec(), foot.vec(),
    otherElbow.vec(), otherHand.vec(), otherKnee.vec(), otherFoot.vec())

/** Les images distinctes d'une planche (la séquence revient souvent au départ), et l'appareil éventuel par image. */
internal fun ExerciseSketch.distinctFrames(): List<SketchFrame> = sequence.distinctBy { it.pose }

internal object SketchFigureCache {
    /** [focus] : image distincte de la planche montrée pleine (la première est le fantôme de départ). */
    data class Key(val exerciseId: String, val dark: Boolean, val thumbnail: Boolean, val focus: Int = 1, val nameFr: String = exerciseId)

    /** L'image distincte qui correspond à une étape de la séquence (la séquence revient souvent au départ). */
    fun focusOf(sketch: ExerciseSketch, phase: Int): Int =
        sketch.distinctFrames().indexOfFirst { it.pose == sketch.sequence.getOrNull(phase)?.pose }.coerceAtLeast(0)
    private val cache = ConcurrentHashMap<Key, GuideThumb>()

    /**
     * Dos au sol, déclaré exercice par exercice (une planche ne dit pas où regarde le visage) ; tout autre corps couché
     * est face au sol. Relu sur les planches d'origine.
     */
    val SUPINE = setOf("breathing", "bridge", "crunch", "dead_bug", "hollow_hold", "hollow_rock", "hollow_tuck", "reverse_crunch",
        "single_bridge", "situp", "vup")

    /**
     * Relues et écartées du premier lot (planche d'origine gardée) : vue de face (planche latérale), rotation du tronc
     * hors du plan de profil, assis au sol (90/90), et quatre conversions qui ne disaient plus le geste de leur planche
     * (pont, hollow rock, relevé de bassin, burpees : enchaînements à plusieurs postures).
     */
    val REVIEWED_OUT = setOf("side_plank", "thoracic", "hip90", "hollow_rock", "bridge", "burpee", "burpee_step", "reverse_crunch")

    fun posture(exerciseId: String): SketchPosture? = ExerciseSketches[exerciseId]?.let { s ->
        SketchRig2027.posture(s.distinctFrames().map { it.pose.points() }, exerciseId in SUPINE)
    }

    /** Converti au premier lot : décor sol, tapis ou mur ; aucun appareil propre à une image ; debout, face ou dos au sol. */
    fun covers(exerciseId: String): Boolean = ExerciseSketches[exerciseId]?.let { s ->
        SketchRig2027.settingOf(s.backdrop) != null && s.distinctFrames().size >= 2 && s.distinctFrames().none { it.apparatus != null } &&
            posture(exerciseId) in SketchRig2027.CONVERTED && exerciseId !in REVIEWED_OUT
    } == true

    fun peek(key: Key): GuideThumb? = cache[key]
    fun get(key: Key): GuideThumb? {
        cache[key]?.let { return it }
        if (!covers(key.exerciseId)) return null
        val sketch = ExerciseSketches.getValue(key.exerciseId)
        val frames = sketch.distinctFrames().map { it.pose.points() }
        val a = AnatomyV2.default
        val theme = if (key.dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
        val scene = SketchRig2027.scene(ExerciseVisual2027(a.taxonomy, a.exercises), FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme)),
            key.exerciseId, key.nameFr, frames, SketchRig2027.settingOf(sketch.backdrop)!!, theme, focus = key.focus.coerceIn(frames.indices), thumbnail = key.thumbnail,
            posture = posture(key.exerciseId)!!)
        return GuideThumb(NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox), scene.background.value.toInt(), scene.contentDescriptionFr)
            .also { cache[key] = it }
    }
}
