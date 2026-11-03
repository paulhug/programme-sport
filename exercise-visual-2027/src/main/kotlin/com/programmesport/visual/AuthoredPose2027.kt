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
    /**
     * Écart hors du plan du profil (atelier L-CL-24), en degrés : un bras écarté sur le côté (prise large sur le dos,
     * coudes ouverts d'un développé), une cuisse ouverte, paraissent plus courts de profil (cos de l'écart). Bras et
     * cuisse : 0 à 80 ; avant-bras et tibia : −80 à 80 (négatif : il revient vers l'axe du corps, comme la main qui
     * rejoint la barre derrière la nuque). L'os ne s'allonge jamais ; la limite du coude et du genou porte alors sur le pli
     * réel (3D) ; la revue vérifie que l'écart déclaré est celui du geste.
     */
    val upperArmOut: Float = 0f,
    val forearmOut: Float = 0f,
    val thighOut: Float = 0f,
    val shankOut: Float = 0f,
    /**
     * Vues de face, de dos et de flanc seulement ([AuthoredSpec.view], [FrontRig2027]), en degrés :
     * [shoulderAbduction] 0 bras le long du corps, 90 à l'horizontale sur le côté, 180 au-dessus de la tête, − croisé
     * devant le corps ; [hipAbduction] + cuisse écartée, − croisée vers l'autre jambe ; [shoulderRotation] et
     * [hipRotation] : rotation du bras ou de la cuisse sur son axe, + externe, − interne (avant-bras d'un « chandelier »,
     * genoux qui basculent assis). La flexion ([shoulder], [hip], [elbow], [knee]) garde son sens : elle porte le segment
     * vers l'avant, donc vers le spectateur de face, qui le voit raccourci. Ignorés de profil.
     */
    val shoulderAbduction: Float = 0f,
    val hipAbduction: Float = 0f,
    val shoulderRotation: Float = 0f,
    val hipRotation: Float = 0f,
    /**
     * Vues de face, de dos, de flanc et de dessus : rotation de l'avant-bras sur son axe (+ pronation depuis la prise
     * neutre, − supination). Elle oriente le manche d'un haltère tenu ([HeldSpec.grip]) ; elle ne déplace aucun os.
     */
    val forearmTwist: Float = 0f,
    /**
     * Vues de face, de dos, de flanc et de dessus : rotation du bras ou de la cuisse autour de l'axe du tronc (abduction
     * horizontale : + vers l'extérieur, − vers l'avant et l'intérieur). C'est le geste du pec deck (bras à 90° qui se
     * referment devant), des écartés couchés et des machines à abducteurs et adducteurs (cuisse fléchie qui s'ouvre) ;
     * le genou et le coude gardent leur pli, le tibia et l'avant-bras gardent leur direction.
     */
    val shoulderHorizontal: Float = 0f,
    val hipHorizontal: Float = 0f,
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
    /** Image en mouvement (saut, élan, réception) : l'équilibre statique n'y est pas exigé. */
    val dynamic: Boolean = false,
    /** Prise en supination (paumes vers soi) : le poing est dessiné retourné. */
    val supinated: Boolean = false,
    /**
     * Mains entre les genoux : la jambe proche est dessinée devant le bras proche (soulevé sumo). Mis sur chaque image
     * quand l'appui déclaré ([AuthoredSpec.stance]) a les mains plus serrées que les pieds.
     */
    val armsInside: Boolean = false,
    /**
     * Appui qui ne glisse pas depuis l'image précédente (par défaut le premier appui commun) ; « none » : aucun (un pas,
     * un saut : la hanche avance de [dx]).
     */
    val anchor: String? = null,
    /**
     * Omoplates (lot D) : élévation (+, vers les oreilles ; −, abaissement) et protraction (+, épaules vers l'avant ; −,
     * rapprochées) de l'épaule par rapport au tronc, en unités du gréement (≈ 1,9 mm). Bornes : −20..35 et −25..25.
     */
    val scapulaUp: Float = 0f,
    val scapulaForward: Float = 0f,
    /**
     * Lot D : hauteur (unités) du point le plus bas du corps au-dessus du sol quand rien ne le porte au sol, sur un banc ou
     * à une barre (saut à la corde, grimper de corde, ergomètre porté par un accessoire). Absente : la hauteur d'avant.
     */
    val lift: Float? = null,
    /**
     * Angles libres (atelier L-CL-24) : « near.knee », « trunk », « far.hip:-10..20 »… L'outil les ajuste, au plus près
     * de la valeur rédigée et dans les limites humaines (± 20° par défaut), pour que les appuis touchent, que rien ne
     * s'enfonce, que l'équilibre tienne et que les consignes déclarées soient respectées. La revue juge le résultat.
     */
    val free: List<String> = emptyList(),
    /**
     * Colonne courbée (25 octobre 2026), en degrés : flexion lombaire et thoracique, + le dos s'arrondit (chat, crunch à
     * la poulie), − il se creuse (vache). [trunk] devient l'orientation du bassin ; les épaules, le cou et les bras
     * suivent le haut du tronc. Bornes : lombaires −30..50, thorax −25..40. Absents : le tronc rigide d'avant.
     */
    val lumbar: Float = 0f,
    val thoracic: Float = 0f,
    /**
     * Vues de face, de dos et de flanc ([AuthoredSpec.view]) : inclinaison latérale du tronc dans le plan de l'image,
     * en degrés ; + vers la droite de l'image, −90 / 90 : corps couché sur le flanc (gainage latéral). Ignorée de profil.
     */
    val trunkSide: Float = 0f,
    /**
     * Vues de face, de dos, de flanc et de dessus : orientation du corps entier autour de la verticale (degrés ; + le
     * sujet tourne vers sa gauche, 90 : il présente son flanc gauche, 180 : son dos). 30 à 45 : trois quarts.
     */
    val yaw: Float = 0f,
    /** Rotation du thorax sur le bassin, autour de l'axe du tronc (+ vers la gauche du sujet) : bûcheron, livre ouvert. */
    val trunkTwist: Float = 0f,
    /**
     * Vue de cette image quand elle diffère de [AuthoredSpec.view] (« front », « back », « flank », « top ») : le corps
     * est le même en 3D, seule la caméra change ; le fantôme est reprojeté dans la vue de l'étape montrée. Le profil
     * ne se mélange pas aux autres vues.
     */
    val view: String? = null,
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
    /** Matériel tenu ou posé sur le corps (atelier L-CL-24, [AuthoredWorld2027]). */
    val held: List<HeldSpec> = emptyList(),
    /** Ce qui porte le corps en plus du sol : banc, caisse, barre fixe… (appuis « partie@support »). */
    val supports: List<SupportSpec> = emptyList(),
    /** Consignes rendues vérifiables, image par image. */
    val checks: List<CheckSpec> = emptyList(),
    /** Accessoires dessinés, sans modèle dans l'atelier (lot D, [Props2027]) ; appuis « partie@accessoire ». */
    val props: List<PropSpec> = emptyList(),
    /** Famille dont la spec a été déclinée (provenance ; la spec livrée est développée, sans héritage). */
    val family: String? = null,
    /**
     * Prise montrée en loupe ([GripInset2027]) : « pronated » ou « supinated » (toutes les images en supination). À
     * déclarer quand la prise fait l'exercice (curl en pronation, tractions en supination) : de profil, le poing ne la
     * dit pas.
     */
    val grip: String? = null,
    /**
     * Vue de la figure (25 octobre 2026) : absente ou « profile », le personnage de profil d'avant, à l'identique ;
     * « front » (de face), « back » (de dos) ou « flank » (de face, couché sur le flanc : [FrameSpec.trunkSide]) — voir
     * [FrontRig2027]. Une seule vue par planche.
     */
    val view: String? = null,
    /** Étape montrée en vignette, quand la deuxième (par défaut) ne distingue pas l'exercice (swing américain : bras au-dessus de la tête). */
    val thumb: Int? = null,
    /**
     * Fantôme du départ : « flat » le dessine en aplat d'une seule teinte, opaque. Translucide (par défaut), ses calques
     * superposés s'additionnent sur les jambes (≈ 0,8 d'opacité contre 0,34 sur la tête) : aux dips, ses jambes se
     * lisaient comme une jambe lancée en ciseaux (relecture du lot 1).
     */
    val ghost: String? = null,
    /**
     * Fantôme de chaque étape (indice d'image, aligné sur [sequence] ; null : le départ). Une étape qui dit deux temps
     * (« incliner le buste puis se relever ») montre l'arrivée avec le premier temps en fantôme ; un retour peut montrer
     * d'où il revient.
     */
    val ghosts: List<Int?>? = null,
    /** Mur placé à distance (lot D) quand aucune partie du corps ne le touche : wall ball, et sa cible. */
    val wall: WallSpec? = null,
    /**
     * Appui du départ montré en loupe, vu de dessus ([StanceInset2027]) : écart des pieds, ouverture des pointes, écart
     * des mains (cm). À déclarer quand l'appui fait l'exercice (soulevé sumo) : de profil, le pied lointain est caché.
     */
    val stance: StanceSpec? = null,
)

/**
 * Mur à distance (lot D) : [offset] depuis la hanche de la première image (+ devant la figure, − derrière), en unités ;
 * [target] : hauteur d'une cible au mur au-dessus du sol (unités), dessinée comme un repère, jamais une norme.
 */
@Serializable
data class WallSpec(val offset: Float, val target: Float? = null)

/** Ce que la pose ne tient pas : un appui qui flotte, une partie dans le sol, une limite dépassée. */
data class PoseIssue(val frame: Int, val code: String, val detailFr: String, val blocking: Boolean, val excess: Float = 0f)

data class AuthoredFigure(val spec: AuthoredSpec, val poses: List<Pose>, val issues: List<PoseIssue>, val wallX: Float?,
                          val world: AuthoredWorld = AuthoredWorld.EMPTY, val solved: List<FrameSpec> = emptyList(),
                          /** Mur à gauche de la figure (poitrine au mur tête en bas) ; à droite sinon. */
                          val wallLeft: Boolean = false,
                          /** Vues de face, de dos et de flanc ([FrontRig2027]) : les images posées ; [poses] reste vide. */
                          val front: List<FrontPose> = emptyList(),
                          /** Les mêmes images en 3D (reprojection du fantôme, matériel, vue de dessus). */
                          val bodies: List<Body3> = emptyList()) {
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
    /** Flexion (+) et extension (−) de la colonne, réparties sur les vertèbres de chaque étage (amplitudes actives courantes). */
    val LUMBAR_LIMIT = -30f..50f
    val THORACIC_LIMIT = -25f..40f

    private val json = Json { ignoreUnknownKeys = false }
    fun parse(text: String): AuthoredSpec = json.decodeFromString(AuthoredSpec.serializer(), text)

    /** Chemin d'une spec parente sous `poses2027/` : `family/<nom>` → `families/<nom>.json`, sinon `<id>.json`. */
    fun specPath(parent: String) = if (parent.startsWith("family/")) "families/${parent.removePrefix("family/")}.json" else "$parent.json"

    /** Avec héritage (`extends`) : [load] rend le texte d'une spec parente (`family/<nom>` : une famille). */
    fun parse(text: String, load: (String) -> String?): AuthoredSpec = AuthoredWorld2027.decode(AuthoredWorld2027.resolve(text, load))

    /** Cheville d'un pied d'appui à plat, déduite de l'inclinaison du tibia (degrés ; + flexion dorsale). */
    fun impliedAnkles(f: FrameSpec): Map<String, Float> {
        val p = fk(f)
        return listOf("near" to Near.NEAR, "far" to Near.FAR).filter { (side, _) -> "${side}_foot" in parts(f) }.associate { (side, s) ->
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
        val p = fk(f)
        ankles + sides.flatMap { (side, l) ->
            val s = if (side == "near") Near.NEAR else Near.FAR
            // Un membre écarté du plan du profil : son pli PROJETÉ peut sembler inversé (avant-bras qui remonte derrière le bras
            // pour tenir une barre sur le dos). La limite humaine porte alors sur le pli réel, recalculé en 3D.
            val elbow3D = if (l.upperArmOut != 0f || l.forearmOut != 0f) flexion3D(p.upperArm.getValue(s), l.upperArmOut, p.forearm.getValue(s), l.forearmOut) else null
            val knee3D = if (l.thighOut != 0f || l.shankOut != 0f) flexion3D(p.thigh.getValue(s), l.thighOut, p.shank.getValue(s), l.shankOut) else null
            listOf("hip" to l.hip, "knee" to l.knee, "ankle" to l.ankle, "shoulder" to l.shoulder, "elbow" to l.elbow, "wrist" to l.wrist)
                .filter { (k, _) -> !(k == "elbow" && elbow3D != null) && !(k == "knee" && knee3D != null) }
                .filter { (k, v) -> v !in LIMITS.getValue(k) }
                .map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de ${LIMITS.getValue(k)}", true) } +
                listOfNotNull(elbow3D?.let { "elbow" to it }, knee3D?.let { "knee" to it }).filter { (k, v) -> v !in LIMITS.getValue(k) }
                    .map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k : pli réel (3D) ${v.toInt()}° hors de ${LIMITS.getValue(k)}", true) } +
                listOf("upperArmOut" to l.upperArmOut, "thighOut" to l.thighOut).filter { (_, v) -> v !in 0f..80f }
                    .map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de 0..80", true) } +
                listOf("forearmOut" to l.forearmOut, "shankOut" to l.shankOut).filter { (_, v) -> v !in -80f..80f }
                    .map { (k, v) -> PoseIssue(i, "LIMIT", "$side.$k = $v° hors de −80..80", true) }
        } + (if (f.neck !in NECK_LIMIT) listOf(PoseIssue(i, "LIMIT", "neck = ${f.neck}° hors de $NECK_LIMIT", true)) else emptyList()) +
            (if (f.lumbar !in LUMBAR_LIMIT || f.thoracic !in THORACIC_LIMIT) listOf(PoseIssue(i, "LIMIT", "colonne (lombaires ${f.lumbar}°, thorax ${f.thoracic}°) hors de $LUMBAR_LIMIT / $THORACIC_LIMIT", true)) else emptyList()) +
            (if (f.scapulaUp !in -20f..35f || f.scapulaForward !in -25f..25f) listOf(PoseIssue(i, "LIMIT", "omoplates (${f.scapulaUp}, ${f.scapulaForward}) hors de −20..35 / −25..25", true)) else emptyList())
    }

    private fun rad(d: Float) = deg(d)

    /** Longueur projetée d'un segment écarté du plan du profil (l'écart d'un avant-bras ou d'un tibia est signé). */
    private fun outScale(deg: Float) = kotlin.math.cos(Math.toRadians(kotlin.math.abs(deg).coerceIn(0f, 80f).toDouble())).toFloat()

    /**
     * Pli réel d'une charnière (degrés, 0 = tendue) à partir des directions projetées et des écarts hors du plan : le
     * segment proximal sort du côté de son écart, le distal du même côté si son écart est positif, revient vers l'axe du
     * corps s'il est négatif.
     */
    fun flexion3D(proximal: Float, proximalOut: Float, distal: Float, distalOut: Float): Float {
        fun v(a: Float, out: Float): Triple<Double, Double, Double> {
            val o = Math.toRadians(out.toDouble()); val c = kotlin.math.cos(o)
            return Triple(kotlin.math.cos(a.toDouble()) * c, kotlin.math.sin(a.toDouble()) * c, kotlin.math.sin(o))
        }
        val u = v(proximal, proximalOut); val f = v(distal, distalOut)
        val dot = (u.first * f.first + u.second * f.second + u.third * f.third).coerceIn(-1.0, 1.0)
        return Math.toDegrees(kotlin.math.acos(dot)).toFloat()
    }

    /** Les parties en appui d'une image, quelle que soit la cible (sol, banc, caisse, barre). */
    private fun parts(f: FrameSpec) = f.contacts.map { it.substringBefore('@') }.toSet()

    /** Angles → posture, hanche à l'origine (les appuis la placeront). */
    fun fk(f: FrameSpec, hip: Vec = Vec(0f, 0f)): Pose {
        val trunk = rad(-90f + f.trunk)
        val down = trunk + rad(180f)
        // Colonne courbée : le bassin porte les cuisses, le thorax porte le cou et les bras.
        val curved = f.lumbar != 0f || f.thoracic != 0f
        val top = if (curved) trunk + rad(f.lumbar + f.thoracic) else trunk
        val topDown = if (curved) top + rad(180f) else down
        val near = f.near; val far = f.far ?: f.near
        fun thigh(l: LimbSpec) = down - rad(l.hip)
        fun shank(l: LimbSpec) = thigh(l) + rad(l.knee)
        // Pied d'appui à plat : il est horizontal, la cheville en découle (vérifiée par [impliedAnkles]).
        val parts = parts(f)
        fun foot(l: LimbSpec, side: String) = if ("${side}_foot" in parts) 0f else shank(l) - rad(90f) - rad(l.ankle)
        fun upper(l: LimbSpec) = topDown - rad(l.shoulder)
        fun fore(l: LimbSpec) = upper(l) - rad(l.elbow)
        // Main à plat : au sol, doigts vers l'avant ; au mur, doigts vers le haut.
        fun hand(l: LimbSpec, side: String) = when {
            f.flatHands && "wall_hands" in f.contacts -> rad(-90f)
            f.flatHands && "${side}_hand" in parts -> 0f
            else -> fore(l) - rad(l.wrist)
        }
        val neck = top + rad(f.neck)
        // Orteils retournés seulement corps couché (planche, pompe) ; debout, l'avant-pied garde la forme du pied.
        val toes = parts.any { it.endsWith("_toes") } && f.trunk > 45f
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
            upperArmScale = mapOf(Near.NEAR to outScale(near.upperArmOut), Near.FAR to outScale(far.upperArmOut)),
            forearmScale = mapOf(Near.NEAR to outScale(near.forearmOut), Near.FAR to outScale(far.forearmOut)),
            thighScale = mapOf(Near.NEAR to outScale(near.thighOut), Near.FAR to outScale(far.thighOut)),
            shankScale = mapOf(Near.NEAR to outScale(near.shankOut), Near.FAR to outScale(far.shankOut)),
            supinated = f.supinated,
            armsInside = f.armsInside,
            scapula = Vec(f.scapulaForward, f.scapulaUp),
            lumbar = rad(f.lumbar), thoracic = rad(f.thoracic),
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
        fun thigh(s: Near) = SegmentFrame(p.hipOf(s), p.thigh.getValue(s), p.thighLength(s), ProfileBody.THIGH, p.facing).outline()
        fun fore(s: Near) = SegmentFrame(p.elbow(s), p.forearm.getValue(s), p.forearmLength(s), ProfileBody.FOREARM, p.facing).outline()
        fun upper(s: Near) = SegmentFrame(p.shoulderOf(s), p.upperArm.getValue(s), p.upperArmLength(s), ProfileBody.UPPER_ARM, p.facing).outline()
        val torso = p.torsoFrame().outline()
        val head = Vec.dir(p.head).let { up -> ProfileBody.map(ProfileBody.HEAD, p.headPivot, up.rot(deg(90f) * p.facing), up) }
        return when (part) {
            // Talon : pied libre (cheville rédigée), c'est son point le plus bas qui porte (attaque du pas).
            "near_foot", "far_foot", "near_toes", "far_toes", "near_heel", "far_heel" -> foot(side(part.substringBefore('_')))
            // Genou au sol : le haut du tibia et le bas de la cuisse, là où l'on s'agenouille.
            "near_knee", "far_knee" -> side(part.substringBefore('_')).let { s ->
                val k = p.knee(s); (shank(s) + thigh(s)).filter { (it - k).length < 70f } }
            "near_hand", "far_hand" -> hand(side(part.substringBefore('_')))
            "near_forearm", "far_forearm" -> side(part.substringBefore('_')).let { fore(it) + hand(it) }
            "seat" -> torso.filter { (it - p.hip).length < 120f } + Near.entries.flatMap { thigh(it).filter { q -> (q - p.hip).length < 140f } }
            "back", "chest" -> torso
            // Haut du dos (omoplates) et bas du dos (lombaires, sacrum) : la face arrière du tronc, sans le reste.
            "upper_back" -> (0..12).map { k -> p.torsoFrame().at(0.6f + 0.035f * k, -1f) }
            "lower_back" -> (0..12).map { k -> p.torsoFrame().at(-0.05f + 0.04f * k, -1f) }
            "head" -> head
            "all" -> torso + head + Near.entries.flatMap { thigh(it) + shank(it) + foot(it) + upper(it) + fore(it) + hand(it) }
            else -> error("Appui inconnu : $part")
        }
    }

    private fun shift(p: Pose, d: Vec) = p.copy(hip = p.hip + d)

    /** Ce que la spec déclare et que l'atelier ne connaît pas : refusé, jamais deviné. */
    fun declarationIssues(spec: AuthoredSpec): List<PoseIssue> = buildList {
        // Une vue par image n'existe que dans une planche de face, de dos, de flanc ou de dessus : le profil ne se mélange pas.
        spec.frames.forEachIndexed { i, f -> if (f.view != null) add(PoseIssue(i, "DECLARATION", "vue par image (${f.view}) dans une planche de profil", true)) }
        val supports = spec.supports.map { MachineKit2027.id(it) } + spec.props.map { it.id }
        spec.supports.forEach { if (it.kind !in AuthoredWorld2027.SURFACES + AuthoredWorld2027.BARS + MachineKit2027.KINDS) add(PoseIssue(-1, "DECLARATION", "support inconnu : ${it.kind}", true)) }
        spec.held.forEach { h ->
            if (h.kind !in AuthoredWorld2027.HELD_KINDS) add(PoseIssue(-1, "DECLARATION", "objet inconnu : ${h.kind}", true))
            if (h.at !in setOf("hands", "near_hand", "far_hand", "back", "front_rack", "hips", "chest", "elbows")) add(PoseIssue(-1, "DECLARATION", "objet ${h.kind} : position inconnue ${h.at}", true))
            h.onFloor.forEach { if (it !in spec.frames.indices) add(PoseIssue(-1, "DECLARATION", "objet ${h.kind} au sol dans une image absente ($it)", true)) }
        }
        spec.frames.forEachIndexed { i, f ->
            f.contacts.map { AuthoredWorld2027.parse(it) }.forEach { c ->
                when {
                    c.target == "floor" || c.target == "wall" -> {}
                    c.target !in supports -> add(PoseIssue(i, "DECLARATION", "appui sur ${c.target}, support non déclaré", true))
                }
                if (c.held && (c.target != "floor" || spec.held.none { it.kind == c.part })) add(PoseIssue(i, "DECLARATION", "appui ${c.part}@${c.target} : objet non tenu ou cible autre que le sol", true))
            }
        }
        spec.checks.forEach { ch -> if (ch.kind !in setOf("angle", "vertical", "over", "above", "gap", "contact")) add(PoseIssue(-1, "DECLARATION", "contrôle inconnu : ${ch.kind}", true)) }
        addAll(Props2027.declarationIssues(spec))
        spec.grip?.let { if (it !in setOf("pronated", "supinated")) add(PoseIssue(-1, "DECLARATION", "prise inconnue : $it", true)) }
        spec.ghost?.let { if (it != "flat") add(PoseIssue(-1, "DECLARATION", "fantôme inconnu : $it", true)) }
        spec.ghosts?.let { g ->
            if (g.size != (spec.sequence?.size ?: spec.frames.size)) add(PoseIssue(-1, "DECLARATION", "fantômes : ${g.size} pour ${spec.sequence?.size ?: spec.frames.size} étapes", true))
            g.filterNotNull().forEach { if (it !in spec.frames.indices) add(PoseIssue(-1, "DECLARATION", "fantôme vers une image absente ($it)", true)) }
        }
        spec.thumb?.let { if (it !in 0 until (spec.sequence?.size ?: spec.frames.size)) add(PoseIssue(-1, "DECLARATION", "vignette vers une étape absente ($it)", true)) }
        spec.stance?.let { st ->
            if (st.feet !in 15f..120f) add(PoseIssue(-1, "DECLARATION", "appui : écart des pieds ${st.feet} cm hors de 15..120", true))
            if (st.toesOut !in 0f..60f) add(PoseIssue(-1, "DECLARATION", "appui : ouverture des pointes ${st.toesOut}° hors de 0..60", true))
            st.hands?.let { if (it !in 10f..120f) add(PoseIssue(-1, "DECLARATION", "appui : écart des mains $it cm hors de 10..120", true)) }
        }
    }

    private class Settled(val pose: Pose, val issues: List<PoseIssue>, val worst: Float, val fresh: List<SupportPlacement>)

    /**
     * Hauteur des barres de suspension. Une image debout au sol, mains à la barre (installer la prise, la quitter), la
     * fixe : la barre est à la prise de cette image. Sinon, au plus bas, le corps garde [AuthoredWorld2027.HANG_CLEARANCE]
     * au-dessus du sol.
     */
    private fun hangingBars(spec: AuthoredSpec): Map<String, Float> = AuthoredWorld2027.HANGING.mapNotNull { kind ->
        val frames = spec.frames.filter { f -> f.contacts.any { AuthoredWorld2027.parse(it).target == kind } }
        if (frames.isEmpty()) return@mapNotNull null
        // Hauteur déclarée (barres parallèles, barre fixe basse) : au-dessus du sol, telle quelle.
        spec.supports.firstOrNull { it.kind == kind }?.height?.let { return@mapNotNull kind to FLOOR_Y - it }
        frames.firstOrNull { f -> f.contacts.map { AuthoredWorld2027.parse(it) }.any { it.onFloor && !it.held } }?.let { f ->
            val p = fk(f); val floor = f.contacts.map { AuthoredWorld2027.parse(it) }.filter { it.onFloor && !it.held }
            val dy = floor.minOf { c -> FLOOR_Y - AuthoredWorld2027.points(p, c.part).maxOf { it.y } }
            return@mapNotNull kind to AuthoredWorld2027.grip(p, Near.NEAR).y + dy
        }
        val below = frames.maxOf { f -> val p = fk(f); outline(p, "all").maxOf { it.y } - AuthoredWorld2027.grip(p, Near.NEAR).y }
        kind to FLOOR_Y - below - AuthoredWorld2027.HANG_CLEARANCE
    }.toMap()

    private fun surfacePlacement(kind: String, spec: AuthoredSpec, pts: List<Vec>, pose: Pose, part: String): SupportPlacement {
        val s = spec.supports.first { it.kind == kind }
        val cx = (pts.minOf { it.x } + pts.maxOf { it.x }) / 2 + s.offset
        val length = when {
            kind == "box" -> AuthoredWorld2027.BOX_WIDTH; kind == "incline_bench" -> AuthoredWorld2027.INCLINE_SEAT
            s.across -> AuthoredWorld2027.BENCH_ACROSS; s.fit -> AuthoredWorld2027.MACHINE_SEAT; else -> AuthoredWorld2027.BENCH_LENGTH
        }
        val top = if (s.fit) pts.maxOf { it.y } else if (kind == "box") FLOOR_Y - (s.height ?: AuthoredWorld2027.BOX_HEIGHT) else FLOOR_Y - Equipment2027.BENCH_TOP
        if (kind == "incline_bench") {
            // Assise sous le siège, dossier qui monte derrière lui ; pour un appui du dos seul, l'assise est sous la hanche.
            val seatX = if (part == "seat") cx else pose.hip.x + s.offset
            return SupportPlacement(kind, seatX - length * 0.35f, seatX + length * 0.65f, top, angle = s.angle ?: 45f)
        }
        return if (s.anchor == "beyond") {
            // Le support commence là où la partie le touche et s'étend à l'opposé des hanches : un pied entier sur la marche
            // (marge 15), les omoplates au bord du banc (marge 2 : au-delà, le dos qui descend entrerait dans le coussin).
            val dir = if (cx >= pose.hip.x) 1f else -1f
            val low = pts.maxOf { it.y }.let { y -> pts.filter { it.y > y - 12f } }
            val margin = if (part in setOf("back", "upper_back", "lower_back", "seat", "chest")) 2f else 15f
            if (dir > 0) (low.minOf { it.x } - margin + s.offset).let { SupportPlacement(kind, it, it + length, top, across = s.across) }
            else (low.maxOf { it.x } + margin + s.offset).let { SupportPlacement(kind, it - length, it, top, across = s.across) }
        } else SupportPlacement(kind, cx - length / 2, cx + length / 2, top, across = s.across, seat = s.fit)
    }

    private fun barPlacement(kind: String, at: Vec) = SupportPlacement(kind, at.x, at.x, at.y, point = at)

    /** Points d'un appui sur un support placé, et leur écart (≥ 0 : au-dessus ; dossier : devant). */
    private fun surfaceGap(sp: SupportPlacement, part: String, pts: List<Vec>): Float? {
        if (sp.kind == "incline_bench" && part == "back") {
            val n = sp.backrestDir.rot(deg(90f)) // normale vers l'avant du dossier
            return pts.minOf { (it - sp.backrestFoot).let { d -> d.x * n.x + d.y * n.y } }
        }
        val within = pts.filter { it.x >= sp.x0 - 2f && it.x <= sp.x1 + 2f }
        return if (within.isEmpty()) null else sp.top - within.maxOf { it.y }
    }

    private fun settle(spec: AuthoredSpec, f: FrameSpec, i: Int, prev: Pose?, prevSpec: FrameSpec?,
                       supports: Map<String, SupportPlacement>, hanging: Map<String, Float>): Settled {
        val machine = spec.supports.filter { it.kind in MachineKit2027.KINDS }.map { MachineKit2027.id(it) }.toSet()
        val props = spec.props.map { it.id }.toSet()
        val contacts = f.contacts.map { AuthoredWorld2027.parse(it) }.filter { it.target != "wall" && it.target !in machine && it.target !in props }
        val floor = contacts.filter { it.onFloor && !it.held }
        val bar = contacts.firstOrNull { it.target in AuthoredWorld2027.BARS }
        val surf = contacts.filter { it.target in AuthoredWorld2027.SURFACES }
        val issues = mutableListOf<PoseIssue>()
        val fresh = mutableListOf<SupportPlacement>()
        fun pts(p: Pose, c: AuthoredWorld2027.Contact) = AuthoredWorld2027.points(p, c.part)
        var pose = fk(f)
        var anchoredX = false
        // Anneaux, pieds au sol (tirage aux anneaux) : l'anneau suit la main, la sangle pivote autour de son ancrage.
        val swing = bar?.target == "rings" && floor.isNotEmpty()
        if (bar != null && !swing && (supports[bar.target] != null || bar.target in hanging)) {
            // Suspendu (ou en appui sur des barres) : la prise est sur la barre, la barre ne bouge pas d'une image à l'autre.
            val g = pts(pose, bar).first()
            val at = supports[bar.target]?.point ?: Vec((prev?.hip?.x ?: 0f) + f.dx + (g.x - pose.hip.x), hanging.getValue(bar.target))
            pose = shift(pose, at - g)
            anchoredX = true
            if (supports[bar.target] == null) fresh += barPlacement(bar.target, at)
        } else if (surf.any { supports[it.target]?.seat == true }) {
            // Assis sur une assise de machine déjà réglée : elle porte le corps ; les pieds doivent toucher le sol (écart sinon).
            val c = surf.first { supports[it.target]?.seat == true }
            pose = shift(pose, Vec(0f, supports.getValue(c.target).top - pts(pose, c).maxOf { it.y }))
        } else if (floor.isNotEmpty()) {
            // Vertical : la partie portante la plus basse touche le sol ; les autres appuis déclarés flottent de leur écart.
            val dy = floor.minOf { c -> FLOOR_Y - pts(pose, c).maxOf { it.y } }
            pose = shift(pose, Vec(0f, dy))
        } else if (surf.isEmpty()) pose = shift(pose, Vec(0f, f.lift?.let { FLOOR_Y - it - outline(pose, "all").maxOf { p -> p.y } } ?: (FLOOR_Y - 600f)))
        if (!anchoredX) {
            // Horizontal : un appui commun avec l'image précédente ne glisse pas (pied planté, mains posées).
            val anchor = if (f.anchor == "none") null else prevSpec?.let { ps -> (f.anchor?.let { listOf(it) } ?: f.contacts).firstOrNull { c ->
                val k = AuthoredWorld2027.parse(c)
                // Le dos, le siège, la poitrine roulent ou glissent sur leur appui : ils n'ancrent jamais l'image (L-CL-24 : la
                // relecture a vu les pieds de l'hip thrust avancer de 5 cm, l'image étant ancrée par le haut du dos).
                c in ps.contacts && c in f.contacts && k.target != "wall" && !k.held &&
                    (f.anchor != null || k.part !in setOf("back", "upper_back", "lower_back", "chest", "seat"))
            } }?.let { AuthoredWorld2027.parse(it) }
            pose = if (prev != null && anchor != null) {
                val a = pts(prev, anchor); val b = pts(pose, anchor)
                shift(pose, Vec(a.minOf { it.x } - b.minOf { it.x }, 0f))
            } else shift(pose, Vec((prev?.hip?.x ?: 0f) + f.dx - pose.hip.x, 0f))
        }
        if (bar == null && floor.isEmpty() && surf.isNotEmpty()) {
            // Porté seulement par un banc ou une caisse : l'appui le plus bas touche son plateau.
            val c = surf.first()
            val top = supports[c.target]?.top ?: if (c.target == "box") FLOOR_Y - (spec.supports.first { it.kind == "box" }.height ?: AuthoredWorld2027.BOX_HEIGHT) else FLOOR_Y - Equipment2027.BENCH_TOP
            pose = shift(pose, Vec(0f, top - pts(pose, c).maxOf { it.y }))
        }
        // Premiers usages : banc, caisse, barre basse placés par cette image.
        surf.forEach { c -> if (supports[c.target] == null && fresh.none { it.kind == c.target }) fresh += surfacePlacement(c.target, spec, pts(pose, c), pose, c.part) }
        if (bar != null && supports[bar.target] == null && fresh.none { it.kind == bar.target }) fresh += if (swing) {
            val g = pts(pose, bar).first(); val s = spec.supports.first { it.kind == "rings" }
            val anchor = Vec(g.x + s.offset, FLOOR_Y - (s.height ?: AuthoredWorld2027.RING_ANCHOR))
            SupportPlacement("rings", anchor.x, anchor.x, anchor.y, point = anchor, strap = (anchor - g).length)
        } else barPlacement(bar.target, pts(pose, bar).first())
        // Un appui au sol déjà posé à l'image précédente ne glisse pas. Mains à une barre fixe : aucun (le corps pivote).
        // Sinon, un pied à plat, même s'il n'ancre pas l'image (hip thrust : le dos roule sur le banc, les pieds restent) ;
        // orteils, genoux et dos roulent sur leur appui. Sauf pas ou saut.
        if (f.anchor != "none" && prev != null && prevSpec != null) f.contacts.filter { it in prevSpec.contacts }.map { AuthoredWorld2027.parse(it) }
            .filter { it.onFloor && !it.held && (anchoredX || it.part.endsWith("_foot")) }.forEach { c ->
                val slide = abs(pts(prev, c).minOf { it.x } - pts(pose, c).minOf { it.x })
                if (slide > CONTACT_TOLERANCE) issues += PoseIssue(i, "SLIDE", "${c.part} glisse de ${slide.toInt()} unités depuis l'image précédente", true, slide - CONTACT_TOLERANCE)
            }
        // Écarts de chaque appui.
        var worst = 0f
        contacts.forEach { c ->
            if (c.held) return@forEach
            val p = pts(pose, c)
            when {
                c.onFloor -> {
                    val gap = FLOOR_Y - p.maxOf { it.y }; worst = maxOf(worst, gap)
                    if (gap > CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "${c.part} flotte de ${gap.toInt()} unités au-dessus du sol", true, gap - CONTACT_TOLERANCE)
                }
                swing && c.target == "rings" -> {
                    val sp = supports["rings"] ?: fresh.first { it.kind == "rings" }
                    val dev = abs((p.first() - sp.point!!).length - sp.strap!!); worst = maxOf(worst, dev)
                    if (dev > AuthoredWorld2027.GRIP_TOLERANCE) issues += PoseIssue(i, "STRAP", "la sangle devrait s'allonger de ${dev.toInt()} unités pour suivre la main", true, dev - AuthoredWorld2027.GRIP_TOLERANCE)
                }
                c.target in AuthoredWorld2027.BARS -> {
                    val b = (supports[c.target] ?: fresh.first { it.kind == c.target }).point!!
                    val gap = (p.first() - b).length; worst = maxOf(worst, gap)
                    if (gap > AuthoredWorld2027.GRIP_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "la prise est à ${gap.toInt()} unités de la barre (${c.target})", true, gap - AuthoredWorld2027.GRIP_TOLERANCE)
                }
                else -> {
                    val sp = supports[c.target] ?: fresh.first { it.kind == c.target }
                    val gap = surfaceGap(sp, c.part, p)
                    if (gap == null) { worst = maxOf(worst, 999f); issues += PoseIssue(i, "OFF_SUPPORT", "${c.part} n'est pas au-dessus du support ${c.target}", true, 200f) }
                    else {
                        worst = maxOf(worst, abs(gap))
                        if (gap > CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "${c.part} flotte de ${gap.toInt()} unités au-dessus de ${c.target}", true, gap - CONTACT_TOLERANCE)
                    }
                }
            }
        }
        // Rien ne s'enfonce dans le sol.
        val deepest = outline(pose, "all").maxOf { it.y }
        if (deepest > FLOOR_Y + PENETRATION_TOLERANCE)
            issues += PoseIssue(i, "PENETRATION", "une partie du corps passe ${(deepest - FLOOR_Y).toInt()} unités sous le sol", true, deepest - FLOOR_Y - PENETRATION_TOLERANCE)
        return Settled(pose, issues, worst, fresh)
    }

    /** La spec entière : limites, posture de chaque image, appuis, alignement des appuis communs d'une image à l'autre. */
    fun build(declared: AuthoredSpec): AuthoredFigure {
        if (declared.id == D35DownhillWalk2027.exerciseId) return D35DownhillWalk2027.build(declared)
        // Vue de face, de dos ou de flanc : son propre gréement ; de profil (vue absente), le chemin d'avant, inchangé.
        if (declared.view != null && declared.view != "profile") return FrontRig2027.build(declared)
        // Prise en supination déclarée pour l'exercice : chaque image a le poing retourné.
        // Mains plus serrées que les pieds : chaque image a les bras entre les genoux.
        val spec = declared.copy(frames = declared.frames.map {
            it.copy(supinated = it.supinated || declared.grip == "supinated", armsInside = it.armsInside || declared.stance?.handsInside == true)
        })
        val issues = (limitViolations(spec) + declarationIssues(spec)).toMutableList()
        if (issues.any { it.code == "DECLARATION" }) return AuthoredFigure(spec, emptyList(), issues, null)
        val wall = spec.setting == "wall"
        val hanging = hangingBars(spec)
        val supports = linkedMapOf<String, SupportPlacement>()
        val placed = mutableListOf<Pose>()
        val solved = mutableListOf<FrameSpec>()
        spec.frames.forEachIndexed { i, f0 ->
            val prev = placed.lastOrNull(); val prevSpec = spec.frames.getOrNull(i - 1)
            val n = f0.contacts.count { it != "wall_hands" && !AuthoredWorld2027.parse(it).held }
            val f = when {
                f0.free.isNotEmpty() -> solveFree(f0) { c ->
                    val st = settle(spec, c, i, prev, prevSpec, supports, hanging)
                    val held = AuthoredWorld2027.place(spec, st.pose, i)
                    // Un écart bloquant coûte d'abord d'exister (100), puis son excès au carré : une solution sans écart l'emporte
                    // toujours sur une solution proche des angles rédigés mais encore fausse.
                    // Coussins et rouleaux de machine : placés par la première image, ils comptent aussi.
                    val machine = if (spec.supports.none { it.kind in MachineKit2027.KINDS }) emptyList() else
                        (placed + st.pose).let { ps -> MachineKit2027.issues(spec, ps, MachineKit2027.place(spec, ps)).filter { it.frame == i } }
                    val props = if (spec.props.isEmpty()) emptyList() else (placed + st.pose).let { ps ->
                        val w = AuthoredWorld(supports.values + st.fresh, ps.mapIndexed { k, p -> AuthoredWorld2027.place(spec, p, k) })
                        Props2027.issues(spec, ps, Props2027.resolve(spec, ps, w)).filter { it.frame == i } }
                    (st.issues + machine + props + AuthoredChecks2027.frameIssues(spec, i, c, st.pose, held, supports.values + st.fresh)).filter { it.blocking }
                        .sumOf { (100f + it.excess * it.excess).toDouble() }.toFloat()
                }
                f0.solveTrunk && n >= 2 -> solveTrunk(f0) { c -> settle(spec, c, i, prev, prevSpec, supports, hanging).worst }
                else -> f0
            }
            val s = settle(spec, f, i, prev, prevSpec, supports, hanging)
            s.fresh.forEach { supports[it.kind] = it }
            issues += s.issues
            placed += s.pose; solved += f
        }
        // Mur : là où les mains déclarées au mur arrivent ; elles doivent y être toutes (± tolérance).
        var wallX: Float? = null
        var wallLeft = false
        // Lot D : autres parties au mur (pieds, orteils, dos, poitrine) — le mur passe par la plus avancée, du côté où elles
        // sont ; toutes doivent l'atteindre et rien ne doit le traverser. Ou un mur à distance ([AuthoredSpec.wall]).
        val wallParts = spec.frames.indices.flatMap { i -> spec.frames[i].contacts.filter { it != "wall_hands" && it.endsWith("@wall") }.map { i to it.substringBefore('@') } }
        if (wallParts.isNotEmpty()) {
            val pts = wallParts.map { (i, part) -> Triple(i, part, outline(placed[i], part)) }
            wallLeft = pts.sumOf { (i, _, q) -> (q.map { it.x }.average() - placed[i].hip.x) } < 0
            wallX = if (wallLeft) pts.minOf { (_, _, q) -> q.minOf { it.x } } else pts.maxOf { (_, _, q) -> q.maxOf { it.x } }
            pts.forEach { (i, part, q) ->
                val gap = if (wallLeft) q.minOf { it.x } - wallX!! else wallX!! - q.maxOf { it.x }
                if (gap > CONTACT_TOLERANCE) issues += PoseIssue(i, "CONTACT_GAP", "$part n'atteint pas le mur (${gap.toInt()} unités)", true, gap - CONTACT_TOLERANCE)
            }
        } else spec.wall?.let { w ->
            wallLeft = w.offset < 0
            wallX = placed.first().hip.x + w.offset
        }
        if (wallX != null && (wallParts.isNotEmpty() || spec.wall != null)) placed.forEachIndexed { i, p ->
            val all = outline(p, "all")
            val over = if (wallLeft) wallX!! - all.minOf { it.x } else all.maxOf { it.x } - wallX!!
            if (over > PENETRATION_TOLERANCE) issues += PoseIssue(i, "PENETRATION", "le corps traverse le mur de ${over.toInt()} unités", true, over)
        }
        if (wall && wallParts.isEmpty() && spec.wall == null) {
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
        val rings = placed.mapIndexed { i, p -> if (spec.frames[i].contacts.any { it.substringAfter('@', "") == "rings" }) AuthoredWorld2027.grip(p, Near.NEAR) else null }
        val machine = MachineKit2027.place(spec, placed)
        issues += MachineKit2027.issues(spec, placed, machine)
        val base = AuthoredWorld(supports.values.toList(), placed.mapIndexed { i, p -> AuthoredWorld2027.place(spec, p, i) }, rings, spec.grip, spec.ghost, machine, spec.stance)
        val shapes = Props2027.resolve(spec, placed, base)
        issues += Props2027.issues(spec, placed, shapes)
        val world = base.copy(props = shapes, propLabels = Props2027.labelsFr(spec))
        issues += AuthoredChecks2027.issues(spec, solved, placed, world)
        // Les angles ajustés restent dans les limites humaines (refusés sinon, jamais corrigés en silence).
        if (spec.frames.any { it.free.isNotEmpty() }) issues += limitViolations(spec.copy(frames = solved)).filter { v -> issues.none { it.detailFr == v.detailFr } }
        return AuthoredFigure(spec, placed, issues, wallX, world, solved, wallLeft)
    }

    /** Un angle libre : nom, bornes (degrés). */
    private class FreeAngle(val name: String, val lo: Float, val hi: Float, val start: Float)

    private fun freeAngles(f: FrameSpec): List<FreeAngle> = (f.free + if (f.solveTrunk && "trunk" !in f.free.map { it.substringBefore(':') }) listOf("trunk:-45..45") else emptyList()).map { raw ->
        val name = raw.substringBefore(':')
        val v = AuthoredWorld2027.specAngle(name, f) ?: error("angle libre inconnu : $name")
        val rel = raw.substringAfter(':', "").takeIf { it.isNotEmpty() }?.split("..")?.map { it.toFloat() }
        val limb = if (name.startsWith("far.")) (f.far ?: f.near) else f.near
        val outOfPlane = when (name.substringAfter('.')) {
            "elbow" -> limb.upperArmOut != 0f || limb.forearmOut != 0f
            "knee" -> limb.thighOut != 0f || limb.shankOut != 0f
            else -> false
        }
        // Membre écarté du plan : le pli projeté est libre, la limite humaine est vérifiée sur le pli réel (limitViolations).
        val limit = when {
            // Lot D : déplacement et hauteur libres (unités), bornés par les écarts rédigés.
            name == "dx" -> -3000f..3000f; name == "lift" -> 0f..3000f
            name == "trunk" -> -180f..180f; name == "neck" -> NECK_LIMIT; outOfPlane -> -180f..360f
            name == "lumbar" -> LUMBAR_LIMIT; name == "thoracic" -> THORACIC_LIMIT
            // Vues de face, de dos, de flanc et de dessus : leurs angles propres ([FrontRig2027.LIMITS]).
            name.substringAfter('.') in FrontRig2027.LIMITS -> FrontRig2027.LIMITS.getValue(name.substringAfter('.'))
            else -> LIMITS.getValue(name.substringAfter('.'))
        }
        val lo = maxOf(limit.start, v + (rel?.get(0) ?: -20f)); val hi = minOf(limit.endInclusive, v + (rel?.get(1) ?: 20f))
        FreeAngle(name, lo, hi, v.coerceIn(lo, hi))
    }

    private fun withAngle(f: FrameSpec, name: String, v: Float): FrameSpec = when (name) {
        "dx" -> f.copy(dx = v); "lift" -> f.copy(lift = v)
        "trunk" -> f.copy(trunk = v)
        "neck" -> f.copy(neck = v)
        "lumbar" -> f.copy(lumbar = v); "thoracic" -> f.copy(thoracic = v)
        "trunkSide" -> f.copy(trunkSide = v); "yaw" -> f.copy(yaw = v); "trunkTwist" -> f.copy(trunkTwist = v)
        else -> {
            val far = name.startsWith("far."); val joint = name.substringAfter('.')
            fun set(l: LimbSpec) = when (joint) {
                "hip" -> l.copy(hip = v); "knee" -> l.copy(knee = v); "ankle" -> l.copy(ankle = v)
                "shoulder" -> l.copy(shoulder = v); "elbow" -> l.copy(elbow = v)
                "shoulderAbduction" -> l.copy(shoulderAbduction = v); "hipAbduction" -> l.copy(hipAbduction = v)
                "shoulderRotation" -> l.copy(shoulderRotation = v); "hipRotation" -> l.copy(hipRotation = v)
                "forearmTwist" -> l.copy(forearmTwist = v)
                "shoulderHorizontal" -> l.copy(shoulderHorizontal = v); "hipHorizontal" -> l.copy(hipHorizontal = v)
                else -> l.copy(wrist = v)
            }
            // Un côté lointain non rédigé suit le proche ; le modifier seul le rend explicite.
            if (far) f.copy(far = set(f.far ?: f.near)) else f.copy(near = set(f.near), far = f.far)
        }
    }

    /**
     * Descente par coordonnées sur les angles libres : pas de 8° à 0,5°, coût = écarts bloquants (100 chacun + excès au
     * carré) + 0,02 × écart à la valeur rédigée (au carré) : l'outil corrige ce qu'il faut, pas davantage.
     */
    internal fun solveFree(f0: FrameSpec, cost: (FrameSpec) -> Float): FrameSpec {
        val free = freeAngles(f0)
        fun total(f: FrameSpec) = cost(f) + 0.02f * free.sumOf { a -> (AuthoredWorld2027.specAngle(a.name, f)!! - a.start).let { (it * it).toDouble() } }.toFloat()
        // Plusieurs départs (la valeur rédigée, puis chaque angle à une borne, puis tous en bas, tous en haut) : une
        // descente locale seule reste coincée (un bras qui doit passer de l'avant à l'arrière du corps).
        val starts = listOf(free.associate { it.name to it.start }) +
            free.flatMap { a -> listOf(a.lo, a.hi).map { v -> free.associate { b -> b.name to if (b === a) v else b.start } } } +
            listOf(free.associate { it.name to it.lo }, free.associate { it.name to it.hi })
        return starts.map { st -> descend(free.fold(f0) { acc, a -> withAngle(acc, a.name, st.getValue(a.name)) }, free, ::total) }.minBy { total(it) }
    }

    private fun descend(start: FrameSpec, free: List<FreeAngle>, total: (FrameSpec) -> Float): FrameSpec {
        var best = start; var bestCost = total(best)
        // Un pas sur un angle, ou sur deux à la fois (un bras qui doit plier le coude ET ramener l'épaule pour atteindre la
        // barre ne trouve pas son chemin un angle après l'autre).
        val moves = free.indices.flatMap { a -> listOf(-1f, 1f).map { listOf(a to it) } } +
            free.indices.flatMap { a -> (a + 1 until free.size).flatMap { b -> listOf(-1f, 1f).flatMap { da -> listOf(-1f, 1f).map { db -> listOf(a to da, b to db) } } } }
        for (step in listOf(8f, 4f, 2f, 1f, 0.5f)) {
            var improved = true; var rounds = 0
            while (improved && rounds++ < 12) {
                improved = false
                for (m in moves) {
                    val c = m.fold(best) { acc, (k, dir) -> val a = free[k]; withAngle(acc, a.name, (AuthoredWorld2027.specAngle(a.name, acc)!! + dir * step).coerceIn(a.lo, a.hi)) }
                    val k = total(c)
                    if (k < bestCost - 1e-3f) { best = c; bestCost = k; improved = true }
                }
            }
        }
        return best
    }

    private fun solveTrunk(f: FrameSpec, gap: (FrameSpec) -> Float): FrameSpec {
        var best = f; var bestGap = gap(f)
        var t = f.trunk - 45f
        while (t <= f.trunk + 45f) {
            val c = f.copy(trunk = t); val g = gap(c)
            if (g < bestGap - 0.01f) { best = c; bestGap = g }
            t += 0.5f
        }
        return best
    }

    /** L'inclinaison retenue pour chaque image (après ajustement éventuel) : pour le rapport et la relecture. */
    fun solvedTrunks(spec: AuthoredSpec): List<Float> = build(spec).solved.map { it.trunk }.ifEmpty { spec.frames.map { it.trunk } }

    /** Écarts d'angle entre deux images : sert à vérifier que Départ et Geste diffèrent vraiment (poignet compris : un curl du poignet est un vrai geste). */
    fun change(a: FrameSpec, b: FrameSpec): Float {
        fun front(x: LimbSpec, y: LimbSpec) = listOf(abs(x.shoulderAbduction - y.shoulderAbduction), abs(x.hipAbduction - y.hipAbduction),
            abs(x.shoulderRotation - y.shoulderRotation), abs(x.hipRotation - y.hipRotation), abs(x.forearmTwist - y.forearmTwist),
            abs(x.shoulderHorizontal - y.shoulderHorizontal), abs(x.hipHorizontal - y.hipHorizontal)).max()
        fun d(x: LimbSpec, y: LimbSpec) = listOf(abs(x.hip - y.hip), abs(x.knee - y.knee), abs(x.shoulder - y.shoulder), abs(x.elbow - y.elbow), abs(x.ankle - y.ankle), abs(x.wrist - y.wrist)).max()
        // Omoplates (lot D) : un haussement ou une traction scapulaire est un vrai geste sans angle articulaire changé.
        return maxOf(abs(a.trunk - b.trunk), abs(a.neck - b.neck), d(a.near, b.near), d(a.far ?: a.near, b.far ?: b.near),
            abs(a.scapulaUp - b.scapulaUp), abs(a.scapulaForward - b.scapulaForward),
            // Chat et vache : la colonne change sans qu'un membre bouge.
            abs(a.lumbar - b.lumbar), abs(a.thoracic - b.thoracic),
            // Vues de face : une abduction, une rotation, une inclinaison, une torsion ou un pivot du corps sont un vrai geste.
            abs(a.trunkSide - b.trunkSide), abs(a.trunkTwist - b.trunkTwist), abs(a.yaw - b.yaw),
            front(a.near, b.near), front(a.far ?: a.near, b.far ?: b.near))
    }

    /** La scène d'une étape de la fiche : l'image de cette étape pleine, le départ en fantôme. */
    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, figure: AuthoredFigure, nameFr: String, theme: com.programmesport.anatomy.AnatomyTheme,
              step: Int, thumbnail: Boolean): ExerciseScene {
        if (figure.spec.id == D35DownhillWalk2027.exerciseId) return D35DownhillWalk2027.scene(visual, painter, theme, step, thumbnail)
        if (figure.spec.id == D35AdductorSketch2027.ID) return D35AdductorSketch2027.scene(visual, painter, figure, nameFr, theme, step, thumbnail)
        if (figure.front.isNotEmpty()) return FrontRig2027.scene(visual, painter, figure, nameFr, theme, step, thumbnail)
        val setting = when (figure.spec.setting) { "mat" -> SketchSetting.MAT; "wall" -> SketchSetting.WALL; else -> SketchSetting.FLOOR }
        val shown = if (thumbnail) figure.spec.thumb ?: step else step
        val index = (figure.spec.sequence?.getOrNull(shown) ?: shown).coerceIn(figure.poses.indices)
        return FigureScene2027.scene(visual, painter, figure.spec.id, nameFr, figure.poses, setting, theme, index, thumbnail,
            figure.wallX?.let { if (figure.wallLeft) it - 4f else it + 4f }, " Illustration synthétique rédigée en angles articulaires et relue visuellement ; elle n'est pas validée par un professionnel.",
            figure.world, figure.spec.takeIf { figure.world.machine.isNotEmpty() },
            ghost = figure.spec.ghosts?.getOrNull(shown)?.coerceIn(figure.poses.indices) ?: 0,
            wallLeft = figure.wallLeft, wallTarget = figure.spec.wall?.target)
    }
}

