package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.MuscleRole
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Vues de face, de dos et de flanc des postures rédigées (25 octobre 2026).
 *
 * Le personnage de profil ne sait montrer que le plan sagittal : un écart (abduction, écartés, pec deck), une rotation
 * de hanche ou un corps couché sur le flanc y deviennent des raccourcis illisibles, et l'équipe d'illustration les a
 * refusés plutôt que de mentir (docs/evidence/grokbot/croquis-none-15-20261025). Ce gréement dessine le même personnage
 * — mêmes os canoniques ([Bones]), même peintre ([FigurePainter.segment] et [FigurePainter.skin]), mêmes teintes,
 * mêmes muscles colorés du catalogue — vu de face ou de dos.
 *
 * Méthode : chaque image est écrite avec les angles de [FrameSpec] et de [LimbSpec] ; le corps est posé en 3D le temps
 * du calcul (flexion vers l'avant, abduction sur le côté, rotation du segment sur son axe), puis projeté sur le plan de
 * l'image. Un segment dirigé vers le spectateur paraît raccourci, jamais allongé. Puis la figure est posée sur ses
 * appuis déclarés, comme de profil : ce qui flotte ou s'enfonce est rapporté, la revue visuelle décide.
 *
 * Repère : x vers la droite de l'image, y vers le bas, z vers le spectateur. De face, le côté gauche du sujet (« near »,
 * celui que montre le profil) est à droite de l'image ; de dos, à gauche.
 */

/** Vue d'une posture rédigée ([AuthoredSpec.view]). */
enum class FigureView(val fr: String) {
    PROFILE("vue de profil"), FRONT("vue de face"), BACK("vue de dos"), FLANK("vue de face, couché sur le flanc"), TOP("vue de dessus");

    companion object {
        fun of(name: String?): FigureView? = when (name) {
            null, "profile" -> PROFILE
            "front" -> FRONT
            "back" -> BACK
            "flank" -> FLANK
            "top" -> TOP
            else -> null
        }
    }
}

/** Vecteur 3D du calcul de pose (x droite, y bas, z vers le spectateur). */
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    val length get() = kotlin.math.sqrt(x * x + y * y + z * z)
    /** Projection sur le plan de l'image. */
    val flat get() = Vec(x, y)
}

/** Rotation 3D (matrice 3 × 3, lignes). */
internal class Rot(val m: FloatArray) {
    operator fun times(v: V3) = V3(m[0] * v.x + m[1] * v.y + m[2] * v.z, m[3] * v.x + m[4] * v.y + m[5] * v.z, m[6] * v.x + m[7] * v.y + m[8] * v.z)
    operator fun times(o: Rot): Rot {
        val r = FloatArray(9)
        for (i in 0..2) for (j in 0..2) r[i * 3 + j] = (0..2).sumOf { k -> (m[i * 3 + k] * o.m[k * 3 + j]).toDouble() }.toFloat()
        return Rot(r)
    }

    companion object {
        /** Flexion : autour de l'axe x, le bas (0, 1, 0) part vers l'avant (0, 0, 1). */
        fun flex(a: Float) = Rot(floatArrayOf(1f, 0f, 0f, 0f, cos(a), -sin(a), 0f, sin(a), cos(a)))
        /** Dans le plan de l'image (autour de z), sens de [Vec.rot]. */
        fun inPlane(a: Float) = Rot(floatArrayOf(cos(a), -sin(a), 0f, sin(a), cos(a), 0f, 0f, 0f, 1f))
        /** Autour de l'axe y (axe d'un segment qui pend) : l'avant (0, 0, 1) part vers x. */
        fun twist(a: Float) = Rot(floatArrayOf(cos(a), 0f, sin(a), 0f, 1f, 0f, -sin(a), 0f, cos(a)))
    }
}

/**
 * Une posture vue de face, de dos ou de flanc, projetée sur le plan de l'image. [side] : +1 si le membre est à droite
 * de l'image. [depth] : profondeur moyenne de chaque membre devant (+) ou derrière (−) le tronc, qui ordonne le dessin.
 */
data class FrontPose(
    val view: FigureView,
    val pelvis: Vec, val neckBase: Vec, val headPivot: Vec, val headUp: Vec,
    val hip: Map<Near, Vec>, val knee: Map<Near, Vec>, val ankle: Map<Near, Vec>,
    val shoulder: Map<Near, Vec>, val elbow: Map<Near, Vec>, val wrist: Map<Near, Vec>,
    val side: Map<Near, Int>,
    val armDepth: Map<Near, Float>, val legDepth: Map<Near, Float>,
    /** Raccourci du tronc (cos de son inclinaison vers le spectateur) : un tronc penché vers l'avant paraît court. */
    val trunkScale: Float,
    val flatHands: Boolean = false,
    /** Le sujet présente son dos à la caméra : muscles de dos (vue de dos, pivot au-delà de 90°, couché sur le ventre vu de dessus). */
    val back: Boolean = view == FigureView.BACK,
    /** Largeur apparente du tronc (1 de face ; plus étroite quand le sujet pivote ou tourne le thorax). */
    val torsoScale: Float = 1f,
    /** La caméra voit le flanc du tronc (de dessus sur le côté, pivot de 90°) : muscles du flanc, ni ventre ni dos. */
    val flank: Boolean = false,
) {
    fun shifted(d: Vec): FrontPose {
        fun m(x: Map<Near, Vec>) = x.mapValues { it.value + d }
        return copy(pelvis = pelvis + d, neckBase = neckBase + d, headPivot = headPivot + d, hip = m(hip), knee = m(knee), ankle = m(ankle),
            shoulder = m(shoulder), elbow = m(elbow), wrist = m(wrist))
    }
    val points get() = listOf(pelvis, neckBase, headPivot, headPivot + headUp * 112f) + Near.entries.flatMap { s ->
        listOf(hip, knee, ankle, shoulder, elbow, wrist).map { it.getValue(s) } }
}

/**
 * Le corps posé en 3D (repère du monde : x vers la droite de la vue de face, y vers le bas, z vers le spectateur de
 * face), avant projection. [handX] et [handZ] : repère de chaque main (prise neutre) pour orienter un objet tenu.
 */
data class Body3(
    val pelvis: V3, val neckBase: V3, val headPivot: V3, val headUp: V3,
    val up: V3, val left: V3, val forward: V3, val chestLeft: V3,
    val hip: Map<Near, V3>, val knee: Map<Near, V3>, val ankle: Map<Near, V3>,
    val shoulder: Map<Near, V3>, val elbow: Map<Near, V3>, val wrist: Map<Near, V3>,
    val handX: Map<Near, V3>, val handZ: Map<Near, V3>, val forearmTwist: Map<Near, Float>,
    val flatHands: Boolean,
    /** Pivot ou torsion déclarés : la face montrée et la largeur du tronc se calculent. */
    val turned: Boolean = false,
) {
    fun moved(d: V3): Body3 {
        fun m(x: Map<Near, V3>) = x.mapValues { it.value + d }
        return copy(pelvis = pelvis + d, neckBase = neckBase + d, headPivot = headPivot + d, hip = m(hip), knee = m(knee), ankle = m(ankle),
            shoulder = m(shoulder), elbow = m(elbow), wrist = m(wrist))
    }
    /** Centre de la prise (milieu du poing), 32 unités au-delà du poignet. */
    fun grip(s: Near): V3 = wrist.getValue(s) + (wrist.getValue(s) - elbow.getValue(s)) * (32f / Bones.FOREARM)
    /** Point d'un appui déclaré, pour qu'il ne glisse pas d'une image à l'autre (profondeur comprise). */
    fun anchor(part: String): V3 {
        val s = if (part.startsWith("far")) Near.FAR else Near.NEAR
        return when (part.substringBefore('@')) {
            "near_foot", "far_foot", "near_toes", "far_toes" -> ankle.getValue(s)
            "near_knee", "far_knee" -> knee.getValue(s)
            "near_hand", "far_hand" -> grip(s)
            "near_forearm", "far_forearm" -> (elbow.getValue(s) + wrist.getValue(s)) * 0.5f
            "seat" -> pelvis
            "head" -> headPivot
            else -> (pelvis + neckBase) * 0.5f
        }
    }
}

/** Formes de face et de dos : demi-largeurs (côté extérieur, côté intérieur) et muscles visibles. */
object FrontBody {
    /** Hanche (tête du fémur) et épaule : écart latéral depuis l'axe du corps (≈ 9 cm et 18 cm pour 1,80 m). */
    const val HIP_HALF = 47f
    const val SHOULDER_HALF = 94f

    val TORSO = RadiusProfile(listOf(
        Triple(-0.2f, 60f, 60f), Triple(-0.1f, 84f, 84f), Triple(0f, 92f, 92f), Triple(0.15f, 86f, 86f), Triple(0.3f, 75f, 75f),
        Triple(0.45f, 77f, 77f), Triple(0.6f, 85f, 85f), Triple(0.75f, 93f, 93f), Triple(0.88f, 99f, 99f), Triple(0.96f, 92f, 92f),
        Triple(1.03f, 58f, 58f), Triple(1.1f, 28f, 28f),
    ))
    private val torsoKnots = listOf(
        Triple(-0.2f, 60f, 60f), Triple(-0.1f, 84f, 84f), Triple(0f, 92f, 92f), Triple(0.15f, 86f, 86f), Triple(0.3f, 75f, 75f),
        Triple(0.45f, 77f, 77f), Triple(0.6f, 85f, 85f), Triple(0.75f, 93f, 93f), Triple(0.88f, 99f, 99f), Triple(0.96f, 92f, 92f),
        Triple(1.03f, 58f, 58f), Triple(1.1f, 28f, 28f),
    )
    /** Tronc vu plus étroit (sujet qui pivote, thorax tourné) : la largeur suit l'ellipse de la section (profondeur ≈ 0,62 × largeur). */
    fun torso(scale: Float) = RadiusProfile(torsoKnots.map { (t, a, b) -> Triple(t, a * scale, b * scale) })
    val THIGH = RadiusProfile(listOf(
        Triple(-0.12f, 20f, 18f), Triple(-0.05f, 40f, 34f), Triple(0.05f, 47f, 40f), Triple(0.3f, 45f, 37f), Triple(0.6f, 39f, 32f),
        Triple(0.85f, 32f, 28f), Triple(1f, 30f, 29f), Triple(1.1f, 22f, 22f),
    ))
    val SHANK = RadiusProfile(listOf(
        Triple(-0.08f, 18f, 18f), Triple(0f, 27f, 26f), Triple(0.2f, 28f, 27f), Triple(0.45f, 23f, 21f), Triple(0.75f, 16f, 15f),
        Triple(0.95f, 13f, 13f), Triple(1.05f, 12f, 12f), Triple(1.1f, 6f, 6f),
    ))
    val UPPER_ARM = RadiusProfile(listOf(
        Triple(-0.15f, 22f, 18f), Triple(-0.02f, 31f, 22f), Triple(0.2f, 30f, 22f), Triple(0.5f, 25f, 21f), Triple(0.85f, 20f, 18f),
        Triple(1f, 18f, 17f), Triple(1.07f, 15f, 15f),
    ))
    val FOREARM = RadiusProfile(listOf(
        Triple(-0.08f, 12f, 12f), Triple(0f, 19f, 18f), Triple(0.2f, 21f, 19f), Triple(0.55f, 16f, 15f), Triple(0.9f, 12f, 11f),
        Triple(1.04f, 11f, 10f), Triple(1.1f, 5f, 5f),
    ))
    val NECK = RadiusProfile(listOf(Triple(-0.1f, 30f, 30f), Triple(0.2f, 22f, 22f), Triple(0.8f, 21f, 21f), Triple(1.15f, 24f, 24f)))

    private fun b(id: String, t0: Float, t1: Float, lo: Float, hi: Float, f: Int = 5, taper: Float = 0.3f, tendon: Boolean = false) =
        Band.of(id, t0, t1, lo, hi, f, taper, tendon)

    /** Une bande des deux côtés de l'axe (u > 0 et son miroir). */
    private fun pair(id: String, t0: Float, t1: Float, lo: Float, hi: Float, f: Int = 5, taper: Float = 0.3f) =
        listOf(b(id, t0, t1, lo, hi, f, taper), b(id, t0, t1, -hi, -lo, f, taper))

    val TORSO_FRONT = pair("muscle:gluteus_medius", -0.02f, 0.16f, 0.72f, 1f, 3, 0.5f) +
        pair("muscle:external_oblique", 0.12f, 0.6f, 0.34f, 0.96f, 6) +
        listOf(b("muscle:rectus_abdominis", 0.04f, 0.62f, -0.3f, 0.3f, 4, 0.7f)) +
        pair("muscle:serratus_anterior", 0.58f, 0.76f, 0.8f, 1f, 4, 0.5f) +
        pair("muscle:pectoralis_major_sternal", 0.62f, 0.87f, 0.06f, 0.9f, 7, 0.45f) +
        pair("muscle:pectoralis_major_clavicular", 0.85f, 0.96f, 0.08f, 0.82f, 4, 0.5f) +
        pair("muscle:trapezius_upper", 0.95f, 1.09f, 0.42f, 0.98f, 4, 0.5f)
    val TORSO_BACK = pair("muscle:gluteus_maximus", -0.2f, 0.14f, 0.02f, 0.95f, 7, 0.45f) +
        pair("muscle:gluteus_medius", 0.08f, 0.24f, 0.6f, 1f, 4, 0.5f) +
        pair("muscle:erector_spinae", 0.12f, 0.62f, 0.02f, 0.28f, 3, 0.6f) +
        pair("muscle:latissimus_dorsi", 0.3f, 0.8f, 0.3f, 1f, 8, 0.4f) +
        pair("muscle:trapezius_lower", 0.48f, 0.8f, 0.02f, 0.34f, 4, 0.5f) +
        pair("muscle:infraspinatus", 0.72f, 0.88f, 0.38f, 0.82f, 4, 0.45f) +
        pair("muscle:teres_major", 0.7f, 0.79f, 0.8f, 1f, 3, 0.5f) +
        pair("muscle:trapezius_middle", 0.78f, 0.96f, 0.02f, 0.7f, 4, 0.45f) +
        pair("muscle:trapezius_upper", 0.92f, 1.1f, 0.02f, 0.98f, 5, 0.45f)

    /** Tronc vu par le flanc : obliques, grand dorsal, dentelé, moyen fessier. */
    val TORSO_FLANK = listOf(b("muscle:gluteus_medius", -0.05f, 0.2f, -0.6f, 0.6f, 4, 0.5f)) +
        pair("muscle:external_oblique", 0.14f, 0.58f, 0.05f, 0.9f, 6) +
        listOf(b("muscle:latissimus_dorsi", 0.4f, 0.82f, -0.85f, 0.05f, 7, 0.4f), b("muscle:serratus_anterior", 0.56f, 0.78f, 0.1f, 0.85f, 5, 0.45f))

    // Membres : u = +1 côté extérieur, −1 côté intérieur.
    val THIGH_FRONT = listOf(
        b("muscle:tensor_fasciae_latae", -0.08f, 0.3f, 0.45f, 1f, 4, 0.5f),
        b("muscle:vastus_lateralis", 0.15f, 0.96f, 0.35f, 1f, 6, 0.35f),
        b("muscle:rectus_femoris", 0.02f, 0.95f, -0.3f, 0.4f, 6, 0.4f),
        b("muscle:adductors", -0.06f, 0.55f, -1f, -0.35f, 5, 0.45f),
        b("muscle:vastus_medialis", 0.55f, 0.98f, -1f, -0.3f, 4, 0.4f),
    )
    val THIGH_BACK = listOf(
        b("muscle:biceps_femoris", 0.1f, 0.96f, 0.02f, 1f, 6, 0.35f),
        b("muscle:medial_hamstrings", 0.1f, 0.96f, -0.85f, 0.02f, 6, 0.35f),
        b("muscle:adductors", -0.06f, 0.5f, -1f, -0.85f, 3, 0.5f),
    )
    val SHANK_FRONT = listOf(
        b("muscle:fibularis", 0.05f, 0.85f, 0.62f, 1f, 3, 0.45f),
        b("muscle:tibialis_anterior", 0.05f, 0.85f, -0.05f, 0.62f, 4, 0.45f),
        b("muscle:gastrocnemius_medial", 0.02f, 0.55f, -1f, -0.55f, 3, 0.5f),
    )
    val SHANK_BACK = listOf(
        b("muscle:gastrocnemius_lateral", -0.02f, 0.58f, 0.02f, 1f, 5, 0.4f),
        b("muscle:gastrocnemius_medial", -0.02f, 0.62f, -1f, 0.02f, 5, 0.4f),
        b("muscle:soleus", 0.45f, 0.86f, -0.9f, 0.9f, 4, 0.5f),
        b("tissue:achilles_tendon", 0.7f, 1.02f, -0.35f, 0.35f, 2, 0.6f, tendon = true),
    )
    val UPPER_ARM_FRONT = listOf(
        b("muscle:deltoid_lateral", -0.15f, 0.45f, 0.4f, 1f, 5, 0.4f),
        b("muscle:deltoid_anterior", -0.15f, 0.42f, -0.6f, 0.4f, 5, 0.4f),
        b("muscle:biceps_brachii", 0.3f, 0.92f, -0.55f, 0.55f, 6, 0.35f),
        b("muscle:brachialis", 0.55f, 0.95f, 0.55f, 1f, 3, 0.45f),
    )
    val UPPER_ARM_BACK = listOf(
        b("muscle:deltoid_lateral", -0.15f, 0.45f, 0.45f, 1f, 5, 0.4f),
        b("muscle:deltoid_posterior", -0.15f, 0.42f, -0.6f, 0.45f, 5, 0.4f),
        b("muscle:triceps_brachii", 0.28f, 0.98f, -0.9f, 0.9f, 6, 0.3f),
    )
    val FOREARM_FRONT = listOf(
        b("muscle:brachioradialis", -0.06f, 0.7f, 0.35f, 1f, 4, 0.4f),
        b("muscle:forearm_flexors", 0f, 0.95f, -1f, 0.35f, 5, 0.45f),
    )
    val FOREARM_BACK = listOf(
        b("muscle:brachioradialis", -0.06f, 0.7f, 0.5f, 1f, 3, 0.4f),
        b("muscle:forearm_extensors", 0f, 0.95f, -1f, 0.5f, 5, 0.45f),
    )
    val NECK_FRONT = pair("muscle:sternocleidomastoid", 0f, 1.05f, 0.1f, 0.7f, 3, 0.5f)
    val NECK_BACK = listOf(b("muscle:neck_extensors", 0f, 1.05f, -0.6f, 0.6f, 3, 0.5f))

    /** Tête de face ou de dos, sans visage : ovale (pivot C1 en bas, axe vers le haut), oreilles suggérées. */
    fun head(pivot: Vec, up: Vec): List<Vec> {
        val u = up * (1f / up.length.coerceAtLeast(1e-3f)); val r = u.rot(deg(90f))
        val c = pivot + u * 56f
        return (0 until 24).map { i ->
            val a = 2 * Math.PI.toFloat() * i / 24
            val x = cos(a); val y = sin(a)
            // Mâchoire plus étroite que le crâne.
            val w = if (y < 0) 46f else 46f - 10f * y
            c + r * (x * w) + u * (y * -58f)
        }
    }

    /** Pied de face : repère cheville, axe le long du tibia, la plante à +62 (sol). Largeur des orteils ≈ 10 cm. */
    val FOOT = listOf(Vec(-8f, -14f), Vec(8f, -16f), Vec(16f, 10f), Vec(28f, 34f), Vec(30f, 52f), Vec(22f, 62f), Vec(-22f, 62f), Vec(-28f, 52f), Vec(-22f, 30f), Vec(-14f, 6f))
    /** Main de face : repère poignet, axe le long de l'avant-bras ; doigts réunis. */
    val HAND = listOf(Vec(-6f, -14f), Vec(6f, -14f), Vec(18f, 10f), Vec(20f, 36f), Vec(14f, 58f), Vec(2f, 64f), Vec(-10f, 58f), Vec(-16f, 34f), Vec(-22f, 22f), Vec(-16f, 4f))
}

object FrontRig2027 {
    const val FLOOR_Y = SketchRig2027.FLOOR_Y

    /** Bornes humaines des angles propres à la vue (degrés), refusées au-delà. */
    val LIMITS = mapOf(
        "shoulderAbduction" to -40f..185f, "hipAbduction" to -30f..55f,
        "shoulderRotation" to -90f..95f, "hipRotation" to -45f..60f, "trunkSide" to -95f..95f,
        "trunkTwist" to -50f..50f, "forearmTwist" to -90f..90f, "yaw" to -360f..360f,
        "shoulderHorizontal" to -135f..135f, "hipHorizontal" to -60f..60f,
    )

    private fun rad(d: Float) = deg(d)

    /** Angles → posture vue de [view], bassin à l'origine (les appuis la placeront). */
    fun fk(f: FrameSpec, view: FigureView): FrontPose = project(body(f), view)

    /**
     * Angles → corps en 3D, bassin à l'origine. Ordre : tronc penché vers l'avant ([FrameSpec.trunk]), incliné dans le
     * plan de l'image ([FrameSpec.trunkSide]), puis tourné autour de la verticale ([FrameSpec.yaw]) ; thorax courbé
     * ([FrameSpec.lumbar], [FrameSpec.thoracic]) puis tourné sur le bassin ([FrameSpec.trunkTwist]). Chaque os garde sa
     * longueur canonique : seule la projection le raccourcit.
     */
    fun body(f: FrameSpec): Body3 {
        val tilted = Rot.inPlane(rad(f.trunkSide)) * Rot.flex(-rad(f.trunk))
        val body = if (f.yaw != 0f) Rot.twist(rad(f.yaw)) * tilted else tilted
        val up = body * V3(0f, -1f, 0f)
        val left = body * V3(1f, 0f, 0f)
        // Haut du tronc : la colonne courbée penche le thorax vers l'avant (flexion) ou l'arrière, puis il tourne sur le bassin.
        val bent = body * Rot.flex(-rad(f.lumbar + f.thoracic))
        val chest = if (f.trunkTwist != 0f) bent * Rot.twist(rad(f.trunkTwist)) else bent
        val upTop = chest * V3(0f, -1f, 0f)
        val neckRot = chest * Rot.flex(-rad(f.neck))
        val pelvis = V3(0f, 0f, 0f)
        val neckBase = pelvis + up * (Bones.TRUNK * 0.45f) + upTop * (Bones.NECK_BASE.y - Bones.TRUNK * 0.45f)
        val headPivot = neckBase + neckRot * V3(0f, -1f, 0f) * Bones.NECK
        val headUp = neckRot * V3(0f, -1f, 0f)
        val sides = mapOf(Near.NEAR to 1f, Near.FAR to -1f) // gauche du sujet (+x de face), droite (−x)
        val j = mutableMapOf<String, Map<Near, V3>>()
        fun put(k: String, s: Near, v: V3) { j[k] = (j[k] ?: emptyMap()) + (s to v) }
        Near.entries.forEach { s ->
            val sg = sides.getValue(s)
            val l = if (s == Near.NEAR) f.near else (f.far ?: f.near)
            // Bras : rotation sur l'axe, flexion vers l'avant, abduction sur le côté — puis coude fléchi vers l'avant du bras.
            // Abduction horizontale : autour de l'axe du tronc, avant tout le reste (absente : le calcul d'avant).
            val chestH = if (l.shoulderHorizontal != 0f) chest * Rot.twist(sg * rad(l.shoulderHorizontal)) else chest
            val arm = chestH * Rot.inPlane(-sg * rad(l.shoulderAbduction)) * Rot.flex(rad(l.shoulder)) * Rot.twist(sg * rad(l.shoulderRotation))
            val shoulder = pelvis + up * (Bones.TRUNK * 0.45f) + upTop * (Bones.SHOULDER.y - Bones.TRUNK * 0.45f) + (chest * V3(sg, 0f, 0f)) * FrontBody.SHOULDER_HALF
            val elbow = shoulder + arm * V3(0f, 1f, 0f) * Bones.UPPER_ARM
            val hand = arm * Rot.flex(rad(l.elbow))
            val wrist = elbow + hand * V3(0f, 1f, 0f) * Bones.FOREARM
            // Jambe : même ordre ; le genou plie vers l'arrière.
            val bodyH = if (l.hipHorizontal != 0f) body * Rot.twist(sg * rad(l.hipHorizontal)) else body
            val leg = bodyH * Rot.inPlane(-sg * rad(l.hipAbduction)) * Rot.flex(rad(l.hip)) * Rot.twist(sg * rad(l.hipRotation))
            val hip = pelvis + left * (sg * FrontBody.HIP_HALF)
            val knee = hip + leg * V3(0f, 1f, 0f) * Bones.THIGH
            val ankle = knee + (leg * Rot.flex(-rad(l.knee))) * V3(0f, 1f, 0f) * Bones.SHANK
            put("shoulder", s, shoulder); put("elbow", s, elbow); put("wrist", s, wrist)
            put("hip", s, hip); put("knee", s, knee); put("ankle", s, ankle)
            // Repère de la main (prise neutre : le manche part vers l'avant de la main), tourné ensuite par [LimbSpec.forearmTwist].
            put("handX", s, hand * V3(1f, 0f, 0f)); put("handZ", s, hand * V3(0f, 0f, 1f))
        }
        return Body3(pelvis, neckBase, headPivot, headUp, up, left, chest * V3(0f, 0f, 1f), chest * V3(1f, 0f, 0f),
            j.getValue("hip"), j.getValue("knee"), j.getValue("ankle"), j.getValue("shoulder"), j.getValue("elbow"), j.getValue("wrist"),
            j.getValue("handX"), j.getValue("handZ"),
            mapOf(Near.NEAR to f.near.forearmTwist, Near.FAR to (f.far ?: f.near).forearmTwist), f.flatHands,
            turned = f.yaw != 0f || f.trunkTwist != 0f)
    }

    /** La caméra : de face (et de flanc), de dos (miroir et profondeur inversée), de dessus (x, profondeur vers le bas). */
    fun see(v: V3, view: FigureView) = when (view) {
        FigureView.BACK -> V3(-v.x, v.y, -v.z)
        FigureView.TOP -> V3(v.x, v.z, -v.y)
        else -> v
    }

    /** Le corps 3D projeté dans [view] : points de l'image, côtés, profondeurs, face montrée. */
    fun project(b: Body3, view: FigureView): FrontPose {
        val toBack = view == FigureView.BACK
        fun flat(m: Map<Near, V3>) = m.mapValues { see(it.value, view).flat }
        val torsoZ = see(b.pelvis + b.up * 140f, view).z
        fun depth(a: Map<Near, V3>, c: Map<Near, V3>) = a.keys.associateWith { s -> (see(a.getValue(s), view).z + see(c.getValue(s), view).z) / 2 - torsoZ }
        val sides = mapOf(Near.NEAR to 1f, Near.FAR to -1f)
        // Côté de l'image de chaque membre ; corps sur le flanc (hanches l'une au-dessus de l'autre) : celui du sujet vu.
        val hips = flat(b.hip)
        val screen = Near.entries.associateWith { s ->
            val dh = hips.getValue(s).x - see(b.pelvis, view).x
            if (abs(dh) >= 1f) (if (dh > 0f) 1 else -1) else (if (toBack) -1 else 1) * sides.getValue(s).toInt()
        }
        // Face montrée et largeur apparente du tronc : calculées seulement quand le corps pivote ou qu'on le voit de dessus
        // (sinon la vue décide, comme avant : une vue de face d'un buste penché garde ses muscles de face).
        val free = b.turned || view == FigureView.TOP
        val back = if (free) see(b.forward, view).z < 0f else toBack
        val flank = free && abs(see(b.chestLeft, view).z) > 0.7f
        val torsoScale = if (!free) 1f else {
            val l = see(b.chestLeft, view).flat.length; val f = see(b.forward, view).flat.length
            kotlin.math.sqrt(l * l + (0.62f * f) * (0.62f * f)).coerceIn(0.55f, 1f)
        }
        return FrontPose(view, see(b.pelvis, view).flat, see(b.neckBase, view).flat, see(b.headPivot, view).flat, see(b.headUp, view).flat,
            hips, flat(b.knee), flat(b.ankle), flat(b.shoulder), flat(b.elbow), flat(b.wrist), screen,
            depth(b.elbow, b.wrist), depth(b.knee, b.ankle), abs(b.up.y).coerceAtLeast(0.2f), b.flatHands, back, torsoScale, flank)
    }

    /** Les angles de vue hors des limites humaines : refusés, comme de profil. */
    fun limitViolations(spec: AuthoredSpec): List<PoseIssue> = spec.frames.flatMapIndexed { i, f ->
        val sides = listOf("near" to f.near, "far" to (f.far ?: f.near))
        sides.flatMap { (side, l) ->
            listOf("shoulderAbduction" to l.shoulderAbduction, "hipAbduction" to l.hipAbduction, "shoulderRotation" to l.shoulderRotation, "hipRotation" to l.hipRotation,
                "forearmTwist" to l.forearmTwist, "shoulderHorizontal" to l.shoulderHorizontal, "hipHorizontal" to l.hipHorizontal)
                .filter { (k, v) -> v !in LIMITS.getValue(k) }.map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de ${LIMITS.getValue(k)}", true) }
        } + (if (f.trunkSide !in LIMITS.getValue("trunkSide")) listOf(PoseIssue(i, "LIMIT", "trunkSide = ${f.trunkSide}° hors de ${LIMITS.getValue("trunkSide")}", true)) else emptyList()) +
            (if (f.trunkTwist !in LIMITS.getValue("trunkTwist")) listOf(PoseIssue(i, "LIMIT", "trunkTwist = ${f.trunkTwist}° hors de ${LIMITS.getValue("trunkTwist")}", true)) else emptyList())
    }

    /** Ce que la vue de face ne sait pas encore dessiner : refusé, jamais deviné. */
    fun declarationIssues(spec: AuthoredSpec): List<PoseIssue> = buildList {
        val base = FigureView.of(spec.view)
        if (base == null || base == FigureView.PROFILE) add(PoseIssue(-1, "DECLARATION", "vue inconnue : ${spec.view}", true))
        if (spec.props.isNotEmpty() || spec.stance != null || spec.grip != null || spec.wall != null || spec.checks.isNotEmpty())
            add(PoseIssue(-1, "DECLARATION", "accessoire dessiné, appui loupé, prise loupée, mur ou contrôle de profil non pris en charge en vue ${spec.view}", true))
        addAll(FrontKit2027.declarationIssues(spec))
        val supports = spec.supports.map { MachineKit2027.id(it) }.toSet()
        spec.frames.forEachIndexed { i, f ->
            f.view?.let { v -> if (FigureView.of(v).let { it == null || it == FigureView.PROFILE }) add(PoseIssue(i, "DECLARATION", "vue d'image inconnue ou de profil : $v", true)) }
            f.contacts.forEach { c ->
                val part = c.substringBefore('@'); val on = c.substringAfter('@', "")
                if (part !in PARTS) add(PoseIssue(i, "DECLARATION", "appui inconnu en vue ${spec.view} : $c", true))
                if (on.isNotEmpty() && (on !in supports || spec.supports.first { MachineKit2027.id(it) == on }.kind !in FrontKit2027.SURFACES))
                    add(PoseIssue(i, "DECLARATION", "appui sur un support qui ne porte pas le corps : $c", true))
            }
        }
    }

    val PARTS = setOf("near_foot", "far_foot", "near_toes", "far_toes", "near_knee", "far_knee", "near_hand", "far_hand",
        "near_forearm", "far_forearm", "seat", "back", "chest", "head")

    // ------------------------------------------------------------------------------------------
    // Contours (mêmes formes que le dessin)
    // ------------------------------------------------------------------------------------------

    private fun frame(a: Vec, b: Vec, profile: RadiusProfile, side: Int): SegmentFrame {
        val d = b - a
        val len = d.length
        val angle = if (len < 1e-3f) deg(90f) else atan2(d.y, d.x)
        return SegmentFrame(a, angle, len, profile, side)
    }

    fun torso(p: FrontPose) = frame(p.pelvis, p.pelvis + (p.neckBase - p.pelvis) * (Bones.TRUNK / Bones.NECK_BASE.y),
        if (p.torsoScale == 1f) FrontBody.TORSO else FrontBody.torso(p.torsoScale), 1)
    fun thigh(p: FrontPose, s: Near) = frame(p.hip.getValue(s), p.knee.getValue(s), FrontBody.THIGH, p.side.getValue(s))
    fun shank(p: FrontPose, s: Near) = frame(p.knee.getValue(s), p.ankle.getValue(s), FrontBody.SHANK, p.side.getValue(s))
    fun upperArm(p: FrontPose, s: Near) = frame(p.shoulder.getValue(s), p.elbow.getValue(s), FrontBody.UPPER_ARM, p.side.getValue(s))
    fun forearm(p: FrontPose, s: Near) = frame(p.elbow.getValue(s), p.wrist.getValue(s), FrontBody.FOREARM, p.side.getValue(s))
    fun neck(p: FrontPose) = frame(p.neckBase, p.headPivot, FrontBody.NECK, 1)

    private fun along(at: Vec, from: Vec, shape: List<Vec>, side: Int): List<Vec> {
        val d = at - from
        val axis = if (d.length < 1e-3f) Vec(0f, 1f) else d * (1f / d.length)
        val across = axis.rot(deg(-90f) * side)
        return shape.map { at + across * it.x + axis * it.y }
    }
    /**
     * Un pied ou une main au bout d'un segment vu en raccourci (tibia, avant-bras dirigés vers le spectateur) est vu de
     * bout lui aussi : sa longueur suit celle du segment (au moins 35 %), sa largeur ne change pas.
     */
    private fun endOn(shape: List<Vec>, projected: Float, bone: Float): List<Vec> {
        val k = (projected / bone).coerceIn(0.35f, 1f)
        return if (k >= 1f) shape else shape.map { Vec(it.x, it.y * k) }
    }
    fun foot(p: FrontPose, s: Near) = along(p.ankle.getValue(s), p.knee.getValue(s),
        endOn(FrontBody.FOOT, distance(p.knee.getValue(s), p.ankle.getValue(s)), Bones.SHANK), p.side.getValue(s))
    fun hand(p: FrontPose, s: Near) = along(p.wrist.getValue(s), p.elbow.getValue(s),
        endOn(FrontBody.HAND, distance(p.elbow.getValue(s), p.wrist.getValue(s)), Bones.FOREARM), p.side.getValue(s))
    fun head(p: FrontPose) = FrontBody.head(p.headPivot, if (p.headUp.length < 0.2f) Vec(0f, -1f) else p.headUp)

    fun outline(p: FrontPose, part: String): List<Vec> {
        fun side(n: String) = if (n.startsWith("near")) Near.NEAR else Near.FAR
        return when (part) {
            "near_foot", "far_foot", "near_toes", "far_toes" -> foot(p, side(part))
            "near_knee", "far_knee" -> side(part).let { s -> val k = p.knee.getValue(s); (thigh(p, s).outline() + shank(p, s).outline()).filter { (it - k).length < 60f } }
            "near_hand", "far_hand" -> hand(p, side(part))
            "near_forearm", "far_forearm" -> side(part).let { forearm(p, it).outline() + hand(p, it) }
            "seat" -> torso(p).outline().filter { (it - p.pelvis).length < 110f } + Near.entries.flatMap { s -> thigh(p, s).outline().filter { (it - p.hip.getValue(s)).length < 90f } }
            "back", "chest" -> torso(p).outline()
            "head" -> head(p)
            "all" -> torso(p).outline() + head(p) + neck(p).outline() + Near.entries.flatMap { s ->
                thigh(p, s).outline() + shank(p, s).outline() + foot(p, s) + upperArm(p, s).outline() + forearm(p, s).outline() + hand(p, s) }
            else -> error("Appui inconnu : $part")
        }
    }

    // ------------------------------------------------------------------------------------------
    // Hauteurs 3D (placement en vue de dessus et en vues par image)
    // ------------------------------------------------------------------------------------------

    /** Point le plus bas (y du monde, épaisseur comprise) d'un segment cylindrique de rayon [r] entre [a] et [z]. */
    private fun lowCylinder(a: V3, z: V3, r: (Float) -> Float, t0: Float = 0f, t1: Float = 1f): Float {
        val d = z - a; val len = d.length.coerceAtLeast(1e-3f); val dy = d.y / len
        val across = kotlin.math.sqrt((1f - dy * dy).coerceAtLeast(0f))
        return (0..12).maxOf { k -> val t = t0 + (t1 - t0) * k / 12; (a + d * t).y + r(t) * across }
    }

    /** Point le plus bas du tronc : section elliptique (largeur du profil de face, profondeur ≈ 0,62 × largeur). */
    private fun lowTorso(b: Body3, t0: Float, t1: Float): Float {
        val axis = (b.neckBase - b.pelvis) * (Bones.TRUNK / Bones.NECK_BASE.y)
        return (0..16).maxOf { k ->
            val t = t0 + (t1 - t0) * k / 16
            val w = FrontBody.TORSO.front(t); val dpt = 0.62f * w
            (b.pelvis + axis * t).y + kotlin.math.sqrt((w * b.chestLeft.y) * (w * b.chestLeft.y) + (dpt * b.forward.y) * (dpt * b.forward.y))
        }
    }

    /** Point le plus bas, en 3D, d'une partie du corps (mêmes noms que les appuis). */
    fun lowest(b: Body3, part: String): Float {
        fun s(n: String) = if (n.startsWith("far")) Near.FAR else Near.NEAR
        fun avg(p: RadiusProfile) = { t: Float -> (p.front(t) + p.back(t)) / 2 }
        fun foot(x: Near): Float {
            val k = b.knee.getValue(x); val a = b.ankle.getValue(x); val d = (a - k) * (1f / (a - k).length.coerceAtLeast(1e-3f))
            val sole = a + d * Bones.ANKLE_HEIGHT
            return sole.y + 28f * kotlin.math.sqrt((1f - d.y * d.y).coerceAtLeast(0f))
        }
        fun hand(x: Near): Float {
            val e = b.elbow.getValue(x); val w = b.wrist.getValue(x); val d = (w - e) * (1f / (w - e).length.coerceAtLeast(1e-3f))
            return lowCylinder(w, w + d * 60f, { 18f })
        }
        fun head(): Float {
            val u = b.headUp * (1f / b.headUp.length.coerceAtLeast(1e-3f)); val c = b.headPivot + u * 56f
            return c.y + kotlin.math.sqrt((46f * b.chestLeft.y) * (46f * b.chestLeft.y) + (58f * u.y) * (58f * u.y) + (50f * b.forward.y) * (50f * b.forward.y))
        }
        fun thigh(x: Near, t1: Float = 1.05f) = lowCylinder(b.hip.getValue(x), b.knee.getValue(x), avg(FrontBody.THIGH), -0.05f, t1)
        fun shank(x: Near) = lowCylinder(b.knee.getValue(x), b.ankle.getValue(x), avg(FrontBody.SHANK), 0f, 1f)
        fun upper(x: Near) = lowCylinder(b.shoulder.getValue(x), b.elbow.getValue(x), avg(FrontBody.UPPER_ARM), -0.1f, 1f)
        fun fore(x: Near) = lowCylinder(b.elbow.getValue(x), b.wrist.getValue(x), avg(FrontBody.FOREARM), 0f, 1f)
        return when (part) {
            "near_foot", "far_foot", "near_toes", "far_toes" -> foot(s(part))
            "near_knee", "far_knee" -> s(part).let { x -> maxOf(lowCylinder(b.knee.getValue(x), b.knee.getValue(x) + (b.hip.getValue(x) - b.knee.getValue(x)) * 0.15f, { 30f }),
                lowCylinder(b.knee.getValue(x), b.knee.getValue(x) + (b.ankle.getValue(x) - b.knee.getValue(x)) * 0.15f, { 27f })) }
            "near_hand", "far_hand" -> hand(s(part))
            "near_forearm", "far_forearm" -> s(part).let { maxOf(fore(it), hand(it)) }
            "seat" -> maxOf(lowTorso(b, -0.2f, 0.2f), Near.entries.maxOf { thigh(it, 0.35f) })
            "back", "chest" -> lowTorso(b, -0.2f, 1.1f)
            "head" -> head()
            "all" -> maxOf(lowTorso(b, -0.2f, 1.1f), head(), Near.entries.maxOf { x -> maxOf(thigh(x), shank(x), foot(x), upper(x), fore(x), hand(x)) })
            else -> error("Appui inconnu : $part")
        }
    }

    // ------------------------------------------------------------------------------------------
    // Construction : angles → posture posée sur ses appuis
    // ------------------------------------------------------------------------------------------

    fun build(spec: AuthoredSpec): AuthoredFigure {
        val view = FigureView.of(spec.view)
        // Les limites de flexion du profil valent aussi de face ; la cheville d'un pied à plat, déduite de profil, non.
        val issues = (AuthoredPose2027.limitViolations(spec).filterNot { "pied à plat" in it.detailFr } + limitViolations(spec) + declarationIssues(spec)).toMutableList()
        if (view == null || issues.any { it.code == "DECLARATION" }) return AuthoredFigure(spec, emptyList(), issues, null)
        // Les appuis se posent dans une vue où l'image garde la verticale du monde : la vue elle-même, ou la face pour le dessus.
        val placeView = if (view == FigureView.TOP) FigureView.FRONT else view
        val mirror = placeView == FigureView.BACK
        // Vue de dessus, ou vues par image : le corps peut s'allonger dans la profondeur de la face ; ses appuis se
        // calculent alors en 3D, épaisseur comprise. Sinon, sur le contour dessiné de la vue, comme avant (inchangé).
        val solid = view == FigureView.TOP || spec.frames.any { it.view != null }
        val placed = mutableListOf<FrontPose>()
        val bodies = mutableListOf<Body3>()
        val solved = mutableListOf<FrameSpec>()
        spec.frames.forEachIndexed { i, f0 ->
            val contacts = f0.contacts.filter { it.substringBefore('@') in PARTS }
            val prev = placed.lastOrNull()
            val prevBody = bodies.lastOrNull()
            // Hauteur visée par chaque appui : le sol, ou le dessus du support (« seat@bench »).
            fun target(c: String) = c.substringAfter('@', "").takeIf { it.isNotEmpty() }?.let { FLOOR_Y - FrontKit2027.top(spec, it) } ?: FLOOR_Y
            val onSupports = contacts.any { '@' in it }
            // Appuis communs avec l'image précédente ; sur un support (assise, banc), seuls ceux-là ancrent la figure.
            val common = prev?.let { spec.frames[i - 1].contacts.filter { it in contacts } }.orEmpty()
                .let { c -> if (onSupports && c.any { '@' in it }) c.filter { '@' in it } else c }
            fun shift(f: FrameSpec): Pair<Body3, FrontPose> {
                val b = body(f)
                if (solid) {
                    // Placement 3D : hauteurs réelles des parties (épaisseur comprise), ancrage en x et en profondeur.
                    val dy = (if (contacts.isEmpty()) FLOOR_Y - lowest(b, "all") else contacts.minOf { c -> target(c) - lowest(b, c.substringBefore('@')) }) - (f.lift ?: 0f)
                    val d = if (prevBody != null && common.isNotEmpty()) common.map { c -> prevBody.anchor(c) - b.anchor(c) }.let { ds -> V3(ds.map { it.x }.average().toFloat(), 0f, ds.map { it.z }.average().toFloat()) }
                        else V3((prevBody?.pelvis?.x ?: 0f) + f.dx - b.pelvis.x, 0f, (prevBody?.pelvis?.z ?: 0f) - b.pelvis.z)
                    val moved = b.moved(V3(d.x, dy, d.z))
                    return moved to project(moved, placeView)
                }
                val raw = project(b, placeView)
                val dy = if (!onSupports) {
                    // Le plus bas des appuis déclarés touche le sol ; sans appui, le point le plus bas du corps.
                    val lowest = (if (contacts.isEmpty()) outline(raw, "all") else contacts.flatMap { outline(raw, it.substringBefore('@')) }).maxOf { it.y }
                    FLOOR_Y - lowest - (f.lift ?: 0f)
                } else contacts.minOf { c -> target(c) - outline(raw, c.substringBefore('@')).maxOf { it.y } } - (f.lift ?: 0f)
                // L'appui commun avec l'image précédente ne glisse pas ; sinon le bassin reste où il était, décalé de dx.
                // Plusieurs appuis communs (deux pieds) : leur milieu reste en place, un écart symétrique ne déplace pas la figure.
                val dx = if (prev != null && common.isNotEmpty()) {
                    common.map { c -> outline(prev, c.substringBefore('@')).map { it.x }.average() - outline(raw, c.substringBefore('@')).map { it.x }.average() }.average().toFloat()
                } else (prev?.pelvis?.x ?: 0f) + f.dx - raw.pelvis.x
                // En profondeur (visible de dessus), même règle, sur les points d'appui 3D.
                val dz = if (prevBody != null && common.isNotEmpty()) common.map { c -> prevBody.anchor(c).z - b.anchor(c).z }.average().toFloat()
                    else (prevBody?.pelvis?.z ?: 0f) - b.pelvis.z
                return b.moved(V3(if (mirror) -dx else dx, dy, dz)) to raw.shifted(Vec(dx, dy))
            }
            fun gaps(q: Pair<Body3, FrontPose>) = contacts.associateWith { c ->
                target(c) - (if (solid) lowest(q.first, c.substringBefore('@')) else outline(q.second, c.substringBefore('@')).maxOf { it.y }) }
            fun sunk(q: Pair<Body3, FrontPose>) = (if (solid) lowest(q.first, "all") else outline(q.second, "all").maxOf { it.y }) - FLOOR_Y
            fun cost(q: Pair<Body3, FrontPose>) = (gaps(q).values.filter { it > AuthoredPose2027.CONTACT_TOLERANCE }.map { it - AuthoredPose2027.CONTACT_TOLERANCE } +
                gaps(q).values.filter { it < -AuthoredPose2027.PENETRATION_TOLERANCE }.map { -it - AuthoredPose2027.PENETRATION_TOLERANCE } +
                listOf(sunk(q) - AuthoredPose2027.PENETRATION_TOLERANCE).filter { it > 0f }).sumOf { (100f + it * it).toDouble() }.toFloat()
            val f = when {
                // Angles libres (assise multi-appuis, bras qui doivent atteindre le sol) : même outil qu'en profil.
                f0.free.isNotEmpty() -> AuthoredPose2027.solveFree(f0) { c -> cost(shift(c)) }
                // Inclinaison latérale ajustée (± 45°, pas de 0,5°) pour que tous les appuis touchent ensemble (gainage latéral).
                f0.solveTrunk && contacts.size >= 2 -> {
                    val range = LIMITS.getValue("trunkSide")
                    (-90..90).map { k -> (f0.trunkSide + k * 0.5f).coerceIn(range.start, range.endInclusive) }.distinct()
                        .minBy { side -> shift(f0.copy(trunkSide = side)).let { q -> (gaps(q).values.maxOrNull() ?: 0f) + maxOf(0f, sunk(q)) * 2f + abs(side - f0.trunkSide) * 0.01f } }
                        .let { f0.copy(trunkSide = it) }
                }
                else -> f0
            }
            val q = shift(f)
            val (b, p) = q
            gaps(q).forEach { (c, gap) ->
                if (gap > AuthoredPose2027.CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "$c ne touche pas ${if ('@' in c) "son support" else "le sol"} (${gap.toInt()} unités)", true, gap - AuthoredPose2027.CONTACT_TOLERANCE)
                if (gap < -AuthoredPose2027.PENETRATION_TOLERANCE) issues += PoseIssue(i, "PENETRATION", "$c s'enfonce dans son support de ${(-gap).toInt()} unités", true, -gap)
            }
            val deepest = sunk(q)
            if (deepest > AuthoredPose2027.PENETRATION_TOLERANCE) issues += PoseIssue(i, "PENETRATION", "une partie du corps s'enfonce dans le sol de ${deepest.toInt()} unités", true, deepest)
            placed += p; bodies += b; solved += f
        }
        // Chaque image dans sa vue : celle de la planche (le placement, à l'identique) ou celle que l'image déclare.
        val shown = spec.frames.indices.map { i ->
            val v = frameView(spec, i)
            if (v == placeView && view != FigureView.TOP) placed[i] else project(bodies[i], v)
        }
        issues += FrontKit2027.issues(spec, bodies)
        // Les angles ajustés restent dans les limites humaines.
        if (spec.frames.any { it.free.isNotEmpty() }) (AuthoredPose2027.limitViolations(spec.copy(frames = solved)).filterNot { "pied à plat" in it.detailFr } + limitViolations(spec.copy(frames = solved)))
            .filter { v -> issues.none { it.detailFr == v.detailFr } }.forEach { issues += it }
        val n = spec.sequence?.size ?: spec.frames.size
        spec.sequence?.forEach { if (it !in spec.frames.indices) issues += PoseIssue(-1, "SEQUENCE", "étape vers une image absente ($it)", true) }
        if (n == 0) issues += PoseIssue(-1, "EMPTY", "aucune image", true)
        return AuthoredFigure(spec, emptyList(), issues, null, solved = solved, front = shown, bodies = bodies)
    }

    /** La vue d'une image : la sienne, sinon celle de la planche. */
    fun frameView(spec: AuthoredSpec, i: Int): FigureView = spec.frames.getOrNull(i)?.view?.let { FigureView.of(it) } ?: FigureView.of(spec.view) ?: FigureView.FRONT

    // ------------------------------------------------------------------------------------------
    // Dessin
    // ------------------------------------------------------------------------------------------

    /** Le personnage vu de face ou de dos, avec le peintre du profil : membres derrière le tronc, tronc, tête, membres devant. */
    fun paint(painter: FigurePainter, p: FrontPose, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, ops: MutableList<DrawOp>) {
        val back = p.back
        fun leg(s: Near, behind: Boolean) {
            painter.segment(thigh(p, s), if (back) FrontBody.THIGH_BACK else FrontBody.THIGH_FRONT, emphasis, style, behind, ops, open = -0.06f..1.08f)
            painter.skin(Smooth.closed(foot(p, s)), behind, style, ops)
            painter.segment(shank(p, s), if (back) FrontBody.SHANK_BACK else FrontBody.SHANK_FRONT, emphasis, style, behind, ops, open = 0.02f..1.05f)
        }
        fun arm(s: Near, behind: Boolean) {
            painter.segment(upperArm(p, s), if (back) FrontBody.UPPER_ARM_BACK else FrontBody.UPPER_ARM_FRONT, emphasis, style, behind, ops)
            painter.skin(Smooth.closed(hand(p, s)), behind, style, ops)
            painter.segment(forearm(p, s), if (back) FrontBody.FOREARM_BACK else FrontBody.FOREARM_FRONT, emphasis, style, behind, ops, open = 0.02f..1.04f)
        }
        // Un membre nettement derrière le plan du tronc passe dessous ; les autres sont dessinés après lui.
        val behindArms = Near.entries.filter { p.armDepth.getValue(it) < -40f }
        val behindLegs = Near.entries.filter { p.legDepth.getValue(it) < -40f }
        behindArms.forEach { arm(it, true) }
        behindLegs.forEach { leg(it, true) }
        Near.entries.filter { it !in behindLegs }.sortedBy { p.legDepth.getValue(it) }.forEach { leg(it, false) }
        painter.segment(torso(p), when { p.flank -> FrontBody.TORSO_FLANK; back -> FrontBody.TORSO_BACK; else -> FrontBody.TORSO_FRONT }, emphasis, style, false, ops)
        painter.segment(neck(p), if (back) FrontBody.NECK_BACK else FrontBody.NECK_FRONT, emphasis, style, false, ops)
        painter.skin(Smooth.closed(head(p)), false, style, ops)
        Near.entries.filter { it !in behindArms }.sortedBy { p.armDepth.getValue(it) }.forEach { arm(it, false) }
    }

    /**
     * La scène d'une étape : l'image montrée pleine, le départ en fantôme (reprojeté dans la vue de l'étape s'il était
     * dans une autre), sol et tapis (ou, vu de dessus, le tapis sous le corps), matériel ; muscles colorés du catalogue.
     */
    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, figure: AuthoredFigure, nameFr: String, theme: AnatomyTheme,
              step: Int, thumbnail: Boolean): ExerciseScene {
        val spec = figure.spec
        val shown = if (thumbnail) spec.thumb ?: step else step
        val focus = (spec.sequence?.getOrNull(shown) ?: shown).coerceIn(figure.front.indices)
        val ghost = spec.ghosts?.getOrNull(shown)?.coerceIn(figure.front.indices) ?: 0
        val view = frameView(spec, focus)
        // Toutes les images dans la vue de l'étape : la leur si elle est la même, sinon reprojetée depuis le corps 3D.
        val poses = figure.front.indices.map { j -> if (frameView(spec, j) == view || figure.bodies.isEmpty()) figure.front[j] else project(figure.bodies[j], view) }
        val top = view == FigureView.TOP
        val gear = spec.held.isNotEmpty() || spec.supports.isNotEmpty()
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val roles = if (thumbnail) setOf(MuscleRole.PRIMARY) else MuscleRole.entries.toSet()
        val wanted = roles.map { visual.roleOf(it) }.toSet()
        val emphasis = painter.resolve(runCatching { visual.emphasis(spec.id) }.getOrDefault(emptyMap()).filterValues { it.role in wanted })
        // Cadre : le contour réellement dessiné de toutes les images (une étape ne recadre pas la suivante), matériel compris.
        val drawn = poses.flatMap { p ->
            mutableListOf<DrawOp>().also { paint(painter, p, emptyMap(), FigureStyle(fibers = false), it) }.mapNotNull { (it as? DrawOp.FillPath)?.path?.bounds }
        }
        val kit = if (gear) FrontKit2027.extent(spec, figure.bodies, view) else emptyList()
        var l = minOf(drawn.minOf { it.left }, kit.minOfOrNull { it.x } ?: Float.MAX_VALUE) - 40f
        var r = maxOf(drawn.maxOf { it.right }, kit.maxOfOrNull { it.x } ?: -Float.MAX_VALUE) + 40f
        val t = minOf(drawn.minOf { it.top }, kit.minOfOrNull { it.y } ?: Float.MAX_VALUE) - 40f
        val b = if (top) maxOf(drawn.maxOf { it.bottom }, kit.maxOfOrNull { it.y } ?: -Float.MAX_VALUE) + 40f else FLOOR_Y + 60f
        val ops = mutableListOf<DrawOp>()
        val fp = poses[focus]
        val xs = fp.points.map { it.x }

        if (top) {
            // Vu de dessus : le sol est le fond, le tapis est sous le corps.
            ops += DrawOp.FillPath(Smooth.roundRect(Vec((l + r) / 2, (t + b) / 2), r - l - 40f, b - t - 40f, 24f), com.programmesport.anatomy.Fill.Solid(colors.mat), 0.9f)
        } else {
            ops += DrawOp.GroundShadow((xs.min() + xs.max()) / 2, FLOOR_Y + 2f, ((xs.max() - xs.min()) / 2 + 60f).coerceAtMost(330f), 10f, palette.shadow, 0.22f)
            Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
            // Tapis : corps au sol (flanc, couché, à genoux sur les mains) ou décor « mat ».
            val lying = poses.any { abs(it.neckBase.y - it.pelvis.y) < 0.5f * Bones.NECK_BASE.y }
            if (spec.setting == "mat" || lying || view == FigureView.FLANK) Equipment2027.mat(FLOOR_Y, l + 40f, r - 40f, colors, ops)
        }
        if (gear) FrontKit2027.draw(spec, figure.bodies, focus, view, colors, front = false, alpha = 1f, ops = ops)
        if (!thumbnail && focus != ghost) {
            paint(painter, poses[ghost], emptyMap(), FigureStyle(alpha = 0.34f, ghost = true, fibers = false), ops)
        }
        paint(painter, fp, emphasis, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops)
        if (gear) FrontKit2027.draw(spec, figure.bodies, focus, view, colors, front = true, alpha = 1f, ops = ops)
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(spec.id) }.getOrDefault(emptyList())
        val gearFr = if (gear) FrontKit2027.labelsFr(spec) else emptyList()
        val description = "$nameFr, ${view.fr}." + (if (gearFr.isNotEmpty()) " Matériel : ${gearFr.joinToString(", ")}." else "") +
            (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") +
            " Illustration synthétique rédigée en angles articulaires et relue visuellement ; elle n'est pas validée par un professionnel."
        return ExerciseScene(spec.id, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }

    /** Distance entre deux points du plan (utilitaire des tests). */
    fun distance(a: Vec, b: Vec) = hypot(a.x - b.x, a.y - b.y)
}
