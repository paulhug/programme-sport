package com.programmesport.visual.rig3d

import com.programmesport.visual.Vec
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Un point projeté : coordonnées à l'écran (unités de l'atlas, y vers le bas) et profondeur (plus grand = plus près). */
data class Projected(val x: Float, val y: Float, val depth: Float) {
    fun xy() = Vec(x, y)
}

/**
 * Caméra orthographique en orbite autour de la figure : `yaw` tourne autour de la verticale (0 = profil
 * côté droit, 90 = de face), `pitch` élève la caméra (0 = à hauteur, 90 = au-dessus). Orthographique :
 * une longueur ne change jamais avec la distance, une amplitude reste comparable d'une vue à l'autre.
 */
data class View3D(val yawDeg: Float, val pitchDeg: Float) {
    private val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
    private val pitch = Math.toRadians(pitchDeg.toDouble()).toFloat()
    /** Direction de la figure vers l'œil. */
    val toCamera = Vec3(sin(yaw) * cos(pitch), -sin(pitch), cos(yaw) * cos(pitch))
    val screenRight = Vec3(cos(yaw), 0f, -sin(yaw))
    val screenUp = screenRight cross toCamera

    fun project(p: Vec3) = Projected(p dot screenRight, -(p dot screenUp), p dot toCamera)
}

/** Les vues nommées : elles seules sont proposées au mouvement réduit et à TalkBack. */
enum class NamedView(val labelFr: String, val view: View3D, val whyFr: String) {
    PROFILE("Profil", View3D(0f, 0f), "La vue de référence : amplitudes, trajectoire de la barre, alignements."),
    THREE_QUARTER("Trois-quarts", View3D(38f, 16f), "Les deux côtés à la fois : écartement des bras et des jambes en volume."),
    FRONT("Face", View3D(90f, 6f), "Largeur de prise, écartement des pieds, genoux dans l'axe."),
    TOP("Dessus", View3D(0f, 90f), "Angle des coudes par rapport au buste, ouverture des pieds."),
    ;

    companion object {
        /** Vue nommée la plus proche, si l'orbite s'en trouve à moins de [snapDeg]. */
        fun near(v: View3D, snapDeg: Float = 9f): NamedView? = entries.filter {
            (it == TOP && v.pitchDeg > 90f - snapDeg) ||
                (abs(angleDiff(it.view.yawDeg, v.yawDeg)) < snapDeg && abs(it.view.pitchDeg - v.pitchDeg) < snapDeg)
        }.minByOrNull { abs(angleDiff(it.view.yawDeg, v.yawDeg)) + abs(it.view.pitchDeg - v.pitchDeg) }

        internal fun angleDiff(a: Float, b: Float): Float {
            var d = (a - b) % 360f
            if (d > 180f) d -= 360f
            if (d < -180f) d += 360f
            return d
        }
    }
}

/**
 * Orbite au doigt (étude P2, pure) : **un doigt à l'horizontale tourne autour de la figure** ; un
 * glissé vertical à un doigt est rendu à la page (la fiche défile) ; l'élévation passe par deux doigts
 * ou par les vues nommées. Jamais d'auto-rotation. Au lâcher, l'orbite s'aimante à une vue nommée
 * proche. En mouvement réduit, seules les vues nommées existent (changement immédiat).
 */
data class Orbit3D(val yawDeg: Float = 0f, val pitchDeg: Float = 0f) {
    val view get() = View3D(yawDeg, pitchDeg)

    /** Ce qu'un glissé fait. */
    enum class Claim { ORBIT, PAGE_SCROLL, ELEVATE }

    fun claim(dx: Float, dy: Float, pointers: Int): Claim = when {
        pointers >= 2 && abs(dy) > abs(dx) -> Claim.ELEVATE
        abs(dx) >= abs(dy) * 1.2f -> Claim.ORBIT
        else -> Claim.PAGE_SCROLL
    }

    fun drag(dx: Float, dy: Float, pointers: Int, degPerPx: Float = 0.45f): Orbit3D = when (claim(dx, dy, pointers)) {
        Claim.ORBIT -> copy(yawDeg = wrap(yawDeg - dx * degPerPx))
        Claim.ELEVATE -> copy(pitchDeg = (pitchDeg + dy * degPerPx).coerceIn(MIN_PITCH, MAX_PITCH))
        Claim.PAGE_SCROLL -> this
    }

    fun release(): Orbit3D = NamedView.near(view)?.let { Orbit3D(it.view.yawDeg, it.view.pitchDeg) } ?: this

    /** Vue nommée en cours (pour la dire), ou une description chiffrée de l'orbite libre. */
    fun describeFr(): String = NamedView.near(view, 1f)?.labelFr
        ?: "Vue libre, ${yawDeg.roundToInt()}° autour, ${pitchDeg.roundToInt()}° au-dessus"

    companion object {
        const val MIN_PITCH = -10f
        const val MAX_PITCH = 90f
        fun of(v: NamedView) = Orbit3D(v.view.yawDeg, v.view.pitchDeg)
        private fun wrap(a: Float): Float { var d = a % 360f; if (d < 0) d += 360f; return d }

        /** Transition entre deux vues (pas d'auto-rotation : seulement quand on a choisi une vue). */
        fun between(a: Orbit3D, b: Orbit3D, t: Float): Orbit3D {
            val e = t * t * (3 - 2 * t)
            return Orbit3D(wrap(a.yawDeg + NamedView.angleDiff(b.yawDeg, a.yawDeg) * e), a.pitchDeg + (b.pitchDeg - a.pitchDeg) * e)
        }
    }
}

/**
 * Toucher projeté : l'articulation la plus proche du doigt dans la vue courante, la plus proche de
 * l'œil quand deux se superposent (un genou caché derrière l'autre n'est pas choisi).
 */
object Hit3D {
    fun joint(pose: Pose3D, view: View3D, x: Float, y: Float, radius: Float): Joint3? =
        pose.joints().mapNotNull { (j, p) ->
            val q = view.project(p)
            val d = hypot(q.x - x, q.y - y)
            if (d <= radius) Triple(j, d, q.depth) else null
        }.minWithOrNull(compareBy<Triple<Joint3, Float, Float>> { (it.second / (radius * 0.35f)).roundToInt() }.thenByDescending { it.third })?.first
}
