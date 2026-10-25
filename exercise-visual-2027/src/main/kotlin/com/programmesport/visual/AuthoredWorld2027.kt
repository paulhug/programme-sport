package com.programmesport.visual

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/*
 * Atelier d'illustration (L-CL-24) : le matériel et les supports d'une posture rédigée, et les contrôles qui en
 * découlent.
 *
 * Une posture reste ÉCRITE en angles articulaires (AuthoredPose2027). Elle déclare désormais aussi :
 * - ce qu'elle tient (`held`) : barre, barre EZ, haltère(s), kettlebell, médecine-ball. L'objet est placé par la
 *   posture (dans la prise, sur le dos, sur l'avant des épaules, au pli de hanche), jamais l'inverse ;
 * - ce qui la porte (`supports`) : banc plat ou incliné, caisse, barre fixe, anneaux, barres parallèles, barre basse.
 *   Les appuis s'écrivent « partie@support » (`back@bench`, `near_foot@box`, `hands@pullbar`) ;
 * - ce que ses consignes imposent (`checks`) : un angle, une verticale, un aplomb, une hauteur, un écart, vérifiés
 *   image par image. La relecture vérifie que chaque contrôle dit bien la consigne qu'il cite.
 * Les contrôles automatiques rapportent ; ils n'admettent rien : la revue visuelle décide.
 *
 * Une famille se décline par héritage (`extends`) : la posture enfant reprend la spec parente et n'écrit que ses
 * différences ; `frames` peut y être un objet { "indice": correctif }. Les familles vivent dans `poses2027/families/`.
 */

/** Ce qui est tenu ou posé sur le corps. */
@Serializable
data class HeldSpec(
    /** barbell (20 kg, disques de 45 cm), ez_bar, dumbbell, kettlebell, medball. */
    val kind: String,
    /**
     * hands (les deux mains ; haltères : un par main), near_hand, far_hand, back (haut du dos, sous C7), front_rack
     * (avant des épaules), hips (pli de hanche), chest (contre la poitrine).
     */
    val at: String = "hands",
    /** Haltère : pronated / supinated (manche vers l'œil, vu en bout) ou neutral (manche dans le plan du profil). */
    val grip: String = "pronated",
    /** Images où l'objet repose au sol (départ d'un soulevé) : il touche le sol, toujours dans la prise. */
    val onFloor: List<Int> = emptyList(),
    /** Barre posée sur le corps : les mains la tiennent (contrôlé). */
    val handsOn: Boolean = true,
    /** Position par image quand l'objet change de place (barre des épaules aux mains) : { "indice": "hands" }. */
    val atByFrame: Map<String, String> = emptyMap(),
    /** Kettlebell : l'anse pivote dans la main, la boule pend à la verticale dans les images immobiles. */
    val pendulum: Boolean = false,
    /** Barre protégée (manchon de mousse, extension de hanche) : dessinée autour de la barre. */
    val pad: Boolean = false,
    /**
     * Images où l'objet passe devant le bras proche : kettlebell au rack ou au-dessus de la tête, la boule sur la face
     * externe de l'avant-bras (sinon dessinée derrière le corps, l'avant-bras paraissait passer devant elle).
     */
    val inFront: List<Int> = emptyList(),
)

/** Ce qui porte le corps, en plus du sol et du mur. */
@Serializable
data class SupportSpec(
    /** bench, incline_bench, box, pullbar, rings, dip_bars, low_bar. */
    val kind: String,
    /** Caisse : hauteur du plateau (unités, ≈ 1,92 mm). */
    val height: Float? = null,
    /** Banc incliné : angle du dossier depuis l'horizontale (degrés). */
    val angle: Float? = null,
    /** Décalage horizontal du support par rapport à sa place par défaut (unités). */
    val offset: Float = 0f,
    /** center : centré sous l'appui ; beyond : commence à l'appui et s'étend à l'opposé des hanches. */
    val anchor: String = "center",
    /**
     * Banc en travers du corps (extension de hanche, fente arrière pied sur le banc) : de profil on n'en voit que la
     * section (≈ 30 cm), pas la longueur.
     */
    val across: Boolean = false,
    /** Nom de la pièce quand il y en a plusieurs du même genre (coussin des cuisses, coussin des chevilles) : `partie@nom`. */
    val id: String? = null,
    /** Coussin, rouleau ([MachineKit2027]) : segment touché (near_thigh, near_shank, near_upper_arm, trunk…). */
    val at: String? = null,
    /** Point du segment (0 : racine, 1 : bout). */
    val t: Float = 0.5f,
    /** Côté du segment où porte la pièce : above, below, front, back. */
    val side: String = "front",
    /** Rouleau : articulation qui doit rester sur l'axe du levier (near_knee…). */
    val pivot: String? = null,
    /** Poulie : point où arrive le câble (hands, near_ankle). */
    val to: String? = null,
    /** Rayon d'un coussin ou d'un rouleau (unités). */
    val radius: Float? = null,
    /** Poulie : colonne devant (par défaut) ou derrière (back) la poignée. */
    val column: String? = null,
    /**
     * Vues de face, de dos, de flanc et de dessus ([FrontKit2027]) : profondeur du support depuis le bassin de la
     * première image (unités ; + vers l'avant du sujet). [offset] y est le décalage vers la gauche du sujet (+).
     */
    val depth: Float = 0f,
    /** Banc, caisse : plateau réglé à la personne (assise de machine) : sa hauteur est celle de l'appui à la première image. */
    val fit: Boolean = false,
    /**
     * Rouleau : garde son côté par rapport au segment (perpendiculaire au tibia, du côté choisi à la première image),
     * au lieu d'une direction fixe de l'image : il reste sur le bas du tibia quand la jambe tourne (extension, flexion).
     */
    val follow: Boolean = false,
)

/** Une consigne rendue vérifiable, image par image. */
@Serializable
data class CheckSpec(
    /** La consigne vérifiée, telle que la fiche la dit (la relecture vérifie la correspondance). */
    val cueFr: String,
    /** angle | vertical | over | above | gap. */
    val kind: String,
    /** Images concernées (toutes par défaut). */
    val frames: List<Int>? = null,
    /** angle : trunk, neck, near.hip, far.knee… ; vertical : near_forearm, near_shank, near_upper_arm, trunk ; sinon un point. */
    val subject: String,
    /** Point de référence (over, above, gap). */
    val reference: String? = null,
    val min: Float? = null,
    val max: Float? = null,
    /** over : écart signé (+ le sujet devant la référence, du côté où regarde le personnage). */
    val signed: Boolean = false,
)

/** Un objet tenu, placé dans une image. */
data class HeldPlacement(val kind: String, val center: Vec, val angle: Float, val far: Boolean, val grip: String,
                         /** Posé au sol dans cette image : il ne pèse pas sur le corps. */
                         val resting: Boolean = false,
                         /** Manchon de mousse autour de la barre. */
                         val pad: Boolean = false,
                         /** Dessiné devant le corps à cette image ([HeldSpec.inFront]). */
                         val inFront: Boolean = false) {
    val radius get() = AuthoredWorld2027.radius(kind, grip, angle)
}

/** Un support placé (le même pour toutes les images). */
data class SupportPlacement(val kind: String, val x0: Float, val x1: Float, val top: Float, val point: Vec? = null, val angle: Float = 0f,
                            val across: Boolean = false,
                            /** Anneaux à sangles inclinées (pieds au sol) : [point] est l'ancrage, la sangle a cette longueur. */
                            val strap: Float? = null,
                            /** Assise de machine réglée à la personne (`fit`) : plateau court sur un montant. */
                            val seat: Boolean = false) {
    /** Banc incliné : pied du dossier (arrière de l'assise) et direction du dossier. */
    val backrestFoot get() = Vec(x0, top)
    val backrestDir get() = Vec.dir(deg(-180f + angle))
}

/** Le monde d'une planche : supports placés, objets tenus par image, anneau tenu par image (sangles inclinées). */
data class AuthoredWorld(val supports: List<SupportPlacement>, val held: List<List<HeldPlacement>>, val rings: List<Vec?> = emptyList(), val grip: String? = null, val ghost: String? = null,
                         val machine: List<MachineKit2027.Part> = emptyList(), val stance: StanceSpec? = null,
                         /** Accessoires dessinés de chaque image ([Props2027]) et leurs noms pour la description. */
                         val props: List<List<PropShape>> = emptyList(), val propLabels: List<String> = emptyList()) {
    fun support(kind: String) = supports.firstOrNull { it.kind == kind }
    companion object { val EMPTY = AuthoredWorld(emptyList(), emptyList()) }
}

object AuthoredWorld2027 {
    val HELD_KINDS = setOf("barbell", "ez_bar", "dumbbell", "kettlebell", "medball", "cable_bar", "rope", "ankle_strap")
    /** Poignées de poulie : dessinées au bout du câble par [MachineKit2027], sans masse propre (le câble tire). */
    val CABLE_HANDLES = setOf("cable_bar", "rope", "ankle_strap")
    val SURFACES = setOf("bench", "incline_bench", "box")
    val BARS = setOf("pullbar", "rings", "dip_bars", "low_bar")
    /** Les barres « en suspension » : leur hauteur laisse les pieds au-dessus du sol (≈ 12 cm au plus bas). */
    val HANGING = setOf("pullbar", "rings", "dip_bars")
    const val HANG_CLEARANCE = 60f
    /** Ancrage des sangles d'anneaux au-dessus du sol (≈ 2,2 m), quand aucune hauteur n'est déclarée. */
    const val RING_ANCHOR = 1150f
    const val BENCH_LENGTH = 620f
    const val BENCH_ACROSS = 160f
    const val BOX_WIDTH = 300f
    const val BOX_HEIGHT = 260f
    const val INCLINE_SEAT = 190f
    const val INCLINE_BACK = 430f
    /** Une prise tient sa barre à ≈ 4 cm près ; une barre posée sur le corps doit être dans les mains (≈ 4 cm). */
    const val GRIP_TOLERANCE = 20f
    /**
     * Hors de l'appui, le centre de masse tombe. Tolérance ≈ 6 cm au-delà des bords de l'appui : la précision d'un modèle
     * de masses de profil (fractions de Winter, centres de segment approchés) ; les 36 postures admises en L-CL-22 y
     * tiennent (la plus proche, `hollow_tuck`, à ≈ 4,4 cm), une course figée sur un pied en sort de ≈ 58 cm.
     */
    const val BALANCE_TOLERANCE = 30f
    /** Suspendu immobile, le centre de masse est sous la prise (≈ 6 cm). */
    const val HANG_TOLERANCE = 30f
    const val BODY_KG = 75f
    val LOAD_KG = mapOf("barbell" to 30f, "ez_bar" to 20f, "dumbbell" to 10f, "kettlebell" to 16f, "medball" to 9f)

    // Dimensions de profil (unités) : disque olympique 45 cm, petit disque 30 cm, haltère hexagonal ≈ 12 cm,
    // kettlebell 16 kg (boule ≈ 21 cm), médecine-ball ≈ 35 cm.
    const val SMALL_PLATE_R = 78f
    /** Assise de machine (≈ 40 cm). */
    const val MACHINE_SEAT = 210f
    const val DB_HEAD_R = 31f
    const val DB_HALF = 34f
    const val DB_HEAD_W = 28f
    const val KB_R = 55f
    const val KB_REACH = 83f
    const val BALL_R = 91f
    /** Manchon de mousse d'une barre protégée (≈ 9 cm de diamètre). */
    const val PAD_R = 24f

    fun radius(kind: String, grip: String, angle: Float) = when (kind) {
        "barbell" -> Equipment2027.PLATE_R
        "ez_bar" -> SMALL_PLATE_R
        "dumbbell" -> if (grip == "neutral") (abs(sin(angle)) * (DB_HALF + DB_HEAD_W) + abs(cos(angle)) * DB_HEAD_R).coerceAtLeast(DB_HEAD_R) else DB_HEAD_R
        "kettlebell" -> KB_R
        "medball" -> BALL_R
        else -> 0f
    }

    /** Centre de la prise d'une main fermée (la barre passe là). */
    fun grip(p: Pose, s: Near): Vec = p.wrist(s) + Vec.dir(p.hand.getValue(s)) * ProfileBody.GRIP_BAR

    // ---------------------------------------------------------------- appuis

    /** Un appui déclaré : partie du corps (ou objet tenu) et ce qu'elle touche (floor, wall, support). */
    data class Contact(val part: String, val target: String) {
        val onFloor get() = target == "floor"
        val held get() = part in HELD_KINDS
    }

    fun parse(c: String): Contact = when {
        c == "wall_hands" -> Contact("hands", "wall")
        '@' in c -> c.substringBefore('@').let { part -> Contact(part, c.substringAfter('@')) }
        else -> Contact(c, "floor")
    }

    /** Points de la partie qui porte sur ce support (la prise pour une barre). */
    fun points(p: Pose, part: String): List<Vec> = when (part) {
        "hands" -> listOf(grip(p, Near.NEAR))
        else -> AuthoredPose2027.outline(p, part)
    }

    // ---------------------------------------------------------------- objets tenus

    fun place(spec: AuthoredSpec, p: Pose, frame: Int): List<HeldPlacement> = spec.held.filter { it.kind !in CABLE_HANDLES }.flatMap { h ->
        val resting = frame in h.onFloor
        val still = spec.frames.getOrNull(frame)?.dynamic != true
        fun handAxis(s: Near) = if (h.kind == "kettlebell" && h.pendulum && still) deg(90f) else p.hand.getValue(s)
        val at = h.atByFrame[frame.toString()] ?: h.at
        when (at) {
            "hands", "near_hand", "far_hand" -> {
                val sides = when {
                    h.at == "near_hand" -> listOf(Near.NEAR)
                    h.at == "far_hand" -> listOf(Near.FAR)
                    h.kind == "dumbbell" -> listOf(Near.FAR, Near.NEAR)
                    else -> listOf(Near.NEAR)
                }
                sides.map { s ->
                    val g = grip(p, s)
                    when (h.kind) {
                        // Kettlebell : la boule prolonge l'axe de la main (au bout du bras en élan), ou pend à la verticale.
                        "kettlebell" -> HeldPlacement(h.kind, g + Vec.dir(handAxis(s)) * KB_REACH, handAxis(s), s == Near.FAR, h.grip, resting, inFront = frame in h.inFront)
                        // Haltère en prise neutre : manche perpendiculaire à l'axe de la main, dans le plan du profil.
                        "dumbbell" -> HeldPlacement(h.kind, g, handAxis(s) + deg(90f), s == Near.FAR, h.grip, resting)
                        else -> HeldPlacement(h.kind, g, 0f, s == Near.FAR, h.grip, resting)
                    }
                }
            }
            "back" -> listOf(HeldPlacement(h.kind, onTorso(p, 0.951f, back = true, r = Equipment2027.BAR_R), 0f, false, h.grip, resting))
            "front_rack" -> listOf(HeldPlacement(h.kind, onTorso(p, 0.951f, back = false, r = Equipment2027.BAR_R), 0f, false, h.grip, resting))
            "hips" -> listOf(HeldPlacement(h.kind, hipCrease(p, if (h.pad) PAD_R else Equipment2027.BAR_R), 0f, false, h.grip, resting, h.pad))
            "chest" -> listOf(HeldPlacement(h.kind, onTorso(p, 0.72f, back = false, r = radius(h.kind, h.grip, 0f)), 0f, false, h.grip, resting))
            // Zercher : la barre au creux des coudes, sur la bissectrice du pli (bras et avant-bras l'enserrent).
            "elbows" -> listOf(HeldPlacement(h.kind, elbowCrook(p, Equipment2027.BAR_R), 0f, false, h.grip, resting))
            else -> error("held.at inconnu : $at")
        }
    }

    /** Creux du coude proche : à l'intérieur du pli, au contact du bras et de l'avant-bras (≈ 2 cm de chair). */
    fun elbowCrook(p: Pose, r: Float): Vec {
        val e = p.elbow(Near.NEAR)
        val u = (p.shoulderOf(Near.NEAR) - e).let { it * (1f / it.length) }; val f = (p.wrist(Near.NEAR) - e).let { it * (1f / it.length) }
        val b = (u + f).let { if (it.length < 1e-3f) u.rot(deg(90f)) else it * (1f / it.length) }
        return e + b * (r + 12f)
    }

    /**
     * Barre posée au pli de la hanche : sur la bissectrice des faces avant du bassin et de la cuisse, au contact des deux
     * (hanche fléchie, elle repose sur le haut des cuisses ; tendue, sur l'avant du bassin).
     */
    fun hipCrease(p: Pose, r: Float): Vec {
        val n1 = p.trunkFront
        val thighAxis = Vec.dir(p.thigh.getValue(Near.NEAR)); val n2 = thighAxis.rot(deg(-90f) * p.facing)
        val b = (n1 + n2).let { if (it.length < 1e-3f) n1 else it * (1f / it.length) }
        val torso = p.torsoFrame().outline()
        val thigh = SegmentFrame(p.hipOf(Near.NEAR), p.thigh.getValue(Near.NEAR), p.thighLength(Near.NEAR), ProfileBody.THIGH, p.facing).outline()
        // Le long de la bissectrice, le premier point hors du corps à la distance r de la surface.
        var d = 20f
        while (d < 200f && (signedDistance(p.hip + b * d, torso) < r || signedDistance(p.hip + b * d, thigh) < r)) d += 1f
        return p.hip + b * d
    }

    /** Point posé sur la surface du tronc (dos ou face avant) à la fraction [t] de la hanche à l'épaule. */
    fun onTorso(p: Pose, t: Float, back: Boolean, r: Float): Vec {
        val depth = if (back) -(ProfileBody.TORSO.back(t) + r) else ProfileBody.TORSO.front(t) + r
        return p.trunkPoint(com.programmesport.anatomy.Point(depth, t * Bones.TRUNK))
    }

    // ---------------------------------------------------------------- centre de masse

    /**
     * Centre de masse du corps (fractions de Winter, 2009) et des charges tenues (masses nominales [LOAD_KG] pour un
     * corps de [BODY_KG]) : l'aplomb que la revue vérifie à l'œil (« la barre au-dessus du milieu du pied »).
     */
    fun centerOfMass(p: Pose, held: List<HeldPlacement>): Vec {
        val parts = mutableListOf<Pair<Vec, Float>>()
        parts += (p.headPivot + Vec.dir(p.head) * 50f) to 0.081f
        parts += (p.hip + (p.shoulder - p.hip) * 0.5f) to 0.497f
        Near.entries.forEach { s ->
            parts += (p.shoulderOf(s) + (p.elbow(s) - p.shoulderOf(s)) * 0.436f) to 0.028f
            parts += (p.elbow(s) + (p.wrist(s) - p.elbow(s)) * 0.43f) to 0.016f
            parts += (p.wrist(s) + Vec.dir(p.hand.getValue(s)) * 13f) to 0.006f
            parts += (p.hipOf(s) + (p.knee(s) - p.hipOf(s)) * 0.433f) to 0.1f
            parts += (p.knee(s) + (p.ankle(s) - p.knee(s)) * 0.433f) to 0.0465f
            parts += (p.ankle(s) + Vec.dir(p.foot.getValue(s)) * 40f) to 0.0145f
        }
        held.filter { !it.resting }.forEach { h -> parts += h.center to (LOAD_KG[h.kind] ?: 0f) / BODY_KG }
        val m = parts.sumOf { it.second.toDouble() }.toFloat()
        return Vec(parts.sumOf { (it.first.x * it.second).toDouble() }.toFloat() / m, parts.sumOf { (it.first.y * it.second).toDouble() }.toFloat() / m)
    }

    // ---------------------------------------------------------------- géométrie

    /** Distance signée d'un point à un contour fermé (négative dedans). */
    fun signedDistance(q: Vec, poly: List<Vec>): Float {
        var inside = false; var best = Float.MAX_VALUE
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[(i + 1) % poly.size]
            if ((a.y > q.y) != (b.y > q.y) && q.x < (b.x - a.x) * (q.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            val ab = b - a; val l2 = ab.x * ab.x + ab.y * ab.y
            val t = if (l2 == 0f) 0f else (((q.x - a.x) * ab.x + (q.y - a.y) * ab.y) / l2).coerceIn(0f, 1f)
            best = minOf(best, (q - (a + ab * t)).length)
        }
        return if (inside) -best else best
    }

    /** Les contours du corps qu'une barre tenue au centre du corps ne doit pas traverser (les bras la tiennent). */
    /**
     * Contrôle « contact » : écart entre la surface d'un objet tenu ([kind]) et le contour d'une partie du corps
     * ([part] : tronc, cou, tête, cuisse proche… ; « corps » ou rien : la plus proche), négatif s'il s'y enfonce. Une
     * barre « sur les épaules » se vérifie ainsi au contact, pas à la distance de l'articulation de l'épaule (relecture
     * du jeté et du thruster : barre tenue à 5 cm devant la gorge, contrôle passé).
     */
    fun contact(kind: String, part: String?, p: Pose, held: List<HeldPlacement>): Float? {
        val m = held.firstOrNull { it.kind == kind && !it.far } ?: return null
        val r = if (m.pad) PAD_R else if (kind == "barbell" || kind == "ez_bar") Equipment2027.BAR_R else m.radius
        val parts = midlineParts(p).filterKeys { part == null || part == "corps" || it == part }
        return parts.values.minOfOrNull { signedDistance(m.center, it) }?.let { it - r }
    }

    fun midlineParts(p: Pose): Map<String, List<Vec>> {
        val torso = p.torsoFrame().outline()
        val head = Vec.dir(p.head).let { up -> ProfileBody.map(ProfileBody.HEAD, p.headPivot, up.rot(deg(90f) * p.facing), up) }
        val neck = SegmentFrame(p.neckBase, p.neck, Bones.NECK, ProfileBody.NECK, -p.facing).outline()
        return buildMap {
            put("tronc", torso); put("tête", head); put("cou", neck)
            Near.entries.forEach { s ->
                val n = if (s == Near.NEAR) "proche" else "lointaine"
                put("cuisse $n", SegmentFrame(p.hipOf(s), p.thigh.getValue(s), p.thighLength(s), ProfileBody.THIGH, p.facing).outline())
                put("jambe $n", SegmentFrame(p.knee(s), p.shank.getValue(s), p.shankLength(s), ProfileBody.SHANK, p.facing).outline())
            }
        }
    }

    /** Le menton, le sommet du crâne : dans le repère de la tête (avant, haut). */
    fun headPoint(p: Pose, local: Vec): Vec = Vec.dir(p.head).let { up -> p.headPivot + up.rot(deg(90f) * p.facing) * local.x + up * local.y }

    fun midfoot(p: Pose, s: Near = Near.NEAR): Vec = AuthoredPose2027.outline(p, if (s == Near.NEAR) "near_foot" else "far_foot").let { f ->
        Vec((f.minOf { it.x } + f.maxOf { it.x }) / 2, f.maxOf { it.y })
    }

    /** Un point nommé d'une image (contrôles déclarés). */
    fun point(name: String, p: Pose, held: List<HeldPlacement>, world: List<SupportPlacement>): Vec? {
        fun side(n: String) = if (n.startsWith("far")) Near.FAR else Near.NEAR
        return when (name) {
            "hip" -> p.hip
            "shoulder" -> p.shoulder
            "neck_base" -> p.neckBase
            "head" -> p.headPivot + Vec.dir(p.head) * 50f
            "chin" -> headPoint(p, Vec(40f, 0f))
            "head_top" -> headPoint(p, Vec(4f, 108f))
            "com" -> centerOfMass(p, held)
            "midfoot", "near_midfoot" -> midfoot(p, Near.NEAR)
            // Le sol (pour une hauteur : « genou arrière près du sol »), la pointe et le talon d'un pied, la poitrine.
            "floor" -> Vec(p.hip.x, AuthoredPose2027.FLOOR_Y)
            "near_toe", "far_toe" -> AuthoredPose2027.outline(p, if (name.startsWith("far")) "far_foot" else "near_foot").maxBy { it.x * p.facing }
            "near_heel", "far_heel" -> AuthoredPose2027.outline(p, if (name.startsWith("far")) "far_foot" else "near_foot").minBy { it.x * p.facing }
            "chest" -> onTorso(p, 0.75f, back = false, r = 0f)
            "far_midfoot" -> midfoot(p, Near.FAR)
            "near_knee", "far_knee" -> p.knee(side(name))
            "near_ankle", "far_ankle" -> p.ankle(side(name))
            "near_elbow", "far_elbow" -> p.elbow(side(name))
            "near_wrist", "far_wrist" -> p.wrist(side(name))
            "near_hand", "far_hand" -> grip(p, side(name))
            in HELD_KINDS -> held.firstOrNull { it.kind == name && !it.far }?.center ?: held.firstOrNull { it.kind == name }?.center
            in BARS -> world.firstOrNull { it.kind == name }?.point
            in SURFACES -> world.firstOrNull { it.kind == name }?.let { Vec((it.x0 + it.x1) / 2, it.top) }
            else -> null
        }
    }

    fun segmentAngle(name: String, p: Pose): Float? = when (name) {
        "trunk" -> p.trunk
        "near_forearm" -> p.forearm.getValue(Near.NEAR); "far_forearm" -> p.forearm.getValue(Near.FAR)
        "near_upper_arm" -> p.upperArm.getValue(Near.NEAR); "far_upper_arm" -> p.upperArm.getValue(Near.FAR)
        "near_shank" -> p.shank.getValue(Near.NEAR); "far_shank" -> p.shank.getValue(Near.FAR)
        "near_thigh" -> p.thigh.getValue(Near.NEAR); "far_thigh" -> p.thigh.getValue(Near.FAR)
        else -> null
    }

    /** Écart d'un segment à la verticale (degrés, 0 vertical, quel que soit le sens). */
    fun fromVertical(a: Float): Float {
        val d = Math.toDegrees(atan2(cos(a).toDouble(), sin(a).toDouble())).toFloat()
        return minOf(abs(d), abs(180f - abs(d)))
    }

    /** Valeur d'un angle rédigé (après ajustement du tronc). */
    fun specAngle(name: String, f: FrameSpec): Float? = when (name) {
        "trunk" -> f.trunk; "neck" -> f.neck
        "lumbar" -> f.lumbar; "thoracic" -> f.thoracic
        "trunkSide" -> f.trunkSide; "yaw" -> f.yaw; "trunkTwist" -> f.trunkTwist
        "scapulaUp" -> f.scapulaUp; "scapulaForward" -> f.scapulaForward
        "dx" -> f.dx; "lift" -> f.lift
        else -> {
            val l = if (name.startsWith("far.")) (f.far ?: f.near) else if (name.startsWith("near.")) f.near else null
            when (name.substringAfter('.')) {
                "hip" -> l?.hip; "knee" -> l?.knee; "ankle" -> l?.ankle
                "shoulder" -> l?.shoulder; "elbow" -> l?.elbow; "wrist" -> l?.wrist
                "shoulderAbduction" -> l?.shoulderAbduction; "hipAbduction" -> l?.hipAbduction
                "shoulderRotation" -> l?.shoulderRotation; "hipRotation" -> l?.hipRotation; "forearmTwist" -> l?.forearmTwist
                "shoulderHorizontal" -> l?.shoulderHorizontal; "hipHorizontal" -> l?.hipHorizontal
                else -> null
            }
        }
    }

    // ---------------------------------------------------------------- familles

    private val json = Json { ignoreUnknownKeys = false }

    /**
     * Résout `extends` : la spec parente (une autre posture, ou `family/<nom>` pour `poses2027/families/<nom>.json`),
     * puis les clés de l'enfant par-dessus ; objets fusionnés, listes remplacées, `frames` corrigé par indice si
     * l'enfant donne un objet.
     */
    fun resolve(text: String, load: (String) -> String?): JsonObject {
        fun go(o: JsonObject, seen: Set<String>): JsonObject {
            val parent = (o["extends"] as? JsonPrimitive)?.content ?: return o
            require(parent !in seen) { "héritage circulaire : $seen → $parent" }
            val ptext = load(parent) ?: error("spec parente absente : $parent")
            val base = go(json.parseToJsonElement(ptext).jsonObject, seen + parent)
            return merge(base, JsonObject(o - "extends"), top = true)
        }
        val root = json.parseToJsonElement(text).jsonObject
        // La famille d'origine (la parente la plus lointaine) reste nommée pour la provenance.
        fun origin(o: JsonObject, seen: Set<String>): String? = (o["extends"] as? JsonPrimitive)?.content?.let { p ->
            if (p in seen) null else load(p)?.let { origin(json.parseToJsonElement(it).jsonObject, seen + p) } ?: p
        }
        val family = origin(root, emptySet())
        return go(root, emptySet()).let { JsonObject(it - "extends" - "abstract" + (if (family != null) mapOf("family" to JsonPrimitive(family)) else emptyMap())) }
    }

    private fun merge(a: JsonObject, b: JsonObject, top: Boolean): JsonObject {
        val out = a.toMutableMap()
        b.forEach { (k, v) ->
            val old = a[k]
            out[k] = when {
                top && k == "frames" && v is JsonObject && old is JsonArray -> JsonArray(old.mapIndexed { i, f ->
                    (v[i.toString()] as? JsonObject)?.let { patch -> merge(f.jsonObject, patch, top = false) } ?: f
                }).also { require(v.keys.all { it.toIntOrNull() in old.indices }) { "frames : indice absent dans ${v.keys}" } }
                v is JsonObject && old is JsonObject -> merge(old, v, top = false)
                else -> v
            }
        }
        return JsonObject(out)
    }

    fun decode(o: JsonElement): AuthoredSpec = json.decodeFromJsonElement(AuthoredSpec.serializer(), o)
}
