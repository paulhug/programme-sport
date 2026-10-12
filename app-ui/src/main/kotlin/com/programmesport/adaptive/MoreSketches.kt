package com.programmesport.adaptive

// Original key poses. Equipment and view are explicit; no generic drawing is assigned to machines.
internal fun additionalSketches(base: Map<String, ExerciseSketch>): Map<String, ExerciseSketch> {
    val hang =
        pose(
            p(50, 31),
            p(50, 43),
            p(50, 65),
            p(30, 27),
            p(22, 10),
            p(44, 77),
            p(44, 89),
            p(70, 27),
            p(78, 10),
            p(56, 77),
            p(56, 89),
        )
    val active =
        hang.copy(
            head = p(50, 27),
            hip = p(50, 61),
            knee = p(44, 73),
            foot = p(44, 85),
            otherKnee = p(56, 73),
            otherFoot = p(56, 85),
        )
    val quad =
        pose(
            p(76, 41),
            p(65, 48),
            p(36, 47),
            p(65, 66),
            p(65, 88),
            p(36, 87),
            p(12, 88),
            p(69, 64),
            p(71, 87),
            p(40, 86),
            p(18, 86),
        )
    val lunge =
        pose(
            p(51, 23),
            p(51, 35),
            p(51, 59),
            p(48, 49),
            p(51, 61),
            p(75, 62),
            p(77, 88),
            p(59, 48),
            p(62, 61),
            p(41, 82),
            p(20, 88),
        )
    val hinge =
        pose(
            p(74, 32),
            p(63, 40),
            p(35, 55),
            p(59, 58),
            p(55, 77),
            p(45, 71),
            p(47, 89),
            p(63, 59),
            p(60, 78),
            p(52, 72),
            p(55, 89),
        )
    val benchBottom =
        pose(p(15, 64), p(28, 66), p(52, 67), p(36, 78), p(40, 59), p(69, 70), p(78, 89))
    val benchTop =
        benchBottom.copy(
            elbow = p(31, 46),
            hand = p(33, 25),
            otherElbow = p(35, 46),
            otherHand = p(37, 25),
        )
    return mapOf(
        "dead_hang" to
            ExerciseSketch(
                hang,
                hang,
                "Installer la prise. Bras allongés, pieds hors du sol si la suspension est confortable.",
                "Maintenir sans élan ni traction active. Même prise, respiration régulière.",
                "pullbar",
                "Vue de face · maintien immobile",
                "Reposer les pieds sur le support de sortie avant de relâcher la prise.",
            ),
        "scap_pull" to
            ExerciseSketch(
                hang,
                active,
                "Mains fixes sur la barre. Suspension confortable, bras allongés.",
                "Éloigner les épaules des oreilles : le corps remonte très peu, coudes toujours allongés.",
                "scap",
                "Vue de dos · activation des omoplates",
                "Relâcher lentement l’activation. Les mains restent fixes et les coudes ne se plient pas.",
            ),
        "pullup" to
            ExerciseSketch(
                hang,
                // Refit the top pose to the filled athlete's short neck: chin at the
                // fixed bar (y=10), with the torso/legs lifted together and hands fixed.
                pose(
                    p(50, 6),
                    p(50, 14),
                    p(50, 39),
                    p(26, 35),
                    p(22, 10),
                    p(44, 54),
                    p(44, 70),
                    p(74, 35),
                    p(78, 10),
                    p(56, 54),
                    p(56, 70),
                ),
                "Prise pronation, accès stable, bras allongés sans douleur.",
                "Tirer les coudes vers le bas ; menton à hauteur de barre sans tendre le cou.",
                "pullbar",
                "Vue de face",
                "Redescendre avec contrôle sans chute en bas de la suspension.",
            ),
        "run" to
            ExerciseSketch(
                base
                    .getValue("walk")
                    .first
                    .copy(elbow = p(62, 41), hand = p(72, 35), foot = p(30, 83)),
                base
                    .getValue("walk")
                    .second
                    .copy(elbow = p(39, 40), hand = p(30, 34), foot = p(62, 85)),
                "Appuis naturels, buste stable, mains relâchées.",
                "Alterner les appuis sans chercher une longueur de foulée imposée.",
                cue = "Recommencer à allure facile, sans exagérer les mouvements du schéma.",
            ),
        "bench" to
            ExerciseSketch(
                benchTop,
                benchBottom,
                "Pieds au sol, bassin posé, barre au-dessus de la poitrine.",
                "Descendre vers le bas de la poitrine sans rebond ; les avant-bras portent la barre.",
                "bench",
                cue =
                    "Repousser la barre avec contrôle. Régler les sécurités ou demander un pareur avant de commencer.",
            ),
        "low_row" to
            ExerciseSketch(
                pose(p(43, 26), p(42, 38), p(42, 70), p(58, 44), p(76, 49), p(61, 75), p(80, 87)),
                pose(p(43, 26), p(42, 38), p(42, 70), p(28, 53), p(45, 54), p(61, 75), p(80, 87)),
                "Assis, appuis stables, bras allongés vers la poulie.",
                "Tirer la poignée vers le bas des côtes ; le buste ne se balance pas.",
                "row",
            ),
        "farmer" to
            ExerciseSketch(
                base
                    .getValue("walk")
                    .first
                    .copy(
                        elbow = p(49, 42),
                        hand = p(49, 62),
                        otherElbow = p(53, 42),
                        otherHand = p(53, 62),
                    ),
                base
                    .getValue("walk")
                    .second
                    .copy(
                        elbow = p(49, 42),
                        hand = p(49, 62),
                        otherElbow = p(53, 42),
                        otherHand = p(53, 62),
                    ),
                "Une charge par main, bras allongés, espace dégagé.",
                "Petits pas réguliers ; garder le buste droit et la prise contrôlée.",
                "farmer",
            ),
        "pallof" to
            ExerciseSketch(
                standing.copy(
                    elbow = p(40, 43),
                    hand = p(50, 39),
                    otherElbow = p(44, 43),
                    otherHand = p(52, 39),
                ),
                standing.copy(
                    elbow = p(65, 35),
                    hand = p(81, 35),
                    otherElbow = p(66, 37),
                    otherHand = p(83, 37),
                ),
                "Poulie sur le côté du corps ; mains au sternum.",
                "Tendre les bras devant sans tourner le bassin ni les épaules.",
                "pallof",
                "Vue oblique · la poulie tire latéralement",
            ),
        "bird_dog" to
            ExerciseSketch(
                quad,
                quad.copy(
                    otherElbow = p(80, 46),
                    otherHand = p(94, 45),
                    knee = p(22, 47),
                    foot = p(5, 47),
                ),
                "Mains sous les épaules, genoux sous les hanches.",
                "Allonger un bras et la jambe opposée. Le bassin reste face au sol.",
            ),
        "hip_hinge" to
            ExerciseSketch(
                standing,
                hinge,
                "Genoux souples, poids réparti sur les pieds.",
                "Reculer les hanches ; le dos garde sa forme, le buste s’incline.",
            ),
        "reverse_lunge" to
            ExerciseSketch(
                standing,
                lunge,
                "Debout, garder la largeur du bassin entre les appuis.",
                "Reculer un pied, puis descendre entre les appuis sans pencher le bassin.",
            ),
        "split_squat" to
            ExerciseSketch(
                lunge.copy(
                    head = p(51, 12),
                    shoulder = p(51, 24),
                    hip = p(51, 48),
                    knee = p(73, 67),
                    otherKnee = p(33, 72),
                ),
                lunge,
                "Position de fente, pieds fixes et séparés en largeur.",
                "Fléchir les deux genoux ; garder tout le pied avant en appui.",
            ),
        "front_plank" to
            ExerciseSketch(
                pose(p(79, 47), p(69, 55), p(47, 72), p(68, 89), p(87, 89), p(26, 87), p(10, 88)),
                pose(p(79, 42), p(69, 50), p(46, 65), p(68, 89), p(87, 89), p(27, 77), p(10, 89)),
                "Avant-bras posés, coudes sous les épaules ; genoux au sol pour s’installer.",
                "Tendre les jambes et aligner tête, tronc et bassin sans creuser le dos.",
                cue = "Maintenir en respirant, puis reposer les genoux doucement.",
            ),
        "knee_pushup" to
            ExerciseSketch(
                pose(p(77, 42), p(66, 51), p(46, 67), p(66, 69), p(66, 89), p(22, 89), p(9, 77)),
                pose(p(80, 66), p(68, 73), p(46, 81), p(57, 81), p(66, 89), p(22, 89), p(9, 77)),
                "Genoux, bassin et tête alignés ; mains en appui stable.",
                "Descendre ce segment du corps d’un bloc en pliant les coudes.",
            ),
        "incline_pushup" to
            ExerciseSketch(
                pose(p(68, 14), p(60, 25), p(42, 55), p(67, 37), p(75, 47), p(26, 72), p(12, 89)),
                pose(p(78, 32), p(69, 41), p(42, 64), p(63, 51), p(75, 47), p(26, 77), p(12, 89)),
                "Mains sur un banc stable, corps aligné jusqu’aux talons.",
                "Approcher la poitrine du bord puis repousser avec les mêmes appuis.",
                "incline",
            ),
        "scap_pushup" to
            ExerciseSketch(
                quad.copy(shoulder = p(65, 51)),
                quad.copy(shoulder = p(65, 46)),
                "À quatre pattes, coudes allongés. Laisser le thorax descendre très peu.",
                "Repousser le sol en écartant les omoplates, sans plier les coudes.",
            ),
        "wrist_rocks" to
            ExerciseSketch(
                quad,
                quad.copy(
                    head = p(81, 42),
                    shoulder = p(70, 49),
                    hip = p(42, 47),
                    elbow = p(68, 68),
                ),
                "Mains à plat, charge partagée avec les genoux.",
                "Avancer doucement les épaules au-dessus des poignets puis reculer.",
            ),
        "double_calf" to
            ExerciseSketch(
                standing,
                standing.copy(
                    head = p(49, 9),
                    shoulder = p(49, 22),
                    hip = p(49, 49),
                    knee = p(47, 66),
                    foot = p(47, 83),
                    otherKnee = p(56, 67),
                    otherFoot = p(59, 83),
                ),
                "Deux pieds en appui, main sur un support pour l’équilibre.",
                "Lever les talons sans rouler sur le bord des pieds.",
                "calf",
            ),
        "db_rdl" to
            ExerciseSketch(
                standing.copy(hand = p(48, 65), otherHand = p(56, 65)),
                hinge,
                "Debout, charges près des cuisses, genoux souples.",
                "Charnière de hanche : les charges restent près des jambes, sans chercher le sol.",
                "farmer",
            ),
        "deadlift" to
            ExerciseSketch(
                hinge.copy(hip = p(38, 65), hand = p(53, 82), elbow = p(58, 65), knee = p(55, 76)),
                standing.copy(hand = p(48, 65), otherElbow = p(54, 46), otherHand = p(55, 65)),
                "Barre près des tibias, dos stable, bras allongés.",
                "Pousser le sol puis finir debout ; la barre reste près des jambes.",
                "barbell",
            ),
        "goblet_squat" to
            ExerciseSketch(
                standing.copy(
                    elbow = p(40, 45),
                    hand = p(51, 36),
                    otherElbow = p(44, 45),
                    otherHand = p(53, 36),
                ),
                base
                    .getValue("squat")
                    .second
                    .copy(
                        elbow = p(44, 56),
                        hand = p(56, 45),
                        otherElbow = p(48, 56),
                        otherHand = p(58, 45),
                    ),
                "Charge tenue à deux mains contre la poitrine.",
                "Descendre avec les pieds à plat et la charge proche du corps.",
                "goblet",
            ),
        "single_bridge" to
            ExerciseSketch(
                base.getValue("bridge").first.copy(otherKnee = p(51, 55), otherFoot = p(70, 50)),
                base.getValue("bridge").second.copy(otherKnee = p(51, 40), otherFoot = p(69, 35)),
                "Un pied au sol ; autre jambe repliée.",
                "Monter le bassin sans le laisser tourner ou creuser le dos.",
            ),
        "biceps_curl" to
            ExerciseSketch(
                standing,
                standing.copy(
                    elbow = p(48, 43),
                    hand = p(58, 29),
                    otherElbow = p(54, 43),
                    otherHand = p(64, 29),
                ),
                "Coudes près du buste et poignets droits.",
                "Fléchir les coudes sans élan du buste.",
                "farmer",
            ),
        "knee_march" to
            ExerciseSketch(
                standing,
                standing.copy(otherKnee = p(75, 55), otherFoot = p(75, 77)),
                "Deux pieds sous le bassin, regard devant.",
                "Monter un genou sans pencher le dos, reposer puis alterner.",
            ),
        "step_up" to
            ExerciseSketch(
                lunge.copy(
                    knee = p(68, 50),
                    foot = p(68, 66),
                    otherKnee = p(35, 74),
                    otherFoot = p(30, 90),
                ),
                pose(
                    p(69, 5),
                    p(69, 17),
                    p(69, 37),
                    p(61, 31),
                    p(60, 44),
                    p(69, 51),
                    p(69, 66),
                    p(75, 31),
                    p(75, 44),
                    p(54, 48),
                    p(50, 68),
                ),
                "Tout un pied sur une marche basse et stable.",
                "Pousser dans ce pied pour monter ; redescendre doucement.",
                "step",
            ),
    )
}
