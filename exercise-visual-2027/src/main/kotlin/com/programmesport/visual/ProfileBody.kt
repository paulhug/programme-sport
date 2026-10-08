package com.programmesport.visual

import com.programmesport.anatomy.VectorPath

/**
 * Corps de profil : profils de rayons et muscles (bandes) de chaque segment, côté latéral visible.
 * Création originale, d'après les proportions de l'atlas 2027 (profondeur du thorax ≈ 25 cm,
 * taille ≈ 19 cm, fessiers ≈ 21 cm, cuisse ≈ 16 cm, mollet ≈ 11 cm pour 1,80 m).
 * Les identifiants sont ceux de la taxonomie ANATOMY-V2 (`muscle:…`, `tissue:…`).
 */
object ProfileBody {
    val TORSO = RadiusProfile(listOf(
        Triple(-0.17f, 8f, 40f), Triple(-0.08f, 30f, 64f), Triple(0f, 40f, 70f), Triple(0.12f, 50f, 64f),
        Triple(0.22f, 54f, 52f), Triple(0.35f, 54f, 44f), Triple(0.48f, 58f, 46f), Triple(0.62f, 70f, 55f),
        Triple(0.75f, 77f, 60f), Triple(0.86f, 72f, 61f), Triple(0.95f, 56f, 55f), Triple(1.03f, 34f, 44f), Triple(1.1f, 20f, 27f),
    ))
    val THIGH = RadiusProfile(listOf(
        Triple(-0.12f, 30f, 26f), Triple(0f, 40f, 44f), Triple(0.2f, 44f, 42f), Triple(0.45f, 43f, 37f),
        Triple(0.7f, 37f, 31f), Triple(0.88f, 30f, 26f), Triple(1f, 27f, 24f), Triple(1.1f, 22f, 21f),
    ))
    val SHANK = RadiusProfile(listOf(
        Triple(-0.08f, 23f, 24f), Triple(0f, 23f, 28f), Triple(0.15f, 20f, 36f), Triple(0.3f, 19f, 38f),
        Triple(0.45f, 18f, 32f), Triple(0.62f, 16f, 23f), Triple(0.8f, 14f, 16f), Triple(0.95f, 13f, 13f), Triple(1.05f, 12f, 13f),
    ))
    val UPPER_ARM = RadiusProfile(listOf(
        Triple(-0.15f, 22f, 22f), Triple(-0.05f, 30f, 30f), Triple(0.15f, 31f, 29f), Triple(0.32f, 27f, 27f),
        Triple(0.55f, 28f, 25f), Triple(0.78f, 24f, 22f), Triple(0.94f, 19f, 19f), Triple(1f, 17f, 18f), Triple(1.07f, 15f, 16f),
    ))
    val FOREARM = RadiusProfile(listOf(
        Triple(-0.06f, 16f, 17f), Triple(0.15f, 22f, 19f), Triple(0.35f, 20f, 17f), Triple(0.6f, 16f, 13f),
        Triple(0.85f, 12f, 10f), Triple(1f, 11f, 10f), Triple(1.05f, 11f, 10f),
    ))
    val NECK = RadiusProfile(listOf(Triple(-0.1f, 24f, 30f), Triple(0.2f, 20f, 22f), Triple(0.8f, 19f, 21f), Triple(1.15f, 21f, 24f)))

    private fun b(id: String, t0: Float, t1: Float, lo: Float, hi: Float, f: Int = 5, taper: Float = 0.25f, tendon: Boolean = false) =
        Band.of(id, t0, t1, lo, hi, f, taper, tendon)

    /** Muscles du tronc vus de côté (u : -1 dos, +1 ventre). Ordre = ordre de dessin. */
    val TORSO_BANDS = listOf(
        b("muscle:gluteus_maximus", -0.17f, 0.2f, -1f, -0.3f, 7, 0.55f),
        b("muscle:gluteus_medius", 0.06f, 0.27f, -0.62f, 0.05f, 5, 0.5f),
        b("muscle:erector_spinae", 0.14f, 0.52f, -1f, -0.66f, 3, 0.6f),
        Band("muscle:external_oblique", 0.2f, 0.6f, listOf(0.2f to -0.25f, 0.3f to -0.62f, 0.6f to -0.2f), listOf(0.2f to 0.55f, 0.35f to 0.74f, 0.6f to 0.62f), 7),
        b("muscle:rectus_abdominis", 0.14f, 0.64f, 0.74f, 1f, 3, 0.7f),
        Band("muscle:latissimus_dorsi", 0.42f, 0.88f, listOf(0.42f to -0.66f, 0.6f to -1f, 0.88f to -0.8f), listOf(0.42f to -0.4f, 0.62f to 0.12f, 0.8f to 0.25f, 0.88f to -0.1f), 8),
        Band("muscle:serratus_anterior", 0.55f, 0.76f, listOf(0.55f to 0.12f, 0.76f to 0.25f), listOf(0.55f to 0.62f, 0.7f to 0.72f, 0.76f to 0.55f), 6),
        Band("muscle:pectoralis_major_sternal", 0.64f, 0.92f, listOf(0.64f to 0.66f, 0.72f to 0.45f, 0.92f to 0.4f), listOf(0.64f to 1f, 0.9f to 1f, 0.92f to 0.8f), 7),
        Band("muscle:pectoralis_major_clavicular", 0.88f, 1.03f, listOf(0.88f to 0.4f, 1.03f to 0.3f), listOf(0.88f to 0.85f, 1.0f to 1f, 1.03f to 0.8f), 4),
        Band("muscle:trapezius_middle", 0.78f, 0.98f, listOf(0.78f to -0.95f, 0.98f to -1f), listOf(0.78f to -0.62f, 0.98f to -0.3f), 4),
        Band("muscle:trapezius_upper", 0.95f, 1.1f, listOf(0.95f to -1f, 1.1f to -1f), listOf(0.95f to -0.3f, 1.1f to 0.1f), 5),
    )

    val THIGH_BANDS = listOf(
        Band("muscle:biceps_femoris", 0.02f, 0.97f, listOf(0.02f to -0.7f, 0.15f to -1f, 0.85f to -1f, 0.97f to -0.4f), listOf(0.02f to -0.2f, 0.5f to -0.3f, 0.97f to -0.05f), 6),
        Band("muscle:vastus_lateralis", 0.06f, 1.0f, listOf(0.06f to -0.2f, 0.5f to -0.3f, 1.0f to -0.05f), listOf(0.06f to 0.4f, 0.6f to 0.45f, 1.0f to 0.35f), 8),
        Band("muscle:rectus_femoris", 0.02f, 0.97f, listOf(0.02f to 0.62f, 0.25f to 0.4f, 0.75f to 0.45f, 0.97f to 0.6f), listOf(0.02f to 0.9f, 0.3f to 1f, 0.95f to 1f, 0.97f to 0.85f), 6),
        b("muscle:tensor_fasciae_latae", -0.12f, 0.24f, 0.05f, 0.6f, 4, 0.5f),
    )

    val SHANK_BANDS = listOf(
        Band("muscle:soleus", 0.32f, 0.86f, listOf(0.32f to -0.9f, 0.6f to -0.95f, 0.86f to -0.6f), listOf(0.32f to 0.05f, 0.86f to -0.1f), 5),
        Band("muscle:gastrocnemius_lateral", -0.04f, 0.58f, listOf(-0.04f to -0.6f, 0.15f to -1f, 0.45f to -1f, 0.58f to -0.7f), listOf(-0.04f to -0.1f, 0.3f to 0f, 0.58f to -0.55f), 6),
        b("muscle:fibularis", 0.06f, 0.86f, 0.02f, 0.42f, 3, 0.4f),
        b("muscle:tibialis_anterior", 0.05f, 0.84f, 0.42f, 1f, 4, 0.45f),
        Band("tissue:achilles_tendon", 0.6f, 1.02f, listOf(0.6f to -0.95f, 1.02f to -1f), listOf(0.6f to -0.62f, 1.02f to -0.45f), 2, tendon = true),
    )

    val UPPER_ARM_BANDS = listOf(
        b("muscle:triceps_brachii", 0.25f, 0.98f, -1f, -0.08f, 6, 0.35f),
        b("muscle:brachialis", 0.42f, 0.95f, -0.08f, 0.2f, 3, 0.4f),
        b("muscle:biceps_brachii", 0.28f, 0.93f, 0.2f, 1f, 6, 0.3f),
        Band("muscle:deltoid_posterior", -0.15f, 0.46f, listOf(-0.15f to -1f, 0.3f to -1f, 0.46f to -0.05f), listOf(-0.15f to -0.35f, 0.46f to 0f), 5),
        Band("muscle:deltoid_lateral", -0.15f, 0.48f, listOf(-0.15f to -0.35f, 0.48f to 0f), listOf(-0.15f to 0.35f, 0.48f to 0.05f), 5),
        Band("muscle:deltoid_anterior", -0.15f, 0.46f, listOf(-0.15f to 0.35f, 0.46f to 0.05f), listOf(-0.15f to 1f, 0.3f to 1f, 0.46f to 0.1f), 5),
    )

    val FOREARM_BANDS = listOf(
        b("muscle:forearm_flexors", 0f, 0.96f, -1f, -0.28f, 5, 0.5f),
        b("muscle:forearm_extensors", 0.02f, 0.96f, -0.28f, 0.42f, 5, 0.5f),
        b("muscle:brachioradialis", -0.1f, 0.78f, 0.42f, 1f, 4, 0.4f),
    )

    val NECK_BANDS = listOf(
        Band("muscle:sternocleidomastoid", 0f, 1.05f, listOf(0f to 0.6f, 1.05f to -0.7f), listOf(0f to 1f, 1.05f to -0.2f), 4),
        b("muscle:neck_extensors", 0f, 1.05f, -1f, -0.72f, 2, 0.6f),
    )

    /** Tête de profil, sans visage identifiable : crâne, front, nez et menton suggérés, oreille. Repère : pivot (C1), haut, avant. */
    val HEAD = listOf(
        Vec(-6f, 0f), Vec(-30f, 8f), Vec(-48f, 32f), Vec(-52f, 60f), Vec(-44f, 88f), Vec(-24f, 104f), Vec(4f, 108f),
        Vec(30f, 100f), Vec(46f, 82f), Vec(52f, 60f), Vec(56f, 46f), Vec(61f, 34f), Vec(56f, 30f), Vec(56f, 20f),
        Vec(53f, 10f), Vec(46f, 2f), Vec(32f, -2f), Vec(14f, 4f),
    )
    val EAR = listOf(Vec(-6f, 46f), Vec(2f, 50f), Vec(4f, 40f), Vec(1f, 32f), Vec(-6f, 30f), Vec(-9f, 38f))

    /** Pied : repère cheville, axe vers les orteils, « bas » vers la plante. */
    val FOOT = listOf(
        Vec(-14f, -14f), Vec(14f, -12f), Vec(40f, 18f), Vec(80f, 34f), Vec(108f, 42f), Vec(122f, 52f), Vec(118f, 62f),
        Vec(84f, 62f), Vec(30f, 60f), Vec(-6f, 62f), Vec(-30f, 60f), Vec(-36f, 44f), Vec(-30f, 22f), Vec(-22f, 2f),
    )

    /** Pied en appui sur les orteils retournés (planche) : talon levé, orteils à plat. */
    val FOOT_TUCKED = listOf(
        Vec(-14f, -14f), Vec(14f, -12f), Vec(40f, 18f), Vec(70f, 34f), Vec(84f, 44f), Vec(98f, 30f), Vec(104f, 38f),
        Vec(98f, 56f), Vec(84f, 64f), Vec(30f, 60f), Vec(-6f, 62f), Vec(-30f, 60f), Vec(-36f, 44f), Vec(-30f, 22f), Vec(-22f, 2f),
    )

    /** Poing fermé : repère poignet, axe de la main. */
    val FIST = listOf(Vec(-2f, -14f), Vec(22f, -17f), Vec(40f, -14f), Vec(50f, -4f), Vec(50f, 10f), Vec(40f, 17f), Vec(20f, 18f), Vec(2f, 13f))
    /** Main à plat au sol : repère poignet, axe vers les doigts, « bas » vers la paume. */
    val FLAT = listOf(Vec(-4f, -10f), Vec(30f, -8f), Vec(70f, 2f), Vec(92f, 8f), Vec(92f, 14f), Vec(40f, 14f), Vec(0f, 12f))

    fun map(points: List<Vec>, origin: Vec, axis: Vec, side: Vec) = points.map { origin + axis * it.x + side * it.y }

    fun closed(points: List<Vec>): VectorPath = Smooth.closed(points)
}
