package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.Point
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-56 (lot 11) : `db_bench`, `hollow_tuck`, `mountain_climber`, `calf_seated`,
 * `db_row`.
 *
 * Cinq exercices de profil : deux forces de bras, deux gainsages au sol et un mollet assis.
 * Chacun reprend un modèle **déjà validé** (développé couché, enroulement abdominal, planche à
 * quatre pattes, position assise) plutôt qu'une géométrie neuve.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L56_FLOOR = 930f

// ─── db_bench : développé couché aux haltères ────────────────────────────────

/**
 * Développé couché aux haltères : **même position allongée que le développé couché admis**
 * (banc, tête à gauche, pieds à droite, ventral vers le plafond). La seule différence est la
 * charge : deux haltères dans les mains au lieu d'une barre, donc une prise **étroite** (les
 * mains à la largeur des épaules) et des coudes légèrement tournés vers les hanches.
 */
object DbBench : ExerciseMotion {
    override val exerciseId = "db_bench"
    override val nameFr = "Développé couché aux haltères"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haltère"
    override val floorY = L56_FLOOR

    private val benchTop = L56_FLOOR - Equipment2027.BENCH_TOP
    private val hip = Vec(640f, benchTop - 64f)
    private val trunk = PI.toFloat()
    private val shoulder = Vec(hip.x - Bones.SHOULDER.y, hip.y - Bones.SHOULDER.x)

    /** Haut : les haltères au-dessus de la poitrine, les bras presque tendus. */
    private val top = Vec(shoulder.x + 8f, shoulder.y - (Bones.UPPER_ARM + Bones.FOREARM) + 10f - 18f)

    /** Bas : au niveau du bas des pectoraux, un peu vers les hanches. */
    private val bottom = Vec(shoulder.x + 62f, hip.y - 64f)

    /**
     * Pieds à plat sous les genoux : le milieu du pied tombe à l'aplomb du genou (même
     * recherche que le développé couché admis).
     */
    private val ankle: Vec = run {
        val y = L56_FLOOR - Bones.ANKLE_HEIGHT
        (760..960).map { x -> Vec(x.toFloat(), y) }.minBy { a ->
            val p = solve(0f, a)
            kotlin.math.abs((a.x + 34f) - p.knee(Near.NEAR).x + 6f)
        }
    }

    override val phases = listOf(
        Phase(0f, "Départ", "Haltères au-dessus de la poitrine, poignets dans l'axe."),
        Phase(0.35f, "Descente", "Les haltères descendent, les coudes vers les hanches."),
        Phase(0.7f, "Bas", "Les haltères marquent une pause au bas de la poitrine."),
        Phase(1f, "Poussée", "Les haltères remontent vers le départ, sans rebond."),
    )

    private fun db(p: Float): Vec =
        Vec(lerp(top.x, bottom.x, Math.pow(p.toDouble(), 1.6).toFloat()), lerp(top.y, bottom.y, ease(p)))

    private fun solve(p: Float, ankleAt: Vec = ankle, dbAt: Vec = db(p)): Pose = solveSplitPose(
        hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(2f),
        ankleNear = ankleAt, ankleFar = ankleAt + FAR,
        footNear = deg(180f), footFar = deg(180f),
        // Genou : le plus haut (le mollet reste au-dessus du sol).
        knee = { -it.y },
        // L'haltère est dans la main : le poignet est au point de la charge.
        wristNear = dbAt, wristFar = dbAt + FAR,
        handNear = null,
        // Coudes légèrement vers les hanches : le coude se pose du côté des pieds.
        elbow = { it.x },
        farOffset = FAR,
    )

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les fesses quittent le banc : le bassin s'enfonce et le tronc se replie.
        FaultKind.HIPS_OFF_BENCH -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 54f), trunk = deg(186f), neck = deg(190f), head = deg(188f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.x },
                farOffset = FAR,
            )
        }
        // Coudes verrouillés : le buste se redresse et les épaules montent vers les oreilles.
        FaultKind.LOCKOUT_HYPEREXTENSION -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(172f), neck = deg(176f), head = deg(174f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.x },
                farOffset = FAR,
            )
        }
        // Le bas du dos cambre : les pieds décollent et le bassin se pose plus haut.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(172f), neck = deg(176f), head = deg(174f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.x },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.CHEST_CONTACT -> pose.wrist(Near.NEAR)
        Anchor.BENCH -> Vec(hip.x, benchTop)
        Anchor.FLOOR -> Vec(ankle.x, L56_FLOOR)
        Anchor.SHOULDER -> pose.shoulder
        Anchor.PELVIS -> pose.hip
        else -> null
    }

    /** Le banc dépasse le corps : il doit rester dans le cadre de la planche. */
    override fun extraBounds(): List<Vec> = listOf(Vec(650f, benchTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L56_FLOOR, 470f, 830f, equipmentColors, ops)
    }
}

// ─── hollow_tuck : gainage creux groupé ─────────────────────────────────────

/**
 * Gainage creux groupé : allongé sur le dos, **les genoux ramenés vers le ventre**, les épaules
 * décollent à peine et les bras restent dirigés vers les pieds.
 *
 * Même convention allongée que l'enroulement abdominal du lot 9 (`Crunch`) : tronc à 180°, tête
 * à gauche, pieds à droite, ventral vers le plafond ; l'enroulement fait **monter** les épaules,
 * donc l'axe hanche → épaule pivote vers 180° + 26°.
 */
object HollowTuck : ExerciseMotion {
    override val exerciseId = "hollow_tuck"
    override val nameFr = "Gainage creux groupé"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "épaules"
    override val floorY = L56_FLOOR

    private val hip = Vec(600f, L56_FLOOR - 46f)
    /** Genoux ramenés au-dessus des hanches : les cuisses contre le ventre. */
    private val kneeTop = Vec(700f, L56_FLOOR - 300f)
    /** Chevilles au-dessus des genoux (flexion complète). */
    private val ankleTop = Vec(790f, L56_FLOOR - 380f)
    /** Angle d'enroulement du tronc au sommet. */
    private const val CURL_DEG = 22f
    private const val CURL = 40f

    override val phases = listOf(
        Phase(0f, "Posé", "Sur le dos, les genoux ramenés vers le ventre, tout est au sol."),
        Phase(0.45f, "Décollage", "On décolle les épaules, bras dirigés vers les pieds."),
        Phase(0.75f, "Maintien", "La forme tient, on respire."),
        Phase(1f, "Retour", "On repose les épaules et les pieds."),
    )

    private fun solve(phase: Float, curl: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val amount = if (curl.isNaN()) CURL * t else curl
        val trunk = deg(180f + CURL_DEG * (amount / CURL))
        val axis = Vec.dir(trunk)
        val front = axis.rot(deg(90f))
        val shoulder = hip + axis * Bones.SHOULDER.y + front * Bones.SHOULDER.x
        // Les bras sont dirigés vers les pieds : les mains restent le long du corps, pas devant
        // la poitrine (sinon on tire sur la nuque).
        // L'axe hanche → épaule pointe vers la tête (convention allongée) : les bras dirigés
        // vers les pieds vont donc à l'opposé de l'axe.
        val wrist = shoulder - axis * 250f + front * 40f
        // Les genoux restent groupés au-dessus des hanches ; ils descendent avec l'enroulement.
        val knee = kneeTop + Vec(0f, amount * 0.5f)
        val ankle = ankleTop + Vec(0f, amount * 0.6f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Pied en plantarflexion, orteils vers les pieds : les jambes sont repliées en l'air,
            // le tibia pointe vers le bas et le pied doit s'en écarter d'au moins 45° (mesuré
            // +81,8° à 150°, hors de la limite à +45°).
            footNear = deg(20f), footFar = deg(20f),
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos se creuse : le bassin se pose plus haut et le tronc s'ouvre.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip - Vec(0f, 42f), trunk = deg(180f), neck = deg(186f), head = deg(192f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête est projetée vers l'avant pour décoller les épaules : les bras partent vers
        // la tête en même temps (c'est ce qui tire sur la nuque).
        FaultKind.HEAD_FORWARD_CHIN -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(214f), head = deg(232f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR) + Vec(-90f, 0f),
                wristFar = base.wrist(Near.FAR) + Vec(-90f, 0f),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.shoulder

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.SHOULDER -> pose.shoulder
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 8f))
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.FLOOR -> Vec(hip.x, L56_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── mountain_climber : montées de genoux en planche ─────────────────────────

/**
 * Montées de genoux en planche : **à quatre pattes, mains plantées et bras tendus** (même
 * construction que la pompe scapulaire du lot 10), puis un genou vient vers l'avant pendant que
 * l'autre jambe reste tendue en arrière.
 *
 * Contrainte du rig : les mains sont plantées et le bras est droit, donc l'épaule est **sur le
 * cercle du bras** ; le bassin ne peut que monter le long de ce cercle quand le genou avance.
 * Le pied de la jambe qui monte **glisse vers l'avant** sur le tapis — c'est la seule façon de
 * ramener le genou vers la poitrine dans une posture segmentée.
 */
object MountainClimber : ExerciseMotion {
    override val exerciseId = "mountain_climber"
    override val nameFr = "Montées de genoux en planche"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = L56_FLOOR

    /** Mains plantées. */
    private val wrist = Vec(800f, L56_FLOOR - 16f)
    /** Longueur du bras tendu. */
    private val arm = Bones.UPPER_ARM + Bones.FOREARM
    /** Inclinaison du bras par rapport à la verticale (les mains sont un peu devant les épaules). */
    private const val PHI = 12f
    /** Avance du pied de la jambe qui monte. */
    private const val DRIVE = 250f
    /** Montée du bassin pendant la montée de genou. */
    private const val HIP_RISE = 22f

    override val phases = listOf(
        Phase(0f, "Planche", "En appui sur les mains, le corps tendu."),
        Phase(0.45f, "Montée", "Le genou vient vers l'avant, le bassin reste à plat."),
        Phase(0.75f, "Haut", "Le genou est près de la poitrine, l'autre jambe est tendue."),
        Phase(1f, "Retour", "Le pied repose, on change de côté."),
    )

    /** Position du genou qui monte : 0 = jambe tendue en arrière, 1 = genou ramené en avant. */
    private fun solve(phase: Float, drive: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val d = if (drive.isNaN()) t else drive
        // L'épaule est sur le cercle du bras : la main ne bouge pas, le bras ne plie pas.
        val shoulder = wrist + Vec(-sin(deg(PHI)) * arm, -cos(deg(PHI)) * arm)
        // Le bassin monte quand le genou avance (il reste sur le cercle de l'épaule).
        val trunk = deg(-6f - HIP_RISE * 0.16f * d)
        // La hanche se déduit de l'épaule : le rig recalcule l'épaule depuis la hanche et le tronc.
        val hip = shoulder - Vec.dir(trunk) * Bones.SHOULDER.y
        // La jambe qui monte : le pied glisse vers l'avant sous le buste.
        val ankleNear = Vec(114f + DRIVE * d, L56_FLOOR - 63f)
        // La jambe qui reste tendue en arrière.
        val ankleFar = Vec(114f, L56_FLOOR - 63f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-2f), head = deg(2f),
            ankleNear = ankleNear, ankleFar = ankleFar,
            // Pied à 100° : les orteils sont au sol, l'orteil pointé. À 135° la jambe tendue
            // sortait de la plage de flexion dorsale (mesuré -76° pour une limite à -60°).
            footNear = deg(100f), footFar = deg(100f),
            // Genou : il reste en avant de la hanche (le genou vient vers la poitrine).
            knee = { it.x },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bassin monte beaucoup trop : le corps se replie en boule.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(-40f, -46f), trunk = deg(deg(base.trunk) - 12f),
                neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin s'affaisse entre les mains et les pieds.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, 46f), trunk = deg(deg(base.trunk) + 8f),
                neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Montée en élan : le pied part d'un coup et la jambe se tend.
        FaultKind.KIPPING -> solve(phase, drive = 1f).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = deg(-2f), head = deg(2f),
                ankleNear = base.ankle(Near.NEAR) + Vec(120f, -30f),
                ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.knee(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.WRIST -> pose.wrist(Near.NEAR)
        Anchor.LOWER_BACK -> pose.trunkPoint(Point(0f, 8f))
        Anchor.FLOOR -> Vec(wrist.x, L56_FLOOR)
        else -> null
    }

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
    }
}

// ─── calf_seated : mollets assis à la machine ───────────────────────────────

/**
 * Mollets assis : assis sur le siège, les **avant-pieds sur le support**, les genoux fléchis.
 * Le mouvement est une **plantarflexion** : le talon se soulève, le pied pivote sur les orteils.
 *
 * Le rig dessine le pied par son angle : l'angle du pied est donc la variable du mouvement, et
 * l'amplitude est une rotation vers la plantarflexion (30°), ce qui reste dans la plage de
 * flexion dorsale (-60° à +45°).
 */
object CalfSeated : ExerciseMotion {
    override val exerciseId = "calf_seated"
    override val nameFr = "Mollets assis à la machine"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "talon"
    override val floorY = L56_FLOOR

    /** Hauteur du siège : les fesses sont assises, le buste droit. */
    private val seatTop = L56_FLOOR - 235f
    /** Bassin posé sur le siège. */
    private val hip = Vec(470f, seatTop - 46f)
    /** Cuisses horizontales : le genou est en avant, à hauteur du siège. */
    private val knee = Vec(hip.x + 236f, seatTop - 40f)
    /** Jambes verticales : la cheville est au-dessus du support. */
    private val ankle = Vec(knee.x, L56_FLOOR - 62f)
    /** Le talon se soulève de 30° : le pied pivote sur les orteils. */
    private const val LIFT = 30f

    override val phases = listOf(
        Phase(0f, "Départ", "Assis, avant-pieds sur le support, talons au repos."),
        Phase(0.45f, "Montée", "Les talons se soulèvent, la pointe des pieds reste en appui."),
        Phase(0.75f, "Haut", "Les mollets sont contractés, l'amplitude est contrôlée."),
        Phase(1f, "Descente", "Les talons redescendent lentement, sans rebond."),
    )

    private fun solve(phase: Float, lift: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val l = if (lift.isNaN()) LIFT * t else lift
        // Le buste reste droit, les mains sur les cuisses.
        val trunk = deg(-90f)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y
        val wrist = Vec(hip.x + 150f, seatTop - 60f)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = deg(-88f), head = deg(-86f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            // Le pied pivote sur les orteils : l'angle tourne vers la plantarflexion.
            footNear = deg(-l), footFar = deg(-l),
            knee = { -it.y },
            wristNear = wrist, wristFar = wrist + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le rebond : le talon tombe d'un coup, le pied se décolle puis retombe sur le support.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -22f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -22f),
                footNear = deg(28f), footFar = deg(28f),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le buste se couche en arrière pour passer plus de poids.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-76f), neck = deg(-74f), head = deg(-72f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Les talons décollent du support : la plante du pied se soulève.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = base.trunk, neck = base.neck, head = base.head,
                ankleNear = base.ankle(Near.NEAR) + Vec(0f, -34f),
                ankleFar = base.ankle(Near.FAR) + Vec(0f, -34f),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    /** Le talon : il est **derrière** la cheville et pivote avec le pied quand le talon se soulève. */
    private fun heel(pose: Pose): Vec =
        pose.ankle(Near.NEAR) - Vec.dir(pose.foot.getValue(Near.NEAR)) * 24f

    override fun tracked(pose: Pose) = heel(pose)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.ANKLE -> pose.ankle(Near.NEAR)
        Anchor.HEEL -> heel(pose)
        Anchor.FOOT -> pose.ankle(Near.NEAR) + Vec.dir(pose.foot.getValue(Near.NEAR)) * 40f
        Anchor.KNEE -> pose.knee(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.FLOOR -> Vec(ankle.x, L56_FLOOR)
        else -> null
    }

    /** Le siège et le repose-pieds dépassent le corps : ils restent dans le cadre. */
    override fun extraBounds(): List<Vec> = listOf(Vec(hip.x + 60f, seatTop), Vec(ankle.x + 40f, L56_FLOOR - 46f))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        // Le siège et le support des pieds : deux blocs simples, dessinés à la main.
        val c = equipmentColors
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(
                    Vec(hip.x - 120f, seatTop), Vec(hip.x + 250f, seatTop),
                    Vec(hip.x + 250f, seatTop + 26f), Vec(hip.x - 120f, seatTop + 26f),
                )
            ),
            Fill.Solid(c.pad.first), 0.95f,
        )
        ops += DrawOp.FillPath(
            Smooth.polygon(
                listOf(
                    Vec(ankle.x - 70f, L56_FLOOR - 62f), Vec(ankle.x + 150f, L56_FLOOR - 62f),
                    Vec(ankle.x + 150f, L56_FLOOR - 30f), Vec(ankle.x - 70f, L56_FLOOR - 30f),
                )
            ),
            Fill.Solid(c.pad.first), 0.95f,
        )
    }
}

// ─── db_row : tirage d'un haltère avec appui ────────────────────────────────

/**
 * Tirage d'un haltère avec appui : une main en appui sur un banc **en avant** du corps, le buste
 * incliné **depuis les hanches**, et le bras chargé qui s'allonge vers le sol puis tire le coude
 * vers la hanche.
 *
 * Géométrie : le buste est incliné de 20° sous l'horizontale (l'épaule à 0,61 m du sol, le bras
 * chargé pend donc juste au-dessus du sol), la main d'appui est **en avant** de l'épaule, sur le
 * banc : la distance épaule–main est celle du bras tendu (300 u).
 */
object DbRow : ExerciseMotion {
    override val exerciseId = "db_row"
    override val nameFr = "Tirage d'un haltère avec appui"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.ELBOW
    override val trackedFr = "haltère"
    override val floorY = L56_FLOOR

    /** Haut du banc d'appui. */
    private val benchTop = L56_FLOOR - 235f
    /** Bassin : jambes légèrement fléchies, buste incliné depuis les hanches. */
    private val hip = Vec(300f, L56_FLOOR - 410f)
    /**
     * Inclinaison du buste sous l'horizontale : **14°, pas 20°**.
     *
     * À 20°, l'épaule descendait jusqu'à 610 (le bras chargé pouvait à peine atteindre le sol, à
     * 300 u de sa portée) et la cuisse partait à 50° sous l'horizontale : le tronc et la cuisse
     * n'étaient plus qu'à 30° l'un de l'autre, la hanche se repliait **sous la limite du
     * gréement** (angle tronc–cuisse à 149°, pour un maximum à 140°) et le buste touchait la
     * cuisse. À 14°, avec les pieds sous les hanches, l'angle tronc–cuisse revient à 133° et le
     * bras chargé descend sous l'épaule, tendu, vers le sol.
     */
    private const val TORSO = 14f
    /** Pieds au sol, **sous les hanches** : les genoux restent au-dessus des chevilles. */
    private val ankle = Vec(300f, L56_FLOOR - Bones.ANKLE_HEIGHT)
    /** Main d'appui, posée sur le banc, en avant de l'épaule. */
    private val wristSupport = Vec(834f, benchTop - 16f)
    /** Épaule : l'haltère descend d'ici, le bras chargé tendu vers le sol. */
    private val shoulder = hip + Vec.dir(deg(TORSO)) * Bones.SHOULDER.y
    /** Haltère en bas : le bras s'allonge vers le sol, tendu sous l'épaule (298 u de portée). */
    private val dbBottom = Vec(shoulder.x, shoulder.y + 298f)
    /** Haltère en haut : aux côtes, le coude vers la hanche. */
    private val dbTop = Vec(413f, L56_FLOOR - 369f)

    override val phases = listOf(
        Phase(0f, "Départ", "Main en appui sur le banc, bras chargé allongé vers le sol."),
        Phase(0.45f, "Tirage", "Le coude part vers la hanche, l'haltère monte aux côtes."),
        Phase(0.75f, "Haut", "L'haltère est aux côtes, le buste n'a pas tourné."),
        Phase(1f, "Descente", "Le bras s'allonge lentement vers le sol."),
    )

    private fun db(p: Float): Vec =
        Vec(lerp(dbBottom.x, dbTop.x, ease(p)), lerp(dbBottom.y, dbTop.y, ease(p)))

    private fun solve(phase: Float, p: Float = Float.NaN): Pose {
        val ph = phase.coerceIn(0f, 1f)
        val t = if (ph <= 0.75f) ease(ph / 0.75f) else ease((1f - ph) / 0.25f)
        val pp = if (p.isNaN()) t else p
        val trunk = deg(TORSO)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        val dbAt = db(pp)
        return solveSplitPose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(8f),
            ankleNear = ankle, ankleFar = ankle + FAR,
            footNear = deg(0f), footFar = deg(0f),
            // Genou : il reste devant de la hanche (jambes légèrement fléchies).
            knee = { it.x },
            wristNear = dbAt, wristFar = wristSupport,
            handNear = null, elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste pivote vers le côté tiré.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(deg(base.trunk) - 16f),
                neck = deg(deg(base.trunk) - 12f), head = deg(deg(base.trunk) - 8f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le bassin se soulève : la poussée vient des jambes.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -54f), trunk = deg(deg(base.trunk) - 4f),
                neck = deg(deg(base.trunk)), head = deg(deg(base.trunk) + 4f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = base.foot.getValue(Near.FAR),
                knee = { it.x },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = null, elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Demi-tirage : l'haltère s'arrête sous la poitrine.
        FaultKind.HALF_REP_PULL -> solve(phase, p = 0.45f)
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)

    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.HAND -> pose.wrist(Near.NEAR)
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.ELBOW -> pose.elbow(Near.NEAR)
        Anchor.PELVIS -> pose.hip
        Anchor.SHOULDER -> pose.shoulder
        Anchor.BENCH -> Vec(wristSupport.x, benchTop)
        Anchor.FLOOR -> Vec(ankle.x, L56_FLOOR)
        else -> null
    }

    /** Le banc d'appui dépasse le corps : il doit rester dans le cadre de la planche. */
    override fun extraBounds(): List<Vec> = listOf(Vec(850f, benchTop))

    override fun setting(equipmentColors: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.mat(L56_FLOOR, 60f, 1000f, equipmentColors, ops)
        Equipment2027.bench(L56_FLOOR, 780f, 920f, equipmentColors, ops)
    }
}
