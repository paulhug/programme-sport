package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.FaultKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mouvements L-CL-53 — lot 8 des guides animés : `thoracic`, `hip_stretch`, `dead_bug`,
 * `bridge`, `chest_press`. Les cinq sont des positionnements ou des extensions simples, où la
 * consigne mesurable est une hauteur ou un angle de segment.
 *
 * SYNTHESIS_UNREVIEWED — non relu par un professionnel. Candidats : hors `Guides.IDS`.
 */

private const val L53_FLOOR = 930f

// ─── hip_stretch : étirement de hanche à genoux ───────────────────────────────

/**
 * Étirement doux des fléchisseurs de hanche : un genou posé sur un coussin, l'autre pied devant,
 * le buste droit ; on rentre le bassin vers la cuisse d'avant pour une tension douce.
 */
object HipStretch : ExerciseMotion {
    override val exerciseId = "hip_stretch"
    override val nameFr = "Étirement doux des fléchisseurs de hanche"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L53_FLOOR

    /**
     * Fente à genoux : le genou arrière est posé sur le coussin (rayon du genou au-dessus du sol) et
     * le pied arrière est à plat EN AVANT de ce genou, comme dans une fente à genoux : la cuisse
     * arrière (236 u) descend de la hanche au genou, le tibia (184 u) va du genou à la cheville.
     */
    private val frontAnkle = Vec(700f, L53_FLOOR - Bones.ANKLE_HEIGHT)
    private val backAnkle = Vec(600f, L53_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(560f, L53_FLOOR - 172f)
    /** Rentrée du bassin vers la cuisse d'avant. */
    private const val PUSH = 56f

    override val phases = listOf(
        Phase(0f, "Neutre", "Un genou au sol, l'autre pied devant, buste droit."),
        Phase(0.45f, "Rentrée", "Le bassin rentre doucement vers la cuisse d'avant."),
        Phase(0.75f, "Maintien", "Tension douce tenue, on respire."),
        Phase(1f, "Retour", "Le bassin repart, la tension se relâche."),
    )

    private fun solve(phase: Float, push: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val advance = if (push.isNaN()) PUSH * t else push
        // Le bassin avance vers la cuisse d'avant et s'abaisse un peu.
        val hipAt = Vec(hip.x + advance * 0.45f, hip.y - advance * 0.25f)
        val trunk = deg(lerp(-88f, -84f, t))
        return solveSplitPose(
            hip = hipAt, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankleNear = frontAnkle, ankleFar = backAnkle + FAR,
            footNear = 0f, footFar = deg(-70f),
            // Genou avant : au-dessus du pied d'avant. Genou arrière : posé au sol, un peu en arrière.
            knee = { k -> if (k.x > 520f) k.x else k.x - 178f },
            wristNear = Vec(640f, hipAt.y - 90f), wristFar = Vec(640f, hipAt.y - 90f) + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le buste s'affaisse sur la cuisse d'avant.
        FaultKind.TORSO_COLLAPSE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(-46f), neck = deg(-42f), head = deg(-40f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = 0f, footFar = deg(-70f),
                knee = { k -> if (k.x > 520f) k.x else k.x - 178f },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le genou glisse vers l'avant : la posture perd son appui, le bassin part avec le genou.
        FaultKind.FEET_UNSTABLE -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(46f, 0f), trunk = base.trunk, neck = base.trunk + deg(2f), head = base.trunk + deg(4f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = backAnkle + Vec(150f, 0f) + FAR,
                footNear = 0f, footFar = deg(-70f),
                knee = { k -> if (k.x > 520f) k.x else k.x - 178f },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.PELVIS -> pose.hip
        Anchor.FLOOR -> Vec(frontAnkle.x, L53_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L53_FLOOR, 60f, 900f, c, ops)
        Equipment2027.mat(L53_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── dead_bug : insecte mort alterné, allongé ────────────────────────────────

/**
 * Insecte mort alterné : sur le dos, un bras et la jambe opposés s'allongent vers le plafond
 * pendant que le bas du dos reste plaqué au sol. Le mouvement se mesure au genou qui descend.
 *
 * Convention reprise du développé couché admis (L-CL-37) : allongé sur le dos, tronc à 180°,
 * tête à gauche, pieds à droite du bassin, ventral vers le plafond.
 */
object DeadBug : ExerciseMotion {
    override val exerciseId = "dead_bug"
    override val nameFr = "Insecte mort alterné"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "genou"
    override val floorY = L53_FLOOR

    /**
     * Convention du développé couché admis (L-CL-37) : allongé sur le dos, tronc à 180°, tête à
     * gauche (l'épaule tombe à gauche du bassin), pieds à droite du bassin, ventral vers le haut.
     */
    /** Bassin à 46 u du sol (≈ 88 mm) : le bas du dos reste plaqué au sol pendant tout le mouvement. */
    private val hip = Vec(600f, L53_FLOOR - 46f)
    /** Pied de la jambe libre : à droite du bassin, il descend vers le sol quand la jambe s'allonge. */
    private val freeAnkleAt = Vec(880f, 700f)
    private val freeAnkleOut = Vec(920f, 790f)

    override val phases = listOf(
        Phase(0f, "Départ", "Sur le dos, hanches et genoux fléchis, bras vers le plafond."),
        Phase(0.45f, "Extension", "Le bras et la jambe opposés s'allongent."),
        Phase(0.75f, "Étendu", "Les membres sont tendus, le bas du dos reste au sol."),
        Phase(1f, "Retour", "Les membres reviennent lentement."),
    )

    private fun solve(phase: Float, extend: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val amount = if (extend.isNaN()) t else extend
        // La jambe libre s'allonge : le pied descend vers le sol, à droite du bassin.
        val freeAnkle = Vec(
            lerp(freeAnkleAt.x, freeAnkleOut.x, amount),
            lerp(freeAnkleAt.y, freeAnkleOut.y, amount),
        )
        // L'autre jambe reste fléchie, genou vers le plafond (à droite du bassin).
        val restAnkle = Vec(900f, L53_FLOOR - 70f)
        // Le bras opposé part vers le plafond : à l'aplomb de l'épaule, bras quasi tendu.
        // À l'extension, le bras s'allonge encore (l'épaule quitte le sol de quelques unités).
        val armWrist = Vec(hip.x - 262f, lerp(hip.y - 296f, hip.y - 300f, amount))
        return solveSplitPose(
            hip = hip, trunk = deg(180f), neck = deg(180f), head = deg(180f),
            ankleNear = freeAnkle, ankleFar = restAnkle + FAR,
            // Angle de pied : 138° au départ, 152° à l'extension (le pied suit la jambe qui descend).
            // Angle de pied : la jambe libre descend (pied 134°), la jambe au repos garde le pied
            // à angle droit (138°). Ces angles tiennent la flexion dorsale de cheville dans ses bornes.
            footNear = deg(134f), footFar = deg(138f),
            // Genou vers le plafond : le score maximal (-y) garde le genou le plus haut.
            knee = { -it.y },
            wristNear = armWrist, wristFar = Vec(hip.x - 262f, hip.y - 296f) + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le bas du dos se décolle : le mouvement devient une extension de hanche.
        FaultKind.HIPS_SHOOT_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip + Vec(0f, -50f), trunk = deg(180f), neck = deg(180f), head = deg(180f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = deg(180f),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // La tête se lève : la nuque prend la charge.
        FaultKind.HEAD_LIFTED -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(180f), neck = deg(206f), head = deg(226f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = base.foot.getValue(Near.NEAR), footFar = deg(180f),
                knee = { -it.y },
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
        Anchor.FLOOR -> Vec(hip.x + 32f, L53_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L53_FLOOR, 60f, 900f, c, ops)
        Equipment2027.mat(L53_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── bridge : pont fessier ───────────────────────────────────────────────────

/**
 * Pont fessier : allongé sur le dos, pieds à plat et proches des fesses, on pousse dans les
 * talons pour lever le bassin jusqu'à l'alignement des cuisses et du tronc.
 *
 * Convention reprise du développé couché admis (L-CL-37) : allongé sur le dos, tronc à 180°,
 * tête à gauche, pieds à droite du bassin.
 */
object Bridge : ExerciseMotion {
    override val exerciseId = "bridge"
    override val nameFr = "Pont fessier"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L53_FLOOR

    /** Pied à plat, à droite du bassin ; talon près des fesses. */
    private val foot = Vec(770f, L53_FLOOR - Bones.ANKLE_HEIGHT)
    private val hip = Vec(600f, L53_FLOOR - 26f)
    /** Hauteur atteinte par le bassin au sommet. */
    private const val RISE = 170f

    override val phases = listOf(
        Phase(0f, "Départ", "Allongé, genoux fléchis, pieds au sol près des fesses."),
        Phase(0.45f, "Montée", "Poussée dans les talons, le bassin monte."),
        Phase(0.75f, "Haut", "Cuisses alignées avec le tronc, épaules au sol."),
        Phase(1f, "Descente", "Le bassin redescend lentement."),
    )

    /**
     * Poignet le long du corps, au sol : les mains restent posees à plat pendant que le bassin
     * monte (elles ne suivent pas la rotation du tronc).
     */
    private fun wristAlongFor(trunkAngle: Float, hipAt: Vec): Vec {
        val axis = Vec.dir(trunkAngle)
        val shoulder = hipAt + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // La main est posée à plat sur le mat : sa hauteur est fixe, seule sa position en x suit l'épaule.
        return Vec(shoulder.x + 234f, L53_FLOOR - 34f)
    }

    private fun solve(phase: Float, rise: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        val t = if (p <= 0.75f) ease(p / 0.75f) else ease((1f - p) / 0.25f)
        val amount = if (rise.isNaN()) RISE * t else rise
        // Le bassin monte : les épaules restent au sol, le tronc pivote vers le haut.
        val hipAt = Vec(hip.x, hip.y - amount)
        // Le tronc suit : de 180° (à plat) vers 180° - 34° au sommet (épaules au sol).
        val trunk = deg(180f - 34f * (amount / RISE))
        val wristAlong = wristAlongFor(trunk, hipAt)
        return solveSplitPose(
            hip = hipAt, trunk = trunk, neck = trunk, head = trunk,
            ankleNear = foot, ankleFar = foot + FAR,
            footNear = deg(180f), footFar = deg(180f),
            // Genou vers le plafond (score maximal : -y garde le genou le plus haut).
            knee = { -it.y },
            // Bras allongés le long du corps, posés au sol : le poignet est à ≈ 295 u de l'épaule.
            wristNear = wristAlong, wristFar = wristAlong + FAR,
            handNear = deg(90f), elbow = { it.y },
            farOffset = FAR,
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Les talons se lèvent : la poussée part du bas de la jambe, plus du bassin.
        FaultKind.HEELS_UP -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(180f), neck = deg(180f), head = deg(180f),
                ankleNear = Vec(base.ankle(Near.NEAR).x + 34f, base.ankle(Near.NEAR).y - 26f),
                ankleFar = base.ankle(Near.FAR) + Vec(34f, -26f),
                footNear = deg(196f), footFar = deg(196f),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        // Le dos se soulève : le mouvement devient une extension de colonne.
        FaultKind.HIPS_SHOOT_UP -> solve(phase, rise = 300f)
        // Le tronc s'arrondit au sommet.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solveSplitPose(
                hip = base.hip, trunk = deg(180f + 30f), neck = deg(200f), head = deg(215f),
                ankleNear = base.ankle(Near.NEAR), ankleFar = base.ankle(Near.FAR),
                footNear = deg(180f), footFar = deg(180f),
                knee = { -it.y },
                wristNear = base.wrist(Near.NEAR), wristFar = base.wrist(Near.FAR),
                handNear = deg(90f), elbow = { it.y },
                farOffset = FAR,
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.PELVIS -> pose.hip
        Anchor.FLOOR -> Vec(foot.x + 32f, L53_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L53_FLOOR, 60f, 900f, c, ops)
        Equipment2027.mat(L53_FLOOR, 60f, 900f, c, ops)
    }
}

// ─── sit_stand : assis-debout sur banc ────────────────────────────────────────

/**
 * Assis-debout sur banc : assis au bord du banc, on penche le buste depuis les hanches, on pousse
 * dans les pieds pour se lever sans élan, puis on recule les hanches pour se rasseoir.
 */
object SitStand : ExerciseMotion {
    override val exerciseId = "sit_stand"
    override val nameFr = "Assis-debout sur banc"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "bassin"
    override val floorY = L53_FLOOR

    /**
     * Les pieds ne bougent pas : le même point au sol du début à la fin.
     * Assis : le tibia est vertical (184 u) et la cuisse horizontale (236 u) — la hanche est donc
     * à 236 u en arrière de la cheville, à hauteur du genou.
     * Debout : la hanche passe au-dessus du pied et la jambe se tend (genou ≈ 16°).
     */
    private val ankle = Vec(620f, L53_FLOOR - Bones.ANKLE_HEIGHT)
    private val seatedHip = Vec(ankle.x - Bones.THIGH, L53_FLOOR - Bones.ANKLE_HEIGHT - Bones.SHANK)
    private val standHip = Vec(ankle.x - 78f, L53_FLOOR - Bones.ANKLE_HEIGHT - STRAIGHT_LEG + 18f)

    override val phases = listOf(
        Phase(0f, "Assis", "Assis au bord du banc, buste légèrement incliné."),
        Phase(0.45f, "Levée", "Le buste part des hanches, les hanches avancent, on pousse."),
        Phase(0.75f, "Debout", "Debout, genoux presque tendus, buste vertical."),
        Phase(1f, "Rassise", "On recule les hanches pour se rasseoir doucement."),
    )

    private fun solve(phase: Float): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Assis (0) → debout (0,75) → retour assis (1).
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        // Le bassin avance au-dessus des pieds en poussant, puis revient au bord du banc.
        val hip = Vec(
            lerp(seatedHip.x, standHip.x, t),
            lerp(seatedHip.y, standHip.y, t),
        )
        // Buste : incliné en assise, vertical debout.
        val trunk = deg(lerp(-78f, -90f, t))
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(2f), head = trunk + deg(4f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = Vec(hip.x + 26f, hip.y - 30f), handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // On se balance en arrière pour se lever : l'élan enlève le travail des jambes.
        FaultKind.KIPPING -> solve(phase).let { base ->
            solvePose(
                hip = base.hip + Vec(-38f, 0f), trunk = base.trunk - deg(12f),
                neck = base.trunk - deg(10f), head = base.trunk - deg(8f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        // Le buste reste plié en haut : on n'a pas fini de se lever.
        FaultKind.ROUNDED_BACK -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk - deg(26f), neck = base.trunk - deg(22f), head = base.trunk - deg(18f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR), handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.hip
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BENCH -> Vec(seatedHip.x - 60f, seatedHip.y + 10f)
        Anchor.FOOT -> ankle
        Anchor.FLOOR -> Vec(ankle.x + 32f, L53_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L53_FLOOR, 60f, 900f, c, ops)
        val sp = SupportPlacement("bench", seatedHip.x - 120f, seatedHip.x + 40f, seatedHip.y, across = false)
        EquipmentKit2027.support(sp, front = false, frameTop = 0f, c = c, ops = ops)
    }
}

// ─── kb_swing : balancement de kettlebell ────────────────────────────────────

/**
 * Balancement de kettlebell : la charge est tenue à deux mains devant le corps, on incline le buste
 * depuis les hanches en rapprochant la charge des cuisses, puis on redresse les hanches rapidement
 * pour faire flotter la charge jusqu'à hauteur de poitrine.
 */
object KbSwing : ExerciseMotion {
    override val exerciseId = "kb_swing"
    override val nameFr = "Balancement de kettlebell"
    override val viewFr = "Profil"
    override val amplitudeKind = AmplitudeKind.TRAVEL
    override val amplitudeJoint = Joint.HIP
    override val trackedFr = "charge"
    override val floorY = L53_FLOOR

    private val ankle = Vec(520f, L53_FLOOR - Bones.ANKLE_HEIGHT)
    /** Inclinaison maximale du buste (à la charge basse). */
    private const val HINGE = 42f

    override val phases = listOf(
        Phase(0f, "Bas", "Charge basse devant les cuisses, buste incliné depuis les hanches."),
        Phase(0.45f, "Balancement", "Les hanches se redressent, la charge monte devant."),
        Phase(0.75f, "Haut", "Charge à hauteur de poitrine, bras tendus."),
        Phase(1f, "Retour", "On incline le buste, la charge redescend entre les cuisses."),
    )

    /** Bras tendu : le poignet est à [ARM_REACH] de l'épaule, le coude quasi droit (≈ 21°). */
    private const val ARM_REACH = 295f

    private fun solve(phase: Float, hinge: Float = Float.NaN): Pose {
        val p = phase.coerceIn(0f, 1f)
        // Bas (0) → haut (0,75) → retour bas (1).
        val t = if (p <= 0.75f) ease(p / 0.75f) else 1f - ease((p - 0.75f) / 0.25f)
        val angle = if (hinge.isNaN()) HINGE * (1f - t) else hinge
        val hip = Vec(500f, ankle.y - STRAIGHT_LEG + 8f)
        val trunk = deg(-90f + angle)
        val axis = Vec.dir(trunk)
        val shoulder = hip + axis * Bones.SHOULDER.y + axis.rot(deg(90f)) * Bones.SHOULDER.x
        // La charge monte devant le corps : le bras tendu suit, la charge reste à hauteur de poitrine.
        val armAngle = deg(lerp(-72f, -34f, t))
        val wrist = shoulder + Vec.dir(armAngle) * ARM_REACH
        return solvePose(
            hip = hip, trunk = trunk, neck = trunk + deg(4f), head = trunk + deg(6f),
            ankle = ankle, footAngle = 0f, knee = { it.x },
            wrist = wrist, handAngle = deg(90f), elbow = { it.y },
        )
    }

    override fun sagittal(phase: Float) = solve(phase)

    override fun sagittalFault(kind: FaultKind, phase: Float): Pose? = when (kind) {
        // Le dos s'arrondit : la charge part dans le bas du dos.
        FaultKind.ROUNDED_BACK -> solve(phase, hinge = 62f)
        // La charge dépasse la hauteur de poitrine : le passage devient incontrôlable.
        FaultKind.BAR_TOO_HIGH -> solve(phase).let { base ->
            solvePose(
                hip = base.hip, trunk = base.trunk, neck = base.trunk + deg(4f), head = base.trunk + deg(6f),
                ankle = ankle, footAngle = 0f, knee = { it.x },
                wrist = base.wrist(Near.NEAR) + Vec(0f, -90f), handAngle = deg(90f), elbow = { it.y },
            )
        }
        else -> null
    }

    override fun tracked(pose: Pose) = pose.wrist(Near.NEAR)
    override fun landmark(anchor: Anchor, pose: Pose, at: Float) = when (anchor) {
        Anchor.BAR -> pose.wrist(Near.NEAR)
        Anchor.FLOOR -> Vec(ankle.x + 32f, L53_FLOOR)
        else -> null
    }

    override fun setting(c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        Equipment2027.floor(L53_FLOOR, 60f, 900f, c, ops)
    }

    /** La kettlebell : un disque de charge et son anse, tenus à deux mains devant le corps. */
    override fun equipmentFront(pose: Pose, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val at = tracked(pose)
        ops += DrawOp.FillPath(Smooth.circle(at, 34f), Fill.Solid(c.chrome.second), alpha)
        ops += DrawOp.StrokePath(Smooth.circle(at, 34f), c.rim, 2f, 0.9f * alpha)
        // Anse : un demi-cercle au-dessus du disque.
        val handle = (0..8).map { i -> at + Vec(cos(deg(180f + 22.5f * i)) * 26f, sin(deg(180f + 22.5f * i)) * 26f) }
        ops += DrawOp.StrokePath(Smooth.lines(listOf(handle))!!, c.ink, 6f, alpha)
    }
}
