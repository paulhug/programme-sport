package com.programmesport.adaptive

import androidx.compose.ui.geometry.Offset
import com.programmesport.ContentPack

/**
 * Original vector storyboards. Recipes are shared only by genuine movement variants. All catalogue
 * IDs must resolve; no generic fallback silently substitutes an unrelated pose.
 */
internal fun completeSketches(base: Map<String, ExerciseSketch>): Map<String, ExerciseSketch> {
    val drawings = mutableMapOf<String, ExerciseSketch>()
    fun bind(ids: String, sketch: ExerciseSketch) {
        ids.split(' ').forEach { drawings[it] = sketch }
    }
    fun scene(
        a: SketchPose,
        b: SketchPose,
        first: String,
        second: String,
        gear: String = "floor",
        view: String = "Vue de profil",
        end: String = "Revenir avec contrôle par le chemin inverse.",
    ) = ExerciseSketch(a, b, first, second, gear, view, end)
    fun story(
        gear: String,
        vararg frames: Pair<SketchPose, String>,
        view: String = "Vue de profil",
    ): ExerciseSketch {
        return ExerciseSketch(
            frames[0].first,
            frames[1].first,
            frames[0].second,
            frames[1].second,
            gear,
            view,
            frames.last().second,
            frames.map { SketchFrame(it.first, it.second) },
        )
    }
    val stand = standing
    val front =
        pose(
            p(50, 15),
            p(50, 28),
            p(50, 55),
            p(34, 44),
            p(32, 63),
            p(43, 73),
            p(40, 89),
            p(66, 44),
            p(68, 63),
            p(57, 73),
            p(60, 89),
        )
    val squat = base.getValue("squat").second
    val hinge = base.getValue("hip_hinge").second
    val lunge = base.getValue("reverse_lunge").second
    val hang = base.getValue("pullup").first
    val pullTop = base.getValue("pullup").second
    val quad = base.getValue("bird_dog").first
    val plank = base.getValue("pushup").first
    val pushLow = base.getValue("pushup").second
    val supine =
        pose(
            p(15, 81),
            p(28, 83),
            p(52, 83),
            p(35, 87),
            p(48, 87),
            p(69, 64),
            p(81, 88),
            p(36, 85),
            p(49, 85),
            p(73, 66),
            p(87, 88),
        )
    val seat =
        pose(
            p(38, 23),
            p(39, 36),
            p(41, 65),
            p(51, 49),
            p(66, 54),
            p(65, 66),
            p(65, 89),
            p(55, 49),
            p(70, 54),
            p(70, 68),
            p(72, 89),
        )
    val seatedFront =
        front.copy(
            hip = p(50, 65),
            knee = p(28, 67),
            foot = p(28, 89),
            otherKnee = p(72, 67),
            otherFoot = p(72, 89),
        )
    fun rack(body: SketchPose) =
        body.copy(
            elbow = body.shoulder + Offset(.20f, .015f),
            hand = body.shoulder + Offset(.03f, -.025f),
            otherElbow = body.shoulder + Offset(.17f, .035f),
            otherHand = body.shoulder + Offset(.07f, -.01f),
        )
    fun backRack(body: SketchPose) =
        body.copy(
            elbow = body.shoulder + Offset(-.07f, .13f),
            hand = body.shoulder + Offset(-.04f, .015f),
            otherElbow = body.shoulder + Offset(.07f, .13f),
            otherHand = body.shoulder + Offset(.03f, .015f),
        )
    fun overhead(body: SketchPose) =
        body.copy(
            elbow = body.shoulder + Offset(.03f, -.135f),
            hand = body.shoulder + Offset(.05f, -.265f),
            otherElbow = body.shoulder + Offset(.065f, -.135f),
            otherHand = body.shoulder + Offset(.085f, -.265f),
        )
    fun armsDown(body: SketchPose) =
        body.copy(
            elbow = body.shoulder + Offset(0f, .15f),
            hand = body.shoulder + Offset(0f, .31f),
            otherElbow = body.shoulder + Offset(.035f, .15f),
            otherHand = body.shoulder + Offset(.035f, .31f),
        )
    val tall =
        stand.copy(
            head = p(49, 21),
            shoulder = p(49, 34),
            hip = p(49, 59),
            knee = p(47, 74),
            foot = p(47, 89),
            otherKnee = p(55, 74),
            otherFoot = p(59, 89),
        )
    val overheadStand = overhead(tall)
    val rackStand = rack(tall)
    val rackSquat = rack(squat)
    val overheadSquat = overhead(squat)
    val deadStart =
        base.getValue("deadlift").first.copy(otherElbow = p(61, 65), otherHand = p(56, 82))
    val deadEnd = base.getValue("deadlift").second
    // Mobility and warm-up. Each posture shows the actual supports, including lying positions.
    bind(
        "hip90",
        scene(
            seatedFront.copy(
                head = p(50, 31),
                shoulder = p(50, 44),
                hip = p(50, 72),
                knee = p(29, 75),
                foot = p(44, 88),
                otherKnee = p(70, 85),
                otherFoot = p(88, 78),
                elbow = p(30, 62),
                hand = p(20, 84),
                otherElbow = p(70, 62),
                otherHand = p(80, 84),
            ),
            seatedFront.copy(
                head = p(50, 31),
                shoulder = p(50, 44),
                hip = p(50, 72),
                knee = p(30, 85),
                foot = p(12, 78),
                otherKnee = p(71, 75),
                otherFoot = p(56, 88),
                elbow = p(30, 62),
                hand = p(20, 84),
                otherElbow = p(70, 62),
                otherHand = p(80, 84),
            ),
            "Assis, mains derrière en appui, genoux fléchis d’un côté.",
            "Basculer les genoux de l’autre côté, sans forcer leur contact au sol.",
            view = "Vue de face · rotations des hanches",
        ),
    )
    val book =
        pose(
            p(18, 36),
            p(30, 40),
            p(57, 40),
            p(30, 58),
            p(30, 77),
            p(64, 62),
            p(85, 64),
            p(33, 59),
            p(33, 78),
            p(66, 65),
            p(87, 67),
        )
    bind(
        "thoracic",
        scene(
            book,
            book.copy(otherElbow = p(36, 24), otherHand = p(42, 7)),
            "Couché sur le côté ; bras devant, genoux superposés.",
            "Ouvrir le bras supérieur ; garder les genoux ensemble. Le bras s’arrête avant de forcer.",
            "mat",
            "Vue du dessus · ouverture du thorax",
        ),
    )
    bind(
        "breathing",
        scene(
            supine,
            supine.copy(hand = p(50, 78), otherHand = p(38, 79)),
            "Allongé confortablement, genoux soutenus ou pieds au sol.",
            "Poser une main sur le ventre et laisser le souffle ralentir sans forcer.",
            end = "Continuer la respiration naturelle ; aucun blocage imposé.",
        ),
    )
    bind(
        "sit_stand",
        scene(
            seat.copy(elbow = p(60, 51), hand = p(78, 49)),
            stand,
            "Assis au bord du banc, pieds à plat.",
            "Incliner le buste depuis les hanches puis pousser dans les pieds pour se relever.",
            "sitstand",
        ),
    )
    val lateral =
        front.copy(
            head = p(34, 31),
            shoulder = p(34, 44),
            hip = p(32, 65),
            knee = p(19, 69),
            foot = p(14, 89),
            otherKnee = p(64, 77),
            otherFoot = p(87, 89),
            elbow = p(44, 57),
            hand = p(47, 49),
            otherElbow = p(52, 57),
            otherHand = p(48, 49),
        )
    bind(
        "lateral_lunge cossack",
        scene(
            front.copy(
                foot = p(14, 89),
                otherFoot = p(87, 89),
                knee = p(30, 72),
                otherKnee = p(70, 72),
            ),
            lateral,
            "Pieds écartés, appuis stables.",
            "Déplacer le bassin au-dessus d’un pied ; l’autre jambe s’allonge.",
            view = "Vue de face",
        ),
    )
    bind(
        "shoulder_tap",
        scene(
            plank,
            plank.copy(otherElbow = p(59, 65), otherHand = p(68, 51)),
            "Planche sur les mains ; écarter les pieds pour stabiliser le bassin.",
            "Une main touche l’épaule opposée ; éviter de tourner le tronc.",
            end = "Reposer la main puis changer de côté.",
        ),
    )
    val tucked =
        supine.copy(
            head = p(21, 69),
            shoulder = p(31, 75),
            hip = p(52, 83),
            elbow = p(48, 68),
            hand = p(64, 62),
            knee = p(62, 58),
            foot = p(80, 68),
            otherKnee = p(65, 60),
            otherFoot = p(83, 70),
        )
    bind(
        "hollow_tuck",
        scene(
            supine,
            tucked,
            "Au sol, genoux fléchis et nuque relâchée.",
            "Décoller légèrement épaules et pieds ; garder les lombaires contrôlées.",
            end = "Maintenir en respirant, puis reposer les appuis.",
        ),
    )
    bind(
        "cat_cow",
        scene(
            quad.copy(head = p(75, 48), shoulder = p(64, 50), hip = p(35, 50)),
            quad.copy(head = p(74, 35), shoulder = p(65, 44), hip = p(35, 45)),
            "À quatre pattes, arrondir doucement le haut du dos sans pousser la tête.",
            "Dérouler doucement et ouvrir la poitrine ; bassin et thorax accompagnent.",
            "catcow",
            end = "Alterner lentement les deux formes, sans forcer les extrêmes.",
        ),
    )
    bind(
        "leg_swing",
        scene(
            stand.copy(
                otherKnee = p(70, 66),
                otherFoot = p(86, 78),
                hand = p(81, 41),
                elbow = p(66, 37),
            ),
            stand.copy(
                otherKnee = p(33, 68),
                otherFoot = p(18, 80),
                hand = p(81, 41),
                elbow = p(66, 37),
            ),
            "Une main au support ; faire avancer la jambe libre.",
            "Laisser revenir puis reculer légèrement la jambe sans bouger le bassin.",
            "wall",
        ),
    )
    bind(
        "arm_circle",
        story(
            "floor",
            front.copy(
                elbow = p(21, 28),
                hand = p(7, 28),
                otherElbow = p(79, 28),
                otherHand = p(93, 28),
            ) to "Bras sur les côtés dans une hauteur confortable.",
            front.copy(
                elbow = p(23, 18),
                hand = p(11, 7),
                otherElbow = p(77, 18),
                otherHand = p(89, 7),
            ) to "Dessiner un petit cercle, sans chercher une amplitude maximale.",
            front.copy(
                elbow = p(23, 38),
                hand = p(10, 47),
                otherElbow = p(77, 38),
                otherHand = p(90, 47),
            ) to "Poursuivre le cercle puis changer de sens lentement.",
            view = "Vue de face · cercles des épaules",
        ),
    )
    // Loaded lower-body variants: bar position and supports differ explicitly.
    bind(
        "back_squat",
        scene(
            backRack(tall),
            backRack(squat),
            "Barre sur les trapèzes ; prise stable et pieds à plat.",
            "Descendre entre les appuis sans laisser la barre entraîner le tronc.",
            "barbell|rack",
        ),
    )
    bind(
        "front_squat",
        scene(
            rackStand,
            rackSquat,
            "Barre soutenue par les épaules ; coudes devant.",
            "Fléchir hanches et genoux en conservant le front rack.",
            "barbell|rack",
        ),
    )
    // Le texte suit le matériel (L-CL-24) : la copie du squat avant parlait d'une barre tenue aux haltères.
    bind("db_front_squat", drawings.getValue("front_squat").copy(backdrop = "db",
        startText = "Haltères posés sur l’avant des épaules ; coudes devant.",
        endText = "Fléchir hanches et genoux en gardant les haltères sur les épaules."))
    bind(
        "overhead_squat",
        scene(
            overheadStand,
            overheadSquat,
            "Charge stable au-dessus de la base d’appui.",
            "Descendre en squat avec les bras allongés et les côtes contrôlées.",
            "barbell",
        ),
    )
    bind(
        "sumo_squat",
        base
            .getValue("goblet_squat")
            .copy(
                first = rack(front),
                second =
                    rack(
                        lateral.copy(
                            head = p(50, 32),
                            shoulder = p(50, 45),
                            hip = p(50, 69),
                            knee = p(22, 72),
                            otherKnee = p(78, 72),
                        )
                    ),
                backdrop = "goblet",
                view = "Vue de face · appuis larges",
            ),
    )
    bind(
        "zercher",
        scene(
            tall.copy(
                elbow = p(51, 48),
                hand = p(60, 39),
                otherElbow = p(55, 49),
                otherHand = p(63, 40),
            ),
            squat.copy(
                elbow = p(50, 58),
                hand = p(61, 52),
                otherElbow = p(54, 59),
                otherHand = p(64, 53),
            ),
            "Barre dans les plis des coudes, près du corps.",
            "Descendre sans arrondir volontairement le tronc sous la charge.",
            "zercher|rack",
        ),
    )
    bind(
        "box_squat",
        drawings
            .getValue("back_squat")
            .copy(
                backdrop = "barbell|boxsquat",
                endText = "Toucher le banc doucement ; repartir sans se balancer.",
            ),
    )
    bind(
        "bar_rdl",
        scene(
            deadEnd,
            hinge,
            "Barre près des cuisses, genoux souples.",
            "Reculer le bassin ; arrêter avant que le dos perde sa forme.",
            "barbell",
        ),
    )
    val sumoStart =
        front.copy(
            head = p(50, 34),
            shoulder = p(50, 47),
            hip = p(50, 68),
            elbow = p(43, 65),
            hand = p(40, 82),
            otherElbow = p(57, 65),
            otherHand = p(60, 82),
            knee = p(24, 71),
            foot = p(18, 89),
            otherKnee = p(76, 71),
            otherFoot = p(82, 89),
        )
    bind(
        "sumo_deadlift",
        scene(
            sumoStart,
            front.copy(foot = p(18, 89), otherFoot = p(82, 89)),
            "Prise entre les jambes, pieds écartés.",
            "Pousser dans les pieds et finir debout, sans tirer avec les bras.",
            "barbell",
            "Vue de face",
        ),
    )
    bind("trap_deadlift", base.getValue("deadlift").copy(backdrop = "trapbar"))
    // Le texte suit le matériel (L-CL-24) : la copie du soulevé de terre parlait d'une barre.
    bind("kb_deadlift", base.getValue("deadlift").copy(backdrop = "kettlebell",
        startText = "Kettlebell au sol entre les pieds, dos stable, bras allongés.",
        endText = "Pousser le sol puis finir debout ; la kettlebell reste près des jambes."))
    bind(
        "single_rdl",
        scene(
            stand.copy(otherFoot = p(64, 79)),
            hinge.copy(otherKnee = p(18, 53), otherFoot = p(4, 52)),
            "Un pied porteur, haltère dans la main opposée.",
            "Basculer depuis la hanche et allonger la jambe libre derrière, bassin face au sol.",
            "single_db",
        ),
    )
    bind(
        "good_morning",
        scene(
            backRack(tall),
            backRack(hinge),
            "Barre légère sur les trapèzes, genoux souples.",
            "Reculer les hanches en gardant la forme du dos.",
            "barbell|rack",
        ),
    )
    bind(
        "walking_lunge",
        base
            .getValue("reverse_lunge")
            .copy(
                startText = "Pieds séparés en largeur ; espace libre devant.",
                endText = "Avancer puis fléchir les deux genoux ; pousser pour poursuivre.",
            ),
    )
    bind(
        "db_lunge",
        base
            .getValue("reverse_lunge")
            .copy(first = armsDown(stand), second = armsDown(lunge), backdrop = "db"),
    )
    bind(
        "front_rack_lunge",
        scene(
            rack(tall),
            rack(lunge),
            "Barre sur les épaules, coudes devant.",
            "Reculer un pied puis descendre entre les appuis.",
            "barbell",
        ),
    )
    bind(
        "overhead_lunge",
        scene(
            overheadStand,
            overhead(lunge),
            "Une charge stable au-dessus d’une épaule.",
            "Descendre en fente en gardant le tronc vertical.",
            "single_db",
        ),
    )
    bind(
        "bulgarian",
        scene(
            armsDown(stand).copy(otherKnee = p(30, 72), otherFoot = p(18, 64)),
            armsDown(lunge).copy(otherKnee = p(36, 84), otherFoot = p(18, 64)),
            "Pied arrière sur un support bas ; pied avant loin du banc.",
            "Descendre sur la jambe avant sans écraser le pied arrière.",
            "db|rearbench",
        ),
    )
    bind("db_step", base.getValue("step_up").copy(backdrop = "db|step"))
    bind(
        "pistol",
        scene(
            stand.copy(
                otherKnee = p(70, 57),
                otherFoot = p(86, 59),
                elbow = p(66, 35),
                hand = p(81, 35),
            ),
            squat.copy(
                otherKnee = p(74, 70),
                otherFoot = p(93, 71),
                otherElbow = p(68, 46),
                otherHand = p(83, 46),
            ),
            "Jamais d’élan : jambe libre devant et pied porteur à plat.",
            "Descendre sur le pied porteur ; la jambe libre reste devant.",
        ),
    )
    val hipLow = pose(p(18, 46), p(29, 58), p(54, 82), p(40, 69), p(55, 79), p(75, 63), p(80, 89))
    bind(
        "hip_thrust",
        scene(
            hipLow,
            hipLow.copy(
                hip = p(54, 60),
                knee = p(76, 60),
                hand = p(54, 58),
                elbow = p(40, 58),
                otherHand = p(57, 59),
                otherElbow = p(43, 60),
            ),
            "Haut du dos au banc, barre protégée sur les hanches.",
            "Pousser les pieds et aligner cuisses et tronc ; ne pas cambrer.",
            "hipbench|hipbar",
        ),
    )
    // Presses, rows, curls. Apparatus is always drawn where the hands actually are.
    val benchTop = base.getValue("bench").first
    val benchLow = base.getValue("bench").second.copy(otherElbow = p(40, 77), otherHand = p(44, 59))
    bind(
        "db_bench",
        scene(
            benchTop,
            benchLow,
            "Dos et bassin au banc ; un haltère par main.",
            "Descendre en gardant les avant-bras sous les charges.",
            "lyingbench|db",
        ),
    )
    val inclined =
        pose(
            p(21, 33),
            p(31, 44),
            p(54, 68),
            p(34, 29),
            p(37, 12),
            p(73, 69),
            p(82, 89),
            p(38, 30),
            p(41, 13),
        )
    val inclinedLow =
        inclined.copy(
            elbow = p(23, 61),
            hand = p(29, 42),
            otherElbow = p(27, 62),
            otherHand = p(33, 43),
        )
    bind(
        "incline_db_bench",
        scene(
            inclined,
            inclinedLow,
            "Banc incliné, pieds au sol et charges au-dessus du haut de poitrine.",
            "Descendre sans décoller le dos du dossier.",
            "inclined|db",
        ),
    )
    bind(
        "incline_bar_bench",
        drawings.getValue("incline_db_bench").copy(backdrop = "inclined|barbell"),
    )
    bind(
        "close_bench",
        base
            .getValue("bench")
            .copy(
                startText = "Prise proche de la largeur d’épaules, poignets stables.",
                endText = "Coudes orientés vers les hanches ; la barre reste sous contrôle.",
            ),
    )
    bind(
        "floor_press",
        scene(
            supine.copy(
                elbow = p(28, 62),
                hand = p(28, 39),
                otherElbow = p(32, 62),
                otherHand = p(32, 39),
            ),
            supine.copy(
                elbow = p(33, 88),
                hand = p(38, 65),
                otherElbow = p(37, 88),
                otherHand = p(42, 65),
            ),
            "Charges au-dessus du thorax, genoux fléchis.",
            "Bras au contact doux du sol, avant-bras sous les haltères.",
            "db",
        ),
    )
    val flyTop =
        pose(
            p(50, 18),
            p(50, 31),
            p(50, 63),
            p(42, 37),
            p(47, 37),
            p(37, 77),
            p(30, 89),
            p(58, 37),
            p(53, 37),
            p(63, 77),
            p(70, 89),
        )
    val flyOpen =
        flyTop.copy(
            elbow = p(22, 34),
            hand = p(7, 38),
            otherElbow = p(78, 34),
            otherHand = p(93, 38),
        )
    bind(
        "db_fly",
        scene(
            flyTop,
            flyOpen,
            "Allongé au banc, bras rapprochés au-dessus du sternum.",
            "Écarter les bras en arc, coudes souples ; ne pas descendre plus bas que votre contrôle.",
            "topbench|db",
            "Vue du dessus · bras vers le plafond raccourcis par la perspective",
        ),
    )
    bind(
        "pullover",
        scene(
            benchTop,
            benchTop.copy(
                elbow = p(12, 45),
                hand = p(7, 24),
                otherElbow = p(15, 47),
                otherHand = p(10, 26),
            ),
            "Haltère tenu à deux mains au-dessus du thorax.",
            "Amener les bras derrière la tête sans soulever les côtes.",
            "lyingbench|single_db",
        ),
    )
    bind(
        "strict_press",
        scene(
            rackStand,
            overheadStand,
            "Barre devant les épaules, genoux stables.",
            "Pousser au-dessus de la tête sans impulsion des jambes.",
            "barbell",
        ),
    )
    bind(
        "db_press",
        drawings
            .getValue("strict_press")
            .copy(
                backdrop = "db",
                startText = "Un haltère près de chaque épaule ; poignets au-dessus des avant-bras.",
            ),
    )
    bind(
        "arnold_press",
        scene(
            seatedFront.copy(
                elbow = p(40, 48),
                hand = p(44, 32),
                otherElbow = p(60, 48),
                otherHand = p(56, 32),
            ),
            seatedFront.copy(
                elbow = p(32, 16),
                hand = p(29, 3),
                otherElbow = p(68, 16),
                otherHand = p(71, 3),
            ),
            "Assis : paumes vers vous, haltères devant les épaules.",
            "Ouvrir les bras en poussant ; rotation progressive, jamais forcée.",
            "frontseat|db",
            "Vue de face",
        ),
    )
    bind(
        "landmine",
        scene(
            rack(base.getValue("hip_stretch").first),
            overhead(base.getValue("hip_stretch").first).copy(elbow = p(65, 23), hand = p(78, 14)),
            "Un genou au sol ; extrémité de barre près de l’épaule.",
            "Pousser en diagonale dans l’arc de la barre ancrée.",
            "landmine",
        ),
    )
    val lateralArms =
        front.copy(
            elbow = p(22, 31),
            hand = p(6, 35),
            otherElbow = p(78, 31),
            otherHand = p(94, 35),
        )
    bind(
        "lateral_raise",
        scene(
            front,
            lateralArms,
            "Charges le long du corps, coudes légèrement fléchis.",
            "Lever sur les côtés jusqu’à hauteur d’épaule au maximum, sans hausser.",
            "db",
            "Vue de face",
        ),
    )
    bind(
        "front_raise",
        scene(
            stand,
            stand.copy(
                elbow = p(67, 28),
                hand = p(87, 29),
                otherElbow = p(69, 32),
                otherHand = p(89, 33),
            ),
            "Petites charges devant les cuisses.",
            "Lever les bras devant vous, sans donner d’élan du dos.",
            "db",
        ),
    )
    bind(
        "reverse_fly",
        scene(
            hinge,
            hinge.copy(
                elbow = p(48, 23),
                hand = p(30, 12),
                otherElbow = p(78, 53),
                otherHand = p(94, 65),
            ),
            "Buste incliné depuis les hanches, charges sous les épaules.",
            "Ouvrir les bras sur les côtés ; le tronc reste immobile.",
            "db",
            "Vue oblique · bras sur les côtés",
        ),
    )
    val rowTop =
        hinge.copy(
            elbow = p(39, 45),
            hand = p(51, 52),
            otherElbow = p(42, 48),
            otherHand = p(55, 55),
        )
    bind(
        "bar_row",
        scene(
            hinge,
            rowTop,
            "Buste incliné et stable, barre sous les épaules.",
            "Tirer vers le bas des côtes sans redresser le buste.",
            "barbell",
        ),
    )
    bind(
        "db_row",
        scene(
            hinge.copy(otherElbow = p(67, 56), otherHand = p(72, 70)),
            rowTop.copy(otherElbow = p(67, 56), otherHand = p(72, 70)),
            "Une main en appui au banc ; un seul haltère dans la main libre.",
            "Coude vers la hanche sans tourner le bassin.",
            "rowbench|single_db",
        ),
    )
    bind(
        "chest_row",
        scene(
            hinge,
            rowTop,
            "Poitrine en appui sur le banc incliné, bras allongés.",
            "Tirer les coudes sans décoller la poitrine du support.",
            "chestbench|db",
        ),
    )
    bind(
        "tbar_row",
        drawings
            .getValue("bar_row")
            .copy(
                backdrop = "landmine",
                startText = "Barre ancrée entre les pieds ; prise sur la poignée adaptée.",
            ),
    )
    bind(
        "shrug",
        scene(
            front,
            front.copy(
                shoulder = p(50, 24),
                elbow = p(34, 40),
                hand = p(32, 59),
                otherElbow = p(66, 40),
                otherHand = p(68, 59),
            ),
            "Haltères au bout des bras allongés.",
            "Monter les épaules verticalement, puis les abaisser sans cercle.",
            "db",
            "Vue de face",
        ),
    )
    bind("chinup neutral_pullup chest_bar", base.getValue("pullup"))
    drawings["chinup"] =
        drawings
            .getValue("chinup")
            .copy(
                startText = "Paumes vers vous (supination), prise confortable.",
                backdrop = "pullbar|supination",
            )
    drawings["neutral_pullup"] =
        drawings
            .getValue("neutral_pullup")
            .copy(
                startText = "Paumes face à face sur des poignées parallèles.",
                backdrop = "neutralbar",
            )
    // Only this higher pull needs extra space above the bar. Both grips and the apparatus
    // share the same framing; the return reuses the exact starting pose.
    fun chestBarFrame(body: SketchPose): SketchPose {
        fun framed(point: Offset) = Offset(point.x, .14f + .82f * point.y)
        return body.copy(
            head = framed(body.head),
            shoulder = framed(body.shoulder),
            hip = framed(body.hip),
            elbow = framed(body.elbow),
            hand = framed(body.hand),
            knee = framed(body.knee),
            foot = framed(body.foot),
            otherElbow = framed(body.otherElbow),
            otherHand = framed(body.otherHand),
            otherKnee = framed(body.otherKnee),
            otherFoot = framed(body.otherFoot),
        )
    }
    val chestBarTop =
        pullTop.copy(
            head = p(50, -3),
            shoulder = p(50, 5),
            hip = p(50, 30),
            elbow = p(33, 31),
            knee = p(44, 45),
            foot = p(44, 61),
            otherElbow = p(67, 31),
            otherKnee = p(56, 45),
            otherFoot = p(56, 61),
        )
    drawings["chest_bar"] =
        drawings
            .getValue("chest_bar")
            .copy(
                first = chestBarFrame(hang),
                second = chestBarFrame(chestBarTop),
                backdrop = "pullbar|chestbar",
                endText =
                    "Tirer haut pour approcher la poitrine de la barre sans projeter la tête.",
            )
    val inverseLow =
        pose(p(72, 57), p(62, 65), p(40, 78), p(61, 49), p(60, 32), p(25, 84), p(10, 89))
    val inverseTop =
        inverseLow.copy(
            head = p(67, 27),
            shoulder = p(57, 38),
            hip = p(39, 61),
            elbow = p(48, 46),
            otherElbow = p(51, 48),
        )
    bind(
        "inverted_row ring_row",
        scene(
            inverseLow,
            inverseTop,
            "Pieds au sol, corps dans un axe, bras allongés.",
            "Tirer la poitrine vers les mains sans casser le bassin.",
            "lowbar",
        ),
    )
    drawings["ring_row"] = drawings.getValue("ring_row").copy(backdrop = "rings")
    bind(
        "ring_pushup",
        base
            .getValue("incline_pushup")
            .copy(
                backdrop = "rings",
                startText = "Mains dans les anneaux et pieds au sol ; sangles réglées.",
                endText = "Descendre entre les anneaux en gardant le corps aligné.",
            ),
    )
    val dipTop =
        pose(
            p(50, 10),
            p(50, 23),
            p(50, 48),
            p(35, 40),
            p(31, 57),
            p(44, 64),
            p(32, 76),
            p(65, 40),
            p(69, 57),
            p(56, 64),
            p(68, 76),
        )
    val dipLow =
        dipTop.copy(
            head = p(50, 27),
            shoulder = p(50, 40),
            hip = p(50, 65),
            elbow = p(26, 45),
            otherElbow = p(74, 45),
            knee = p(44, 78),
            foot = p(32, 85),
            otherKnee = p(56, 78),
            otherFoot = p(68, 85),
        )
    bind(
        "dips ring_dip",
        scene(
            dipTop,
            dipLow,
            "Appui bras allongés, épaules contrôlées.",
            "Fléchir les coudes dans votre amplitude confortable.",
            "dipbars",
            "Vue de face",
        ),
    )
    drawings["ring_dip"] =
        drawings
            .getValue("ring_dip")
            .copy(
                backdrop = "rings",
                startText = "Anneaux près du corps, appui stable acquis au préalable.",
            )
    val pike = plank.copy(hip = p(40, 35), shoulder = p(68, 52), head = p(75, 61), knee = p(25, 60))
    bind(
        "pike_pushup",
        scene(
            pike,
            pike.copy(shoulder = p(73, 68), head = p(80, 80), elbow = p(59, 76)),
            "Hanches levées et bras en appui au sol.",
            "Approcher la tête devant la ligne des mains ; repousser sans charger la nuque.",
        ),
    )
    bind(
        "diamond_pushup",
        base
            .getValue("pushup")
            .copy(
                startText = "Mains rapprochées sous la poitrine, poignets confortables.",
                endText = "Coudes proches du tronc ; descendre et remonter d’un bloc.",
            ),
    )
    // Dedicated machine diagrams: seats, pivots, pads and cable directions.
    val latStart =
        seat.copy(elbow = p(40, 19), hand = p(41, 4), otherElbow = p(45, 21), otherHand = p(47, 5))
    val latEnd =
        seat.copy(
            elbow = p(28, 46),
            hand = p(44, 31),
            otherElbow = p(32, 48),
            otherHand = p(48, 33),
        )
    bind(
        "lat_pulldown",
        scene(
            latStart,
            latEnd,
            "Cuisses maintenues, bras allongés vers la poulie haute.",
            "Tirer la barre devant la poitrine ; éviter le tirage derrière la nuque.",
            "seat|lat",
        ),
    )
    val legStraight =
        seat.copy(
            knee = p(66, 66),
            foot = p(87, 67),
            otherKnee = p(69, 69),
            otherFoot = p(91, 70),
            hand = p(42, 66),
            otherHand = p(47, 67),
            elbow = p(40, 50),
            otherElbow = p(44, 51),
        )
    val legBent = legStraight.copy(foot = p(63, 88), otherFoot = p(68, 90))
    bind(
        "leg_extension",
        scene(
            legBent,
            legStraight,
            "Genoux dans l’axe de la machine ; rouleau sur le bas des tibias.",
            "Tendre les genoux sans décoller les cuisses ni lancer la charge.",
            "seat|legext",
        ),
    )
    bind(
        "leg_curl",
        scene(
            legStraight,
            legBent.copy(foot = p(54, 86), otherFoot = p(59, 88)),
            "Cuisses maintenues, rouleau au-dessus des talons.",
            "Plier les genoux pour ramener les talons sous le siège.",
            "seat|legcurl",
        ),
    )
    val pressLow =
        pose(
            p(16, 52),
            p(25, 64),
            p(40, 80),
            p(24, 78),
            p(38, 85),
            p(65, 55),
            p(68, 31),
            p(29, 80),
            p(43, 86),
            p(68, 59),
            p(73, 35),
        )
    val pressHigh =
        pressLow.copy(
            knee = p(58, 55),
            foot = p(80, 27),
            otherKnee = p(64, 56),
            otherFoot = p(85, 31),
        )
    bind(
        "leg_press",
        scene(
            pressLow,
            pressHigh,
            "Bassin au dossier, pieds sur le plateau, sécurités réglées.",
            "Repousser le plateau sans décoller le bassin ni verrouiller brutalement les genoux.",
            "legpress",
        ),
    )
    bind(
        "chest_press",
        scene(
            seat.copy(
                elbow = p(27, 48),
                hand = p(44, 37),
                otherElbow = p(32, 51),
                otherHand = p(48, 41),
            ),
            seat.copy(
                elbow = p(58, 36),
                hand = p(78, 36),
                otherElbow = p(61, 40),
                otherHand = p(81, 40),
            ),
            "Poignées près de la poitrine, dos contre le dossier.",
            "Pousser les poignées devant en gardant les épaules contrôlées.",
            "seat|chestmachine",
        ),
    )
    bind(
        "hack_squat",
        scene(
            backRack(tall),
            backRack(squat),
            "Dos et épaules contre les coussins du chariot.",
            "Fléchir puis étendre les jambes ; bassin toujours au dossier.",
            "hack",
        ),
    )
    bind(
        "smith_squat",
        drawings
            .getValue("back_squat")
            .copy(
                backdrop = "barbell|smith",
                startText = "Barre guidée et butées réglées ; pieds stables.",
            ),
    )
    val prone = pose(p(20, 61), p(33, 65), p(58, 64), p(28, 78), p(40, 80), p(78, 63), p(94, 61))
    bind(
        "lying_leg_curl",
        scene(
            prone,
            prone.copy(foot = p(79, 36), otherFoot = p(83, 39)),
            "Ventre sur le support ; axe de rotation face aux genoux.",
            "Ramener les talons sans soulever le bassin.",
            "lyingbench|lyingcurl",
        ),
    )
    bind(
        "calf_seated",
        scene(
            legBent,
            legBent.copy(foot = p(63, 83), otherFoot = p(68, 85)),
            "Avant-pieds sur le support ; coussins sur les cuisses.",
            "Lever les talons sans rebond ; les genoux restent fléchis.",
            "seat|seatedcalf",
        ),
    )
    val legsClosed =
        seatedFront.copy(
            knee = p(44, 74),
            otherKnee = p(56, 74),
            foot = p(43, 89),
            otherFoot = p(57, 89),
            elbow = p(33, 48),
            hand = p(36, 64),
            otherElbow = p(67, 48),
            otherHand = p(64, 64),
        )
    val legsOpen =
        legsClosed.copy(
            knee = p(25, 72),
            otherKnee = p(75, 72),
            foot = p(19, 88),
            otherFoot = p(81, 88),
        )
    bind(
        "hip_abduction",
        scene(
            legsClosed,
            legsOpen,
            "Coussins à l’extérieur des cuisses, bassin en appui.",
            "Écarter les cuisses sans tourner le bassin.",
            "frontseat|abduction",
            "Vue de face",
        ),
    )
    bind(
        "hip_adduction",
        scene(
            legsOpen,
            legsClosed,
            "Coussins à l’intérieur des cuisses ; ouverture confortable.",
            "Rapprocher les cuisses, puis retenir le retour.",
            "frontseat|adduction",
            "Vue de face",
        ),
    )
    val pecOpen =
        seatedFront.copy(
            elbow = p(26, 32),
            hand = p(13, 29),
            otherElbow = p(74, 32),
            otherHand = p(87, 29),
        )
    val pecClosed =
        seatedFront.copy(
            elbow = p(43, 34),
            hand = p(47, 31),
            otherElbow = p(57, 34),
            otherHand = p(53, 31),
        )
    bind(
        "pec_deck",
        scene(
            pecOpen,
            pecClosed,
            "Bras ouverts sur les poignées à hauteur de poitrine.",
            "Rapprocher les bras devant sans hausser les épaules (bras raccourcis par la perspective).",
            "frontseat|pecdeck",
            "Vue de face",
        ),
    )
    bind(
        "reverse_pec_deck",
        scene(
            pecClosed,
            pecOpen,
            "Poitrine contre le dossier, poignées devant.",
            "Écarter les bras vers l’arrière sans décoller la poitrine.",
            "frontseat|pecdeck",
            "Vue de dos",
        ),
    )
    bind(
        "shoulder_machine",
        drawings
            .getValue("arnold_press")
            .copy(
                first =
                    seatedFront.copy(
                        elbow = p(25, 39),
                        hand = p(24, 20),
                        otherElbow = p(75, 39),
                        otherHand = p(76, 20),
                    ),
                backdrop = "frontseat|shouldermachine",
                startText = "Dos au dossier, poignées près des épaules.",
                endText = "Pousser dans la trajectoire guidée sans creuser le dos.",
            ),
    )
    bind(
        "cable_fly",
        scene(
            front.copy(
                elbow = p(23, 37),
                hand = p(8, 33),
                otherElbow = p(77, 37),
                otherHand = p(92, 33),
            ),
            front.copy(
                elbow = p(38, 35),
                hand = p(48, 31),
                otherElbow = p(62, 35),
                otherHand = p(52, 31),
            ),
            "Deux câbles latéraux ; appuis décalés et tronc stable.",
            "Rapprocher les mains devant en conservant les coudes souples.",
            "dualcable",
            "Vue de face",
        ),
    )
    bind(
        "straight_pulldown",
        scene(
            stand.copy(
                elbow = p(65, 21),
                hand = p(81, 13),
                otherElbow = p(69, 25),
                otherHand = p(85, 17),
            ),
            stand.copy(
                elbow = p(53, 43),
                hand = p(56, 61),
                otherElbow = p(57, 45),
                otherHand = p(60, 64),
            ),
            "Bras presque allongés vers la poulie haute.",
            "Amener les mains vers les cuisses en gardant le tronc stable.",
            "cablehigh",
        ),
    )
    bind(
        "cable_lateral",
        drawings
            .getValue("lateral_raise")
            .copy(
                second =
                    lateralArms.copy(otherElbow = front.otherElbow, otherHand = front.otherHand),
                backdrop = "cablelowright",
                startText = "Une poignée reliée à la poulie basse opposée.",
            ),
    )
    bind(
        "cable_kickback",
        scene(
            stand.copy(
                elbow = p(65, 35),
                hand = p(82, 42),
                otherElbow = p(68, 39),
                otherHand = p(84, 45),
            ),
            stand.copy(
                elbow = p(65, 35),
                hand = p(82, 42),
                otherElbow = p(68, 39),
                otherHand = p(84, 45),
                otherKnee = p(33, 72),
                otherFoot = p(18, 86),
            ),
            "Mains au support ; sangle à la cheville de la jambe libre.",
            "Reculer la jambe sans déplacer le bassin ni cambrer.",
            "anklecable",
        ),
    )
    val kneel = pose(p(48, 28), p(48, 40), p(48, 67), p(61, 37), p(53, 22), p(49, 88), p(22, 88))
    bind(
        "cable_crunch",
        scene(
            kneel,
            kneel.copy(
                head = p(65, 57),
                shoulder = p(59, 62),
                elbow = p(76, 63),
                hand = p(69, 48),
                otherElbow = p(76, 64),
                otherHand = p(71, 48),
            ),
            "À genoux, corde près des tempes ; les bras servent à tenir.",
            "Rapprocher le thorax du bassin sans tirer sur la tête.",
            "cablehigh",
        ),
    )
    bind(
        "woodchop",
        scene(
            front.copy(
                elbow = p(29, 20),
                hand = p(16, 10),
                otherElbow = p(44, 25),
                otherHand = p(19, 13),
            ),
            front.copy(
                elbow = p(63, 45),
                hand = p(76, 61),
                otherElbow = p(73, 47),
                otherHand = p(80, 63),
            ),
            "Prise à deux mains près de la poulie haute latérale.",
            "Guider les mains en diagonale ; laisser les pieds pivoter si nécessaire.",
            "cableleft",
            "Vue de face",
        ),
    )
    val curlTop = base.getValue("biceps_curl").second
    bind(
        "hammer_curl bar_curl ez_curl reverse_curl cable_curl",
        scene(
            stand,
            curlTop,
            "Coudes près du buste, prise conforme à la variante.",
            "Fléchir les coudes sans faire avancer le buste.",
            "db",
        ),
    )
    drawings["bar_curl"] =
        drawings
            .getValue("bar_curl")
            .copy(
                backdrop = "barbell",
                startText = "Paumes vers l’avant ; barre devant les cuisses.",
            )
    for (id in listOf("ez_curl", "reverse_curl")) drawings[id] =
        drawings
            .getValue(id)
            .copy(
                backdrop = "ez",
                startText =
                    if (id == "reverse_curl")
                        "Pronation : paumes vers le sol, poignets confortables."
                    else "Prise sur les angles de la barre EZ.",
            )
    drawings["hammer_curl"] =
        drawings
            .getValue("hammer_curl")
            .copy(startText = "Paumes face à face pendant toute la flexion.")
    drawings["cable_curl"] =
        drawings
            .getValue("cable_curl")
            .copy(
                backdrop = "cablelow",
                startText = "Poignée de poulie basse, paumes vers le haut.",
            )
    bind(
        "preacher_curl",
        scene(
            seat.copy(elbow = p(60, 58), hand = p(76, 76)),
            seat.copy(elbow = p(60, 58), hand = p(64, 36)),
            "Arrière du bras soutenu par le pupitre.",
            "Fléchir le coude ; le bras reste au support.",
            "seat|preacher|single_db",
        ),
    )
    bind(
        "incline_curl",
        scene(
            inclined.copy(
                elbow = p(34, 53),
                hand = p(35, 70),
                otherElbow = p(38, 53),
                otherHand = p(39, 72),
            ),
            inclined.copy(
                elbow = p(34, 53),
                hand = p(46, 37),
                otherElbow = p(38, 53),
                otherHand = p(50, 37),
            ),
            "Dos contre le banc incliné, bras le long du corps.",
            "Plier les coudes sans avancer les épaules.",
            "inclined|db",
        ),
    )
    bind(
        "overhead_triceps",
        scene(
            overheadStand,
            overheadStand.copy(
                elbow = p(48, 18),
                hand = p(33, 28),
                otherElbow = p(52, 18),
                otherHand = p(37, 28),
            ),
            "Haltère tenu à deux mains au-dessus des épaules.",
            "Fléchir les coudes pour descendre derrière la tête ; les bras restent levés.",
            "single_db",
        ),
    )
    bind(
        "skullcrusher",
        scene(
            benchTop,
            benchTop.copy(
                elbow = p(31, 46),
                hand = p(15, 55),
                otherElbow = p(35, 46),
                otherHand = p(19, 55),
            ),
            "Au banc, barre EZ au-dessus des épaules.",
            "Plier les coudes en contrôlant la barre près du front ; ne pas la lâcher.",
            "lyingbench|ez",
        ),
    )
    bind(
        "triceps_kickback",
        scene(
            rowTop.copy(otherElbow = p(67, 56), otherHand = p(72, 70)),
            rowTop.copy(
                elbow = p(39, 45),
                hand = p(22, 50),
                otherElbow = p(67, 56),
                otherHand = p(72, 70),
            ),
            "Buste incliné, coude près du tronc et main libre en appui.",
            "Allonger l’avant-bras derrière ; le bras reste immobile.",
            "rowbench|single_db",
        ),
    )
    bind(
        "triceps_pushdown",
        scene(
            stand.copy(
                elbow = p(50, 44),
                hand = p(67, 37),
                otherElbow = p(54, 44),
                otherHand = p(71, 37),
            ),
            stand.copy(
                elbow = p(50, 44),
                hand = p(54, 63),
                otherElbow = p(54, 44),
                otherHand = p(58, 63),
            ),
            "Coudes au buste, poignée reliée à la poulie haute.",
            "Tendre les coudes pour descendre la poignée ; ne pas peser du buste.",
            "cablehigh",
        ),
    )
    bind(
        "wrist_curl wrist_extension",
        scene(
            seat.copy(elbow = p(54, 64), hand = p(79, 66)),
            seat.copy(elbow = p(54, 64), hand = p(78, 59)),
            "Paume vers le plafond, avant-bras posé sur le support, la main dépasse du bord.",
            "Mobiliser seulement le poignet ; l’avant-bras reste posé.",
            "seat|wristbench|single_db|supination",
        ),
    )
    drawings["wrist_extension"] =
        drawings
            .getValue("wrist_extension")
            .copy(
                startText = "Paume vers le sol, avant-bras en appui.",
                endText = "Relever le dos de la main dans une petite amplitude.",
                backdrop = "seat|wristbench|single_db|pronation",
            )
    val faceStart =
        front.copy(
            elbow = p(42, 32),
            hand = p(47, 21),
            otherElbow = p(58, 32),
            otherHand = p(53, 21),
        )
    bind(
        "face_pull",
        scene(
            faceStart,
            front.copy(
                elbow = p(23, 36),
                hand = p(29, 17),
                otherElbow = p(77, 36),
                otherHand = p(71, 17),
            ),
            "Corde face au visage, appuis stables.",
            "Séparer les mains en tirant vers le haut du visage ; ne pas avancer la tête.",
            "facecable",
            "Vue de face · poulie devant vous",
        ),
    )
    // Cardio sequences show pedal or handle position and not a generic standing person.
    val bikeA =
        pose(
            p(53, 20),
            p(46, 32),
            p(32, 58),
            p(59, 38),
            p(71, 42),
            p(56, 62),
            p(44, 86),
            p(61, 40),
            p(73, 44),
            p(43, 76),
            p(62, 81),
        )
    val bikeB =
        bikeA.copy(knee = p(43, 76), foot = p(62, 81), otherKnee = p(56, 62), otherFoot = p(44, 86))
    bind(
        "bike airbike",
        scene(
            bikeA,
            bikeB,
            "Bassin sur la selle ; un genou garde une légère flexion en bas.",
            "Alterner les pédales avec le bassin stable et les mains souples.",
            "bike",
            end = "Poursuivre à la cadence prévue, puis ralentir avant de descendre.",
        ),
    )
    drawings["airbike"] =
        drawings
            .getValue("airbike")
            .copy(
                first = bikeA.copy(hand = p(73, 36), otherHand = p(64, 49)),
                second = bikeB.copy(hand = p(64, 49), otherHand = p(73, 36)),
                backdrop = "airbike",
                startText = "Selle réglée, pieds aux pédales et mains aux bras mobiles.",
            )
    val rowCatch =
        pose(
            p(52, 28),
            p(44, 40),
            p(32, 66),
            p(61, 43),
            p(78, 47),
            p(58, 52),
            p(67, 79),
            p(62, 46),
            p(80, 50),
            p(61, 56),
            p(70, 82),
        )
    val rowLegs =
        rowCatch.copy(
            head = p(28, 30),
            shoulder = p(20, 42),
            hip = p(9, 68),
            elbow = p(38, 44),
            hand = p(57, 47),
            otherElbow = p(41, 47),
            otherHand = p(60, 50),
            knee = p(38, 72),
            otherKnee = p(40, 75),
        )
    val rowFinish =
        rowLegs.copy(
            head = p(10, 27),
            shoulder = p(13, 40),
            elbow = p(7, 55),
            hand = p(26, 59),
            otherElbow = p(10, 57),
            otherHand = p(29, 61),
        )
    bind(
        "rower",
        story(
            "rower",
            rowCatch to "Attaque : tibias presque verticaux, bras allongés, bassin devant.",
            rowLegs to "Pousser avec les jambes ; les bras restent allongés.",
            rowFinish to "Ouvrir légèrement les hanches, puis tirer vers le bas des côtes.",
            rowLegs to "Retour : allonger les bras, puis réincliner le buste.",
            rowCatch to "Une fois les mains au-delà des genoux, replier les jambes.",
        ),
    )
    val folded =
        squat.copy(
            head = p(68, 55),
            shoulder = p(62, 64),
            elbow = p(63, 77),
            hand = p(64, 89),
            otherElbow = p(67, 77),
            otherHand = p(69, 89),
        )
    val jump =
        overhead(tall)
            .copy(knee = p(43, 70), foot = p(42, 83), otherKnee = p(55, 70), otherFoot = p(60, 83))
    val burpeeFloor =
        pose(
            p(80, 82),
            p(69, 85),
            p(43, 85),
            p(57, 80),
            p(65, 89),
            p(27, 87),
            p(12, 89),
            p(61, 81),
            p(69, 89),
            p(29, 87),
            p(15, 89),
        )
    bind(
        "burpee_step",
        story(
            "floor",
            stand to "Debout ; espace dégagé.",
            folded to "Fléchir les jambes et poser les mains avant de reculer.",
            plank to "Reculer un pied puis l’autre : planche, sans pompe.",
            folded to "Ramener les pieds un par un près des mains.",
            stand to "Se redresser sans saut.",
        ),
    )
    bind(
        "burpee",
        story(
            "floor",
            stand to "Départ debout.",
            folded to "Poser les mains puis reculer les pieds.",
            burpeeFloor to "Abaisser le corps au sol avec contrôle.",
            folded to "Repousser puis ramener les pieds près des mains.",
            jump to "Se redresser, petit saut et réception souple.",
        ),
    )
    val swingBack =
        hinge.copy(
            hand = p(33, 77),
            elbow = p(47, 58),
            otherHand = p(37, 78),
            otherElbow = p(51, 60),
        )
    val swingTop =
        tall.copy(
            elbow = p(66, 34),
            hand = p(84, 34),
            otherElbow = p(70, 37),
            otherHand = p(88, 37),
        )
    bind(
        "kb_swing",
        scene(
            swingBack,
            swingTop,
            "Reculer les hanches, kettlebell entre les cuisses.",
            "L’extension des hanches fait flotter la charge à hauteur de poitrine.",
            "kettlebell",
            end = "Laisser revenir, puis reculer les hanches ; les bras accompagnent.",
        ),
    )
    bind(
        "kb_american",
        story(
            "kettlebell",
            swingBack to "Charnière de hanche, charge entre les cuisses.",
            swingTop to "L’extension des hanches accélère la charge.",
            overheadStand to "Accompagner jusqu’au-dessus de la tête sans cambrer.",
            swingBack to "Revenir dans la charnière, puis reposer devant.",
        ),
    )
    bind(
        "kb_clean",
        story(
            "kettlebell_single",
            swingBack to "Une main en prise, charge entre les jambes.",
            hinge.copy(
                hip = p(49, 54),
                head = p(51, 18),
                shoulder = p(50, 31),
                hand = p(61, 49),
                elbow = p(56, 37),
            ) to "Étendre les hanches ; garder le coude proche.",
            rackStand to "Passer la main autour de la poignée ; recevoir sans choc au front rack.",
            stand to "Redescendre et reposer avec contrôle.",
        ),
    )
    bind(
        "kb_snatch",
        story(
            "kettlebell_single",
            swingBack to "Départ depuis le balancement à une main.",
            swingTop to "Accélérer par les hanches, coude souple près du corps.",
            overheadStand to "Passer la main et stabiliser au-dessus de l’épaule.",
            rackStand to "Redescendre par une trajectoire apprise, sans choc contre l’avant-bras.",
        ),
    )
    bind(
        "suitcase",
        base
            .getValue("farmer")
            .copy(
                backdrop = "single_db",
                startText = "Une charge dans une main ; épaules à la même hauteur.",
                endText = "Marcher sans incliner le tronc ; changer de côté après la dose.",
                cue = "S’arrêter debout, buste droit, charge toujours tenue ; changer de main ensuite.",
            ),
    )
    bind(
        "wall_ball",
        story(
                "ball|targetwall",
                rackSquat to "Ballon devant la poitrine, descente en squat.",
                rackStand to "Pousser dans le sol puis accompagner avec les bras.",
                overheadStand to "Lancer vers la cible autorisée.",
                rackSquat to "Recevoir près du corps en amortissant bras et jambes.",
            )
            .let {
                it.copy(
                    frames =
                        it.frames.mapIndexed { i, f ->
                            if (i == 2) f.copy(apparatus = "ballflight|targetwall") else f
                        }
                )
            },
    )
    val sled =
        pose(
            p(65, 37),
            p(58, 47),
            p(36, 66),
            p(74, 49),
            p(90, 51),
            p(26, 78),
            p(14, 89),
            p(76, 53),
            p(90, 55),
            p(48, 76),
            p(48, 89),
        )
    bind(
        "sled_push",
        scene(
            sled,
            sled.copy(
                knee = p(48, 76),
                foot = p(48, 89),
                otherKnee = p(26, 78),
                otherFoot = p(14, 89),
            ),
            "Mains aux poignées ; corps incliné d’un bloc.",
            "Pousser par petits pas alternés, couloir libre devant.",
            "sled",
        ),
    )
    val ropePull =
        tall.copy(
            elbow = p(63, 41),
            hand = p(78, 48),
            otherElbow = p(42, 46),
            otherHand = p(55, 47),
        )
    bind(
        "sled_pull",
        scene(
            ropePull,
            ropePull.copy(
                elbow = p(42, 46),
                hand = p(55, 47),
                otherElbow = p(63, 41),
                otherHand = p(78, 48),
            ),
            "Face au traîneau, corde libre sans boucle autour des mains.",
            "Ramener une main après l’autre et garder le mou hors des pieds.",
            "sledrope",
        ),
    )
    bind(
        "battle_rope",
        scene(
            front.copy(
                elbow = p(34, 41),
                hand = p(29, 31),
                otherElbow = p(66, 49),
                otherHand = p(71, 62),
            ),
            front.copy(
                elbow = p(34, 49),
                hand = p(29, 62),
                otherElbow = p(66, 41),
                otherHand = p(71, 31),
            ),
            "Une corde par main, genoux souples et tronc stable.",
            "Lever et baisser les bras en alternance pour créer les vagues.",
            "battlerope",
            "Vue de face",
        ),
    )
    // Olympic lifts: drive, receiving position and standing finish are separate frames.
    val dip =
        tall.copy(
            head = p(49, 25),
            shoulder = p(49, 38),
            hip = p(47, 65),
            knee = p(53, 77),
            otherKnee = p(61, 77),
        )
    val catch =
        squat.copy(head = p(54, 24), shoulder = p(51, 37), hip = p(40, 59), knee = p(59, 70))
    val splitCatch = overhead(lunge)
    bind(
        "push_press",
        story(
            "barbell",
            rackStand to "Front rack stable.",
            rack(dip) to "Courte flexion verticale, talons au sol.",
            overheadStand to "Impulsion des jambes puis poussée des bras, sans seconde flexion.",
            rackStand to "Redescendre aux épaules avec contrôle.",
        ),
    )
    bind(
        "push_jerk",
        story(
            "barbell",
            rackStand to "Front rack stable.",
            rack(dip) to "Courte flexion puis extension des jambes.",
            overhead(catch) to "Passer sous la barre : réception genoux fléchis, bras allongés.",
            overheadStand to "Se redresser seulement une fois la barre stabilisée.",
        ),
    )
    bind(
        "split_jerk",
        story(
            "barbell",
            rackStand to "Barre aux épaules.",
            rack(dip) to "Impulsion verticale des jambes.",
            splitCatch to "Recevoir en fente avant-arrière, bras allongés, pieds à largeur de hanches.",
            overheadStand to "Rassembler les pieds par petits pas après stabilisation.",
        ),
    )
    bind(
        "power_clean",
        story(
            "barbell",
            deadStart to "Départ au sol : barre près des tibias, dos stable.",
            deadEnd to "Pousser le sol puis accélérer par l’extension des hanches.",
            rack(catch) to
                "Passer les coudes devant, recevoir sur les épaules en flexion partielle.",
            rackStand to "Se redresser pour terminer l’épaulé.",
        ),
    )
    bind(
        "hang_power_clean",
        drawings
            .getValue("power_clean")
            .copy(
                first = hinge,
                frames =
                    drawings.getValue("power_clean").frames.mapIndexed { i, f ->
                        if (i == 0)
                            SketchFrame(hinge, "Départ en suspension, barre au-dessus des genoux.")
                        else f
                    },
            ),
    )
    bind(
        "squat_clean",
        drawings
            .getValue("power_clean")
            .copy(
                frames =
                    drawings.getValue("power_clean").frames.mapIndexed { i, f ->
                        if (i == 2)
                            SketchFrame(
                                rackSquat,
                                "Recevoir la barre sur les épaules en squat contrôlé.",
                            )
                        else f
                    }
            ),
    )
    bind(
        "clean_jerk",
        story(
            "barbell",
            deadStart to "Départ au sol, préparation de l’épaulé.",
            rackSquat to "Réceptionner l’épaulé sur les épaules.",
            rackStand to "Se redresser et stabiliser le front rack.",
            rack(dip) to "Impulsion des jambes pour le jeté.",
            splitCatch to "Passer sous la barre et recevoir en fente.",
            overheadStand to "Stabiliser puis rassembler les pieds.",
        ),
    )
    bind(
        "power_snatch",
        story(
            "barbell",
            deadStart to "Prise large au sol ; dos stable et pieds à plat.",
            deadEnd to "Accélérer près du corps avec l’extension des hanches.",
            overhead(catch) to "Recevoir bras allongés, genoux fléchis sans squat complet.",
            overheadStand to "Se redresser et stabiliser la barre.",
        ),
    )
    bind(
        "hang_snatch",
        drawings
            .getValue("power_snatch")
            .copy(
                first = hinge,
                frames =
                    drawings.getValue("power_snatch").frames.mapIndexed { i, f ->
                        if (i == 0)
                            SketchFrame(hinge, "Départ en prise large, barre à la suspension.")
                        else f
                    },
            ),
    )
    bind(
        "squat_snatch",
        drawings
            .getValue("power_snatch")
            .copy(
                frames =
                    drawings.getValue("power_snatch").frames.mapIndexed { i, f ->
                        if (i == 2)
                            SketchFrame(
                                overheadSquat,
                                "Recevoir bras allongés en squat, barre au-dessus des appuis.",
                            )
                        else f
                    }
            ),
    )
    bind(
        "snatch_balance",
        story(
            "barbell",
            backRack(tall) to "Barre légère sur les trapèzes, prise large.",
            backRack(dip) to "Courte impulsion, puis pousser activement sous la barre.",
            overheadSquat to "Recevoir en squat avec les bras allongés.",
            overheadStand to "Stabiliser et se redresser.",
        ),
    )
    bind(
        "sumo_high_pull",
        story(
            "barbell",
            sumoStart to "Pieds écartés, prise entre les jambes.",
            front to "Étendre les jambes et les hanches avant de tirer avec les bras.",
            front.copy(
                elbow = p(25, 29),
                hand = p(40, 39),
                otherElbow = p(75, 29),
                otherHand = p(60, 39),
            ) to "Guider les coudes vers le haut et l’extérieur, sans gêne d’épaule.",
            sumoStart to "Redescendre la barre près du corps.",
            view = "Vue de face",
        ),
    )
    bind(
        "medball_clean",
        story(
            "ball",
            deadStart to "Ballon au sol, mains de chaque côté.",
            deadEnd to "Étendre jambes et hanches pour lui donner de la hauteur.",
            rackSquat to "Passer sous le ballon et le recevoir devant la poitrine.",
            rackStand to "Se relever puis reposer avec contrôle.",
        ),
    )
    bind("db_clean", drawings.getValue("power_clean").copy(backdrop = "db"))
    bind("db_hang_clean", drawings.getValue("hang_power_clean").copy(backdrop = "db"))
    // Le texte suit le matériel (L-CL-24) : « stabiliser la barre » pour un haltère.
    bind("db_snatch", drawings.getValue("power_snatch").copy(backdrop = "single_db").let { d ->
        d.copy(frames = d.sequence.map { f -> f.copy(text = f.text
            .replace("Prise large au sol", "Haltère au sol entre les pieds, une main")
            .replace("stabiliser la barre", "stabiliser l’haltère au-dessus de la tête")) })
    })
    bind("db_push_press", drawings.getValue("push_press").copy(backdrop = "db"))
    bind("db_push_jerk", drawings.getValue("push_jerk").copy(backdrop = "db"))
    bind(
        "thruster",
        story(
            "barbell",
            rackStand to "Barre sur les épaules.",
            rackSquat to "Descendre en front squat.",
            rackStand to "Pousser dans les pieds et prolonger l’extension vers le haut.",
            overheadStand to "Finir avec les bras allongés, sans nouvelle flexion des jambes.",
            rackStand to "Revenir au front rack avant le squat suivant.",
        ),
    )
    bind("db_thruster", drawings.getValue("thruster").copy(backdrop = "db"))
    val hollow =
        tucked.copy(
            elbow = p(17, 65),
            hand = p(6, 52),
            knee = p(72, 74),
            foot = p(93, 67),
            otherElbow = p(20, 67),
            otherHand = p(9, 54),
            otherKnee = p(74, 77),
            otherFoot = p(94, 70),
        )
    bind(
        "hollow",
        scene(
            supine,
            hollow,
            "Partir genoux repliés et dos contrôlé.",
            "Éloigner bras et jambes uniquement tant que le bas du dos reste stable.",
            end = "Maintenir la forme en respirant ; reposer avant de perdre le contrôle.",
        ),
    )
    val archLow = pose(p(16, 83), p(28, 86), p(53, 86), p(16, 88), p(4, 88), p(73, 87), p(92, 88))
    val archHigh =
        archLow.copy(
            head = p(18, 73),
            shoulder = p(29, 78),
            elbow = p(16, 72),
            hand = p(4, 68),
            knee = p(72, 79),
            foot = p(91, 73),
            otherElbow = p(20, 74),
            otherHand = p(8, 70),
            otherKnee = p(74, 81),
            otherFoot = p(94, 76),
        )
    bind(
        "arch",
        scene(
            archLow,
            archHigh,
            "Sur le ventre, nuque dans l’axe et membres allongés.",
            "Décoller peu les bras et les cuisses ; la hauteur n’est pas un objectif.",
            end = "Maintenir avec une respiration fluide puis relâcher.",
        ),
    )
    fun rotatePose(b: SketchPose, angle: Float, pivot: Offset): SketchPose {
        val c = kotlin.math.cos(angle)
        val s = kotlin.math.sin(angle)
        fun r(p: Offset): Offset {
            val q = p - pivot
            return pivot + Offset(q.x * c - q.y * s, q.x * s + q.y * c)
        }
        return b.copy(
            head = r(b.head),
            shoulder = r(b.shoulder),
            hip = r(b.hip),
            elbow = r(b.elbow),
            hand = r(b.hand),
            knee = r(b.knee),
            foot = r(b.foot),
            otherElbow = r(b.otherElbow),
            otherHand = r(b.otherHand),
            otherKnee = r(b.otherKnee),
            otherFoot = r(b.otherFoot),
        )
    }
    bind(
        "hollow_rock",
        scene(
            rotatePose(hollow, -.12f, p(52, 83)),
            rotatePose(hollow, .12f, p(52, 83)),
            "Forme en cuillère stable.",
            "Petit balancement d’ensemble ; ne pas donner de coups avec les jambes.",
        ),
    )
    val sitTop =
        supine.copy(
            head = p(58, 40),
            shoulder = p(54, 52),
            hip = p(52, 83),
            elbow = p(68, 57),
            hand = p(80, 65),
            otherElbow = p(71, 58),
            otherHand = p(84, 66),
        )
    bind(
        "situp",
        scene(
            supine,
            sitTop,
            "Genoux fléchis, bras libres sans tirer sur la nuque.",
            "Enrouler puis redresser le buste ; contrôler la descente.",
        ),
    )
    bind(
        "crunch",
        scene(
            supine,
            supine.copy(
                head = p(22, 67),
                shoulder = p(33, 76),
                hand = p(49, 73),
                elbow = p(36, 68),
                otherElbow = p(40, 70),
                otherHand = p(52, 75),
            ),
            "Dos au sol, pieds posés et genoux fléchis.",
            "Décoller seulement le haut des épaules en rapprochant côtes et bassin.",
        ),
    )
    bind(
        "reverse_crunch",
        scene(
            supine.copy(
                knee = p(52, 58),
                foot = p(78, 57),
                otherKnee = p(56, 60),
                otherFoot = p(82, 60),
            ),
            supine.copy(
                hip = p(48, 77),
                knee = p(43, 53),
                foot = p(67, 47),
                otherKnee = p(47, 55),
                otherFoot = p(71, 49),
            ),
            "Genoux au-dessus des hanches, bras au sol.",
            "Rouler légèrement le bassin vers le thorax sans lancer les jambes.",
        ),
    )
    bind(
        "vup",
        scene(
            supine.copy(
                knee = p(72, 86),
                foot = p(94, 86),
                otherKnee = p(73, 88),
                otherFoot = p(94, 89),
            ),
            sitTop.copy(
                knee = p(68, 64),
                foot = p(82, 44),
                otherKnee = p(71, 66),
                otherFoot = p(86, 47),
                hand = p(79, 44),
                otherHand = p(82, 47),
            ),
            "Bras et jambes allongés au sol.",
            "Rapprocher buste et jambes pour former un V, sans tirer la tête.",
        ),
    )
    val sideHang =
        pose(
            p(43, 29),
            p(44, 40),
            p(45, 64),
            p(40, 24),
            p(37, 7),
            p(46, 77),
            p(46, 91),
            p(46, 24),
            p(45, 7),
            p(52, 77),
            p(54, 91),
        )
    val kneeRaise =
        sideHang.copy(
            knee = p(69, 64),
            foot = p(73, 85),
            otherKnee = p(72, 67),
            otherFoot = p(77, 87),
        )
    bind(
        "hanging_knee",
        scene(
            sideHang,
            kneeRaise,
            "Suspension stable ; mains fixes et bras allongés.",
            "Monter les genoux sans lancer les jambes.",
            "highbar",
        ),
    )
    bind(
        "knees_elbows",
        scene(
            sideHang,
            kneeRaise.copy(
                hip = p(52, 58),
                knee = p(56, 37),
                foot = p(74, 51),
                otherKnee = p(60, 40),
                otherFoot = p(78, 54),
            ),
            "Suspension stable sans balancement.",
            "Enrouler le bassin et rapprocher les genoux des coudes.",
            "highbar",
        ),
    )
    val toes =
        sideHang.copy(
            hip = p(59, 54),
            knee = p(51, 30),
            foot = p(39, 8),
            otherKnee = p(56, 31),
            otherFoot = p(46, 8),
        )
    bind(
        "toes_bar",
        scene(
            sideHang,
            toes,
            "Bras allongés et tronc stable, sans élan.",
            "Monter les pieds vers la barre en enroulant le bassin.",
            "highbar",
        ),
    )
    val archHang =
        sideHang.copy(
            hip = p(35, 65),
            knee = p(23, 78),
            foot = p(14, 85),
            otherKnee = p(26, 80),
            otherFoot = p(18, 87),
        )
    val hollowHang =
        sideHang.copy(
            hip = p(51, 64),
            knee = p(64, 76),
            foot = p(74, 84),
            otherKnee = p(68, 77),
            otherFoot = p(78, 86),
        )
    bind(
        "kip_swing",
        scene(
            archHang,
            hollowHang,
            "Petite forme en arc ; épaules mobiles et mains fixes.",
            "Passer en forme creuse à partir des épaules, sans grand coup de jambes.",
            "highbar",
        ),
    )
    bind(
        "kipping_pullup",
        story(
            "highbar",
            archHang to "Passer par une petite forme en arc.",
            hollowHang to "Revenir en forme creuse et utiliser les hanches.",
            sideHang.copy(
                head = p(42, 4),
                shoulder = p(44, 16),
                hip = p(45, 42),
                elbow = p(27, 25),
                otherElbow = p(40, 29),
                knee = p(53, 60),
                foot = p(61, 77),
                otherKnee = p(59, 63),
                otherFoot = p(68, 79),
            ) to "Tirer pour amener le menton au niveau de la barre.",
            hollowHang to "Repousser légèrement et réintégrer le balancement sous contrôle.",
        ),
    )
    bind(
        "butterfly",
        drawings
            .getValue("kipping_pullup")
            .copy(
                frames =
                    listOf(
                        SketchFrame(archHang, "Départ du cycle continu, bras allongés."),
                        SketchFrame(
                            hollowHang,
                            "Les jambes et les hanches accompagnent la montée.",
                        ),
                        SketchFrame(
                            drawings.getValue("kipping_pullup").frames[2].pose,
                            "Passer le menton au-dessus de la barre, sans cassure de nuque.",
                        ),
                        SketchFrame(
                            archHang.copy(head = p(48, 22), shoulder = p(47, 33)),
                            "Redescendre en arc sous la barre pour rejoindre le cycle suivant.",
                        ),
                    )
            ),
    )
    bind(
        "kipping_toes",
        story(
            "highbar",
            archHang to "Petit balancement contrôlé depuis l’arc.",
            hollowHang to "Passer en creux et repousser la barre.",
            toes to "Enrouler le bassin et amener les pieds vers la barre.",
            hollowHang to "Redescendre les jambes en arc avant de reprendre le cycle.",
        ),
    )
    val muscleHang =
        pose(
            p(50, 55),
            p(50, 66),
            p(50, 80),
            p(33, 49),
            p(27, 33),
            p(43, 89),
            p(35, 94),
            p(67, 49),
            p(73, 33),
            p(57, 89),
            p(65, 94),
        )
    val muscleHigh =
        muscleHang.copy(
            head = p(50, 15),
            shoulder = p(50, 28),
            hip = p(50, 53),
            elbow = p(25, 40),
            otherElbow = p(75, 40),
            knee = p(43, 68),
            foot = p(35, 83),
            otherKnee = p(57, 68),
            otherFoot = p(65, 83),
        )
    val muscleTransition =
        muscleHigh.copy(
            head = p(50, 8),
            shoulder = p(50, 20),
            hip = p(50, 42),
            elbow = p(24, 29),
            otherElbow = p(76, 29),
        )
    val muscleSupport =
        muscleHigh.copy(
            head = p(50, 6),
            shoulder = p(50, 15),
            hip = p(50, 40),
            elbow = p(34, 24),
            otherElbow = p(66, 24),
            knee = p(43, 57),
            foot = p(35, 73),
            otherKnee = p(57, 57),
            otherFoot = p(65, 73),
        )
    bind(
        "bar_muscleup ring_muscleup",
        story(
            "musclebar",
            muscleHang to "Suspension stable, prise et prérequis déjà maîtrisés.",
            muscleHigh to "Tirage haut vers le bas de la poitrine.",
            muscleTransition to
                "Passer les épaules au-dessus des mains : transition accompagnée à l’apprentissage.",
            muscleSupport to "Repousser jusqu’à l’appui, puis inverser le mouvement avec contrôle.",
            view = "Vue de face · phases de transition",
        ),
    )
    drawings["ring_muscleup"] = drawings.getValue("ring_muscleup").copy(backdrop = "rings")
    val lsit =
        pose(
            p(42, 25),
            p(43, 38),
            p(43, 66),
            p(37, 53),
            p(32, 69),
            p(67, 66),
            p(89, 66),
            p(50, 54),
            p(56, 69),
            p(70, 70),
            p(92, 70),
        )
    bind(
        "l_sit",
        scene(
            lsit.copy(
                knee = p(65, 56),
                foot = p(68, 77),
                otherKnee = p(68, 60),
                otherFoot = p(72, 80),
            ),
            lsit,
            "Appui bras allongés, genoux groupés devant.",
            "Allonger les jambes devant sans laisser les épaules remonter.",
            "parallettes",
            end = "Maintenir en respirant, puis reposer les pieds.",
        ),
    )
    val inverted =
        pose(
            p(45, 72),
            p(42, 63),
            p(48, 39),
            p(38, 76),
            p(35, 89),
            p(51, 23),
            p(56, 6),
            p(44, 76),
            p(44, 89),
            p(54, 23),
            p(59, 6),
        )
    val invertedLow =
        inverted.copy(
            head = p(46, 84),
            shoulder = p(43, 74),
            hip = p(49, 50),
            elbow = p(27, 77),
            otherElbow = p(57, 77),
            knee = p(52, 34),
            foot = p(56, 17),
            otherKnee = p(56, 34),
            otherFoot = p(59, 17),
        )
    val wallInverted =
        inverted.copy(
            head = p(30, 72),
            shoulder = p(33, 63),
            hip = p(27, 39),
            elbow = p(37, 76),
            hand = p(40, 89),
            knee = p(24, 23),
            foot = p(19, 6),
            otherElbow = p(31, 76),
            otherHand = p(31, 89),
            otherKnee = p(21, 23),
            otherFoot = p(16, 6),
        )
    bind(
        "handstand",
        scene(
            pike.copy(foot = p(16, 62), otherFoot = p(20, 64)),
            wallInverted,
            "Monter progressivement les pieds au mur en rapprochant les mains.",
            "Bras allongés, bassin au-dessus des épaules ; garder une sortie contrôlée.",
            "handwall",
            end = "Redescendre par petits pas, sans tomber sur la tête.",
        ),
    )
    bind(
        "hspu",
        scene(
            inverted,
            invertedLow,
            "Appui dos au mur maîtrisé ; tête au-dessus d’un support adapté.",
            "Descendre la tête devant la ligne des mains, sans impact ni charge brutale sur la nuque.",
            "rightwall|headpad",
        ),
    )
    bind(
        "wall_walk",
        story(
            "handwall",
            plank to "Planche, pieds proches du mur.",
            pike.copy(foot = p(16, 62), otherFoot = p(20, 64)) to
                "Monter les pieds et rapprocher les mains progressivement.",
            wallInverted to "Arrêter à une distance du mur qui reste contrôlée.",
            plank to "Revenir par petits pas de mains et de pieds jusqu’au sol.",
        ),
    )
    bind(
        "handstand_walk",
        scene(
            inverted,
            inverted.copy(hand = p(68, 87), elbow = p(64, 73), otherHand = p(65, 89)),
            "Équilibre déjà maîtrisé, sortie apprise et trajet dégagé.",
            "Transférer légèrement le poids et avancer une main, puis l’autre.",
            end = "Sortir par la technique apprise avant de perdre le contrôle.",
        ),
    )
    val climb =
        sideHang.copy(
            hand = p(51, 12),
            elbow = p(45, 26),
            otherHand = p(51, 26),
            otherElbow = p(62, 39),
            knee = p(65, 66),
            foot = p(53, 80),
            otherKnee = p(38, 68),
            otherFoot = p(48, 81),
        )
    bind(
        "rope_climb",
        story(
            "climbrope",
            climb to "Prises stables et verrouillage de corde entre les pieds, appris au sol.",
            climb.copy(
                hip = p(47, 50),
                head = p(48, 17),
                shoulder = p(49, 29),
                knee = p(54, 66),
                otherKnee = p(46, 66),
            ) to "Pousser avec les jambes avant de remonter les mains.",
            climb.copy(
                hand = p(51, 5),
                otherHand = p(51, 17),
                hip = p(47, 51),
                knee = p(65, 54),
                foot = p(53, 68),
                otherKnee = p(38, 56),
                otherFoot = p(48, 69),
            ) to "Remonter les genoux puis verrouiller les pieds à nouveau.",
            climb to "Descendre en contrôlant pieds et prises, sans glisser sur les mains.",
        ),
    )
    bind(
        "mountain_climber",
        scene(
            plank,
            plank.copy(otherKnee = p(59, 63), otherFoot = p(43, 82)),
            "Mains sous les épaules, tronc aligné.",
            "Ramener un genou devant sans tourner le bassin ; alterner.",
        ),
    )
    val bear =
        quad.copy(knee = p(36, 78), otherKnee = p(40, 79), foot = p(20, 89), otherFoot = p(26, 89))
    bind(
        "bear_crawl",
        scene(
            bear,
            bear.copy(
                hand = p(77, 89),
                elbow = p(71, 66),
                otherKnee = p(52, 73),
                otherFoot = p(43, 89),
            ),
            "Genoux légèrement décollés du sol, dos stable.",
            "Avancer une main et le pied opposé par petits pas.",
        ),
    )
    val boxLanding =
        squat.copy(
            head = p(66, 14),
            shoulder = p(61, 27),
            hip = p(48, 51),
            knee = p(75, 51),
            foot = p(65, 69),
            otherKnee = p(79, 53),
            otherFoot = p(72, 69),
            elbow = p(76, 27),
            hand = p(89, 27),
            otherElbow = p(80, 29),
            otherHand = p(92, 29),
        )
    bind(
        "box_jump",
        story(
            "jumpbox",
            stand.copy(foot = p(30, 89), otherFoot = p(37, 89)) to
                "Box stable et hauteur déjà maîtrisée.",
            jump to "Impulsion des jambes avec l’aide des bras.",
            boxLanding to "Réceptionner les deux pieds sur le plateau, genoux souples.",
            base.getValue("step_up").second to "Se redresser puis descendre en marchant.",
        ),
    )
    bind(
        "broad_jump",
        story(
            "floor",
            squat to "Préparer jambes et hanches, réception libre devant.",
            jump to "Se projeter vers l’avant avec l’aide des bras.",
            squat to "Réceptionner sur les deux pieds avec hanches et genoux fléchis.",
            stand to "Se stabiliser complètement avant le saut suivant.",
        ),
    )
    val ropePose =
        front.copy(
            elbow = p(34, 48),
            hand = p(27, 56),
            otherElbow = p(66, 48),
            otherHand = p(73, 56),
        )
    val ropeJump =
        ropePose.copy(
            head = p(50, 10),
            shoulder = p(50, 23),
            hip = p(50, 50),
            knee = p(43, 68),
            foot = p(40, 84),
            otherKnee = p(57, 68),
            otherFoot = p(60, 84),
        )
    bind(
        "single_under double_under",
        scene(
            ropePose,
            ropeJump,
            "Coudes près du corps ; rotation surtout par les poignets.",
            "Petit saut vertical et réception souple, sans replier les genoux devant.",
            "jumprope",
            "Vue de face",
        ),
    )
    drawings["double_under"] =
        drawings
            .getValue("double_under")
            .copy(
                backdrop = "doublejumprope",
                endText = "Deux passages de corde pendant un même saut ; le corps reste allongé.",
            )
    bind(
        "slam_ball",
        story(
                "ball",
                rackStand to "Ballon adapté à la frappe au sol, rebond connu.",
                overheadStand to "Monter le ballon sans creuser le dos.",
                hinge to "Lancer vers le sol devant les pieds en engageant les hanches.",
                deadStart to "Laisser le ballon se stabiliser puis le ramasser.",
            )
            .let {
                it.copy(
                    frames =
                        it.frames.mapIndexed { i, f ->
                            if (i == 2) f.copy(apparatus = "ballground") else f
                        }
                )
            },
    )
    bind(
        "skierg",
        story(
            "skierg",
            overheadStand to "Poignées hautes et pieds stables.",
            hinge.copy(hand = p(69, 62), otherHand = p(73, 65)) to
                "Engager le tronc et les hanches puis tirer.",
            hinge.copy(hand = p(41, 75), otherHand = p(45, 78)) to
                "Terminer mains près des cuisses et genoux souples.",
            overheadStand to "Redresser le corps et laisser remonter les poignées.",
        ),
    )
    // Extended complexes with additional key positions.
    val turkishFloor =
        supine.copy(
            elbow = p(28, 60),
            hand = p(28, 38),
            otherElbow = p(36, 88),
            otherHand = p(49, 88),
        )
    val turkishElbow =
        turkishFloor.copy(
            head = p(32, 47),
            shoulder = p(36, 60),
            elbow = p(36, 37),
            hand = p(36, 14),
            otherElbow = p(24, 86),
            otherHand = p(9, 88),
        )
    val turkishHand =
        turkishElbow.copy(
            head = p(47, 33),
            shoulder = p(49, 47),
            elbow = p(49, 26),
            hand = p(49, 5),
            otherElbow = p(31, 68),
            otherHand = p(19, 89),
        )
    val turkishBridge =
        turkishHand.copy(hip = p(57, 69), otherKnee = p(69, 83), otherFoot = p(50, 89))
    bind(
        "turkish",
        story(
            "single_db",
            turkishFloor to "Charge au-dessus de l’épaule, genou du même côté fléchi.",
            turkishElbow to "Passer sur le coude libre en maintenant la charge verticale.",
            turkishHand to "Passer en appui sur la main libre.",
            turkishBridge to
                "Lever le bassin et glisser la jambe libre dessous pour poser le genou.",
            overhead(base.getValue("hip_stretch").first) to
                "Redresser le tronc en demi-fente, charge stable.",
            overheadStand to "Se lever, puis inverser chaque étape jusqu’au sol.",
        ),
    )
    val ghdStraight =
        pose(p(14, 44), p(27, 46), p(51, 47), p(32, 58), p(48, 55), p(73, 47), p(94, 48))
    val ghdDown =
        ghdStraight.copy(
            head = p(30, 85),
            shoulder = p(39, 75),
            elbow = p(30, 64),
            hand = p(33, 49),
            otherElbow = p(34, 66),
            otherHand = p(37, 52),
        )
    bind(
        "ghd_hip",
        scene(
            ghdStraight,
            ghdDown,
            "Pieds verrouillés, hanches libres au bord du support.",
            "Plier aux hanches sans arrondir volontairement le dos ; revenir à l’alignement.",
            "ghd",
        ),
    )
    bind(
        "back_extension",
        scene(
            pose(p(20, 16), p(30, 27), p(51, 48), p(28, 41), p(42, 38), p(70, 68), p(85, 86)),
            pose(p(32, 84), p(40, 74), p(51, 48), p(29, 65), p(32, 51), p(70, 68), p(85, 86)),
            "Coussin sous le pli des hanches, pieds verrouillés au banc à 45°.",
            "Incliner depuis les hanches puis revenir à l’alignement, sans cambrer en haut.",
            "roman",
        ),
    )
    val ghdSit =
        ghdStraight.copy(
            head = p(53, 11),
            shoulder = p(51, 23),
            elbow = p(65, 35),
            hand = p(78, 43),
            otherElbow = p(69, 35),
            otherHand = p(82, 43),
        )
    bind(
        "ghd_situp",
        scene(
            ghdSit,
            ghdStraight,
            "Assis sur le GHD réglé, pieds verrouillés ; apprentissage accompagné.",
            "Reculer le buste dans l’amplitude apprise ; le dessin montre une amplitude limitée.",
            "ghd",
            end = "Revenir assis par l’action coordonnée des jambes et des hanches.",
        ),
    )
    bind(
        "burpee_box",
        story(
                "jumpbox",
                burpeeFloor to "Effectuer le passage au sol devant la box (box hors champ).",
                folded to "Revenir sur les pieds, mains hors de la trajectoire (box hors champ).",
                boxLanding to "Sauter sur la box et amortir avec les deux pieds.",
                stand to
                    "Descendre de l’autre côté avec contrôle (position debout recentrée dans le dessin).",
            )
            .let { sequence ->
                sequence.copy(
                    frames =
                        sequence.frames.mapIndexed { i, frame ->
                            if (i < 2) frame.copy(apparatus = "floor") else frame
                        }
                )
            },
    )
    val overBar =
        pose(
            p(72, 24),
            p(68, 36),
            p(54, 53),
            p(76, 43),
            p(85, 34),
            p(78, 50),
            p(84, 69),
            p(80, 46),
            p(89, 37),
            p(81, 53),
            p(88, 71),
        )
    bind(
        "burpee_bar",
        story(
                "groundbar",
                burpeeFloor to
                    "Burpee face à une barre immobilisée, située hors champ devant la tête.",
                folded to "Ramener les pieds et se préparer à franchir ; barre hors champ.",
                overBar to "Franchir la barre avec une marge suffisante.",
                stand to "Réceptionner souplement puis se retourner (position debout recentrée).",
            )
            .let { sequence ->
                sequence.copy(
                    frames =
                        sequence.frames.mapIndexed { i, frame ->
                            if (i < 2) frame.copy(apparatus = "floor") else frame
                        }
                )
            },
    )
    // Material wording and free-arm position follow each unilateral variant.
    for (id in
        listOf("db_clean", "db_hang_clean", "db_push_press", "db_push_jerk", "db_thruster")) {
        val d = drawings.getValue(id)
        drawings[id] =
            d.copy(
                frames =
                    d.sequence.map { f ->
                        f.copy(
                            text =
                                f.text
                                    .replace("la barre", "les haltères")
                                    .replace("Barre", "Haltères")
                                    .replace("barre", "haltères")
                                    .replace("haltères stabilisée", "haltères stabilisés")
                        )
                    }
            )
    }
    for (id in listOf("db_snatch", "kb_clean", "kb_snatch", "overhead_lunge", "turkish")) {
        if (id == "turkish") continue // free hand is essential to the floor transitions
        val d = drawings.getValue(id)
        val frames =
            d.sequence.map { f ->
                f.copy(
                    pose =
                        f.pose.copy(
                            otherElbow = f.pose.shoulder + Offset(.12f, .13f),
                            otherHand = f.pose.shoulder + Offset(.17f, .24f),
                        )
                )
            }
        drawings[id] = d.copy(frames = frames)
    }
    val pack = ContentPack.load()
    return pack.exercises
        .associate { exercise ->
            val d =
                if (exercise.illustration == "legacy") base.getValue(exercise.id)
                else drawings.getValue(exercise.illustration)
            exercise.id to d
        }
        .also { check(it.size == pack.exercises.size) }
}
