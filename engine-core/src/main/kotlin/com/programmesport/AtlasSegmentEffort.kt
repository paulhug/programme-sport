package com.programmesport

import kotlin.math.abs

/**
 * Effort estimé par tronçon pour l'Atlas.
 *
 * L'Explorer (forme, couleur, fantôme à l'écran) reste à Claude.
 * Ici : la pente recevable, le relief avec sa provenance, l'estimation,
 * la comparaison de deux parcours, et le refus explicite quand une donnée manque.
 *
 * L'estimation reprend la règle de marche déjà utilisée par [RouteDuration]
 * (4 km/h + 1 min par 10 m montés, hystérésis 3 m de [RouteMath.ascent]).
 * Ce n'est pas une mesure physiologique, ni une heure d'arrivée.
 * Une altitude absente, sans provenance, contradictoire ou hors plage n'est pas comblée.
 */
object AtlasSegmentEffort {
    const val FORMULA_FR =
        "Estimation du moteur, règle de marche : 4 km/h sur l'horizontale plus 1 min par 10 m de montée " +
            "(hystérésis 3 m). Descente, terrain technique, météo, charge et pauses non modélisés. " +
            "Ce n'est pas une mesure physiologique ni une heure d'arrivée."

    const val DEFAULT_SEGMENT_M = 500.0

    private const val MIN_GRADE_M = 20.0
    private const val MAX_EDGE_M = OutingFigures.BROKEN_M
    private const val AGREE_M = 0.05
    private const val FLAT_SECONDS_PER_KM = 900.0

    /** Intensité d'estimation, du plus facile au plus coûteux. L'Experience choisit les couleurs. */
    enum class Band { CALME, MODERE, SOUTENU, DUR, BRAISE }

    data class Segment(
        val index: Int,
        val fromM: Double,
        val toM: Double,
        val distanceM: Double,
        /** Null si le tronçon n'est pas entièrement couvert par des altitudes recevables. */
        val ascentM: Double?,
        val descentM: Double?,
        /** Pente signée, moyenne pondérée par la distance, uniquement sur les paires recevables. */
        val meanGradePercent: Double?,
        val maxUphillPercent: Double?,
        val maxDownhillPercent: Double?,
        val coveredGradeM: Double,
        val gradePairs: Int,
        /** Montée recevable / distance, en %. Null si le dénivelé du tronçon n'est pas complet. */
        val climbPercent: Double?,
        val effortSeconds: Double?,
        val band: Band?,
        val kind: OutingFigures.Kind,
        val provenance: List<String>,
        val gapFr: String?,
    )

    data class Profile(
        val segments: List<Segment>,
        val distanceM: Double,
        val ascentM: Double?,
        val descentM: Double?,
        val effortSeconds: Double?,
        val kind: OutingFigures.Kind,
        val formulaFr: String,
        val sources: List<String>,
        val notes: List<String>,
    )

    enum class Harder { LEFT, RIGHT, TIE, NOT_COMPARABLE }

    data class Comparison(
        val distanceDeltaM: Double,
        val ascentDeltaM: Double?,
        val effortSecondsDelta: Double?,
        val effortPerKmLeft: Double?,
        val effortPerKmRight: Double?,
        val harder: Harder,
        val notes: List<String>,
    )

    fun ofPoints(
        points: List<GeoPoint>,
        cells: List<CellAltitude>? = null,
        provenance: String? = null,
        segmentM: Double = DEFAULT_SEGMENT_M,
    ): Profile = assemble(listOf(points), cells, provenance, segmentM, emptyList())

    /**
     * Un tronçon publié (jambe de [RunningRoute.segments]) n'est jamais fusionné avec le suivant.
     * Un écart de plus de 10 m n'est ni dessiné ni estimé.
     */
    fun ofRoute(
        route: RunningRoute,
        cells: List<CellAltitude>? = null,
        provenance: String? = null,
        segmentM: Double = DEFAULT_SEGMENT_M,
    ): Profile {
        val legs = RouteMath.segments(route)
        require(legs.flatten() == route.points) { "Les tronçons ne recomposent pas la trace. Aucun effort inventé." }
        val gaps = legs.zipWithNext().map { (a, b) -> RouteMath.distance(a.last(), b.first()) }
        return assemble(legs, cells, provenance, segmentM, gaps)
    }

    fun compare(left: Profile, right: Profile): Comparison {
        val notes = mutableListOf<String>()
        val ascentDelta = if (left.ascentM != null && right.ascentM != null) {
            right.ascentM - left.ascentM
        } else {
            notes += "Dénivelé non comparé : au moins un parcours n'a pas un relief complet."
            null
        }
        val perLeft = perKm(left)
        val perRight = perKm(right)
        val effortDelta = if (left.effortSeconds != null && right.effortSeconds != null) {
            right.effortSeconds - left.effortSeconds
        } else {
            notes += "Effort non comparé : estimation absente d'au moins un côté. Le nombre connu n'est pas recopié."
            null
        }
        val harder = if (perLeft != null && perRight != null) {
            val diff = perRight - perLeft
            val scale = maxOf(perLeft, perRight)
            when {
                abs(diff) <= maxOf(1.0, scale * 0.01) -> Harder.TIE
                diff > 0 -> Harder.RIGHT
                else -> Harder.LEFT
            }
        } else {
            Harder.NOT_COMPARABLE
        }
        if (harder == Harder.NOT_COMPARABLE && notes.none { it.startsWith("Effort non comparé") }) {
            notes += "Pas de vainqueur : l'effort estimé n'est pas disponible des deux côtés sur une distance comparable."
        }
        notes += "Comparaison d'estimations du même moteur. Pas une performance mesurée."
        return Comparison(
            distanceDeltaM = right.distanceM - left.distanceM,
            ascentDeltaM = ascentDelta,
            effortSecondsDelta = effortDelta,
            effortPerKmLeft = perLeft,
            effortPerKmRight = perRight,
            harder = harder,
            notes = notes,
        )
    }

    private fun perKm(profile: Profile): Double? {
        val effort = profile.effortSeconds ?: return null
        if (profile.distanceM < 100.0) return null
        return effort / (profile.distanceM / 1000.0)
    }

    private data class Sample(val point: GeoPoint, val source: String?)
    private data class Prepared(val samples: List<Sample>, val notes: List<String>)
    private data class Gain(val up: Double, val down: Double)

    private fun assemble(
        legs: List<List<GeoPoint>>,
        cells: List<CellAltitude>?,
        provenance: String?,
        segmentM: Double,
        gaps: List<Double>,
    ): Profile {
        require(segmentM.isFinite() && segmentM in 100.0..100_000.0) { "Longueur de tronçon refusée." }
        val flat = legs.flatten()
        val prepared = prepare(flat, cells, provenance)
        var cursor = 0
        val slices = legs.map { leg ->
            val slice = prepared.samples.subList(cursor, cursor + leg.size)
            cursor += leg.size
            slice
        }
        val pieces = slices.flatMap { chunk(it, segmentM) }
        var along = 0.0
        val segments = pieces.mapIndexed { index, piece ->
            val segment = measure(index, piece, along)
            along = segment.toM
            segment
        }
        val notes = prepared.notes.toMutableList()
        if (gaps.any { it > 10.0 }) {
            notes += "Des tronçons sont séparés de plus de 10 m. Aucune liaison n'est dessinée ni estimée."
        }
        val effort = if (segments.isNotEmpty() && segments.all { it.effortSeconds != null }) {
            segments.sumOf { it.effortSeconds!! }
        } else {
            null
        }
        if (effort == null && segments.any { it.effortSeconds != null }) {
            notes += "Effort total non additionné : au moins un tronçon n'a pas de relief complet."
        } else if (effort == null) {
            notes += "Aucun tronçon n'a d'effort estimé."
        }
        val ascent = if (segments.isNotEmpty() && segments.all { it.ascentM != null }) {
            segments.sumOf { it.ascentM!! }
        } else {
            null
        }
        val descent = if (segments.isNotEmpty() && segments.all { it.descentM != null }) {
            segments.sumOf { it.descentM!! }
        } else {
            null
        }
        if (ascent == null) notes += "Dénivelé total non additionné : le relief n'est pas complet sur toute la trace."
        return Profile(
            segments = segments,
            distanceM = segments.sumOf { it.distanceM },
            ascentM = ascent,
            descentM = descent,
            effortSeconds = effort,
            kind = if (effort != null) OutingFigures.Kind.JUSTIFIED_ESTIMATE else OutingFigures.Kind.NOT_CALCULABLE,
            formulaFr = FORMULA_FR,
            sources = segments.flatMap { it.provenance }.distinct(),
            notes = notes.distinct(),
        )
    }

    private fun prepare(points: List<GeoPoint>, cells: List<CellAltitude>?, provenance: String?): Prepared {
        require(points.size in 2..20_000 && points.all { it.valid() }) { "Trace refusée. Aucun effort inventé." }
        if (cells != null) require(cells.size == points.size) { "Le relief ne couvre pas la trace point à point." }
        val notes = linkedSetOf<String>()
        val blanketRaw = provenance?.trim()?.takeIf { it.isNotEmpty() }
        val blanketOk = blanketRaw != null && AtlasProvenance.establishes(blanketRaw)
        if (blanketRaw != null && !blanketOk) {
            notes += "« $blanketRaw » n'est pas une provenance d'altitude. Un nom de fichier ou une source de géométrie ne prouve pas le relief."
        }
        val blanket = if (blanketOk) blanketRaw else null
        val samples = points.mapIndexed { index, raw ->
            val pointZ = raw.elevation
            val cell = cells?.get(index)
            val cellZ = cell?.zM?.takeIf { it.isFinite() && it in -500.0..9000.0 }
            val cellSrc = cell?.sourceFr?.trim().orEmpty()
            when {
                cell != null && cell.zM != null && cellZ == null -> {
                    notes += "Altitude de relief hors plage ou non finie : ignorée."
                    Sample(raw.copy(elevation = null), null)
                }
                cell != null && cellZ != null && cellSrc.isEmpty() -> {
                    notes += "Altitude sans provenance : ignorée."
                    Sample(raw.copy(elevation = null), null)
                }
                cell != null && cellZ != null && !AtlasProvenance.establishes(cellSrc) -> {
                    notes += "« $cellSrc » n'est pas une provenance d'altitude. L'échantillon n'est pas retenu."
                    Sample(raw.copy(elevation = null), null)
                }
                cell != null && cellZ != null && pointZ != null && abs(pointZ - cellZ) > AGREE_M -> {
                    notes += "Altitude contradictoire entre le point et le relief : ignorée, sans moyenne."
                    Sample(raw.copy(elevation = null), null)
                }
                cell != null && cellZ != null -> Sample(raw.copy(elevation = cellZ), cellSrc)
                cell != null -> {
                    if (pointZ != null) {
                        notes += "Trou de relief conservé. L'altitude déjà portée par le point n'est pas réutilisée."
                    }
                    Sample(raw.copy(elevation = null), null)
                }
                pointZ != null && blanket == null -> {
                    notes += "Altitude sans provenance : ignorée."
                    Sample(raw.copy(elevation = null), null)
                }
                pointZ != null -> Sample(raw, blanket)
                else -> Sample(raw.copy(elevation = null), null)
            }
        }
        return Prepared(samples, notes.toList())
    }

    /** Coupe sur un point existant. Aucun sommet intermédiaire n'est créé. */
    private fun chunk(samples: List<Sample>, segmentM: Double): List<List<Sample>> {
        if (samples.size < 2) return listOf(samples)
        val out = mutableListOf<List<Sample>>()
        var current = mutableListOf(samples.first())
        var run = 0.0
        for (i in 1 until samples.size) {
            val step = RouteMath.distance(samples[i - 1].point, samples[i].point)
            current += samples[i]
            run += step
            val last = i == samples.lastIndex
            if (!last && run >= segmentM) {
                out += current.toList()
                current = mutableListOf(samples[i])
                run = 0.0
            }
        }
        if (current.size >= 2) out += current.toList()
        return out
    }

    private fun measure(index: Int, samples: List<Sample>, fromM: Double): Segment {
        val points = samples.map { it.point }
        var distance = 0.0
        for (i in 1 until points.size) distance += RouteMath.distance(points[i - 1], points[i])
        val gain = reliefGain(points)
        val grades = grades(points)
        val effort = gain?.let { distance / 1000.0 * FLAT_SECONDS_PER_KM + it.up * OutingFigures.CLIMB_SECONDS_PER_METRE }
        val climb = if (gain != null && distance > 0.0) gain.up / distance * 100.0 else null
        val provenance = samples.mapNotNull { sample ->
            if (sample.point.elevation != null) sample.source?.takeIf { it.isNotEmpty() } else null
        }.distinct()
        val gap = when {
            gain != null -> null
            points.any { it.elevation != null } ->
                "Relief incomplet sur ce tronçon. La partie sans altitude n'est pas estimée et n'est pas mise à zéro."
            else -> "Altitude absente sur ce tronçon. Aucun effort estimé."
        }
        return Segment(
            index = index,
            fromM = fromM,
            toM = fromM + distance,
            distanceM = distance,
            ascentM = gain?.up,
            descentM = gain?.down,
            meanGradePercent = grades.mean,
            maxUphillPercent = grades.up,
            maxDownhillPercent = grades.down,
            coveredGradeM = grades.coveredM,
            gradePairs = grades.pairs,
            climbPercent = climb,
            effortSeconds = effort,
            band = climb?.let(::bandOf),
            kind = if (effort != null) OutingFigures.Kind.JUSTIFIED_ESTIMATE else OutingFigures.Kind.NOT_CALCULABLE,
            provenance = provenance,
            gapFr = gap,
        )
    }

    private fun bandOf(climbPercent: Double): Band = when {
        climbPercent < 2.0 -> Band.CALME
        climbPercent < 5.0 -> Band.MODERE
        climbPercent < 8.0 -> Band.SOUTENU
        climbPercent < 12.0 -> Band.DUR
        else -> Band.BRAISE
    }

    /** Même hystérésis que [RouteMath.ascent], plus la descente. Null dès qu'une altitude ou une corde manque. */
    private fun reliefGain(points: List<GeoPoint>): Gain? {
        if (points.size < 2 || points.any { it.elevation == null }) return null
        for ((a, b) in points.zipWithNext()) {
            if (RouteMath.distance(a, b) > MAX_EDGE_M) return null
        }
        var anchor = points.first().elevation!!
        var up = 0.0
        var down = 0.0
        for (point in points.drop(1)) {
            val z = point.elevation!!
            if (z - anchor >= 3.0) {
                up += z - anchor
                anchor = z
            } else if (anchor - z >= 3.0) {
                down += anchor - z
                anchor = z
            }
        }
        return Gain(up, down)
    }

    private data class Grades(
        val mean: Double?,
        val up: Double?,
        val down: Double?,
        val coveredM: Double,
        val pairs: Int,
    )

    /**
     * Pente entre échantillons distants d'au moins 20 m, comme [RouteProfile].
     * Les échantillons denses qui ont tous une altitude sont regroupés.
     * Un trou ou une corde de plus de 2 km casse la paire : rien n'est interpolé.
     */
    private fun grades(points: List<GeoPoint>): Grades {
        var pending: GeoPoint? = null
        var pendingM = 0.0
        var weighted = 0.0
        var covered = 0.0
        var up: Double? = null
        var down: Double? = null
        var pairs = 0
        fun emit(end: GeoPoint) {
            val start = pending ?: return
            val rise = end.elevation!! - start.elevation!!
            val grade = 100.0 * rise / pendingM
            weighted += grade * pendingM
            covered += pendingM
            if (grade > 0.0) up = maxOf(up ?: grade, grade)
            if (grade < 0.0) down = minOf(down ?: grade, grade)
            pairs += 1
            pending = end
            pendingM = 0.0
        }
        for ((a, b) in points.zipWithNext()) {
            val step = RouteMath.distance(a, b)
            val broken = step > MAX_EDGE_M || a.elevation == null || b.elevation == null
            if (broken) {
                pending = null
                pendingM = 0.0
                continue
            }
            if (pending == null) pending = a
            pendingM += step
            if (pendingM >= MIN_GRADE_M) emit(b)
        }
        val mean = if (pairs == 0) null else weighted / covered
        return Grades(mean, up, down, covered, pairs)
    }
}
