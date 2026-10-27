package com.programmesport

/**
 * Portrait d'un itinéraire sans score unique.
 * Chaque écart est une dimension sourcée, ou un refus.
 * Une estimation géographique n'est pas un diagnostic de fatigue.
 */
object AtlasCharacter {
    data class Bin(val label: String, val fromPercent: Double, val toPercent: Double, val distanceM: Double)

    data class ConstraintNote(val segmentId: String?, val textFr: String, val cause: GeoCause?)

    data class Portrait(
        val routeKey: String,
        val distanceM: Double,
        val ascentM: Double?,
        val descentM: Double?,
        val bins: List<Bin>,
        val unknownGradeM: Double,
        val surfaces: List<String>,
        val constraints: List<ConstraintNote>,
        val causes: List<GeoCause>,
    )

    data class Answer(val known: Boolean, val yes: Boolean?, val becauseFr: String)

    data class Dimension(val nameFr: String, val left: String, val right: String, val comparable: Boolean)

    data class MultiCompare(val dimensions: List<Dimension>, val notes: List<String>)

    private val bins = listOf(
        Bin("descente franche", -100.0, -8.0, 0.0),
        Bin("descente", -8.0, -3.0, 0.0),
        Bin("plat", -3.0, 3.0, 0.0),
        Bin("montée", 3.0, 8.0, 0.0),
        Bin("montée franche", 8.0, 100.0, 0.0),
    )

    fun portrait(
        routeKey: String,
        profile: AtlasSegmentEffort.Profile,
        terrain: List<RouteTerrain> = emptyList(),
    ): Portrait {
        val distances = DoubleArray(bins.size)
        var unknown = 0.0
        val constraints = mutableListOf<ConstraintNote>()
        for (segment in profile.segments) {
            val grade = segment.meanGradePercent
            val covered = segment.coveredGradeM
            if (grade == null || covered <= 0.0) {
                unknown += segment.distanceM
                constraints += ConstraintNote(
                    AtlasContract.idOf(routeKey, segment),
                    segment.gapFr ?: "Pente non calculée sur ce tronçon.",
                    GeoCause.ELEVATION_UNKNOWN,
                )
                continue
            }
            val index = bins.indexOfFirst { grade >= it.fromPercent && grade < it.toPercent }
                .let { if (it < 0) bins.lastIndex else it }
            distances[index] += covered
            val missed = segment.distanceM - covered
            if (missed > 1.0) unknown += missed
            if (grade >= 8.0) {
                constraints += ConstraintNote(
                    AtlasContract.idOf(routeKey, segment),
                    "Montée recevable d'environ ${grade.toInt()} % sur ${covered.toInt()} m.",
                    null,
                )
            }
        }
        val surfaces = terrain.mapNotNull { slice ->
            val surface = slice.surface?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (slice.distanceM <= 0.0) return@mapNotNull null
            "${slice.nature.ifBlank { "revêtement" }} · $surface · ${slice.distanceM.toInt()} m"
        }
        if (terrain.isEmpty()) {
            constraints += ConstraintNote(null, "Revêtement non fourni. Aucune surface n'est déduite du nom du parcours.", GeoCause.GEOMETRY_INSUFFICIENT)
        }
        val causes = mutableListOf<GeoCause>()
        if (profile.ascentM == null) causes += GeoCause.ELEVATION_UNKNOWN
        if (unknown > 0.0) causes += GeoCause.ELEVATION_INCOMPLETE
        return Portrait(
            routeKey = routeKey,
            distanceM = profile.distanceM,
            ascentM = profile.ascentM,
            descentM = profile.descentM,
            bins = bins.mapIndexed { index, bin -> bin.copy(distanceM = distances[index]) },
            unknownGradeM = unknown,
            surfaces = surfaces,
            constraints = constraints,
            causes = causes.distinct(),
        )
    }

    /** « Une sortie avec des montées » : oui, non, ou inconnu. Jamais un score. */
    fun hasRealClimbs(portrait: Portrait): Answer {
        val ascent = portrait.ascentM
        if (ascent == null || portrait.distanceM <= 0.0) {
            return Answer(false, null, "Dénivelé incomplet : on ne peut pas dire si la sortie est exigeante.")
        }
        val steep = portrait.bins.last().distanceM
        val ratio = ascent / portrait.distanceM
        val yes = ratio >= 0.04 || steep >= portrait.distanceM * 0.15
        val because = if (yes) {
            "Dénivelé positif ${ascent.toInt()} m sur ${portrait.distanceM.toInt()} m, dont ${steep.toInt()} m à 8 % ou plus."
        } else {
            "Dénivelé positif ${ascent.toInt()} m, sans part notable au-dessus de 8 %."
        }
        return Answer(true, yes, because)
    }

    fun compare(left: Portrait, right: Portrait): MultiCompare {
        val dimensions = mutableListOf<Dimension>()
        dimensions += Dimension(
            "Distance",
            "${left.distanceM.toInt()} m",
            "${right.distanceM.toInt()} m",
            true,
        )
        dimensions += if (left.ascentM != null && right.ascentM != null) {
            Dimension("Dénivelé positif", "${left.ascentM.toInt()} m", "${right.ascentM.toInt()} m", true)
        } else {
            Dimension("Dénivelé positif", left.ascentM?.toInt()?.toString() ?: "inconnu", right.ascentM?.toInt()?.toString() ?: "inconnu", false)
        }
        dimensions += if (left.descentM != null && right.descentM != null) {
            Dimension("Dénivelé négatif", "${left.descentM.toInt()} m", "${right.descentM.toInt()} m", true)
        } else {
            Dimension("Dénivelé négatif", "inconnu", "inconnu", false)
        }
        val leftSteep = left.bins.last().distanceM
        val rightSteep = right.bins.last().distanceM
        dimensions += Dimension(
            "Distance à 8 % ou plus",
            "${leftSteep.toInt()} m",
            "${rightSteep.toInt()} m",
            left.unknownGradeM == 0.0 && right.unknownGradeM == 0.0,
        )
        return MultiCompare(
            dimensions = dimensions,
            notes = listOf(
                "Pas de score unique. Chaque ligne se lit seule.",
                "Une ligne non comparable ne reçoit pas la valeur de l'autre parcours.",
            ),
        )
    }
}

/** Structures stables pour le Copilote, le Fil et le Coach. Aucune écriture. */
object AtlasContract {
    data class SegmentView(
        val id: String,
        val index: Int,
        val distanceM: Double,
        val ascentM: Double?,
        val descentM: Double?,
        val gradePercent: Double?,
        val provenance: List<String>,
    )

    data class EstimateView(val nameFr: String, val value: Double?, val kind: OutingFigures.Kind, val formulaFr: String)

    data class Impossibility(val cause: GeoCause, val textFr: String)

    data class ComparisonLink(val otherRouteKey: String?, val recordingId: String?, val textFr: String)

    data class Bundle(
        val routeKey: String,
        val segments: List<SegmentView>,
        val estimates: List<EstimateView>,
        val impossibilities: List<Impossibility>,
        val comparisons: List<ComparisonLink>,
        val sourceActivityIds: List<String>,
        /** Toujours faux : une sortie réelle n'est écrite que par le journal canonique, après validation. */
        val writesJournal: Boolean,
        val notAFatigueDiagnosis: Boolean,
    )

    fun idOf(routeKey: String, segment: AtlasSegmentEffort.Segment) =
        "$routeKey#${segment.index}#${segment.fromM.toInt()}"

    fun bundle(
        routeKey: String,
        profile: AtlasSegmentEffort.Profile,
        activity: AtlasActivity.Report? = null,
        follow: AtlasFollow.Report? = null,
        ghost: AtlasGhost.Frame? = null,
        sourceActivityIds: List<String> = emptyList(),
    ): Bundle {
        val segments = profile.segments.map { segment ->
            SegmentView(
                id = idOf(routeKey, segment),
                index = segment.index,
                distanceM = segment.distanceM,
                ascentM = segment.ascentM,
                descentM = segment.descentM,
                gradePercent = segment.meanGradePercent,
                provenance = segment.provenance,
            )
        }
        val estimates = mutableListOf<EstimateView>()
        if (activity != null) {
            estimates += EstimateView("Durée indicative", activity.duration.value, activity.duration.kind, activity.duration.formulaFr)
            estimates += EstimateView("Coût relatif", activity.relativeCostM.value, activity.relativeCostM.kind, activity.relativeCostM.formulaFr)
        }
        val impossibilities = mutableListOf<Impossibility>()
        activity?.causes?.forEach { impossibilities += Impossibility(it, activity.duration.formulaFr) }
        follow?.causes?.forEach { impossibilities += Impossibility(it, follow.notes.firstOrNull() ?: it.name) }
        ghost?.causes?.forEach { impossibilities += Impossibility(it, ghost.messageFr) }
        val links = mutableListOf<ComparisonLink>()
        if (follow != null) links += ComparisonLink(null, null, "Suivi : ${follow.verdict.name}, ${follow.followedM.toInt()} m dans le sens du tracé.")
        if (ghost != null) links += ComparisonLink(null, ghost.referenceId, ghost.messageFr)
        return Bundle(
            routeKey = routeKey,
            segments = segments,
            estimates = estimates,
            impossibilities = impossibilities.distinctBy { it.cause to it.textFr },
            comparisons = links,
            sourceActivityIds = (sourceActivityIds + activity?.paceRecordingIds.orEmpty() + listOfNotNull(ghost?.referenceId)).distinct(),
            writesJournal = false,
            notAFatigueDiagnosis = true,
        )
    }

    /**
     * Point d'entrée pour Codex. Remplace la lecture d'effort de marche seule (#176)
     * par la chaîne #179 : activité, suivi, fantôme, et provenance d'altitude séparée
     * du nom de géométrie. N'écrit pas le journal.
     */
    fun integration(
        routeKey: String,
        geometryLabel: String?,
        profile: AtlasSegmentEffort.Profile,
        activity: AtlasActivity.Report? = null,
        follow: AtlasFollow.Report? = null,
        ghost: AtlasGhost.Frame? = null,
        activityKind: com.programmesport.outing.OutdoorKind? = null,
    ): AtlasProvenance.Chain = AtlasProvenance.chain(
        routeKey, geometryLabel, profile, activity, follow, ghost, activityKind,
    )
}
