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
        // Haut arrondi sur la hanche (même raison qu'au genou).
        Triple(-0.17f, 8f, 7f), Triple(-0.14f, 24f, 20f), Triple(-0.1f, 33f, 30f), Triple(0f, 40f, 44f), Triple(0.2f, 44f, 42f), Triple(0.45f, 43f, 37f),
        Triple(0.7f, 37f, 31f), Triple(0.88f, 30f, 26f), Triple(1f, 27f, 24f), Triple(1.1f, 22f, 21f),
    ))
    val SHANK = RadiusProfile(listOf(
        // Haut arrondi, posé sur le bas de la cuisse : le genou se lit sans « genouillère ».
        Triple(-0.11f, 6f, 6f), Triple(-0.08f, 16f, 17f), Triple(-0.04f, 22f, 24f), Triple(0f, 23f, 28f), Triple(0.15f, 20f, 36f), Triple(0.3f, 19f, 38f),
        Triple(0.45f, 18f, 32f), Triple(0.62f, 16f, 23f), Triple(0.8f, 14f, 16f), Triple(0.95f, 13f, 13f), Triple(1.03f, 12.5f, 13f),
        // Bout arrondi, posé sur le pied (dessiné dessous) : la cheville se lit sans « manchette ».
        Triple(1.08f, 10f, 10.5f), Triple(1.11f, 5f, 5.5f),
    ))
    val UPPER_ARM = RadiusProfile(listOf(
        Triple(-0.15f, 22f, 22f), Triple(-0.05f, 30f, 30f), Triple(0.15f, 31f, 29f), Triple(0.32f, 27f, 27f),
        Triple(0.55f, 28f, 25f), Triple(0.78f, 24f, 22f), Triple(0.94f, 19f, 19f), Triple(1f, 17f, 18f), Triple(1.07f, 15f, 16f),
    ))
    val FOREARM = RadiusProfile(listOf(
        Triple(-0.1f, 5f, 5f), Triple(-0.07f, 13f, 14f), Triple(-0.02f, 17f, 17.5f), Triple(0.15f, 22f, 19f), Triple(0.35f, 20f, 17f), Triple(0.6f, 16f, 13f),
        Triple(0.85f, 12f, 10f), Triple(1f, 11f, 10f), Triple(1.04f, 10.5f, 9.5f),
        Triple(1.08f, 8f, 7.5f), Triple(1.11f, 4f, 3.5f),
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
        Band("muscle:gastrocnemius_lateral", -0.04f, 0.58f, listOf(-0.04f to -0.4f, 0.12f to -1f, 0.45f to -1f, 0.58f to -0.7f), listOf(-0.04f to -0.32f, 0.08f to -0.1f, 0.3f to 0f, 0.58f to -0.55f), 6),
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

    /**
     * Pied de profil (côté latéral du pied proche) : repère cheville, axe vers les orteils, « bas »
     * vers la plante (sol à +62). Dessiné SOUS la jambe : son haut reste caché par le bout arrondi du
     * tibia. Talon saillant derrière le tendon d'Achille, cou-de-pied, jointures, coussinet, orteils.
     * Longueur ≈ 26 cm pour 1,80 m.
     */
    val FOOT = listOf(
        Vec(0f, -12f), Vec(9f, -9f), Vec(13f, 0f), Vec(22f, 8f), Vec(38f, 17f), Vec(57f, 27f), Vec(74f, 36f),
        Vec(86f, 42f), Vec(95f, 44.5f), Vec(102f, 46.5f), Vec(107f, 50f), Vec(109.5f, 55.5f), Vec(107f, 60.5f),
        Vec(98f, 62.5f), Vec(84f, 62f), Vec(62f, 60f), Vec(36f, 60.5f), Vec(10f, 62f), Vec(-12f, 62f),
        Vec(-23f, 58.5f), Vec(-30f, 49f), Vec(-30.5f, 35f), Vec(-26f, 21f), Vec(-19f, 8f), Vec(-14f, -2f), Vec(-10f, -9f),
    )
    /** Séparations des orteils, tendons extenseurs (cou-de-pied), bord latéral de la plante. */
    val FOOT_DETAILS: List<List<Vec>> = listOf(
        listOf(Vec(96f, 46f), Vec(100f, 53f), Vec(100.5f, 61f)),
        listOf(Vec(102.5f, 48f), Vec(105.5f, 54f), Vec(105.5f, 60f)),
        listOf(Vec(18f, 6f), Vec(40f, 20f), Vec(66f, 34f), Vec(88f, 45f)),
        listOf(Vec(-24f, 55f), Vec(0f, 58.5f), Vec(40f, 57.5f), Vec(78f, 59f), Vec(96f, 60f)),
    )

    /** Pied en appui sur les orteils retournés (planche) : talon levé, orteils à plat, pliés au coussinet. */
    val FOOT_TUCKED = listOf(
        Vec(0f, -12f), Vec(9f, -9f), Vec(13f, 0f), Vec(22f, 8f), Vec(38f, 17f), Vec(57f, 27f), Vec(76f, 35f), Vec(86f, 40f),
        Vec(88.7f, 46.5f), Vec(92.1f, 37.1f), Vec(95.5f, 27.7f), Vec(99.1f, 23.7f), Vec(102.6f, 22.9f), Vec(104.7f, 25.8f),
        Vec(104.9f, 31.2f), Vec(101.5f, 40.6f), Vec(98.1f, 50f), Vec(95f, 59f), Vec(86f, 63f), Vec(62f, 60f), Vec(36f, 60.5f),
        Vec(10f, 62f), Vec(-12f, 62f), Vec(-23f, 58.5f), Vec(-30f, 49f), Vec(-30.5f, 35f), Vec(-26f, 21f), Vec(-19f, 8f), Vec(-14f, -2f), Vec(-10f, -9f),
    )
    val FOOT_TUCKED_DETAILS: List<List<Vec>> = listOf(
        listOf(Vec(91f, 44f), Vec(97f, 47f), Vec(100f, 52f)),
        listOf(Vec(95f, 30f), Vec(100f, 33f)),
        listOf(Vec(18f, 6f), Vec(40f, 20f), Vec(66f, 33f), Vec(84f, 41f)),
        listOf(Vec(-24f, 55f), Vec(0f, 58.5f), Vec(40f, 57.5f), Vec(80f, 59f)),
    )

    /** Malléole externe (bout du péroné), dans le repère de la jambe : centre à `t`, `u`, demi-axes. */
    val MALLEOLUS = Triple(1.0f, -0.18f, Vec(6.5f, 8.5f))

    /** Position de la barre dans le repère de la main (le poing l'enveloppe). */
    const val GRIP_BAR = 18f

    /**
     * Main en prise autour d'une barre vue en coupe : dos de la main, jointures, doigts enroulés
     * autour de la barre (centre à [GRIP_BAR] sur l'axe), pouce refermé côté paume (+y).
     */
    val FIST: List<Vec> = buildList {
        add(Vec(-3f, -11f)); add(Vec(6f, -14f))
        for (k in 0..12) {
            val a = deg(-110f + 250f * k / 12)
            val r = if (k in 2..6) 16.5f else 16f // jointures légèrement saillantes
            add(Vec(GRIP_BAR + kotlin.math.cos(a) * r, kotlin.math.sin(a) * r))
        }
        add(Vec(2f, 12f)); add(Vec(-4f, 6f))
    }
    val FIST_DETAILS: List<List<Vec>> = listOf(
        arc(Vec(GRIP_BAR, 0f), 11.5f, -70f, 75f),
        listOf(Vec(GRIP_BAR + 9.5f, 4f), Vec(GRIP_BAR + 15.5f, 6f)),
        listOf(Vec(GRIP_BAR + 5f, 9.5f), Vec(GRIP_BAR + 8.5f, 14.5f)),
        listOf(Vec(3f, 8f), Vec(11f, 12.5f), Vec(21f, 13.5f)),
    )

    /** Main à plat au sol : repère poignet, axe vers les doigts, « bas » vers la paume (le sol à +16). */
    val FLAT = listOf(
        Vec(-6f, -9f), Vec(10f, -10f), Vec(30f, -7f), Vec(42f, -8f), Vec(52f, -5f), Vec(70f, -1f), Vec(84f, 3f),
        Vec(90f, 9f), Vec(88f, 15f), Vec(60f, 16f), Vec(34f, 16f), Vec(14f, 16f), Vec(2f, 14f), Vec(-5f, 7f),
    )
    val FLAT_DETAILS: List<List<Vec>> = listOf(
        listOf(Vec(44f, -4f), Vec(62f, 1f), Vec(84f, 6f)),
        listOf(Vec(46f, 2f), Vec(64f, 6f), Vec(85f, 11f)),
        listOf(Vec(12f, 9f), Vec(26f, 11f), Vec(40f, 11f)),
    )

    private fun ellipse(c: Vec, rx: Float, ry: Float) = (0..16).map { i ->
        val a = (2 * Math.PI * i / 16).toFloat(); Vec(c.x + kotlin.math.cos(a) * rx, c.y + kotlin.math.sin(a) * ry)
    }

    private fun arc(c: Vec, r: Float, from: Float, to: Float) = (0..10).map { i ->
        val a = deg(from + (to - from) * i / 10); Vec(c.x + kotlin.math.cos(a) * r, c.y + kotlin.math.sin(a) * r)
    }

    fun map(points: List<Vec>, origin: Vec, axis: Vec, side: Vec) = points.map { origin + axis * it.x + side * it.y }

    fun closed(points: List<Vec>): VectorPath = Smooth.closed(points)
}
