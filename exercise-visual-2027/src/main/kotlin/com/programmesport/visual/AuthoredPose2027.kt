package com.programmesport.visual

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/*
 * Postures RÉDIGÉES en angles articulaires (L-CL-22, après la bêta Galaxy 0.47).
 *
 * La conversion des planches (SketchRig2027) reprenait des points mal proportionnés et visait pieds et mains par
 * cinématique inverse : genoux pliés à l'envers, course dessinée en fente, quadrupédie méconnaissable. Une posture
 * est désormais ÉCRITE comme un entraîneur la dit — inclinaison du tronc, flexion de hanche, de genou, de cheville,
 * d'épaule, de coude — dans les limites articulaires humaines (refusée au-delà), puis posée sur ses appuis déclarés
 * par le contour réellement dessiné (pied, genou, main, avant-bras, dos…). Ce qui ne touche pas le sol alors qu'il
 * devrait, ou qui s'y enfonce, est mesuré et rapporté : la revue visuelle décide, jamais un test seul.
 *
 * Repère : personnage de profil regardant vers la droite (un corps dos au sol a la tête à gauche) ; angles en degrés.
 */

/** Un côté du corps. Flexions positives ; extension (hanche, épaule, cheville) négative. */
@Serializable
data class LimbSpec(
    /** Flexion de hanche : + cuisse vers l'avant ; − cuisse en arrière du tronc (extension, ≤ 35°). */
    val hip: Float = 0f,
    /** Flexion de genou : 0 tendu, + talon vers la fesse (≤ 160°). */
    val knee: Float = 0f,
    /** Cheville : + pointe vers le tibia (flexion dorsale), − pointe tendue (flexion plantaire). */
    val ankle: Float = 0f,
    /** Flexion d'épaule : 0 bras le long du corps, 90 devant à l'horizontale, 180 au-dessus de la tête, − en arrière. */
    val shoulder: Float = 0f,
    /** Flexion de coude : 0 tendu, + main vers l'épaule (≤ 155°). */
    val elbow: Float = 0f,
    /** Poignet : + paume vers l'avant-bras ; l'axe de la main suit l'avant-bras à 0. */
    val wrist: Float = 0f,
)

/** Une image : le tronc, le cou, les deux côtés, les appuis déclarés. */
@Serializable
data class FrameSpec(
    /** Inclinaison du tronc depuis la verticale : 0 debout, + vers l'avant (90 : horizontal face au sol), − vers l'arrière (−90 : dos au sol). */
    val trunk: Float = 0f,
    /** Cou : + menton vers la poitrine, − tête en arrière. */
    val neck: Float = 0f,
    val near: LimbSpec = LimbSpec(),
    val far: LimbSpec? = null,
    /**
     * Appuis : near_foot / far_foot (pied à plat : la cheville se déduit, refusée hors limites), near_toes / far_toes
     * (avant-pied, talon levé ; orteils retournés si le corps est couché), near_knee, far_knee, near_hand, far_hand
     * (main à plat si [flatHands]), near_forearm, far_forearm, seat, back, chest, head, wall_hands (mains au mur).
     */
    val contacts: List<String> = listOf("near_foot", "far_foot"),
    /** Main à plat (appui) plutôt que poing. */
    val flatHands: Boolean = false,
    /** Déplacement horizontal libre quand aucun appui n'est commun avec l'image précédente (unités du gréement). */
    val dx: Float = 0f,
    /**
     * Inclinaison du tronc ajustée (± 45° autour de [trunk]) pour que tous les appuis déclarés touchent ensemble
     * (planche, pompe, pont) ; l'écart restant, s'il y en a un, est rapporté comme d'habitude.
     */
    val solveTrunk: Boolean = false,
)

/**
 * Une planche rédigée : une image par étape de la séquence de la fiche (Départ, Geste, Retour…), le décor, et la trace
 * de qui l'a écrite et relue. [sequence] : image montrée à chaque étape (par défaut une image par étape).
 */
@Serializable
data class AuthoredSpec(
    val id: String,
    val setting: String = "floor",
    val frames: List<FrameSpec>,
    val sequence: List<Int>? = null,
    val noteFr: String? = null,
)

/** Ce que la pose ne tient pas : un appui qui flotte, une partie dans le sol, une limite dépassée. */
data class PoseIssue(val frame: Int, val code: String, val detailFr: String, val blocking: Boolean)

data class AuthoredFigure(val spec: AuthoredSpec, val poses: List<Pose>, val issues: List<PoseIssue>, val wallX: Float?) {
    val blocking get() = issues.filter { it.blocking }
    fun poseAt(step: Int): Pose = poses[(spec.sequence?.getOrNull(step) ?: step).coerceIn(poses.indices)]
}

object AuthoredPose2027 {
    const val FLOOR_Y = SketchRig2027.FLOOR_Y
    /** Un appui déclaré peut flotter de 10 unités (≈ 2 cm) au plus ; une partie non portante pas s'enfoncer de plus de 4. */
    const val CONTACT_TOLERANCE = 10f
    const val PENETRATION_TOLERANCE = 4f

    val LIMITS = mapOf(
        "hip" to -35f..145f, "knee" to 0f..160f, "ankle" to -70f..40f,
        "shoulder" to -70f..185f, "elbow" to 0f..155f, "wrist" to -80f..80f,
    )
    val NECK_LIMIT = -60f..75f

    private val json = Json { ignoreUnknownKeys = false }
    fun parse(text: String): AuthoredSpec = json.decodeFromString(AuthoredSpec.serializer(), text)

    /** Cheville d'un pied d'appui à plat, déduite de l'inclinaison du tibia (degrés ; + flexion dorsale). */
    fun impliedAnkles(f: FrameSpec): Map<String, Float> {
        val p = fk(f)
        return listOf("near" to Near.NEAR, "far" to Near.FAR).filter { (side, _) -> "${side}_foot" in f.contacts }.associate { (side, s) ->
            var d = ((p.shank.getValue(s) - deg(90f)) * 180f / Math.PI.toFloat()) % 360f
            if (d > 180f) d -= 360f; if (d < -180f) d += 360f
            side to d
        }
    }

    /** Les angles hors des limites humaines : refusés, jamais corrigés en silence. */
    fun limitViolations(spec: AuthoredSpec): List<PoseIssue> = spec.frames.flatMapIndexed { i, f ->
        val ankles = impliedAnkles(f).filterValues { it !in LIMITS.getValue("ankle") }.map { (side, a) ->
            PoseIssue(i, "LIMIT", "$side : pied à plat impossible, la cheville devrait faire ${a.toInt()}° (hors de ${LIMITS.getValue("ankle")})", true)
        }
        val sides = listOf("near" to f.near, "far" to (f.far ?: f.near))
        ankles + sides.flatMap { (side, l) ->
            listOf("hip" to l.hip, "knee" to l.knee, "ankle" to l.ankle, "shoulder" to l.shoulder, "elbow" to l.elbow, "wrist" to l.wrist)
                .filter { (k, v) -> v !in LIMITS.getValue(k) }
                .map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de ${LIMITS.getValue(k)}", true) }
        } + (if (f.neck !in NECK_LIMIT) listOf(PoseIssue(i, "LIMIT", "neck = ${f.neck}° hors de $NECK_LIMIT", true)) else emptyList())
    }

    private fun rad(d: Float) = deg(d)

    /** Angles → posture, hanche à l'origine (les appuis la placeront). */
    fun fk(f: FrameSpec, hip: Vec = Vec(0f, 0f)): Pose {
        val trunk = rad(-90f + f.trunk)
        val down = trunk + rad(180f)
        val near = f.near; val far = f.far ?: f.near
        fun thigh(l: LimbSpec) = down - rad(l.hip)
        fun shank(l: LimbSpec) = thigh(l) + rad(l.knee)
        // Pied d'appui à plat : il est horizontal, la cheville en découle (vérifiée par [impliedAnkles]).
        fun foot(l: LimbSpec, side: String) = if ("${side}_foot" in f.contacts) 0f else shank(l) - rad(90f) - rad(l.ankle)
        fun upper(l: LimbSpec) = down - rad(l.shoulder)
        fun fore(l: LimbSpec) = upper(l) - rad(l.elbow)
        // Main à plat : au sol, doigts vers l'avant ; au mur, doigts vers le haut.
        fun hand(l: LimbSpec, side: String) = when {
            f.flatHands && "wall_hands" in f.contacts -> rad(-90f)
            f.flatHands && "${side}_hand" in f.contacts -> 0f
            else -> fore(l) - rad(l.wrist)
        }
        val neck = trunk + rad(f.neck)
        // Orteils retournés seulement corps couché (planche, pompe) ; debout, l'avant-pied garde la forme du pied.
        val toes = f.contacts.any { it.endsWith("_toes") } && f.trunk > 45f
        return Pose(
            hip = hip, trunk = trunk, neck = neck, head = neck,
            thigh = mapOf(Near.NEAR to thigh(near), Near.FAR to thigh(far)),
            shank = mapOf(Near.NEAR to shank(near), Near.FAR to shank(far)),
            foot = mapOf(Near.NEAR to foot(near, "near"), Near.FAR to foot(far, "far")),
            upperArm = mapOf(Near.NEAR to upper(near), Near.FAR to upper(far)),
            forearm = mapOf(Near.NEAR to fore(near), Near.FAR to fore(far)),
            hand = mapOf(Near.NEAR to hand(near, "near"), Near.FAR to hand(far, "far")),
            grip = if (f.flatHands) Pose.Grip.FLAT else Pose.Grip.FIST,
            tucked = toes,
        )
    }

    /** Points du contour réellement dessiné d'une partie (mêmes formes que le peintre). */
    fun outline(p: Pose, part: String): List<Vec> {
        fun side(s: String) = if (s == "near") Near.NEAR else Near.FAR
        fun foot(s: Near): List<Vec> {
            val axis = Vec.dir(p.foot.getValue(s)); val down = axis.rot(deg(90f) * p.facing)
            return ProfileBody.map(if (p.tucked) ProfileBody.FOOT_TUCKED else ProfileBody.FOOT, p.ankle(s), axis, down)
        }
        fun hand(s: Near): List<Vec> {
            val axis = Vec.dir(p.hand.getValue(s)); val down = axis.rot(deg(90f) * p.facing)
            return ProfileBody.map(if (p.grip == Pose.Grip.FIST) ProfileBody.FIST else ProfileBody.FLAT, p.wrist(s), axis, down)
        }
        fun shank(s: Near) = SegmentFrame(p.knee(s), p.shank.getValue(s), p.shankLength(s), ProfileBody.SHANK, p.facing).outline()
        fun thigh(s: Near) = SegmentFrame(p.hip, p.thigh.getValue(s), p.thighLength(s), ProfileBody.THIGH, p.facing).outline()
        fun fore(s: Near) = SegmentFrame(p.elbow(s), p.forearm.getValue(s), p.forearmLength(s), ProfileBody.FOREARM, p.facing).outline()
        fun upper(s: Near) = SegmentFrame(p.shoulder, p.upperArm.getValue(s), p.upperArmLength(s), ProfileBody.UPPER_ARM, p.facing).outline()
        val torso = SegmentFrame(p.hip, p.trunk, Bones.TRUNK, ProfileBody.TORSO, -p.facing).outline()
        val head = Vec.dir(p.head).let { up -> ProfileBody.map(ProfileBody.HEAD, p.headPivot, up.rot(deg(90f) * p.facing), up) }
        return when (part) {
            "near_foot", "far_foot", "near_toes", "far_toes" -> foot(side(part.substringBefore('_')))
            // Genou au sol : le haut du tibia et le bas de la cuisse, là où l'on s'agenouille.
            "near_knee", "far_knee" -> side(part.substringBefore('_')).let { s ->
                val k = p.knee(s); (shank(s) + thigh(s)).filter { (it - k).length < 70f } }
            "near_hand", "far_hand" -> hand(side(part.substringBefore('_')))
            "near_forearm", "far_forearm" -> side(part.substringBefore('_')).let { fore(it) + hand(it) }
            "seat" -> torso.filter { (it - p.hip).length < 120f } + Near.entries.flatMap { thigh(it).filter { q -> (q - p.hip).length < 140f } }
            "back", "chest" -> torso
            "head" -> head
            "all" -> torso + head + Near.entries.flatMap { thigh(it) + shank(it) + foot(it) + upper(it) + fore(it) + hand(it) }
            else -> error("Appui inconnu : $part")
        }
    }

    private fun shift(p: Pose, d: Vec) = p.copy(hip = p.hip + d)

    /** La spec entière : limites, posture de chaque image, appuis, alignement des appuis communs d'une image à l'autre. */
    fun build(spec: AuthoredSpec): AuthoredFigure {
        val issues = limitViolations(spec).toMutableList()
        val wall = spec.setting == "wall"
        val placed = mutableListOf<Pose>()
        spec.frames.forEachIndexed { i, f0 ->
            val floorContacts = f0.contacts.filter { it != "wall_hands" }
            val f = if (f0.solveTrunk && floorContacts.size >= 2) solveTrunk(f0, floorContacts) else f0
            var pose = fk(f)
            // Vertical : la partie portante la plus basse touche le sol ; les autres appuis déclarés flottent de leur écart.
            if (floorContacts.isNotEmpty()) {
                val dy = floorContacts.minOf { c -> FLOOR_Y - outline(pose, c).maxOf { it.y } }
                pose = shift(pose, Vec(0f, dy))
                floorContacts.forEach { c ->
                    val gap = FLOOR_Y - outline(pose, c).maxOf { it.y }
                    if (gap > CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "$c flotte de ${gap.toInt()} unités au-dessus du sol", true)
                }
            } else pose = shift(pose, Vec(0f, FLOOR_Y - 600f))
            // Horizontal : un appui commun avec l'image précédente ne glisse pas (pied planté, mains posées).
            val prev = placed.lastOrNull()
            val prevSpec = spec.frames.getOrNull(i - 1)
            val anchor = prevSpec?.let { ps -> floorContacts.firstOrNull { it in ps.contacts && it != "back" && it != "chest" && it != "seat" } }
            pose = if (prev != null && anchor != null) {
                val a = outline(prev, anchor); val b = outline(pose, anchor)
                shift(pose, Vec(a.minOf { it.x } - b.minOf { it.x }, 0f))
            } else shift(pose, Vec((prev?.hip?.x ?: 0f) + f.dx - pose.hip.x, 0f))
            // Rien ne s'enfonce dans le sol.
            val deepest = outline(pose, "all").maxOf { it.y }
            if (deepest > FLOOR_Y + PENETRATION_TOLERANCE)
                issues += PoseIssue(i, "PENETRATION", "une partie du corps passe ${(deepest - FLOOR_Y).toInt()} unités sous le sol", true)
            placed += pose
        }
        // Mur : là où les mains déclarées au mur arrivent ; elles doivent y être toutes (± tolérance).
        var wallX: Float? = null
        if (wall) {
            val handFrames = spec.frames.indices.filter { "wall_hands" in spec.frames[it].contacts }
            if (handFrames.isNotEmpty()) {
                wallX = handFrames.maxOf { i -> (outline(placed[i], "near_hand") + outline(placed[i], "far_hand")).maxOf { it.x } }
                handFrames.forEach { i ->
                    val reach = (outline(placed[i], "near_hand") + outline(placed[i], "far_hand")).maxOf { it.x }
                    if (wallX!! - reach > CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "les mains n'atteignent pas le mur (${(wallX!! - reach).toInt()} unités)", true)
                }
            }
        }
        val n = spec.sequence?.size ?: spec.frames.size
        spec.sequence?.forEach { if (it !in spec.frames.indices) issues += PoseIssue(-1, "SEQUENCE", "étape vers une image absente ($it)", true) }
        if (n == 0) issues += PoseIssue(-1, "EMPTY", "aucune image", true)
        return AuthoredFigure(spec, placed, issues, wallX)
    }

    /** Le plus grand écart des appuis quand la partie la plus basse touche le sol. */
    private fun worstGap(f: FrameSpec, contacts: List<String>): Float {
        val p = fk(f)
        val lows = contacts.map { c -> outline(p, c).maxOf { it.y } }
        val deepest = lows.max()
        return lows.maxOf { deepest - it }
    }

    private fun solveTrunk(f: FrameSpec, contacts: List<String>): FrameSpec {
        var best = f; var bestGap = worstGap(f, contacts)
        var t = f.trunk - 45f
        while (t <= f.trunk + 45f) {
            val c = f.copy(trunk = t); val g = worstGap(c, contacts)
            if (g < bestGap - 0.01f) { best = c; bestGap = g }
            t += 0.5f
        }
        return best
    }

    /** L'inclinaison retenue pour chaque image (après ajustement éventuel) : pour le rapport et la relecture. */
    fun solvedTrunks(spec: AuthoredSpec): List<Float> = spec.frames.map { f ->
        val c = f.contacts.filter { it != "wall_hands" }
        if (f.solveTrunk && c.size >= 2) solveTrunk(f, c).trunk else f.trunk
    }

    /** Écarts d'angle entre deux images : sert à vérifier que Départ et Geste diffèrent vraiment. */
    fun change(a: FrameSpec, b: FrameSpec): Float {
        fun d(x: LimbSpec, y: LimbSpec) = listOf(abs(x.hip - y.hip), abs(x.knee - y.knee), abs(x.shoulder - y.shoulder), abs(x.elbow - y.elbow), abs(x.ankle - y.ankle)).max()
        return maxOf(abs(a.trunk - b.trunk), abs(a.neck - b.neck), d(a.near, b.near), d(a.far ?: a.near, b.far ?: b.near))
    }

    /** La scène d'une étape de la fiche : l'image de cette étape pleine, le départ en fantôme. */
    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, figure: AuthoredFigure, nameFr: String, theme: com.programmesport.anatomy.AnatomyTheme,
              step: Int, thumbnail: Boolean): ExerciseScene {
        val setting = when (figure.spec.setting) { "mat" -> SketchSetting.MAT; "wall" -> SketchSetting.WALL; else -> SketchSetting.FLOOR }
        val index = (figure.spec.sequence?.getOrNull(step) ?: step).coerceIn(figure.poses.indices)
        return FigureScene2027.scene(visual, painter, figure.spec.id, nameFr, figure.poses, setting, theme, index, thumbnail,
            figure.wallX?.let { it + 4f }, " Illustration synthétique rédigée en angles articulaires et relue visuellement ; elle n'est pas validée par un professionnel.")
    }
}

