package com.programmesport.visual.rig3d

import com.programmesport.visual.BackSquat
import com.programmesport.visual.BenchPress
import com.programmesport.visual.Bones
import com.programmesport.visual.Deadlift
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.PullUp
import com.programmesport.visual.PushUp
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import com.programmesport.visual.guide.FaultKind
import com.programmesport.visual.guide.Guides
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Un réglage hors du plan de profil, nommé, chiffré et justifié par la phrase du guide qui le fixe.
 * C'est ce que la 3D ajoute : ce que le profil disait en mots devient une géométrie vérifiable.
 */
data class Setting3(val key: String, val labelFr: String, val valueFr: String, val sourceFr: String)

/**
 * Une posture fautive montrée en 3D, toujours rattachée à une erreur du guide ([guideErrorId]) : celles
 * que seule la 3D dessine (vues de face ou de dessus dans les guides) et celles que le profil dessine déjà
 * ([sagittal], la même posture plane que l'explorateur, complétée par le gréement).
 */
data class Fault3(
    val name: String,
    val titleFr: String,
    val guideErrorId: String,
    val sagittal: FaultKind? = null,
    /** Vue où elle se lit (les fautes de profil se lisent de profil). */
    val view: NamedView? = null,
    /** Contacts que la faute rompt **par définition** (début du libellé : « talon », « avant-pied ») ; les autres restent tenus. */
    val releases: List<String> = emptyList(),
) {
    /** Faute que la vue de profil ne peut pas montrer. */
    val only3D: Boolean get() = sagittal == null

    companion object {
        val ELBOWS_FLARED = Fault3("ELBOWS_FLARED", "Coudes ouverts en T", "err-elbows", view = NamedView.TOP)
        val KNEES_IN = Fault3("KNEES_IN", "Genoux qui rentrent", "err-knees", view = NamedView.FRONT)
        val GRIP_TOO_WIDE = Fault3("GRIP_TOO_WIDE", "Prise trop large", "err-wide", view = NamedView.FRONT)
        fun of(kind: FaultKind, titleFr: String, guideErrorId: String) = Fault3(kind.name, titleFr, guideErrorId, kind, NamedView.PROFILE,
            when (kind) {
                FaultKind.HEELS_UP -> listOf("talon")
                FaultKind.FEET_UNSTABLE -> listOf("talon", "avant-pied")
                else -> emptyList()
            })
    }
}

/** Les fautes montrables d'un mouvement, dans l'ordre des erreurs de son guide. */
object Faults3 {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<Fault3>>()

    fun of(m: Motion3D): List<Fault3> = cache.getOrPut(m.exerciseId) {
        val errors = runCatching { Guides.of(m.exerciseId)?.errors }.getOrNull().orEmpty()
        val own = m.only3DFaults
        val fromGuide = errors.mapNotNull { e ->
            own.firstOrNull { it.guideErrorId == e.id }
                ?: e.fault?.takeIf { m.motion.sagittalFault(it, 0.5f) != null }?.let { Fault3.of(it, e.titleFr, e.id) }
        }
        fromGuide + own.filter { it !in fromGuide }
    }
}

/** Barre tenue : son axe (le long du côté du corps) et sa demi-longueur entre les manchons. */
data class Bar3(val center: Vec3, val along: Vec3, val radius: Float, val halfLength: Float, val plates: Boolean)

/**
 * Une image 3D résolue : posture, matériel tenu, contacts à tenir, et ce que la 3D a dû déplacer par
 * rapport au profil d'origine (corps et barre, en mm) pour que les os gardent leur longueur.
 */
data class Frame3(
    val pose: Pose3D, val bar: Bar3?, val contacts: List<Invariants3.Contact>, val bodyShiftMm: Float = 0f, val barShiftMm: Float = 0f,
    /** Matériel posé ou tenu autre que la barre (banc, barres parallèles, charge, machine), dessiné et trié avec la figure. */
    val props: List<Prop3> = emptyList(),
)

/**
 * Matériel 3D générique (kit machine) : pavés (banc, siège, dossier, plateforme, cales), tiges (rails, barres
 * parallèles, câble, barre de tirage) et boules (charge tenue, poulie). Rien n'est décoratif : chaque pièce porte un
 * appui ou une charge, et les contacts du [Frame3] disent qui s'y tient.
 */
sealed interface Prop3 {
    enum class Role { PAD, FRAME, LOAD, CABLE }
    val role: Role
    data class Block(val center: Vec3, val hx: Vec3, val hy: Vec3, val hz: Vec3, override val role: Role) : Prop3 {
        /** Point de la face supérieure (côté -y) au-dessus de (x, z). */
        val topY: Float get() = center.y - kotlin.math.abs(hy.y) - kotlin.math.abs(hx.y) - kotlin.math.abs(hz.y)
    }
    data class Rod(val a: Vec3, val b: Vec3, val radius: Float, override val role: Role) : Prop3
    data class Ball(val center: Vec3, val radius: Float, override val role: Role) : Prop3
}

/**
 * Mouvement 3D d'un guide. Il part du mouvement de profil existant (mêmes phases, même identité,
 * même tronc et même bassin) et résout bras et jambes **en 3D** sous les contraintes réelles :
 * mains fixes sur la barre à la largeur du guide, pieds posés à l'écartement et à l'ouverture du
 * guide, genoux dans l'axe des pieds. Là où l'allonge réelle d'un bras écarté ne permet pas la
 * posture de profil, c'est la 3D qui décide et l'écart est mesuré ([shiftMm]), jamais caché.
 */
interface Motion3D {
    val motion: ExerciseMotion
    val exerciseId: String get() = motion.exerciseId
    val settings: List<Setting3>
    val floorY: Float? get() = motion.floorY
    /** Fautes que seule la 3D dessine pour ce mouvement (les autres viennent du guide, voir [Faults3]). */
    val only3DFaults: List<Fault3> get() = emptyList()
    /**
     * Articulations que le mouvement tient en miroir gauche–droite (toutes par défaut). Une fente n'en tient que le haut
     * du corps : ses jambes sont asymétriques par définition, et c'est la fidélité au profil qui les vérifie.
     */
    val mirrored: Set<JointKind> get() = JointKind.entries.toSet()
    /** Toutes les fautes montrables, dans l'ordre des erreurs du guide. */
    val faults: List<Fault3> get() = Faults3.of(this)

    fun frame(phase: Float, fault: Fault3? = null): Frame3 = frameFrom(base(phase, fault), phase, fault).let { f ->
        if (fault == null || fault.releases.isEmpty()) f
        else f.copy(contacts = f.contacts.filterNot { c -> fault.releases.any { c.labelFr.startsWith(it) } })
    }
    /** La posture plane de départ (profil résolu dans le plan) que le gréement complète ; fautive si la faute est de profil. */
    fun base(phase: Float, fault: Fault3? = null): Pose =
        fault?.sagittal?.let { motion.sagittalFault(it, phase) } ?: motion.sagittal(phase)
    /** Résout la 3D à partir d'une posture plane donnée (posture juste, fautive ou d'installation). */
    fun frameFrom(base: Pose, phase: Float, fault: Fault3? = null): Frame3
    fun pose(phase: Float) = frame(phase).pose

    /** Ce que la 3D a dû déplacer par rapport au profil à cette phase (mm, 0 si rien). */
    fun shiftMm(phase: Float): Float = frame(phase).let { maxOf(it.bodyShiftMm, it.barShiftMm) }
}

/** Outils communs de résolution. */
internal object Solve3 {
    val R_ARM = Body3D.reach(Bones.UPPER_ARM, Bones.FOREARM)
    val R_LEG = Body3D.reach(Bones.THIGH, Bones.SHANK)

    fun rotY(v: Vec3, a: Float) = Vec3(v.x * cos(a) - v.z * sin(a), v.y, v.x * sin(a) + v.z * cos(a))
    /** Rotation de [v] autour de l'axe unitaire [k] (Rodrigues) ; autour de [Vec3.UP], c'est [rotY]. */
    fun rotAbout(v: Vec3, k: Vec3, a: Float) = v * cos(a) + (k cross v) * sin(a) + k * ((k dot v) * (1 - cos(a)))

    /**
     * Pieds : demi-écart des chevilles, ouverture des pointes, jambes libres (suspension), et sol des
     * orteils retournés (pompe : avant-pied en appui, orteils repliés à plat sur le sol).
     */
    data class Feet(
        val half: Float, val toeOutDeg: Float, val free: Boolean = false, val tuckedFloorY: Float? = null,
        /**
         * Appuis distincts (fente) : le côté droit (proche de l'œil) reprend la jambe proche du profil, le gauche la jambe
         * lointaine, ramenée de son décalage de dessin ([Pose.farShift]) — deux chevilles et deux pieds réels, jamais
         * la cheville proche dupliquée.
         */
        val split: Boolean = false,
        /**
         * Ouverture des pointes autour de la normale de la sole (plateau incliné de la presse) au lieu de la verticale :
         * sur un appui qui n'est pas horizontal, tourner le pied autour de la verticale décollerait talon ou avant-pied.
         */
        val toeOutOnSole: Boolean = false,
    ) {
        /** Jambe du profil qui donne ce côté. */
        fun source(s: Side) = if (split && s == Side.LEFT) Near.FAR else Near.NEAR
    }

    /** Cheville du profil (plan de profil, sans décalage de dessin) qui donne le côté [s]. */
    fun ankle2(p: Pose, feet: Feet, s: Side): Vec = feet.source(s).let { n -> if (n == Near.FAR) p.ankle(n) - p.farShift else p.ankle(n) }

    /**
     * Pôle du genou repris du profil : le genou plie du côté où le profil le plie (hip thrust : vers le plafond,
     * dips : vers l'avant), ouvert dans l'axe du pied. Le pôle par défaut (la pointe du pied) ne vaut que debout.
     */
    fun kneeFromProfile(p: Pose, feet: Feet): (Side, Vec3) -> Vec3 = { s, f ->
        val n = feet.source(s)
        val d = Vec3.of(p.knee(n) - p.hipOf(n)).normalized()
        d + Vec3(0f, 0f, f.z)
    }

    /**
     * Poignet tenu à une flexion de coude ≤ [maxFlexDeg] : si l'épaule est trop proche de la cible (rack, charge
     * contre la poitrine), la cible recule le long de [away] jusqu'à la distance minimale des deux os. Jamais un os
     * raccourci, jamais une limite relâchée : c'est la charge qui se place, et l'écart est rendu à l'appelant.
     */
    fun clearFlexion(shoulder: Vec3, wrist: Vec3, away: Vec3, maxFlexDeg: Float): Vec3 {
        val inner = Math.toRadians((180f - maxFlexDeg).toDouble())
        val min = sqrt((Bones.UPPER_ARM * Bones.UPPER_ARM + Bones.FOREARM * Bones.FOREARM -
            2 * Bones.UPPER_ARM * Bones.FOREARM * kotlin.math.cos(inner).toFloat()))
        if (wrist.distanceTo(shoulder) >= min) return wrist
        val u = away.normalized(); val d = wrist - shoulder
        // |d + u t| = min, t ≥ 0.
        val b = d dot u; val c = (d dot d) - min * min
        val t = -b + sqrt((b * b - c).coerceAtLeast(0f))
        return wrist + u * t
    }

    /** Ce que chaque exercice décide pour un bras : le poignet (cible) et le choix du coude sur son cercle. */
    fun interface ElbowRule { fun pick(side: Side, reach: IK3.Reach, shoulder: Vec3, wrist: Vec3, trunk: Pose3D): Vec3 }

    /**
     * Posture 3D à partir de la posture de profil [p] : tronc, bassin, tête repris (décalés de [lift]),
     * jambes et bras résolus en 3D. [wrists] : cibles des poignets par côté.
     */
    fun pose(
        p: Pose, lift: Vec, feet: Feet, wrists: Map<Side, Vec3>, elbow: ElbowRule,
        kneePole: (Side, Vec3) -> Vec3 = { _, f -> f },
    ): Pose3D {
        val pelvis = Vec3.of(p.hip + lift)
        val axis = Vec3.of(p.trunkAxis); val front = Vec3.of(p.trunkFront)
        val right = (axis cross front).normalized()
        val headUp = Vec3.of(Vec.dir(p.head))
        val headFront = Vec3.of(Vec.dir(p.head).rot(deg(90f) * p.facing))
        val bare = Pose3D(pelvis, axis, front, Vec3.of(p.neckBase + lift), Vec3.of(p.headPivot + lift), headUp, headFront,
            emptyMap(), emptyMap(), p.grip)
        val legs = Side.entries.associateWith { s ->
            val f2 = Vec.dir(p.foot.getValue(feet.source(s))); val n2 = f2.rot(deg(90f) * p.facing)
            val hip = pelvis + right * (s.sign * Body3D.HIP_HALF)
            val f = if (feet.toeOutOnSole) rotAbout(Vec3.of(f2), -Vec3.of(n2), s.sign * deg(feet.toeOutDeg)) else rotY(Vec3.of(f2), s.sign * deg(feet.toeOutDeg))
            val n = if (feet.toeOutOnSole) Vec3.of(n2) else rotY(Vec3.of(n2), s.sign * deg(feet.toeOutDeg))
            var ankle = Vec3.of(ankle2(p, feet, s) + if (feet.free) lift else Vec(0f, 0f), s.sign * feet.half)
            if (feet.free) {
                // Jambes libres (suspension) : la cheville suit la jambe, ramenée à portée sans rien allonger.
                val d = ankle - hip
                if (d.length > R_LEG) ankle = hip + d.normalized() * R_LEG
            }
            val knee = IK3.twoBone(hip, ankle, Bones.THIGH, Bones.SHANK).circle.toward(kneePole(s, f))
            val reached = knee + (ankle - knee).normalized() * Bones.SHANK
            val ball = reached + f * Body3D.BALL_FRONT + n * Bones.ANKLE_HEIGHT
            val toe = feet.tuckedFloorY?.let { y ->
                // Orteils repliés : de l'avant-pied jusqu'au sol, vers l'avant, à leur longueur.
                val drop = (y - ball.y).coerceIn(0f, Body3D.TOES - 1f)
                val fwd = Vec3(f.x, 0f, f.z).normalized()
                ball + fwd * sqrt(Body3D.TOES * Body3D.TOES - drop * drop) + Vec3.DOWN * drop
            } ?: (reached + f * Body3D.TOE_FRONT + n * (Bones.ANKLE_HEIGHT - Body3D.TOE_DROP))
            Leg3(hip, knee, reached, reached + f * -Body3D.HEEL_BACK + n * Bones.ANKLE_HEIGHT, ball, toe)
        }
        val shoulderMid = Vec3.of(p.shoulder + lift)
        val arms = Side.entries.associateWith { s ->
            val sh = shoulderMid + right * (s.sign * Body3D.SHOULDER_HALF)
            val target = wrists.getValue(s)
            val reach = IK3.twoBone(sh, target, Bones.UPPER_ARM, Bones.FOREARM)
            val e = elbow.pick(s, reach, sh, target, bare)
            // Coude posé sur le cercle : le poignet est l'extrémité atteinte, à longueur exacte.
            val w = e + (reach.end - e).normalized() * Bones.FOREARM
            val hand = if (p.grip == Pose.Grip.FLAT) w + Vec3.of(Vec.dir(p.hand.getValue(Near.NEAR))) * Body3D.HAND
            else w + (w - e).normalized() * Body3D.HAND
            Arm3(sh, e, w, hand)
        }
        return bare.copy(legs = legs, arms = arms)
    }

    /**
     * Mode d'appui d'un pied sur une surface horizontale (sol, box, banc).
     * FLAT = talon + avant-pied ; BALL = avant-pied seul ; DORSUM = dessus du pied (bulgare).
     */
    enum class FootSupport { FLAT, BALL, DORSUM }

    /** Contacts d'un pied sur une surface horizontale à [supportY]. */
    fun footOnSupport(
        pose: Pose3D, s: Side, supportY: Float, whatFr: String,
        support: FootSupport = FootSupport.FLAT,
    ): List<Invariants3.Contact> {
        val l = pose.leg(s)
        return when (support) {
            FootSupport.FLAT -> listOf(
                Invariants3.Contact("talon ${s.labelFr} $whatFr", l.heel, Vec3(l.heel.x, supportY, l.heel.z)),
                Invariants3.Contact("avant-pied ${s.labelFr} $whatFr", l.ball, Vec3(l.ball.x, supportY, l.ball.z)),
            )
            FootSupport.BALL -> listOf(
                Invariants3.Contact("avant-pied ${s.labelFr} $whatFr", l.ball, Vec3(l.ball.x, supportY, l.ball.z)),
            )
            FootSupport.DORSUM -> listOf(
                Invariants3.Contact("dessus du pied ${s.labelFr} $whatFr", l.ball, Vec3(l.ball.x, supportY, l.ball.z)),
            )
        }
    }

    /** Contacts des pieds posés à plat (talon et avant-pied au sol). */
    fun feetOnFloor(pose: Pose3D, floorY: Float): List<Invariants3.Contact> = Side.entries.flatMap { s ->
        val l = pose.leg(s)
        listOf(Invariants3.Contact("talon ${s.labelFr} au sol", l.heel, Vec3(l.heel.x, floorY, l.heel.z)),
            Invariants3.Contact("avant-pied ${s.labelFr} au sol", l.ball, Vec3(l.ball.x, floorY, l.ball.z)))
    }

    /**
     * L-CL-44 — appuis qui apparaissent/disparaissent : ne déclare un contact que si le point
     * du corps est réellement à portée de la surface (pas de contact inventé en vol / swing).
     */
    fun planted(bodyY: Float, supportY: Float, tol: Float = 0.6f) = kotlin.math.abs(bodyY - supportY) < tol

    /** Pied planté (FLAT / BALL) seulement si réellement posé ; sinon liste vide. */
    fun footContactsIfPlanted(
        pose: Pose3D, s: Side, supportY: Float, whatFr: String, tol: Float = 0.6f,
    ): List<Invariants3.Contact> {
        val l = pose.leg(s)
        val heel = planted(l.heel.y, supportY, tol)
        val ball = planted(l.ball.y, supportY, tol)
        return when {
            heel && ball -> footOnSupport(pose, s, supportY, whatFr, FootSupport.FLAT)
            ball -> footOnSupport(pose, s, supportY, whatFr, FootSupport.BALL)
            else -> emptyList()
        }
    }

    /** Orteils au sol seulement s'ils y sont réellement (planche / burpee / bear). */
    fun toesIfPlanted(pose: Pose3D, s: Side, floorY: Float, whatFr: String = "au sol", tol: Float = 0.6f): List<Invariants3.Contact> {
        val t = pose.leg(s).toe
        return if (planted(t.y, floorY, tol))
            listOf(Invariants3.Contact("orteils ${s.labelFr} $whatFr", t, Vec3(t.x, floorY, t.z)))
        else emptyList()
    }

    /** Mains au sol seulement si les poignets y sont réellement. */
    fun handsIfPlanted(
        pose: Pose3D, targets: Map<Side, Vec3>, floorY: Float, whatFr: String = "au sol", tol: Float = 0.6f,
    ): List<Invariants3.Contact> = Side.entries.flatMap { s ->
        val w = pose.arm(s).wrist
        if (planted(w.y, floorY, tol) || planted(w.y, targets.getValue(s).y, tol))
            listOf(Invariants3.Contact("main ${s.labelFr} $whatFr", w, Vec3(targets.getValue(s).x, floorY, targets.getValue(s).z)))
        else emptyList()
    }


    /**
     * Abaissement du corps (vers le bas, ≥ 0) pour que des pieds posés restent à portée de jambes
     * tendues : pieds plus écartés que les hanches, le bassin est un peu plus bas que sur le profil.
     */
    fun legLift(p: Pose, feet: Feet): Float {
        if (feet.free) return 0f
        val right = (Vec3.of(p.trunkAxis) cross Vec3.of(p.trunkFront)).normalized()
        return Side.entries.maxOf { s ->
            val hip = Vec3.of(p.hip) + right * (s.sign * Body3D.HIP_HALF)
            val ankle = Vec3.of(ankle2(p, feet, s), s.sign * feet.half)
            val dx = ankle.x - hip.x; val dz = ankle.z - hip.z
            (ankle.y - sqrt((R_LEG * R_LEG - dx * dx - dz * dz).coerceAtLeast(0f)) - hip.y).coerceAtLeast(0f)
        }
    }

    /** Écartement du coude vu de dessus (voir [Angles3.elbowFlare]) pour un coude candidat. */
    fun flare(t: Pose3D, s: Side, shoulder: Vec3, elbow: Vec3): Float {
        val d = inPlane(elbow - shoulder, t.front)
        return Math.toDegrees(kotlin.math.atan2(((d dot t.right) * s.sign).toDouble(), (d dot -t.axis).toDouble())).toFloat()
    }

    fun wristsOn(pose: Pose3D, targets: Map<Side, Vec3>, whatFr: String): List<Invariants3.Contact> = Side.entries.map { s ->
        Invariants3.Contact("main ${s.labelFr} $whatFr", pose.arm(s).wrist, targets.getValue(s))
    }

    fun cm(units: Float) = "${(units * UNIT_MM / 10f).roundToInt()} cm"
    fun degFr(v: Float) = "${v.roundToInt()}°"

    /** Hauteur (y) du poignet à l'allonge, au-dessus ([above]) ou au-dessous de l'épaule. */
    fun reachY(shoulder: Vec3, wx: Float, wz: Float, above: Boolean): Float {
        val dx = wx - shoulder.x; val dz = wz - shoulder.z
        val h = sqrt((R_ARM * R_ARM - dx * dx - dz * dz).coerceAtLeast(0f))
        return if (above) shoulder.y - h else shoulder.y + h
    }
}

/**
 * Développé couché. Largeur de prise **déduite** de la consigne du guide : « en bas du mouvement,
 * avant-bras verticaux, de face comme de profil ». Mains fixes sur la barre pendant toute la
 * répétition. En bas, le coude est sous le poignet (avant-bras vertical vu des pieds) ; pendant la
 * descente il garde **l'écartement du bas** (« coudes à 45–70° du buste ») : sous le poignet dès le
 * début de la descente, il s'ouvrait à 86°, ce que la courbe de lecture a montré.
 * En haut, bras tendus à cette largeur, la barre ne monte pas aussi haut que sur le profil d'origine.
 */
object Bench3D : Motion3D {
    override val motion = BenchPress
    private const val WRIST_BELOW_BAR = 18f
    private val feet = Solve3.Feet(half = 110f, toeOutDeg = 15f)

    /** Demi-largeur de prise (centre des mains) : celle du mouvement plan, qui en règle aussi les crochets. */
    val gripHalf: Float get() = BenchPress.gripHalf3D

    override val only3DFaults = listOf(Fault3.ELBOWS_FLARED)

    override val settings: List<Setting3> = listOf(
        Setting3("grip", "Largeur de prise", "${Solve3.cm(gripHalf * 2)} entre les centres des mains",
            "Déduite de « en bas, avant-bras verticaux, de face comme de profil »."),
        Setting3("feet", "Pieds", "${Solve3.cm(feet.half * 2)} entre les chevilles, pointes ouvertes de ${feet.toeOutDeg.roundToInt()}°",
            "« Un peu plus écartés que les hanches, à peu près sous les genoux »."),
    )

    override fun base(phase: Float, fault: Fault3?) =
        if (fault == Fault3.ELBOWS_FLARED) BenchPress.sagittalFault(FaultKind.BAR_TOO_HIGH, phase)!! else super.base(phase, fault)

    /** Poignets sur la barre à cette phase, ramenés à l'allonge réelle si le profil les plaçait trop haut. */
    private fun wrists(p: Pose): Map<Side, Vec3> {
        val w = p.wrist(Near.NEAR)
        val sh = Vec3.of(p.shoulder, Body3D.SHOULDER_HALF)
        val y = maxOf(w.y, Solve3.reachY(sh, w.x, gripHalf, above = true))
        return Side.entries.associateWith { s -> Vec3(w.x, y, s.sign * gripHalf) }
    }

    private val forearmVertical = Solve3.ElbowRule { s, reach, _, w, _ ->
        reach.circle.onPlane(Vec3.Z, w.z).maxByOrNull { it.y } ?: reach.circle.toward(Vec3.Z * s.sign.toFloat() + Vec3.DOWN * 0.3f)
    }

    /** L'écartement du bas, avant-bras verticaux de face comme de profil (≈ 67° sur ce gréement). */
    val bottomFlareDeg: Float by lazy { Angles3.elbowFlare(solve(BenchPress.sagittal(1f), forearmVertical).first, Side.RIGHT)!! }

    /**
     * Le coude garde l'écartement du bas ; un faible rappel vers l'avant-bras vertical vu des pieds (la
     * consigne du bas, nulle en bas) départage les coudes possibles quand le bras est presque tendu.
     */
    private val keepsBottomFlare = Solve3.ElbowRule { s, reach, sh, w, t ->
        val axis = reach.circle.center
        reach.circle.argmin { e ->
            val d = Solve3.flare(t, s, sh, e) - bottomFlareDeg
            val f = w - e
            val front = Math.toDegrees(kotlin.math.atan2(kotlin.math.abs(f.z).toDouble(), kotlin.math.abs(f.y).toDouble())).toFloat()
            // Le coude plie du côté du sol, jamais vers le plafond (rappel continu : symétrie gauche–droite exacte).
            // Mesuré depuis le centre du cercle des coudes : seule la direction du pli compte, pas la pente du bras.
            val up = ((e - axis) dot t.front).coerceAtLeast(0f)
            d * d + FOREARM_WEIGHT * front * front + 1e3f * up * up
        }
    }
    private const val FOREARM_WEIGHT = 0.02f

    /** Faute : coudes en T, bras perpendiculaires au tronc (écartement ≈ 90° vu de dessus). */
    private val elbowsT = Solve3.ElbowRule { s, reach, sh, _, t ->
        reach.circle.onPlane(t.axis, sh dot t.axis).maxByOrNull { it.y } ?: reach.circle.toward(Vec3.Z * s.sign.toFloat())
    }

    private fun solve(p: Pose, rule: Solve3.ElbowRule): Pair<Pose3D, Map<Side, Vec3>> {
        val w = wrists(p)
        return Solve3.pose(p, Vec(0f, 0f), feet, w, rule) to w
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        // « Barre trop haute » : le guide dit « coudes à 90° » ; la 3D le dessine ainsi (même règle que les coudes en T).
        val tee = fault == Fault3.ELBOWS_FLARED || fault?.sagittal == FaultKind.BAR_TOO_HIGH
        val (pose, w) = solve(p, if (tee) elbowsT else keepsBottomFlare)
        val barY = w.getValue(Side.RIGHT).y - WRIST_BELOW_BAR
        val bar = Bar3(Vec3(w.getValue(Side.RIGHT).x, barY, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, BenchPress.floorY),
            barShiftMm = (w.getValue(Side.RIGHT).y - p.wrist(Near.NEAR).y) * UNIT_MM)
    }
}

/** Barre olympique : 2,20 m, disques à partir de ±66 cm du centre (repère de l'atlas). */
internal const val BAR_HALF = 574f

/**
 * Traction. Le corps pend aux mains : s'il est trop bas pour l'allonge réelle des bras écartés, il
 * remonte (jamais un bras allongé). Prise choisie pour qu'en haut, à la hauteur d'épaules du profil
 * (menton au-dessus de la barre), le coude reste sous 140° de flexion : à 51 cm il en faudrait 150.
 */
object PullUp3D : Motion3D {
    override val motion = PullUp
    private val BAR = Vec(520f, 118f)
    /**
     * ≈ 77 cm entre les centres des mains, ≈ 1,6 × la largeur des épaules. Sur ce gréement, c'est l'écart où, menton
     * au-dessus de la barre, l'avant-bras reste proche de la verticale vu de face (≈ 15°) avec le coude sur le côté du
     * buste et sous 140° de flexion ; plus serrée, le coude passerait loin à l'extérieur de la main.
     */
    val gripHalf = 200f
    /** Le coude ne passe pas devant la poitrine : au plus ≈ 12 cm devant l'épaule (bord du buste vu de profil). */
    private const val ELBOW_AHEAD_MAX = 64f
    private val feet = Solve3.Feet(half = 30f, toeOutDeg = 6f, free = true)
    override val only3DFaults = listOf(Fault3.GRIP_TOO_WIDE)

    override val settings = listOf(
        Setting3("grip", "Largeur de prise", "${Solve3.cm(gripHalf * 2)} entre les centres des mains",
            "« Un peu plus écartées que les épaules » ; plus serrée, le coude dépasserait 140° de flexion en haut."),
        Setting3("legs", "Jambes", "Serrées, pendantes", "« Gainage, sans élan »."),
    )

    private fun half(fault: Fault3?) = if (fault == Fault3.GRIP_TOO_WIDE) gripHalf * 1.4f else gripHalf

    /** Remontée du corps nécessaire pour que les épaules soient à portée des mains (≤ 0 vers le haut). */
    private fun lift(p: Pose, half: Float): Vec {
        val sh = Vec3.of(p.shoulder, Body3D.SHOULDER_HALF)
        val w = Vec3(BAR.x, BAR.y + 18f, half)
        val lowest = Solve3.reachY(w, sh.x, sh.z, above = false)
        return Vec(0f, minOf(0f, lowest - sh.y))
    }

    /**
     * Prise en pronation, « coudes vers les hanches » (L-CL-23, revue 0.47) : vu de face, l'avant-bras aussi proche de
     * la verticale que le permet le gréement ; le coude reste sur le côté du buste, jamais porté devant la poitrine
     * (schéma de la supination), jamais au-dessus de l'épaule.
     */
    private val rule = Solve3.ElbowRule { s, reach, sh, w, t ->
        reach.circle.argmin { e ->
            // Inclinaison de l'avant-bras vu de face (y vers le bas) : 0 = vertical, > 0 = main à l'extérieur du coude.
            val f = w - e
            val tilt = Math.toDegrees(kotlin.math.atan2((f.z * s.sign).toDouble(), (-f.y).toDouble())).toFloat()
            val ahead = (((e - sh) dot t.front) - ELBOW_AHEAD_MAX).coerceAtLeast(0f)
            val above = (sh.y - 10f - e.y).coerceAtLeast(0f)
            tilt * tilt + 200f * ahead * ahead + 1e4f * above * above
        }
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        val h = half(fault)
        val w = Side.entries.associateWith { s -> Vec3(BAR.x, BAR.y + 18f, s.sign * h) }
        val lift = lift(p, h)
        val pose = Solve3.pose(p, lift, feet, w, rule)
        return Frame3(pose, Bar3(Vec3(BAR.x, BAR.y, 0f), Vec3.Z, 8f, 330f, plates = false), Solve3.wristsOn(pose, w, "sur la barre fixe"),
            bodyShiftMm = -lift.y * UNIT_MM)
    }
}

/**
 * Squat arrière. Pieds « à peu près à la largeur des épaules, pointes ouvertes de 15 à 30° »,
 * genoux dans l'axe des pointes (choisis ainsi, et vérifiés). Barre sur le haut du dos, le long des
 * épaules ; mains assez larges pour que le coude ne dépasse pas sa flexion plausible. Debout, jambes
 * tendues pieds écartés : le bassin est un peu plus bas que sur le profil.
 */
object Squat3D : Motion3D {
    override val motion = BackSquat
    private val feet = Solve3.Feet(half = 105f, toeOutDeg = 22f)
    val gripHalf = 200f
    override val only3DFaults = listOf(Fault3.KNEES_IN)

    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(feet.half * 2)} entre les chevilles, pointes ouvertes de ${feet.toeOutDeg.roundToInt()}°",
            "« À peu près à la largeur des épaules, pointes ouvertes de 15 à 30° »."),
        Setting3("knees", "Genoux", "Dans l'axe des pointes", "« Les genoux suivent la direction des pointes de pieds »."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les centres des mains",
            "« Aussi serrée que les épaules le permettent » : plus serrée, le coude dépasserait sa flexion plausible sur ce gréement."),
    )

    private val rule = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.axis - t.front * 0.4f) }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        val lift = Vec(0f, Solve3.legLift(p, feet))
        val w2 = p.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * gripHalf) }
        // Faute : le genou part vers l'intérieur du pied au lieu de suivre la pointe.
        val pole: (Side, Vec3) -> Vec3 = if (fault == Fault3.KNEES_IN) { s, f -> f - Vec3.Z * (0.32f * s.sign) } else { _, f -> f }
        val solved = Solve3.pose(p, lift, feet, w, rule, pole)
        // Talons levés (faute) : le pied pivote, l'avant-pied doit rester au sol — tout le corps descend d'autant.
        val down = if (fault?.releases?.contains("talon") == true) BackSquat.floorY!! - Side.entries.maxOf { solved.leg(it).ball.y } else 0f
        val d = Vec3(0f, down, 0f)
        val pose = if (down == 0f) solved else solved.map { it + d }
        val grips = w.mapValues { it.value + d }
        val barAt = BackSquat.tracked(p) + lift
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f) + d, pose.right, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, grips, "sur la barre") + Solve3.feetOnFloor(pose, BackSquat.floorY!!),
            bodyShiftMm = (lift.y + down) * UNIT_MM, barShiftMm = (lift.y + down) * UNIT_MM)
    }
}

/**
 * Soulevé de terre. Pieds « à peu près de la largeur des hanches, pointes légèrement ouvertes » ;
 * mains « juste à l'extérieur des tibias » : la largeur de prise est **déduite** du passage des
 * genoux. Bras tendus, la barre pend aux mains ; au départ elle est posée au sol : bras écartés, le
 * corps descend d'autant pour l'atteindre.
 */
object Deadlift3D : Motion3D {
    override val motion = Deadlift
    private val feet = Solve3.Feet(half = 52f, toeOutDeg = 10f)
    /** Rayon du genou et demi-largeur de la main, en unités (conception). */
    private const val KNEE_R = 30f
    private const val HAND_HALF = 23f
    private const val WRIST_ABOVE_BAR = 18f

    val gripHalf: Float = run {
        val probe = Side.entries.associateWith { s -> Vec3(0f, 0f, s.sign * Body3D.SHOULDER_HALF) }
        val widest = (0..20).maxOf { k ->
            val p = Deadlift.sagittal(k / 20f)
            val w = p.wrist(Near.NEAR)
            Solve3.pose(p, Vec(0f, Solve3.legLift(p, feet)), feet, probe.mapValues { (_, v) -> Vec3(w.x, w.y, v.z) }, { _, r, _, _, t -> r.circle.toward(-t.front) })
                .leg(Side.RIGHT).knee.z
        }
        widest + KNEE_R + 6f + HAND_HALF
    }

    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(feet.half * 2)} entre les chevilles, pointes ouvertes de ${feet.toeOutDeg.roundToInt()}°",
            "« À peu près de la largeur des hanches, pointes légèrement ouvertes »."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les centres des mains",
            "Déduite de « mains juste à l'extérieur des tibias » : les bras passent à l'extérieur des genoux."),
    )

    private val rule = Solve3.ElbowRule { s, reach, _, _, t -> reach.circle.toward(-t.front + Vec3.Z * (0.2f * s.sign)) }

    /** Poignet bras tendus sous l'épaule (abaissée de [drop]) : y. */
    private fun hangY(p: Pose, drop: Float) = Solve3.reachY(Vec3.of(p.shoulder + Vec(0f, drop), Body3D.SHOULDER_HALF), p.wrist(Near.NEAR).x, gripHalf, above = false)

    /** Ce qu'il faut descendre de plus, au départ, pour que la barre posée au sol soit atteinte bras tendus. */
    private val floorDrop: Float = run {
        val p = Deadlift.sagittal(1f)
        val drop = Solve3.legLift(p, feet)
        (p.wrist(Near.NEAR).y - hangY(p, drop)).coerceAtLeast(0f)
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        val e = phase.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val drop = Solve3.legLift(p, feet) + floorDrop * e
        val y = hangY(p, drop)
        val w2 = p.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, y, s.sign * gripHalf) }
        val pose = Solve3.pose(p, Vec(0f, drop), feet, w, rule)
        val barAt = Vec(w2.x, y + WRIST_ABOVE_BAR)
        return Frame3(pose, Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true),
            Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, Deadlift.floorY!!),
            bodyShiftMm = drop * UNIT_MM, barShiftMm = kotlin.math.abs(y - w2.y) * UNIT_MM)
    }
}

/**
 * Pompe. Mains « un peu plus larges que les épaules », pieds écartés de la largeur des hanches (le
 * guide le permet) ; coudes « vers l'arrière en diagonale, à environ 45° du buste vus de dessus » :
 * l'écartement est **résolu** à 45° (le coude cherché sur son cercle), jamais du côté du sol.
 */
object PushUp3D : Motion3D {
    override val motion = PushUp
    val handHalf = Body3D.SHOULDER_HALF + 44f
    private val feet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = PushUp.floorY)
    /** Écartement visé du coude (guide : ≈ 45° vu de dessus). */
    const val FLARE_DEG = 45f
    override val only3DFaults = listOf(Fault3.ELBOWS_FLARED)

    override val settings = listOf(
        Setting3("hands", "Mains", "${Solve3.cm(handHalf * 2)} entre les centres des mains", "« Un peu plus larges que les épaules »."),
        Setting3("elbows", "Coudes", "≈ ${FLARE_DEG.roundToInt()}° du buste, vus de dessus", "« Vers l'arrière en diagonale, à environ 45° du buste »."),
        Setting3("feet", "Pieds", "Largeur des hanches", "« Pieds joints, ou écartés de la largeur des hanches »."),
    )

    /**
     * Coude à l'écartement visé ; il plie vers le haut et l'arrière, jamais vers le sol : le côté du
     * cercle tourné vers l'avant du tronc (le sol, en appui facial) est exclu.
     */
    private fun rule(flare: Float) = Solve3.ElbowRule { s, reach, sh, _, t ->
        reach.circle.argmin { e -> kotlin.math.abs(Solve3.flare(t, s, sh, e) - flare) + if (((e - reach.circle.center) dot t.front) > 0f) 1000f else 0f }
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val p = base
        val w2 = p.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pose = Solve3.pose(p, Vec(0f, 0f), feet, w, rule(if (fault == Fault3.ELBOWS_FLARED) 88f else FLARE_DEG))
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "au sol") + Side.entries.map { s ->
            pose.leg(s).toe.let { t -> Invariants3.Contact("orteils ${s.labelFr} au sol", t, Vec3(t.x, PushUp.floorY, t.z)) } })
    }
}

object Motions3D {
    val ALL: List<Motion3D> = listOf(Bench3D, PullUp3D, Squat3D, PushUp3D, Deadlift3D, BarRow3D, BarRdl3D, LegPress3D, LatPulldown3D, Farmer3D, DbStepUp3D, ReverseLunge3D, HipThrust3D, FrontPlank3D, Burpee3D, BoxJump3D)
    /**
     * Candidats L-CL-37 (fichier [Lcl37Motions3D]) — **hors** [ALL] pour préserver
     * `Rig3DTest.identitiesMatchTheProfileGuides` (égalité ALL ↔ ExerciseMotions.ALL).
     * Codex, à l'admission : déplacer chaque id retenu vers [ALL] **et** ExerciseMotions.ALL
     * (+ Guides.IDS). Utiliser `ofCandidate` pour les candidats (pas `of`).
     */
    val CANDIDATES: List<Motion3D> = listOf(
        StrictPress3D, Dips3D, GobletSquat3D,
        DeadHang3D, BulgarianSplit3D, BearCrawl3D, HangingKnee3D,
        SledPush3D, SledPull3D,
        // Lot L-CL-48 : trois exercices sans guide, choisis par fréquence dans les modèles de séances.
        BodySquat3D, ScapPull3D, Walk3D,
        // Lot L-CL-49 : cinq exercices sans guide, choisis par fréquence puis par ordre alphabétique.
        Calf3D, DiamondPushUp3D,
        // Lot L-CL-50 : lot 5, reprises et nouveaux exercices.
        BarCurl3D, BicepsCurl3D, BoxSquat3D, FrontRaise3D, HipHinge3D,
        // Reprises du lot 5 : bird_dog et db_lunge, corrigees sur le moteur 3D.
        BirdDog3D, DbLunge3D,
        // Lot L-CL-51 : trois nouveaux exercices sans guide.
        DbPress3D, GoodMorning3D, TricepsPushdown3D,
        // Lot L-CL-52 : lot 7, cinq mobilités sans guide.
        Ankle3D, Breathing3D, WallSlide3D, LegSwing3D, CatCow3D,
        // Lot L-CL-53 : lot 8, cinq exercices sans guide.
        KbSwing3D, HipStretch3D, DeadBug3D, Bridge3D, SitStand3D,
        // Lot L-CL-54 : lot 9, cinq exercices sans guide.
        ArchHold3D, BroadJump3D, BurpeeStep3D, ChestBar3D, Crunch3D,
        // Lot L-CL-55 : lot 10, cinq exercices au sol sans guide.
        HollowHold3D, HollowRock3D, ReverseCrunch3D, SingleBridge3D, ScapPushup3D,
        DbBench3D, HollowTuck3D, MountainClimber3D, CalfSeated3D, DbRow3D,
        KneePushup3D, ArmCircle3D, Pullover3D, DoubleCalf3D, KneeMarch3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        KneePushup3D, ArmCircle3D, Pullover3D, DoubleCalf3D, KneeMarch3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        KneePushup3D, ArmCircle3D, Pullover3D, DoubleCalf3D, KneeMarch3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        InclinePushup3D, CouchStretch3D, ShoulderTap3D, FrontSquat3D, StepUp3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        PikePushup3D, SumoSquat3D, SingleRdl3D, TricepsKickback3D, Chinup3D,
        SplitSquat3D, KbDeadlift3D, Situp3D, NeutralPullup3D, LSit3D,
        // Lot L-CL-61 : lot 16 — le gainage latéral, avec son modèle 3D dédié.
        SidePlank3D,
    )
    /**
     * Ancien parking L-CL-42 « études » : vide depuis L-CL-43 (bulgarian_split / db_step_up
     * tiennent les invariants stricts). Conservé pour les lecteurs historiques.
     */
    val LCL42_STUDIES: List<Motion3D> = emptyList()
    /**
     * Ids dont la 3D n'est pas jugée fidèle pour une admission stricte : vide depuis le lot moteur 3D (26/10), les
     * candidats (dont machines L-CL-41) tiennent les invariants stricts (`CandidateGuides3DTest`). L'admission reste
     * une décision de Codex.
     */
    val CANDIDATE_UNFAITHFUL_3D_IDS: List<String> = emptyList()
    /**
     * Ancien parking « études moteur » : vide depuis L-CL-41 (machines déplacées vers [CANDIDATES] après consignes
     * mesurables + faute dessinable). Conservé pour ne pas casser les lecteurs du rapport moteur.
     */
    val MACHINE_STUDIES: List<Motion3D> = emptyList()
    /** Admis seulement — les candidats restent hors projection jusqu'à admission Codex. */
    fun of(exerciseId: String) = ALL.firstOrNull { it.exerciseId == exerciseId }
    fun ofCandidate(exerciseId: String) = CANDIDATES.firstOrNull { it.exerciseId == exerciseId }
    /**
     * Résolution par id, **admis ou candidats** : une biblio couvre les deux cohortes (le
     * burpee et le box jump sont admis, le bear crawl et la suspension au genou sont
     * candidats). Sans cette porte, un exercice admis sortait du contrôle strict.
     */
    fun ofAny(exerciseId: String) = of(exerciseId) ?: ofCandidate(exerciseId)
}
