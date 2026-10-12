package com.programmesport.media

import com.programmesport.DoseReference
import com.programmesport.Exercise
import com.programmesport.GuideSource
import com.programmesport.LoadKind
import com.programmesport.Pack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MovementPattern
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId

/** D'où vient chaque champ de la fiche : rien n'y est sans origine. */
enum class FieldProvenance(val labelFr: String) {
    CATALOGUE("Fiche du catalogue"),
    ANATOMY_V2("Moteur anatomique"),
    PRESCRIPTION("Prescription du moteur"),
    PATTERN_GUIDE("Repère général pour ce type de mouvement"),
    POSE_CAPTION("Légende de la séquence de postures"),
}

data class InstructionText(val text: String, val provenance: FieldProvenance)

/** Mode de charge : la loi impose « poids du corps » explicite pour un exercice sans charge externe. */
enum class LoadMode(val labelFr: String) {
    BODYWEIGHT("Poids du corps"),
    EXTERNAL_LOAD("Charge externe"),
    MACHINE("Charge de la machine"),
    CARDIO_MACHINE("Ergomètre : intensité par l'effort"),
    BAND("Élastique"),
}

/**
 * Tempo prescrit, lu dans la notation à quatre temps (`3-1-1-0`, `3110` ou `31X0`) : freinage
 * (excentrique), pause en position étirée, poussée ou tirage (concentrique), pause en position
 * contractée. `X` = aussi vite que possible avec contrôle. Le moteur le prescrit ; la fiche
 * l'explique, sans jamais en inventer un.
 */
data class TempoSpec(val eccentricS: Int, val bottomPauseS: Int, val concentricS: Int?, val topPauseS: Int) {
    val explanationFr: String
        get() = listOf(
            "$eccentricS s de freinage (phase excentrique)",
            if (bottomPauseS == 0) "sans pause en position étirée" else "$bottomPauseS s de pause en position étirée",
            concentricS?.let { "$it s de poussée ou de tirage (phase concentrique)" } ?: "phase concentrique aussi rapide que possible, contrôlée",
            if (topPauseS == 0) "sans pause en position contractée" else "$topPauseS s de pause en position contractée",
        ).joinToString(", ").replaceFirstChar { it.uppercase() } + "."

    val notation: String get() = "$eccentricS-$bottomPauseS-${concentricS ?: "X"}-$topPauseS"

    companion object {
        private val DASHED = Regex("^\\s*(\\d{1,2})\\s*-\\s*(\\d{1,2})\\s*-\\s*(\\d{1,2}|[xX])\\s*-\\s*(\\d{1,2})\\s*$")
        private val COMPACT = Regex("^\\s*(\\d)(\\d)(\\d|[xX])(\\d)\\s*$")
        /** Écriture des séances : « 2 / 1 / 2 » (pause en haut absente = 0) ou « 2 / 1 / 2 / 1 » (WC-PEDAGOGY-C02). */
        private val SLASHED = Regex("^\\s*(\\d{1,2})\\s*/\\s*(\\d{1,2})\\s*/\\s*(\\d{1,2}|[xX])\\s*(?:/\\s*(\\d{1,2})\\s*)?$")

        fun parse(text: String?): TempoSpec? {
            if (text == null) return null
            SLASHED.matchEntire(text)?.let { m ->
                val (e, b, c) = m.destructured
                return TempoSpec(e.toInt(), b.toInt(), c.toIntOrNull(), m.groupValues[4].ifEmpty { "0" }.toInt())
            }
            val m = DASHED.matchEntire(text) ?: COMPACT.matchEntire(text) ?: return null
            val (e, b, c, t) = m.destructured
            return TempoSpec(e.toInt(), b.toInt(), c.toIntOrNull(), t.toInt())
        }
    }
}

data class MuscleLine(val structure: StructureId, val labelFr: String, val role: MuscleRole)

data class SimilarExercise(val exerciseId: String, val nameFr: String, val sharedPrimaryFr: List<String>)

data class ExerciseInstructionSheet(
    val exerciseId: String,
    val titleFr: String,
    val loadMode: LoadMode,
    /** « Poids du corps », ou la charge prescrite (libellé de Work, `Load.label()`). */
    val loadLabelFr: String,
    val equipmentFr: List<String>,
    val pattern: MovementPattern?,
    val startPosture: InstructionText?,
    val movement: InstructionText?,
    val endPosture: InstructionText?,
    val trajectory: InstructionText?,
    val amplitude: InstructionText?,
    val steps: List<InstructionText>,
    val breathing: InstructionText?,
    val tempo: TempoSpec?,
    val vigilance: List<InstructionText>,
    val safety: InstructionText?,
    val commonErrors: List<InstructionText>,
    val easier: InstructionText?,
    val progression: InstructionText?,
    val counting: InstructionText?,
    val muscles: List<MuscleLine>,
    val jointsFr: List<String>,
    val similar: List<SimilarExercise>,
    val media: MediaResolution?,
    val sources: List<GuideSource>,
) {
    /** Champs absents : à montrer comme absents (ou masquer), jamais à combler. */
    fun missingFields(): List<String> = buildList {
        if (startPosture == null) add("posture de départ")
        if (movement == null) add("mouvement")
        if (endPosture == null) add("posture d'arrivée")
        if (breathing == null) add("respiration")
        if (tempo == null) add("tempo (non prescrit)")
        if (commonErrors.isEmpty()) add("erreurs fréquentes")
        if (muscles.isEmpty()) add("muscles")
    }
}

/**
 * Assemble une fiche depuis l'exercice du catalogue, son matériel, ANATOMY-V2, le catalogue média
 * et, si elle existe, la prescription du moteur. Lecture seule, sans état, thread-safe.
 */
class InstructionBuilder(private val pack: Pack, private val anatomy: AnatomyV2, private val media: MediaCatalog?) {
    private val equipment = pack.equipment.associateBy { it.id }

    data class PoseCaptions(val start: String?, val end: String?)

    fun build(
        exercise: Exercise,
        prescription: DoseReference? = null,
        poseCaptions: PoseCaptions? = null,
        mediaRequest: MediaRequest? = null,
    ): ExerciseInstructionSheet {
        val t = exercise.technique
        val ea = anatomy.exercises[exercise.id]
        fun cat(text: String?) = text?.trim()?.takeIf { it.isNotEmpty() }?.let { InstructionText(it, FieldProvenance.CATALOGUE) }
        val mode = loadMode(exercise)
        val loadLabel = prescription?.load?.takeIf { it.valid() }?.label()?.replaceFirstChar { it.uppercase() }
            ?: if (mode == LoadMode.BODYWEIGHT) "Poids du corps" else "${mode.labelFr} : fixée par la prescription"
        val guide = ea?.pattern?.let { PatternGuides[it] }
        return ExerciseInstructionSheet(
            exerciseId = exercise.id,
            titleFr = exercise.fr,
            loadMode = mode,
            loadLabelFr = loadLabel,
            equipmentFr = exercise.equipment.map { equipment[it]?.name ?: it },
            pattern = ea?.pattern,
            startPosture = cat(t.setup) ?: poseCaptions?.start?.let { InstructionText(it, FieldProvenance.POSE_CAPTION) },
            movement = cat(t.execution),
            endPosture = poseCaptions?.end?.let { InstructionText(it, FieldProvenance.POSE_CAPTION) },
            trajectory = guide?.let { InstructionText(it.first, FieldProvenance.PATTERN_GUIDE) },
            amplitude = guide?.let { InstructionText(it.second, FieldProvenance.PATTERN_GUIDE) },
            steps = t.steps.mapNotNull { cat(it) },
            breathing = cat(t.breathing),
            tempo = TempoSpec.parse(prescription?.tempo),
            vigilance = t.checks.mapNotNull { cat(it) },
            safety = cat(t.safety),
            commonErrors = sentences(t.errors).map { InstructionText(it, FieldProvenance.CATALOGUE) },
            easier = cat(t.easier),
            progression = cat(t.progression),
            counting = cat(t.counting),
            muscles = ea?.muscles?.entries?.sortedBy { it.value }?.map { (id, role) ->
                val s = anatomy.taxonomy[id]
                MuscleLine(id, s.commonFr ?: s.labelFr, role)
            }.orEmpty(),
            jointsFr = ea?.joints?.map { anatomy.taxonomy[it].labelFr }.orEmpty(),
            similar = SimilarExercises.find(anatomy, pack, exercise.id),
            media = mediaRequest?.let { media?.resolve(it, exercise.fr) },
            sources = t.sources,
        )
    }

    fun loadMode(exercise: Exercise): LoadMode {
        val kinds = exercise.equipment.mapNotNull { equipment[it]?.kind }
        return when {
            exercise.equipment.any { it in CARDIO_MACHINES } -> LoadMode.CARDIO_MACHINE
            LoadKind.MACHINE in kinds -> LoadMode.MACHINE
            kinds.any { it in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.ADDED_UNKNOWN_TARE, LoadKind.BODYWEIGHT_PLUS) } -> LoadMode.EXTERNAL_LOAD
            LoadKind.BAND in kinds -> LoadMode.BAND
            else -> LoadMode.BODYWEIGHT
        }
    }

    private fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?;])\\s+")).map { it.trim().trimEnd(';').trim() }.filter { it.length > 3 }

    private companion object {
        val CARDIO_MACHINES = setOf("bike", "rower", "skierg", "airbike")
    }
}

/** Exercices proches pour la navigation : même schéma moteur, muscles principaux en commun. */
object SimilarExercises {
    fun find(anatomy: AnatomyV2, pack: Pack, exerciseId: String, limit: Int = 5): List<SimilarExercise> {
        val me = anatomy.exercises[exerciseId] ?: return emptyList()
        fun primaries(id: String) = anatomy.exercises[id]?.withRole(MuscleRole.PRIMARY)?.flatMap { anatomy.exercises.related(it) }?.toSet().orEmpty()
        val mine = primaries(exerciseId)
        return pack.exercises.asSequence()
            .filter { it.id != exerciseId && anatomy.exercises[it.id]?.pattern == me.pattern }
            .map { ex ->
                val theirs = primaries(ex.id)
                val shared = mine intersect theirs
                Triple(ex, shared, if (mine.isEmpty() || theirs.isEmpty()) 0.0 else shared.size.toDouble() / (mine union theirs).size)
            }
            .filter { it.third >= 0.34 }
            .sortedWith(compareByDescending<Triple<Exercise, Set<StructureId>, Double>> { it.third }.thenBy { it.first.id })
            .take(limit)
            .map { (ex, shared, _) ->
                SimilarExercise(ex.id, ex.fr, shared.filter { anatomy.taxonomy[it].group == null }.map { anatomy.taxonomy[it].let { s -> s.commonFr ?: s.labelFr } }.sorted())
            }
            .toList()
    }
}

/**
 * Repères GÉNÉRAUX par schéma moteur (information pédagogique, loi XI-8) : trajectoire, puis
 * amplitude. Ils ne remplacent pas la fiche de l'exercice et sont toujours étiquetés comme tels.
 */
object PatternGuides {
    private val guides: Map<MovementPattern, Pair<String, String>> = mapOf(
        MovementPattern.SQUAT to ("Le bassin descend entre les talons en reculant légèrement ; les genoux suivent l'axe des pieds ; l'inclinaison du buste reste constante." to
            "Aussi bas que possible en gardant le dos neutre et les talons au sol ; s'arrêter avant que le bassin ne bascule."),
        MovementPattern.HINGE to ("Les hanches reculent et le buste s'incline dos plat ; la charge reste près des jambes et se déplace à la verticale du milieu du pied." to
            "Jusqu'à une tension nette à l'arrière des cuisses, sans arrondir le bas du dos."),
        MovementPattern.LUNGE to ("Le bassin descend à la verticale ; le genou avant reste dans l'axe du pied, le genou arrière se dirige vers le sol." to
            "Jusqu'à frôler le sol avec le genou arrière si c'est indolore, puis remonter en poussant dans le pied avant."),
        MovementPattern.STEP_UP to ("La poussée vient du pied posé sur la marche ; le bassin monte à la verticale, sans rotation." to
            "Extension complète de la hanche et du genou en haut, descente contrôlée."),
        MovementPattern.HIP_EXTENSION to ("Le bassin décrit un arc autour des appuis ; la fin du mouvement vient des fessiers, pas d'une cambrure." to
            "Jusqu'à l'alignement des épaules, des hanches et des genoux."),
        MovementPattern.HIP_ABDUCTION to ("La cuisse s'écarte de l'axe du corps, le bassin reste stable." to "Jusqu'à sentir nettement le côté de la hanche, sans incliner le tronc."),
        MovementPattern.HIP_ADDUCTION to ("La cuisse revient vers l'axe du corps." to "De l'écartement confortable jusqu'au rapprochement des appuis."),
        MovementPattern.KNEE_FLEXION to ("Le talon se rapproche des fessiers en arc autour du genou ; la cuisse reste immobile." to
            "Flexion complète si elle est indolore, retour lent jusqu'à une extension presque complète."),
        MovementPattern.KNEE_EXTENSION to ("La jambe se tend en arc autour du genou ; la cuisse reste plaquée." to "Jusqu'à l'extension complète, sans verrouillage brutal."),
        MovementPattern.CALF_RAISE to ("Le talon monte à la verticale ; le poids reste sur l'avant du pied, chevilles alignées." to "De l'étirement du mollet jusqu'à la pointe des pieds."),
        MovementPattern.HORIZONTAL_PUSH to ("Les mains ou la charge s'éloignent perpendiculairement au tronc ; coudes à environ 45° du corps." to
            "Descente jusqu'à frôler la poitrine ou le support, omoplates toujours en appui."),
        MovementPattern.VERTICAL_PUSH to ("La charge monte à la verticale au-dessus des épaules ; la tête s'efface puis revient sous la charge." to
            "Jusqu'aux bras tendus au-dessus de la tête, sans cambrer le bas du dos."),
        MovementPattern.HORIZONTAL_PULL to ("Les coudes reculent le long du corps ; les omoplates se rapprochent en fin de mouvement." to
            "Bras tendus au départ, coudes en arrière du tronc à l'arrivée."),
        MovementPattern.VERTICAL_PULL to ("Les coudes descendent vers les hanches ; la poitrine monte vers la barre ou la barre descend vers le haut de la poitrine." to
            "Bras tendus au départ, épaules engagées ; arrivée menton au-dessus de la barre ou barre en haut de la poitrine."),
        MovementPattern.ELBOW_FLEXION to ("L'avant-bras décrit un arc autour du coude ; le coude reste immobile près du corps." to "Du bras presque tendu à la contraction complète."),
        MovementPattern.ELBOW_EXTENSION to ("L'avant-bras décrit un arc autour du coude ; le bras reste fixe." to "Jusqu'à l'extension complète, sans claquer le coude."),
        MovementPattern.SHOULDER_ISOLATION to ("Le bras décrit un arc autour de l'épaule, coude légèrement fléchi et figé." to "Environ jusqu'à la hauteur des épaules, sans les hausser."),
        MovementPattern.CHEST_ISOLATION to ("Les bras se referment en arc devant la poitrine, coudes légèrement fléchis." to
            "Ouverture jusqu'à un étirement confortable des pectoraux, fermeture devant le sternum."),
        MovementPattern.GRIP to ("Seuls le poignet ou les doigts bougent ; l'avant-bras reste en appui." to "Amplitude complète du poignet, sans douleur."),
        MovementPattern.CARRY to ("Marche normale, tronc vertical, charges immobiles." to "Distance ou durée prescrite, épaules basses."),
        MovementPattern.CORE_ANTI_EXTENSION to ("Le tronc ne bouge pas : le bas du dos ne se creuse pas pendant que la position est tenue ou que les membres bougent." to
            "Position tenue ; raccourcir le bras de levier dès que le dos se creuse."),
        MovementPattern.CORE_ANTI_ROTATION to ("Le tronc résiste à la rotation : bassin et épaules restent face à l'avant." to "Position tenue ou bras qui avancent sans que le tronc tourne."),
        MovementPattern.CORE_ANTI_LATERAL_FLEXION to ("Le tronc reste droit malgré l'appui ou la charge d'un seul côté." to "Position tenue ou marche, sans inclinaison latérale."),
        MovementPattern.CORE_FLEXION to ("Le tronc ou le bassin s'enroule progressivement." to "Enroulement contrôlé, retour lent."),
        MovementPattern.CORE_EXTENSION to ("Le tronc se redresse, colonne neutre." to "Jusqu'à l'alignement du tronc et des jambes, sans hyperextension."),
        MovementPattern.ROTATION to ("La rotation vient ensemble du tronc et des hanches ; les bras restent longs." to "Diagonale complète et contrôlée."),
        MovementPattern.OLYMPIC_LIFT to ("La barre reste près du corps et monte à la verticale ; extension rapide des hanches, puis réception sous la charge." to
            "Du départ prévu jusqu'à la réception, suivie d'une stabilisation complète."),
        MovementPattern.THROW to ("La poussée part des jambes et se transmet au lancer, vers la cible." to "Extension complète du corps au lâcher."),
        MovementPattern.JUMP to ("Flexion rapide puis extension des hanches, des genoux et des chevilles ; réception souple, genoux dans l'axe." to
            "Réception amortie, sans que les genoux rentrent."),
        MovementPattern.GYMNASTICS to ("Le corps se déplace autour de la barre ou des appuis, gainé en permanence." to
            "Selon la progression ; ne jamais forcer une position d'épaule douloureuse."),
        MovementPattern.FULL_BODY to ("Plusieurs mouvements s'enchaînent ; chaque phase garde sa propre technique." to "Chaque phase complète avant la suivante."),
        MovementPattern.LOCOMOTION to ("Foulée naturelle, appui sous le centre de gravité, buste légèrement en avant." to "Allure ou durée prescrite."),
        MovementPattern.CYCLICAL_CARDIO to ("Mouvement continu et régulier ; la poussée vient des jambes puis du haut du corps." to "Cycle complet à chaque répétition."),
        MovementPattern.MOBILITY to ("Mouvement lent et contrôlé, dans une amplitude indolore." to "Progressive, jamais forcée."),
        MovementPattern.BREATHING to ("Inspiration par le nez qui gonfle le ventre, expiration lente." to "Rythme lent et confortable."),
    )

    operator fun get(pattern: MovementPattern): Pair<String, String>? = guides[pattern]

    val covered: Set<MovementPattern> get() = guides.keys
}
