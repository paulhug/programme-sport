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
    PROFILE("vue de profil"), FRONT("vue de face"), BACK("vue de dos"), FLANK("vue de face, couché sur le flanc");

    companion object {
        fun of(name: String?): FigureView? = when (name) {
            null, "profile" -> PROFILE
            "front" -> FRONT
            "back" -> BACK
            "flank" -> FLANK
            else -> null
        }
    }
}

/** Vecteur 3D du calcul de pose (x droite, y bas, z vers le spectateur). */
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    /** Projection sur le plan de l'image. */
    val flat get() = Vec(x, y)
}

/** Rotation 3D (matrice 3 × 3, lignes). */
private class Rot(val m: FloatArray) {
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
) {
    fun shifted(d: Vec): FrontPose {
        fun m(x: Map<Near, Vec>) = x.mapValues { it.value + d }
        return copy(pelvis = pelvis + d, neckBase = neckBase + d, headPivot = headPivot + d, hip = m(hip), knee = m(knee), ankle = m(ankle),
            shoulder = m(shoulder), elbow = m(elbow), wrist = m(wrist))
    }
    val points get() = listOf(pelvis, neckBase, headPivot, headPivot + headUp * 112f) + Near.entries.flatMap { s ->
        listOf(hip, knee, ankle, shoulder, elbow, wrist).map { it.getValue(s) } }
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
    )

    private fun rad(d: Float) = deg(d)

    /** Angles → posture vue de [view], bassin à l'origine (les appuis la placeront). */
    fun fk(f: FrameSpec, view: FigureView): FrontPose {
        // Tronc : penché vers l'avant ([FrameSpec.trunk]), puis incliné sur le côté dans le plan de l'image.
        val body = Rot.inPlane(rad(f.trunkSide)) * Rot.flex(-rad(f.trunk))
        val up = body * V3(0f, -1f, 0f)
        val left = body * V3(1f, 0f, 0f)
        // Haut du tronc : la colonne courbée penche le thorax vers l'avant (flexion) ou l'arrière.
        val chest = body * Rot.flex(-rad(f.lumbar + f.thoracic))
        val upTop = chest * V3(0f, -1f, 0f)
        val neckRot = chest * Rot.flex(-rad(f.neck))
        val toBack = view == FigureView.BACK
        fun see(v: V3) = if (toBack) V3(-v.x, v.y, -v.z) else v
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
            val arm = chest * Rot.inPlane(-sg * rad(l.shoulderAbduction)) * Rot.flex(rad(l.shoulder)) * Rot.twist(sg * rad(l.shoulderRotation))
            val shoulder = pelvis + up * (Bones.TRUNK * 0.45f) + upTop * (Bones.SHOULDER.y - Bones.TRUNK * 0.45f) + (chest * V3(sg, 0f, 0f)) * FrontBody.SHOULDER_HALF
            val elbow = shoulder + arm * V3(0f, 1f, 0f) * Bones.UPPER_ARM
            val wrist = elbow + (arm * Rot.flex(rad(l.elbow))) * V3(0f, 1f, 0f) * Bones.FOREARM
            // Jambe : même ordre ; le genou plie vers l'arrière.
            val leg = body * Rot.inPlane(-sg * rad(l.hipAbduction)) * Rot.flex(rad(l.hip)) * Rot.twist(sg * rad(l.hipRotation))
            val hip = pelvis + left * (sg * FrontBody.HIP_HALF)
            val knee = hip + leg * V3(0f, 1f, 0f) * Bones.THIGH
            val ankle = knee + (leg * Rot.flex(-rad(l.knee))) * V3(0f, 1f, 0f) * Bones.SHANK
            put("shoulder", s, shoulder); put("elbow", s, elbow); put("wrist", s, wrist)
            put("hip", s, hip); put("knee", s, knee); put("ankle", s, ankle)
        }
        fun flat(k: String) = j.getValue(k).mapValues { see(it.value).flat }
        val torsoZ = see(pelvis + up * 140f).z
        fun depth(a: String, b: String) = j.getValue(a).keys.associateWith { s -> (see(j.getValue(a).getValue(s)).z + see(j.getValue(b).getValue(s)).z) / 2 - torsoZ }
        // Côté de l'image de chaque membre ; corps sur le flanc (hanches l'une au-dessus de l'autre) : celui du sujet vu.
        val screen = Near.entries.associateWith { s ->
            val dh = flat("hip").getValue(s).x - see(pelvis).x
            if (abs(dh) >= 1f) (if (dh > 0f) 1 else -1) else (if (toBack) -1 else 1) * sides.getValue(s).toInt()
        }
        return FrontPose(view, see(pelvis).flat, see(neckBase).flat, see(headPivot).flat, see(headUp).flat,
            flat("hip"), flat("knee"), flat("ankle"), flat("shoulder"), flat("elbow"), flat("wrist"), screen,
            depth("elbow", "wrist"), depth("knee", "ankle"), abs(up.y).coerceAtLeast(0.2f), f.flatHands)
    }

    /** Les angles de vue hors des limites humaines : refusés, comme de profil. */
    fun limitViolations(spec: AuthoredSpec): List<PoseIssue> = spec.frames.flatMapIndexed { i, f ->
        val sides = listOf("near" to f.near, "far" to (f.far ?: f.near))
        sides.flatMap { (side, l) ->
            listOf("shoulderAbduction" to l.shoulderAbduction, "hipAbduction" to l.hipAbduction, "shoulderRotation" to l.shoulderRotation, "hipRotation" to l.hipRotation)
                .filter { (k, v) -> v !in LIMITS.getValue(k) }.map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de ${LIMITS.getValue(k)}", true) }
        } + (if (f.trunkSide !in LIMITS.getValue("trunkSide")) listOf(PoseIssue(i, "LIMIT", "trunkSide = ${f.trunkSide}° hors de ${LIMITS.getValue("trunkSide")}", true)) else emptyList())
    }

    /** Ce que la vue de face ne sait pas encore dessiner : refusé, jamais deviné. */
    fun declarationIssues(spec: AuthoredSpec): List<PoseIssue> = buildList {
        if (FigureView.of(spec.view) == null) add(PoseIssue(-1, "DECLARATION", "vue inconnue : ${spec.view}", true))
        if (spec.held.isNotEmpty() || spec.supports.isNotEmpty() || spec.props.isNotEmpty() || spec.stance != null || spec.grip != null || spec.wall != null)
            add(PoseIssue(-1, "DECLARATION", "matériel, appui loupé ou mur non pris en charge en vue ${spec.view} (vue de face : sol et tapis)", true))
        spec.frames.forEachIndexed { i, f ->
            f.contacts.filterNot { it in PARTS }.forEach { add(PoseIssue(i, "DECLARATION", "appui inconnu en vue ${spec.view} : $it", true)) }
            if (f.free.isNotEmpty()) add(PoseIssue(i, "DECLARATION", "angles libres non pris en charge en vue ${spec.view}", true))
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

    fun torso(p: FrontPose) = frame(p.pelvis, p.pelvis + (p.neckBase - p.pelvis) * (Bones.TRUNK / Bones.NECK_BASE.y), FrontBody.TORSO, 1)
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
    // Construction : angles → posture posée sur ses appuis
    // ------------------------------------------------------------------------------------------

    fun build(spec: AuthoredSpec): AuthoredFigure {
        val view = FigureView.of(spec.view)
        // Les limites de flexion du profil valent aussi de face ; la cheville d'un pied à plat, déduite de profil, non.
        val issues = (AuthoredPose2027.limitViolations(spec).filterNot { "pied à plat" in it.detailFr } + limitViolations(spec) + declarationIssues(spec)).toMutableList()
        if (view == null || issues.any { it.code == "DECLARATION" }) return AuthoredFigure(spec, emptyList(), issues, null)
        val placed = mutableListOf<FrontPose>()
        val solved = mutableListOf<FrameSpec>()
        spec.frames.forEachIndexed { i, f0 ->
            val contacts = f0.contacts.filter { it in PARTS }
            val prev = placed.lastOrNull()
            fun place(f: FrameSpec): FrontPose {
                val raw = fk(f, view)
                // Le plus bas des appuis déclarés touche le sol ; sans appui, le point le plus bas du corps.
                val lowest = (if (contacts.isEmpty()) outline(raw, "all") else contacts.flatMap { outline(raw, it) }).maxOf { it.y }
                val dy = FLOOR_Y - lowest - (f.lift ?: 0f)
                // L'appui commun avec l'image précédente ne glisse pas ; sinon le bassin reste où il était, décalé de dx.
                val common = prev?.let { spec.frames[i - 1].contacts.filter { it in contacts } }.orEmpty()
                // Plusieurs appuis communs (deux pieds) : leur milieu reste en place, un écart symétrique ne déplace pas la figure.
                val dx = if (prev != null && common.isNotEmpty()) {
                    common.map { c -> outline(prev, c).map { it.x }.average() - outline(raw, c).map { it.x }.average() }.average().toFloat()
                } else (prev?.pelvis?.x ?: 0f) + f.dx - raw.pelvis.x
                return raw.shifted(Vec(dx, dy))
            }
            fun gaps(p: FrontPose) = contacts.associateWith { c -> FLOOR_Y - outline(p, c).maxOf { it.y } }
            fun sunk(p: FrontPose) = outline(p, "all").maxOf { it.y } - FLOOR_Y
            // Inclinaison latérale ajustée (± 45°, pas de 0,5°) pour que tous les appuis touchent ensemble (gainage latéral).
            val f = if (f0.solveTrunk && contacts.size >= 2) {
                val range = LIMITS.getValue("trunkSide")
                (-90..90).map { k -> (f0.trunkSide + k * 0.5f).coerceIn(range.start, range.endInclusive) }.distinct()
                    .minBy { side -> place(f0.copy(trunkSide = side)).let { p -> (gaps(p).values.maxOrNull() ?: 0f) + maxOf(0f, sunk(p)) * 2f + abs(side - f0.trunkSide) * 0.01f } }
                    .let { f0.copy(trunkSide = it) }
            } else f0
            val p = place(f)
            gaps(p).forEach { (c, gap) ->
                if (gap > AuthoredPose2027.CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "$c ne touche pas le sol (${gap.toInt()} unités)", true, gap - AuthoredPose2027.CONTACT_TOLERANCE)
            }
            val deepest = sunk(p)
            if (deepest > AuthoredPose2027.PENETRATION_TOLERANCE) issues += PoseIssue(i, "PENETRATION", "une partie du corps s'enfonce dans le sol de ${deepest.toInt()} unités", true, deepest)
            placed += p; solved += f
        }
        val n = spec.sequence?.size ?: spec.frames.size
        spec.sequence?.forEach { if (it !in spec.frames.indices) issues += PoseIssue(-1, "SEQUENCE", "étape vers une image absente ($it)", true) }
        if (n == 0) issues += PoseIssue(-1, "EMPTY", "aucune image", true)
        return AuthoredFigure(spec, emptyList(), issues, null, solved = solved, front = placed)
    }

    // ------------------------------------------------------------------------------------------
    // Dessin
    // ------------------------------------------------------------------------------------------

    /** Le personnage vu de face ou de dos, avec le peintre du profil : membres derrière le tronc, tronc, tête, membres devant. */
    fun paint(painter: FigurePainter, p: FrontPose, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, ops: MutableList<DrawOp>) {
        val back = p.view == FigureView.BACK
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
        painter.segment(torso(p), if (back) FrontBody.TORSO_BACK else FrontBody.TORSO_FRONT, emphasis, style, false, ops)
        painter.segment(neck(p), if (back) FrontBody.NECK_BACK else FrontBody.NECK_FRONT, emphasis, style, false, ops)
        painter.skin(Smooth.closed(head(p)), false, style, ops)
        Near.entries.filter { it !in behindArms }.sortedBy { p.armDepth.getValue(it) }.forEach { arm(it, false) }
    }

    /** La scène d'une étape : l'image montrée pleine, le départ en fantôme, sol et tapis ; muscles colorés du catalogue. */
    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, figure: AuthoredFigure, nameFr: String, theme: AnatomyTheme,
              step: Int, thumbnail: Boolean): ExerciseScene {
        val poses = figure.front
        val spec = figure.spec
        val view = FigureView.of(spec.view) ?: FigureView.FRONT
        val shown = if (thumbnail) spec.thumb ?: step else step
        val focus = (spec.sequence?.getOrNull(shown) ?: shown).coerceIn(poses.indices)
        val ghost = spec.ghosts?.getOrNull(shown)?.coerceIn(poses.indices) ?: 0
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val roles = if (thumbnail) setOf(MuscleRole.PRIMARY) else MuscleRole.entries.toSet()
        val wanted = roles.map { visual.roleOf(it) }.toSet()
        val emphasis = painter.resolve(runCatching { visual.emphasis(spec.id) }.getOrDefault(emptyMap()).filterValues { it.role in wanted })
        // Cadre : le contour réellement dessiné de toutes les images (une étape ne recadre pas la suivante).
        val drawn = poses.flatMap { p ->
            mutableListOf<DrawOp>().also { paint(painter, p, emptyMap(), FigureStyle(fibers = false), it) }.mapNotNull { (it as? DrawOp.FillPath)?.path?.bounds }
        }
        var l = drawn.minOf { it.left } - 40f; var r = drawn.maxOf { it.right } + 40f
        val t = drawn.minOf { it.top } - 40f; val b = FLOOR_Y + 60f
        val ops = mutableListOf<DrawOp>()
        val fp = poses[focus]
        val xs = fp.points.map { it.x }

        ops += DrawOp.GroundShadow((xs.min() + xs.max()) / 2, FLOOR_Y + 2f, ((xs.max() - xs.min()) / 2 + 60f).coerceAtMost(330f), 10f, palette.shadow, 0.22f)
        Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
        // Tapis : corps au sol (flanc, couché, à genoux sur les mains) ou décor « mat ».
        val lying = poses.any { abs(it.neckBase.y - it.pelvis.y) < 0.5f * Bones.NECK_BASE.y }
        if (spec.setting == "mat" || lying || view == FigureView.FLANK) Equipment2027.mat(FLOOR_Y, l + 40f, r - 40f, colors, ops)
        if (!thumbnail && focus != ghost) {
            paint(painter, poses[ghost], emptyMap(), FigureStyle(alpha = 0.34f, ghost = true, fibers = false), ops)
        }
        paint(painter, fp, emphasis, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops)
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(spec.id) }.getOrDefault(emptyList())
        val description = "$nameFr, ${view.fr}." + (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") +
            " Illustration synthétique rédigée en angles articulaires et relue visuellement ; elle n'est pas validée par un professionnel."
        return ExerciseScene(spec.id, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }

    /** Distance entre deux points du plan (utilitaire des tests). */
    fun distance(a: Vec, b: Vec) = hypot(a.x - b.x, a.y - b.y)
}
