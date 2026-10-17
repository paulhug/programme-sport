package com.programmesport.adaptive

import kotlin.collections.getValue
import androidx.compose.ui.geometry.Offset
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

/*
 * Conversion des planches de poses vers le personnage 2027 (L-CL-17). Depuis le retour Galaxy 0.47 (L-CL-22), elle
 * n'est plus montrée : elle pliait des genoux à l'envers et dessinait la course en marche. Elle reste pour la relecture
 * (`IllustrationAudit2027Capture`) ; ce que la fiche montre est décidé par `ExerciseIllustration2027.kind`.
 */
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
