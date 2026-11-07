package com.programmesport.visual.rig3d

import com.programmesport.visual.Bones
import com.programmesport.visual.ProfileBody
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Les muscles au travail sur les volumes du gréement (EXERCISE-VISUALS-2027 §12.9) : chaque muscle des
 * guides devient une **zone** posée sur la face anatomique de son segment (avant de la cuisse, arrière du
 * bras…). La face se déduit des articulations elles-mêmes — l'avant-bras se replie côté biceps, la jambe
 * côté ischio-jambiers — si bien qu'elle suit toute posture et toute faute. Une zone n'est visible que si
 * sa face regarde la caméra : on tourne autour, le triceps apparaît de dos et disparaît de face.
 *
 * Ce sont des **zones**, pas des contours anatomiques : leur place est celle d'un manuel d'anatomie de
 * surface, à l'échelle du mannequin ; les contours fins restent sur la figure de profil.
 */
object MuscleZones3D {
    enum class Segment { UPPER_ARM, FOREARM, THIGH, SHANK, TRUNK, SHOULDER }
    enum class Face { ANTERIOR, POSTERIOR, LATERAL, MEDIAL }

    /**
     * Une zone : sur [segment], du côté [face], de [t0] à [t1] le long du segment (0 = articulation proche du
     * tronc ; tronc : 0 = bassin, 1 = base du cou), de largeur [width] (fraction du rayon local) ; au tronc,
     * [offset] décale à droite et à gauche (fraction de la demi-largeur, symétrique).
     */
    data class Zone(val segment: Segment, val face: Face, val t0: Float, val t1: Float, val width: Float, val offset: Float = 0f)

    /** Les 26 muscles des cinq guides. */
    val ZONES: Map<String, List<Zone>> = mapOf(
        "muscle:quadriceps" to listOf(Zone(Segment.THIGH, Face.ANTERIOR, .14f, .86f, .78f)),
        "muscle:hamstrings" to listOf(Zone(Segment.THIGH, Face.POSTERIOR, .2f, .88f, .7f)),
        "muscle:adductors" to listOf(Zone(Segment.THIGH, Face.MEDIAL, .06f, .52f, .62f)),
        "muscle:soleus" to listOf(Zone(Segment.SHANK, Face.POSTERIOR, .22f, .7f, .72f)),
        "muscle:biceps_brachii" to listOf(Zone(Segment.UPPER_ARM, Face.ANTERIOR, .28f, .86f, .66f)),
        "muscle:brachialis" to listOf(Zone(Segment.UPPER_ARM, Face.LATERAL, .55f, .9f, .5f)),
        "muscle:triceps_brachii" to listOf(Zone(Segment.UPPER_ARM, Face.POSTERIOR, .14f, .86f, .72f)),
        "muscle:brachioradialis" to listOf(Zone(Segment.FOREARM, Face.LATERAL, .02f, .48f, .58f)),
        "muscle:forearm_flexors" to listOf(Zone(Segment.FOREARM, Face.ANTERIOR, .1f, .62f, .66f)),
        "muscle:deltoid_anterior" to listOf(Zone(Segment.SHOULDER, Face.ANTERIOR, 0f, .3f, .7f)),
        "muscle:deltoid_posterior" to listOf(Zone(Segment.SHOULDER, Face.POSTERIOR, 0f, .3f, .7f)),
        "muscle:pectoralis_major_sternal" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, .62f, .8f, .34f, .42f)),
        "muscle:pectoralis_major_clavicular" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, .83f, .91f, .26f, .46f)),
        "muscle:serratus_anterior" to listOf(Zone(Segment.TRUNK, Face.LATERAL, .58f, .74f, .22f)),
        "muscle:rectus_abdominis" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, .16f, .56f, .2f, .14f)),
        "muscle:transversus_abdominis" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, .14f, .36f, .18f, .5f)),
        "muscle:external_oblique" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, .3f, .56f, .2f, .74f)),
        "muscle:erector_spinae" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .12f, .62f, .16f, .2f)),
        "muscle:latissimus_dorsi" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .44f, .76f, .3f, .68f)),
        "muscle:teres_major" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .76f, .84f, .2f, .82f)),
        "muscle:rhomboids" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .74f, .88f, .2f, .3f)),
        "muscle:trapezius_upper" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .93f, 1f, .24f, .4f)),
        "muscle:trapezius_middle" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .82f, .92f, .22f, .32f)),
        "muscle:trapezius_lower" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .6f, .78f, .16f, .14f)),
        "muscle:rotator_cuff" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .8f, .9f, .2f, .64f)),
        "muscle:gluteus_maximus" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, -.14f, .1f, .34f, .46f)),
        // L-CL-47 : zones manquantes pour guides proposés (farmer, dynamiques, hanging_knee).
        "muscle:gluteus_medius" to listOf(Zone(Segment.TRUNK, Face.LATERAL, -.08f, .08f, .28f, .62f)),
        "muscle:quadratus_lumborum" to listOf(Zone(Segment.TRUNK, Face.POSTERIOR, .08f, .28f, .18f, .55f)),
        "muscle:hand_intrinsics" to listOf(Zone(Segment.FOREARM, Face.ANTERIOR, .72f, .98f, .55f)),
        "muscle:gastrocnemius" to listOf(Zone(Segment.SHANK, Face.POSTERIOR, .05f, .55f, .78f)),
        "muscle:iliopsoas" to listOf(Zone(Segment.TRUNK, Face.ANTERIOR, -.05f, .18f, .22f, .35f)),
        "muscle:rectus_femoris" to listOf(Zone(Segment.THIGH, Face.ANTERIOR, .1f, .7f, .55f)),
    ).let { zones ->
        // Projection schématique commune des obliques ; l'identité et le nom restent ceux du catalogue.
        zones + ("muscle:internal_oblique" to zones.getValue("muscle:external_oblique"))
    }

    /**
     * Une zone posée : un fuseau de [a] à [b] (sur la surface), de rayon [radius], dont la surface regarde
     * vers [normal]. [side] : côté du corps (`null` pour une zone axiale du tronc).
     */
    data class Patch(val structure: String, val side: Side?, val a: Vec3, val b: Vec3, val radius: Float, val normal: Vec3) {
        val center get() = (a + b) * 0.5f
    }

    /** Rayons des volumes de [Figure3D] (proche / loin) : les zones s'y posent. */
    private val LIMB = mapOf(Segment.UPPER_ARM to (30f to 19f), Segment.FOREARM to (20f to 12f), Segment.THIGH to (44f to 28f), Segment.SHANK to (29f to 14f))
    /** Demi-largeurs du tronc (sections de [Figure3D]). */
    private val WIDTH = listOf(-0.15f to 84f, 0f to 98f, 0.2f to 92f, 0.42f to 80f, 0.6f to 92f, 0.78f to 100f, 0.92f to 98f, 1.03f to 70f)

    private fun halfWidth(t: Float): Float {
        val i = WIDTH.indexOfLast { it.first <= t }.coerceIn(0, WIDTH.size - 2)
        val (t0, w0) = WIDTH[i]; val (t1, w1) = WIDTH[i + 1]
        return w0 + (w1 - w0) * ((t - t0) / (t1 - t0)).coerceIn(0f, 1f)
    }

    /** Partie de [v] perpendiculaire à [axis], normalisée ; `null` si presque nulle. */
    private fun perp(v: Vec3, axis: Vec3): Vec3? = inPlane(v, axis).takeIf { it.length > 1e-3f * maxOf(1f, v.length) }?.normalized()

    /** Direction « avant » d'un segment de membre, déduite de son articulation (repli), sinon du buste. */
    private fun anterior(p: Pose3D, s: Side, seg: Segment): Vec3 {
        val l = p.leg(s); val arm = p.arm(s)
        fun fold(axis: Vec3, toward: Vec3, sign: Float): Vec3? {
            val bend = 1f - abs((toward.normalized() dot axis.normalized()))
            return if (bend < 0.015f) null else perp(toward, axis.normalized())?.times(sign)
        }
        val (axis, folded) = when (seg) {
            // Le coude se plie vers l'avant : l'avant-bras indique l'avant du bras, et le bras l'avant de l'avant-bras.
            Segment.UPPER_ARM -> (arm.elbow - arm.shoulder) to fold(arm.elbow - arm.shoulder, arm.wrist - arm.elbow, 1f)
            Segment.FOREARM -> (arm.wrist - arm.elbow) to fold(arm.wrist - arm.elbow, arm.shoulder - arm.elbow, 1f)
            // Le genou se plie vers l'arrière : la jambe indique l'arrière de la cuisse, la cuisse l'arrière de la jambe.
            Segment.THIGH -> (l.knee - l.hip) to fold(l.knee - l.hip, l.ankle - l.knee, -1f)
            Segment.SHANK -> (l.ankle - l.knee) to fold(l.ankle - l.knee, l.hip - l.knee, -1f)
            Segment.SHOULDER, Segment.TRUNK -> (arm.elbow - arm.shoulder) to null
        }
        // Membre tendu : l'avant du buste, ou à défaut la direction de la tête (bras tendus vers le plafond).
        return folded ?: perp(p.front, axis.normalized())?.takeIf { inPlane(p.front, axis.normalized()).length > .3f }
            ?: perp(p.axis, axis.normalized()) ?: p.front
    }

    private fun limb(p: Pose3D, s: Side, z: Zone, structure: String): Patch {
        val arm = p.arm(s); val l = p.leg(s)
        val (from, to) = when (z.segment) {
            Segment.UPPER_ARM -> arm.shoulder to arm.elbow
            Segment.FOREARM -> arm.elbow to arm.wrist
            Segment.THIGH -> l.hip to l.knee
            Segment.SHANK -> l.knee to l.ankle
            else -> arm.shoulder to arm.elbow
        }
        val axis = (to - from).normalized()
        val front = anterior(p, s, z.segment)
        val out = perp(p.right * s.sign.toFloat(), axis) ?: p.right * s.sign.toFloat()
        val n = when (z.face) {
            Face.ANTERIOR -> front; Face.POSTERIOR -> front * -1f
            Face.LATERAL -> out; Face.MEDIAL -> out * -1f
        }
        if (z.segment == Segment.SHOULDER) {
            // Deltoïde : sur la boule de l'épaule, vers l'avant ou l'arrière du buste, en descendant un peu le long du bras.
            val dir = if (z.face == Face.ANTERIOR) p.front else p.front * -1f
            val a = arm.shoulder + dir * 16f
            return Patch(structure, s, a, a + axis * (Bones.UPPER_ARM * z.t1), 31f * z.width, dir)
        }
        val (r0, r1) = LIMB.getValue(z.segment)
        // Un ventre musculaire : presque la largeur visible du membre, posé sur sa face (pas un trait).
        val r = (r0 + (r1 - r0) * ((z.t0 + z.t1) / 2)) * z.width
        fun at(t: Float) = from + (to - from) * t + n * ((r0 + (r1 - r0) * t) * 0.5f)
        // Les extrémités du fuseau rentrent d'un rayon : la zone finit en ogive dans ses bornes.
        val inset = minOf(r, (z.t1 - z.t0) * (to - from).length * 0.35f) / (to - from).length
        return Patch(structure, s, at(z.t0 + inset), at(z.t1 - inset), r, n)
    }

    private fun trunk(p: Pose3D, side: Side?, z: Zone, structure: String): Patch {
        // Section elliptique du tronc (comme le volume) : avant et arrière du profil, demi-largeur des sections.
        fun point(t: Float): Pair<Vec3, Vec3> {
            val c = p.pelvis + p.axis * (t * Bones.TRUNK)
            val f = ProfileBody.TORSO.front(t); val b = ProfileBody.TORSO.back(t)
            val mid = c + p.front * ((f - b) / 2); val depth = (f + b) / 2; val half = halfWidth(t)
            val u = if (z.face == Face.LATERAL) 1f else z.offset.coerceIn(0f, .95f)
            val lat = (side?.sign?.toFloat() ?: 0f) * u
            val fwd = sqrt((1f - lat * lat).coerceAtLeast(0f)) * if (z.face == Face.POSTERIOR) -1f else 1f
            val pt = mid + p.front * (fwd * depth * 0.96f) + p.right * (lat * half * 0.96f)
            val n = (p.front * (fwd / depth) + p.right * (lat / half)).normalized()
            return pt to n
        }
        val r = halfWidth((z.t0 + z.t1) / 2) * z.width
        val inset = minOf(r, (z.t1 - z.t0) * Bones.TRUNK * 0.35f) / Bones.TRUNK
        val (a, na) = point(z.t0 + inset); val (b, nb) = point(z.t1 - inset)
        return Patch(structure, side, a, b, r, (na + nb).normalized())
    }

    /** Les zones des muscles [structures] posées sur [p] ; un muscle pair a une zone de chaque côté. */
    fun patches(p: Pose3D, structures: Collection<String>): List<Patch> = structures.flatMap { id ->
        ZONES[id].orEmpty().flatMap { z ->
            when {
                z.segment == Segment.TRUNK && z.offset == 0f && z.face != Face.LATERAL -> listOf(trunk(p, null, z, id))
                z.segment == Segment.TRUNK -> Side.entries.map { s -> trunk(p, s, z, id) }
                else -> Side.entries.map { s -> limb(p, s, z, id) }
            }
        }
    }
}

/** Un muscle au travail, tel que la 3D le présente : nom, rôle dans ce mouvement, mots du guide, vue où il se voit. */
data class Muscle3(
    val structure: String,
    val nameFr: String,
    val role: com.programmesport.anatomy.MuscleRole,
    val roleFr: String,
    /** Ce que le guide dit de son rôle dans ce mouvement. */
    val guideFr: String?,
    /** La vue nommée où sa zone regarde le plus la caméra. */
    val bestView: NamedView,
)

object Muscles3D {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<Muscle3>>()
    // Taxonomie et rôles seulement : pas la géométrie de la carte corporelle (ressource lourde, inutile ici).
    private val taxonomy by lazy { com.programmesport.anatomy.AnatomyTaxonomy(com.programmesport.anatomy.AnatomyCatalogV2.structures) }
    private val catalog by lazy { com.programmesport.anatomy.ExerciseAnatomyCatalog(taxonomy, com.programmesport.anatomy.ExerciseAnatomyCatalogV2.entries) }

    /** Rôles du catalogue d'anatomie (ceux que colore aussi la figure de profil), seulement pour les muscles qui ont une zone. */
    fun roles(exerciseId: String): Map<String, com.programmesport.anatomy.MuscleRole> =
        catalog[exerciseId]?.muscles.orEmpty()
            .mapKeys { it.key.value }.filterKeys { it in MuscleZones3D.ZONES }

    /** Combien la zone d'un muscle regarde la caméra dans une vue (somme sur ses côtés, 0 si elle s'en détourne). */
    fun facing(p: Pose3D, structure: String, view: View3D): Float =
        MuscleZones3D.patches(p, listOf(structure)).sumOf { maxOf(0f, it.normal dot view.toCamera).toDouble() }.toFloat()

    /** Les muscles au travail, principaux d'abord ; la meilleure vue est cherchée à [phase]. */
    fun of(m: Motion3D, phase: Float = 1f): List<Muscle3> = cache.getOrPut("${m.exerciseId}@$phase") {
        val guide = runCatching { com.programmesport.visual.guide.Guides.of(m.exerciseId) }.getOrNull()
        val p = m.frame(phase).pose
        roles(m.exerciseId).entries.sortedWith(compareBy({ it.value.ordinal }, { guide?.muscleRolesFr?.keys?.indexOf(it.key)?.takeIf { i -> i >= 0 } ?: 99 }))
            .map { (id, role) ->
                val name = runCatching { taxonomy[com.programmesport.anatomy.StructureId(id)].let { it.commonFr ?: it.labelFr } }.getOrDefault(id)
                Muscle3(id, name, role, when (role) {
                    com.programmesport.anatomy.MuscleRole.PRIMARY -> "Muscle principal"
                    com.programmesport.anatomy.MuscleRole.SECONDARY -> "Muscle secondaire"
                    com.programmesport.anatomy.MuscleRole.STABILIZER -> "Stabilisateur"
                }, guide?.muscleRolesFr?.get(id), NamedView.entries.maxBy { facing(p, id, it.view) })
            }
    }
}
