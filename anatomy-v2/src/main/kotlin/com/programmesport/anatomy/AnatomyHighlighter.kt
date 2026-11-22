package com.programmesport.anatomy

/**
 * Rôles de surbrillance. Les couleurs appartiennent au design system de Work ; chaque rôle a un
 * libellé pour que l'information ne passe jamais par la seule couleur (légende, lecteur d'écran).
 * L'ordre de l'énumération est l'ordre de priorité quand une forme reçoit plusieurs rôles.
 */
enum class HighlightRole(val labelFr: String) {
    SELECTED("Zone choisie"),
    SYMPTOM_ACTIVE("Symptôme en cours"),
    PRIMARY("Muscle principal"),
    SECONDARY("Muscle secondaire"),
    STABILIZER("Stabilisateur"),
    JOINT("Articulation mobilisée"),
    SYMPTOM_HISTORY("Symptôme passé"),
    LOAD("Charge récente estimée"),
}

data class Highlight(
    val structure: StructureId,
    /** Côtés concernés ; vide = tous les côtés dessinés. */
    val sides: Set<BodySide> = emptySet(),
    val role: HighlightRole,
    /** 0–1 : opacité ou saturation proposée au rendu. */
    val intensity: Float = 1f,
) {
    init {
        require(intensity in 0f..1f)
    }
}

/**
 * Ce qu'il faut peindre sur une forme. `via` est renseigné quand la forme représente une structure
 * qu'elle recouvre (muscle profond, articulation) : le rendu peut alors la hachurer plutôt que la
 * remplir, pour ne pas laisser croire que la structure dessinée est celle qui est concernée.
 */
data class ShapePaint(val shapeId: String, val role: HighlightRole, val intensity: Float, val via: StructureId?)

class AnatomyHighlighter(private val taxonomy: AnatomyTaxonomy, private val geometry: AnatomyGeometry) {
    // Only immutable atlas geometry is indexed, never journal readings or highlight choices.
    // A region selection must not scan both figures once for every highlighted structure.
    private val indexes = geometry.figures.mapValues { (_, figure) -> lazy { ShapeIndex(figure) } }

    private inner class ShapeIndex(figure: BodyFigure) {
        val direct = figure.shapes.groupBy { it.site.structure }
        val fine = figure.shapes.groupBy { taxonomy.fineRegionOf(it.site.structure) }
        val broad = figure.shapes.groupBy { taxonomy.broadRegionOf(it.site.structure) }
    }

    fun paint(view: BodyView, highlights: List<Highlight>): List<ShapePaint> {
        val figure = geometry[view]
        val best = linkedMapOf<String, ShapePaint>()
        highlights.forEach { h ->
            val (shapes, via) = shapesFor(figure, h.structure)
            shapes.filter { h.sides.isEmpty() || it.site.side in h.sides || it.site.side == BodySide.MIDLINE }.forEach { shape ->
                val candidate = ShapePaint(shape.id, h.role, h.intensity, via)
                val current = best[shape.id]
                if (current == null || h.role < current.role || (h.role == current.role && h.intensity > current.intensity)) best[shape.id] = candidate
            }
        }
        return best.values.toList()
    }

    /**
     * Formes qui représentent une structure dans une vue : les siennes ; sinon celles de ses parties
     * (un groupe) ; sinon, pour une structure profonde ou une articulation, celles de sa région.
     */
    fun shapesFor(figure: BodyFigure, structure: StructureId): Pair<List<AnatomyShape>, StructureId?> {
        // Public callers can supply another immutable figure: never reuse an index by view alone.
        val index = if (geometry.figures[figure.view] === figure) indexes.getValue(figure.view).value else ShapeIndex(figure)
        index.direct[structure]?.let { return it to null }
        val parts = taxonomy.parts(structure).flatMap { index.direct[it.id].orEmpty() }
        if (parts.isNotEmpty()) return parts to null
        val s = taxonomy[structure]
        val region = if (s.kind == StructureKind.REGION) s.id else s.region
        val regionShapes = index.fine[region].orEmpty()
        if (regionShapes.isNotEmpty()) return regionShapes to structure.takeIf { s.kind != StructureKind.REGION }
        // Région large : toutes ses sous-régions.
        val broad = index.broad[taxonomy.broadRegionOf(region)].orEmpty()
        return broad to structure.takeIf { s.kind != StructureKind.REGION }
    }

    fun forExercise(anatomy: ExerciseAnatomy, includeJoints: Boolean = false): List<Highlight> =
        anatomy.muscles.map { (id, role) ->
            Highlight(id, role = when (role) {
                MuscleRole.PRIMARY -> HighlightRole.PRIMARY
                MuscleRole.SECONDARY -> HighlightRole.SECONDARY
                MuscleRole.STABILIZER -> HighlightRole.STABILIZER
            }, intensity = when (role) { MuscleRole.PRIMARY -> 1f; MuscleRole.SECONDARY -> 0.7f; MuscleRole.STABILIZER -> 0.45f })
        } + if (includeJoints) anatomy.joints.map { Highlight(it, role = HighlightRole.JOINT, intensity = 0.6f) } else emptyList()

    fun forSelection(selection: AnatomySelection, role: HighlightRole = HighlightRole.SELECTED): List<Highlight> =
        selection.sites.map { Highlight(it.structure, if (it.side == BodySide.MIDLINE) emptySet() else setOf(it.side), role) }

    /**
     * Pont avec `AnatomicalLoad` de Work (scores 0–3 par zone legacy) : une zone legacy éclaire sa
     * région V2. C'est un indice logiciel, jamais une mesure ; le libellé du rôle le dit.
     */
    fun forLegacyLoad(scores: Map<String, Double>): List<Highlight> =
        scores.mapNotNull { (zone, score) ->
            LEGACY_LOAD_REGION[zone]?.let { Highlight(StructureId.region(it), role = HighlightRole.LOAD, intensity = (score / 3.0).coerceIn(0.0, 1.0).toFloat()) }
        }

    private companion object {
        val LEGACY_LOAD_REGION = mapOf(
            "epaule" to "shoulder", "coude" to "elbow", "poignet" to "wrist_hand", "dos" to "lower_back", "hanche" to "hip",
            "genou" to "knee", "cheville" to "ankle_foot",
        )
    }
}
