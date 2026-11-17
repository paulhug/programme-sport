package com.programmesport.visual

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.MuscleRole

/**
 * Vignette d'un exercice guidé (recette Galaxy 0.46, WC-G46-PED-01) : la **même figure** que sa fiche
 * et son explorateur — même gréement, mêmes proportions, mêmes mains et pieds, même matériel — à une
 * phase retenue, sans texte, sans trajectoire ni repère, rôle principal seul en couleur. Ce n'est
 * jamais un autre dessin miniaturisé : ce qu'on reconnaît dans la liste est ce qu'on retrouve en
 * ouvrant la fiche.
 *
 * Les exercices sans guide gardent la planche de poses de leur fiche (même dessin en vignette et en
 * fiche) : la cohérence vaut exercice par exercice, jusqu'à ce que leur guide existe.
 */
object GuideThumbnails {
    /** La phase qui nomme le geste au premier coup d'œil, et pourquoi. */
    data class Choice(val phase: Float, val phaseFr: String, val whyFr: String)

    val CHOICES: Map<String, Choice> = mapOf(
        "bench" to Choice(0.5f, "Descente",
            "Allongé sur le banc, barre à mi-course au-dessus de la poitrine : banc, prise et trajet se lisent ensemble ; bras tendus, la figure ne dirait qu'un maintien de barre."),
        "back_squat" to Choice(1f, "Bas",
            "Le bas du squat est la silhouette du geste : hanches au niveau des genoux, barre sur les trapèzes."),
        "deadlift" to Choice(1f, "Départ au sol",
            "Barre au sol, dos neutre penché : ce qui distingue le soulevé de terre d'une simple station debout barre en main."),
        "pullup" to Choice(1f, "Menton au-dessus",
            "Corps sous la barre fixe, menton au-dessus : la suspension seule ne dit pas la traction."),
        "pushup" to Choice(0f, "Haut",
            "Corps gainé en planche, bras tendus : la planche se lit en petit ; plus bas, la figure se colle au sol et le muscle principal sort du champ."),
        "bar_row" to Choice(1f, "Haut",
            "Barre au torse, buste penché : le tirage se lit ; bras allongés, ce n'est qu'une charnière."),
        "bar_rdl" to Choice(1f, "Bas",
            "Charnière basse, barre près des jambes : ce qui distingue le RDL d'un simple maintien debout."),
        "leg_press" to Choice(1f, "Bas",
            "Presse basse : genoux pliés, dos au dossier, plateau sur sa glissière — le geste de machine se lit."),
        "lat_pulldown" to Choice(1f, "Bas",
            "Barre au haut de poitrine, cuisses sous les cales : le tirage vertical se reconnaît."),
        "farmer" to Choice(0f, "Appui gauche",
            "Marche farmer : pied gauche devant, un haltère par main, buste droit, charges basses."),
        "db_step_up" to Choice(1f, "Debout sur la marche",
            "Les deux pieds sur la box, genoux tendus, haltères le long du corps."),
        "burpee" to Choice(0.55f, "Pompe basse",
            "Burpee avec pompe : poitrine proche du sol, mains plantées — le cœur du geste."),
        "box_jump" to Choice(0.8f, "Réception",
            "Deux pieds sur la box, genoux souples : distinct du step-up."),
        "front_plank" to Choice(0.5f, "Maintien",
            "Ligne talons–tête sur avant-bras : le gainage isométrique, sans fausse amplitude."),
        "hip_thrust" to Choice(1f, "Haut",
            "Bassin haut, dos sur le banc : l'alignement épaules–bassin–genoux nomme le geste."),
        "reverse_lunge" to Choice(1f, "Bas",
            "Fente arrière basse : genou avant fléchi, pas arrière lisible — debout, le geste disparaît."),
    )

    /**
     * Vignettes candidates L-CL-37 (guides L-CL-35 + motions). **Ne pas** fusionner dans [CHOICES]
     * tant que [guide.Guides.IDS] n'inclut pas ces ids (test d'égalité CHOICES↔IDS).
     * Codex copie les entrées retenues dans CHOICES à l'admission.
     */
    val CANDIDATE_CHOICES: Map<String, Choice> = mapOf(
        "strict_press" to Choice(0.5f, "Poussée",
            "Barre à mi-course devant le visage : départ aux épaules et verrouillage se lisent ensemble."),

        "dips" to Choice(1f, "Bas",
            "Corps bas entre les barres, coudes fléchis : le dip se reconnaît ; bras tendus, ce n'est qu'un appui."),
        "dead_hang" to Choice(0.5f, "Maintien",
            "Suspension active : bras tendus, pieds hors sol, épaules engagées."),
        "bear_crawl" to Choice(0.5f, "Pas croisé",
            "Main et pied opposés avancés, genoux décollés, dos plat."),
        "hanging_knee" to Choice(1f, "Haut",
            "Suspendu, genoux montés devant, bras tendus — pas une traction."),
        "sled_push" to Choice(0.5f, "Appui droit",
            "Poussée : mains aux montants, tronc incliné, pas alternés, traîneau engagé."),
        "sled_pull" to Choice(0f, "Main avant",
            "Traction à la corde : main avancée, mou derrière, genoux souples."),
        "bulgarian_split" to Choice(1f, "Bas",
            "Pied avant au sol, dessus du pied arrière sur le banc, cuisse avant proche de l'horizontale."),
        "squat" to Choice(1f, "Bas",
            "Squat bas au poids du corps : cuisse et depth ensemble."),
        "scap_pull" to Choice(0.5f, "Épaules abaissées",
            "Suspendu, épaules basses et bras tendus : la traction scapulaire se reconnaît."),
        "walk" to Choice(0.5f, "Appui droit",
            "Marche : un pied avance, l'autre repousse, le bassin progresse."),
        "calf" to Choice(0.7f, "Haut",
            "Talon décollé, corps monté : la montée sur pointes se reconnaît."),        "diamond_pushup" to Choice(0.7f, "Bas",
            "Mains serrées sous la poitrine, coudes le long du corps."),
        // Lot L-CL-50 : lot 5.
        "bird_dog" to Choice(0.5f, "Extension croisée",
            "Bras et jambe opposés tendus : l'oiseau-chien se reconnaît."),
        "db_lunge" to Choice(0.7f, "Bas",
            "Fente arrière aux haltères, genou avant fléchi, talon arrière levé."),
        "db_press" to Choice(0.7f, "Au-dessus",
            "Haltères au-dessus de la tête, buste droit : le développé se reconnaît."),
        "good_morning" to Choice(0.75f, "Incliné",
            "Buste incliné, dos plat, barre sur les épaules : l'inclinaison se reconnaît."),
        "triceps_pushdown" to Choice(0.7f, "Bas",
            "Coudes tendus, poignée aux cuisses : l'extension se reconnaît."),
        "ankle" to Choice(0.75f, "Limite",
            "Genou avancé vers le mur, talon au sol : la mobilité de cheville se reconnaît."),
        "breathing" to Choice(0.45f, "Inspiration",
            "Buste qui se soulève à peine, épaules lourdes : la respiration calme se reconnaît."),
        "wall_slide" to Choice(0.75f, "Haut",
            "Mains en haut le long du mur, coudes fixes : le glissement se reconnaît."),
        "leg_swing" to Choice(0.75f, "Retour",
            "Jambe libre qui passe sous le corps, bassin fixe : le balancement se reconnaît."),
        "cat_cow" to Choice(0.3f, "Arrondi",
            "Dos bombé à quatre pattes : la mobilité du dos se reconnaît."),
        "sit_stand" to Choice(0.75f, "Debout",
            "Buste redressé, hanches au-dessus des pieds : la levée se reconnaît."),
        "hip_stretch" to Choice(0.75f, "Maintien",
            "Jambe d'arrière tendue, bassin avancé : l'étirement de hanche se reconnaît."),
        "dead_bug" to Choice(0.75f, "Étendu",
            "Membre tendus vers le plafond, dos au sol : l'insecte mort se reconnaît."),
        "bridge" to Choice(0.75f, "Haut",
            "Bassin levé, cuisses alignées : le pont fessier se reconnaît."),
        "arch_hold" to Choice(0.75f, "Maintien",
            "Bras et cuisses décollés du sol, buste posé : le maintien en arc se reconnaît."),
        "broad_jump" to Choice(0.5f, "Vol",
            "Corps en l'air, bras montés devant, deux pieds à la réception : le saut se reconnaît."),
        "burpee_step" to Choice(0.5f, "Planche",
            "Corps gainé sur les mains, pieds reculés : le burpee se reconnaît."),
        "chest_bar" to Choice(0.75f, "Poitrine à la barre",
            "Poitrine approchée de la barre, coudes vers le bas : la traction poitrine se reconnaît."),
        "crunch" to Choice(0.75f, "Haut",
            "Seules les épaules ont quitté le sol, le bassin est posé : l'enroulement se reconnaît."),
        "hollow_hold" to Choice(0.75f, "Maintien",
            "Corps creusé, épaules et jambes décollées du sol : le maintien en creux se reconnaît."),
        "hollow_rock" to Choice(0.45f, "Balancement",
            "Tout le corps bascule d'un bloc, le bas du dos reste au sol : le balancement se reconnaît."),
        "reverse_crunch" to Choice(0.75f, "Haut",
            "Le bassin roule vers le thorax, les genoux restent pliés : le roulement se reconnaît."),
        "single_bridge" to Choice(0.75f, "Haut",
            "Bassin monté sur une jambe, cuisse porteuse et tronc alignés : le pont se reconnaît."),
        "scap_pushup" to Choice(0.75f, "Poussée",
            "Genoux au sol, bras tendus, thorax bas : la pompe d'omoplates se reconnaît."),
        "db_bench" to Choice(0.7f, "Bas",
            "Allongé sur le banc, haltères au bas des pectoraux : le développé se reconnaît."),
        "hollow_tuck" to Choice(0.45f, "Décollage",
            "Genoux ramenés au ventre, épaules décollées à peine : le gainage se reconnaît."),
        "mountain_climber" to Choice(0.75f, "Haut",
            "En planche, un genou vient vers l'avant, l'autre jambe est tendue : la montée se reconnaît."),
        "calf_seated" to Choice(0.75f, "Haut",
            "Assis, talons soulevés, buste droit : le mollet se reconnaît."),
        "db_row" to Choice(0.75f, "Haut",
            "Buste incliné, haltère aux côtes, main d'appui au banc : le tirage se reconnaît."),
        "knee_pushup" to Choice(0.7f, "Bas",
            "Sur les genoux, buste descendu entre les mains : la pompe se reconnaît."),
        "arm_circle" to Choice(0.5f, "Cercles",
            "Bras levés en cercle, buste droit : les cercles se reconnaissent."),
        "pullover" to Choice(0.4f, "Derrière la tête",
            "Allongé sur le banc, bras derrière la tête : le pull-over se reconnaît."),
        "double_calf" to Choice(0.75f, "Haut",
            "Debout sur les pointes, buste droit : le mollet se reconnaît."),
        "knee_march" to Choice(0.5f, "Montée",
            "Un genou monte devant, buste droit : la marche se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "knee_pushup" to Choice(0.7f, "Bas",
            "Sur les genoux, buste descendu entre les mains : la pompe se reconnaît."),
        "arm_circle" to Choice(0.5f, "Cercles",
            "Bras levés en cercle, buste droit : les cercles se reconnaissent."),
        "pullover" to Choice(0.4f, "Derrière la tête",
            "Allongé sur le banc, bras derrière la tête : le pull-over se reconnaît."),
        "double_calf" to Choice(0.75f, "Haut",
            "Debout sur les pointes, buste droit : le mollet se reconnaît."),
        "knee_march" to Choice(0.5f, "Montée",
            "Un genou monte devant, buste droit : la marche se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "knee_pushup" to Choice(0.7f, "Bas",
            "Sur les genoux, buste descendu entre les mains : la pompe se reconnaît."),
        "arm_circle" to Choice(0.5f, "Cercles",
            "Bras levés en cercle, buste droit : les cercles se reconnaissent."),
        "pullover" to Choice(0.4f, "Derrière la tête",
            "Allongé sur le banc, bras derrière la tête : le pull-over se reconnaît."),
        "double_calf" to Choice(0.75f, "Haut",
            "Debout sur les pointes, buste droit : le mollet se reconnaît."),
        "knee_march" to Choice(0.5f, "Montée",
            "Un genou monte devant, buste droit : la marche se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "incline_pushup" to Choice(0.7f, "Bas",
            "Mains sur le banc, poitrine au bord : la pompe inclinée se reconnaît."),
        "couch_stretch" to Choice(0.75f, "Maintien",
            "Genou sur le support, buste redressé : l'étirement se reconnaît."),
        "shoulder_tap" to Choice(0.5f, "Touche",
            "Planche, une main sur l'épaule opposée : la touche se reconnaît."),
        "front_squat" to Choice(0.75f, "Bas",
            "Barre sur l'avant des épaules, cuisse basse : le squat avant se reconnaît."),
        "step_up" to Choice(0.75f, "En haut",
            "Un pied sur la marche, bassin à hauteur : la montée se reconnaît."),
        "kb_swing" to Choice(0.75f, "Haut",
            "Charge à hauteur de poitrine, buste redressé : le balancement se reconnaît."),
        "hip_hinge" to Choice(0.75f, "Bas",
            "Buste incliné, dos plat, hanches en arrière : la charnière se reconnaît."),
        "bar_curl" to Choice(0.7f, "Haut",
            "Coudes au corps, barre devant les épaules : le curl se reconnaît."),
        "biceps_curl" to Choice(0.7f, "Haut",
            "Coudes au buste, haltères devant les épaules : le curl se reconnaît."),
        "box_squat" to Choice(0.75f, "Sur la boîte",
            "Bassins au niveau de la boîte, buste droit : le squat sur boîte se reconnaît."),
        "front_raise" to Choice(0.7f, "Horizontale",
            "Bras à l'horizontale devant, épaules basses : l'élévation frontale se reconnaît."),
        "goblet_squat" to Choice(1f, "Bas",
            "Squat bas, kettlebell contre la poitrine : charge frontale et profondeur se lisent ensemble."),
    )

    /** Rendu léger, carré, sans texte : ce que la liste montre. */
    fun options(choice: Choice) = VisualOptions(
        focusPhase = choice.phase, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false,
        muscles = true, fibers = false, innerEdges = false, roles = setOf(MuscleRole.PRIMARY),
    )

    /** `null` pour un exercice sans guide (il garde la planche de sa fiche). */
    fun scene(visual: ExerciseVisual2027, exerciseId: String, theme: AnatomyTheme): ExerciseScene? {
        val motion = ExerciseMotions.of(exerciseId) ?: return null
        val choice = CHOICES[exerciseId] ?: return null
        val full = visual.render(motion, theme, options(choice))
        return full.copy(viewBox = frame(motion.pose(choice.phase), full.viewBox), labels = emptyList())
    }

    /** Outils de réception seulement : jamais appelé par les listes de l’application. */
    fun candidateScene(visual: ExerciseVisual2027, exerciseId: String, theme: AnatomyTheme): ExerciseScene? {
        val motion = ExerciseMotions.ofCandidate(exerciseId) ?: return null
        val choice = CANDIDATE_CHOICES[exerciseId] ?: return null
        val full = visual.render(motion, theme, options(choice))
        return full.copy(viewBox = frame(motion.pose(choice.phase), full.viewBox), labels = emptyList())
    }

    /**
     * Cadre carré autour du corps à la phase retenue, un peu de matériel autour ; jamais plus large que
     * le cadre de la fiche (rien d'inventé hors champ).
     */
    internal fun frame(pose: Pose, sheet: Bounds): Bounds {
        val body = BodyBounds.of(pose)
        val side = maxOf(body.width, body.height) * 1.12f
        val cx = (body.left + body.right) / 2; val cy = (body.top + body.bottom) / 2
        var l = cx - side / 2; var t = cy - side / 2
        // Glissé (pas rétréci) pour rester dans le cadre de la fiche quand c'est possible.
        if (side <= sheet.width) l = l.coerceIn(sheet.left, sheet.right - side)
        if (side <= sheet.height) t = t.coerceIn(sheet.top, sheet.bottom - side)
        return Bounds(l, t, l + side, t + side)
    }
}
