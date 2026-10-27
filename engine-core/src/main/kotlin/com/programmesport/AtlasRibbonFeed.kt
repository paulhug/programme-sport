package com.programmesport

import com.programmesport.outing.OutingMark
import com.programmesport.outing.RecordingSummary

/**
 * Données réelles pour le ruban de Claude.
 *
 * [Reading] a les mêmes champs que `com.programmesport.experience.outdoor.AtlasReading`
 * (branche `claude/ux-entrainement-20261026`, `AtlasRibbon.kt`). Codex recopie ces champs.
 * Ce module ne dessine rien et n'écrit pas le journal.
 *
 * Une recherche non terminée, un trou, un accès restreint ou une géométrie illisible
 * ne deviennent pas un itinéraire complet.
 */
object AtlasRibbonFeed {
    enum class FollowVerdict { SAME_DIRECTION, REVERSED, NOT_THE_SAME, INSUFFICIENT }

    enum class GhostKind { TIME_DELTA, DIFFERENT_PATH, ELEVATION_MISMATCH, UNMEASURED, GPS_INTERRUPT, RECORDED_EVENT }

    data class RibbonSegment(
        val id: String,
        val fromM: Double,
        val toM: Double,
        val followedM: Double,
        val reversedM: Double,
        val activeSeconds: Int?,
        val gradePercent: Double?,
        val causesFr: List<String>,
    )

    data class GhostMark(
        val kind: GhostKind,
        val atM: Double?,
        val deltaSeconds: Int?,
        val messageFr: String,
        val referenceFr: String,
    )

    data class Reading(
        val routeNameFr: String,
        val routeM: Double,
        val verdict: FollowVerdict,
        val followedM: Double,
        val reversedM: Double,
        val activeSeconds: Int?,
        val segments: List<RibbonSegment>,
        val notesFr: List<String>,
        val ghost: GhostMark?,
    )

    enum class Selection { CHOSEN, PREVIEW, NONE }

    data class Feed(
        val reading: Reading,
        val routeId: String?,
        /** Même liste que la géométrie reçue. Jamais une ligne ajoutée. */
        val points: List<GeoPoint>,
        val searchPhase: AtlasRun.Phase?,
        val searchFinished: Boolean,
        val selection: Selection,
        val chosenId: String?,
        /** Autres identifiants reçus. Ils ne remplacent pas [chosenId]. */
        val alternativeIds: List<String>,
        val statedDistanceM: Double?,
        val measuredDistanceM: Double,
        val estimatedSeconds: Double?,
        val estimateFormulaFr: String?,
        val observedSeconds: Int?,
        val provenanceFr: String?,
        val provenanceEstablished: Boolean,
        val missing: List<String>,
        val followedSegmentIds: List<String>,
        val unmatchedSegmentIds: List<String>,
        val refusalFr: List<String>,
        val interrupted: Boolean,
        val restrictedM: Double,
        val completeItinerary: Boolean,
        val writesJournal: Boolean,
        val geometryInvented: Boolean,
    ) {
        init {
            require(!writesJournal)
            require(!geometryInvented)
            require(!completeItinerary || (searchFinished && selection == Selection.CHOSEN))
            require(selection != Selection.CHOSEN || (chosenId != null && chosenId == routeId))
        }
    }

    fun ofPublication(
        publication: AtlasRun.Publication,
        elevationSource: String?,
        live: RecordingSummary? = null,
        liveMarks: List<OutingMark> = emptyList(),
        previous: RecordingSummary? = null,
        previousMarks: List<OutingMark> = emptyList(),
        now: Long = 0L,
    ): Feed {
        val selected = publication.selectedId
        val chosen = selected?.let { id -> publication.routes.firstOrNull { it.id == id } }
        if (selected != null && chosen == null) return absentChoice(publication)
        val route = chosen ?: publication.routes.firstOrNull() ?: return empty(publication)
        return of(route, elevationSource, publication, live, liveMarks, previous, previousMarks, now)
    }

    fun of(
        route: RunningRoute,
        elevationSource: String?,
        publication: AtlasRun.Publication? = null,
        live: RecordingSummary? = null,
        liveMarks: List<OutingMark> = emptyList(),
        previous: RecordingSummary? = null,
        previousMarks: List<OutingMark> = emptyList(),
        now: Long = 0L,
    ): Feed {
        val phrase = AtlasRun.reliefPhrase(route, elevationSource)?.takeIf { AtlasProvenance.establishes(it) }
        val established = phrase != null
        val restrictedM = route.terrain.filter { RouteNetworkRank.restricted(it.access) }.sumOf { it.distanceM }
        val profile = try {
            if (route.points.size !in 2..20_000 || route.points.any { !it.valid() }) null
            else AtlasSegmentEffort.ofRoute(route, provenance = phrase)
        } catch (_: IllegalArgumentException) {
            null
        }
        val follow = if (profile != null && live != null && live.samples.size <= 20_000) {
            try {
                AtlasFollow.compare(route.points, live, liveMarks, profile.segments, route.id)
            } catch (_: IllegalArgumentException) {
                null
            }
        } else null
        val segments = segmentsOf(route.id, profile, follow, established, live != null)
        val measured = profile?.distanceM ?: 0.0
        val missing = mutableListOf<String>()
        val notes = mutableListOf<String>()
        if (profile == null) {
            missing += "Géométrie illisible ou hors borne. Aucun point n'est ajouté."
        }
        if (!established) missing += "Altitude sans source recevable. La pente n'est pas affichée."
        if (live == null) missing += "Pas de trace observée. Le parcours n'est pas déclaré suivi."
        if (restrictedM > 0.0) {
            missing += "Accès restreint indiqué sur ${restrictedM.toInt()} m."
            notes += "Un accès restreint n'est pas un passage disponible."
        }
        profile?.segments?.mapNotNull { it.gapFr }?.distinct()?.forEach {
            missing += it
            notes += it
        }
        val legGap = profile?.notes?.filter { "séparés de plus de 10 m" in it }.orEmpty()
        legGap.forEach {
            missing += it
            notes += it
        }
        if (profile != null && route.distanceM.isFinite() && kotlin.math.abs(measured - route.distanceM) > 1.0) {
            notes += "Distance mesurée ${measured.toInt()} m. Distance annoncée ${route.distanceM.toInt()} m. L'annoncée ne remplace pas la mesure."
        }
        var searchFinished = false
        var chosenId: String? = null
        var selection = Selection.NONE
        val alternatives = publication?.routes?.map { it.id }?.filter { it != route.id }.orEmpty()
        val refusals = publication?.report?.refusals?.map { it.textFr }.orEmpty()
        val interrupted = publication?.phase == AtlasRun.Phase.CANCELLED ||
            publication?.phase == AtlasRun.Phase.INCOMPLETE ||
            publication?.stop == RouteVariantSearch.Stop.INTERRUPTED ||
            publication?.stop == RouteVariantSearch.Stop.BUDGET ||
            publication?.stop == RouteVariantSearch.Stop.CANCELLED
        if (publication != null) {
            searchFinished = publication.finished
            chosenId = publication.selectedId
            selection = if (
                publication.finished &&
                publication.phase == AtlasRun.Phase.PUBLISHED &&
                publication.selectedId == route.id
            ) {
                Selection.CHOSEN
            } else {
                Selection.PREVIEW
            }
            if (selection == Selection.PREVIEW) {
                notes += when {
                    publication.selectedId == null -> "Aperçu d'un itinéraire reçu. Aucun choix n'est établi."
                    publication.selectedId != route.id -> "Aperçu. Cet itinéraire n'est pas celui qui a été choisi."
                    else -> "Cet itinéraire n'est pas publié comme le choix."
                }
            }
            if (!publication.finished) {
                notes += "Recherche non terminée. Les tronçons reçus ne forment pas un itinéraire complet."
            }
            publication.stopFr?.let { notes += it }
            when (publication.phase) {
                AtlasRun.Phase.CANCELLED -> notes += "Recherche annulée. Aucune suite n'est inventée."
                AtlasRun.Phase.SUPERSEDED -> notes += "Cette demande a été remplacée. Son résultat n'est plus le choix."
                AtlasRun.Phase.INCOMPLETE -> notes += "Réponse incomplète."
                AtlasRun.Phase.REFUSED -> notes += "Aucun itinéraire reçu n'est retenu."
                else -> Unit
            }
            if (alternatives.isNotEmpty()) {
                notes += "Autres itinéraires reçus, non affichés comme le choix : ${alternatives.joinToString(", ")}."
            }
        } else {
            missing += "Pas de recherche rattachée. La géométrie seule n'est pas un itinéraire complet du fournisseur."
        }
        val ghost = ghostOf(live, liveMarks, previous, previousMarks, now)
        if (previous != null && ghost?.kind != GhostKind.TIME_DELTA) {
            notes += "La sortie ${previous.id} n'est pas un écart de temps sur ce parcours."
        }
        follow?.notes?.take(4)?.forEach { notes += it }
        val gapped = profile?.segments?.any { it.gapFr != null } == true || legGap.isNotEmpty()
        val complete = selection == Selection.CHOSEN &&
            profile != null &&
            !gapped &&
            restrictedM == 0.0
        val reading = Reading(
            routeNameFr = route.name.ifBlank { route.id },
            routeM = measured,
            verdict = follow?.verdict?.let { FollowVerdict.valueOf(it.name) } ?: FollowVerdict.INSUFFICIENT,
            followedM = follow?.followedM ?: 0.0,
            reversedM = follow?.reversedM ?: 0.0,
            activeSeconds = follow?.activeSeconds,
            segments = segments,
            notesFr = notes.distinct(),
            ghost = ghost,
        )
        return Feed(
            reading = reading,
            routeId = route.id,
            points = route.points,
            searchPhase = publication?.phase,
            searchFinished = searchFinished,
            selection = selection,
            chosenId = chosenId,
            alternativeIds = alternatives,
            statedDistanceM = route.distanceM,
            measuredDistanceM = measured,
            estimatedSeconds = profile?.effortSeconds,
            estimateFormulaFr = profile?.formulaFr,
            observedSeconds = follow?.activeSeconds,
            provenanceFr = phrase,
            provenanceEstablished = established,
            missing = missing.distinct(),
            followedSegmentIds = segments.filter { it.followedM > 1.0 }.map { it.id },
            unmatchedSegmentIds = segments.filter { it.followedM <= 1.0 && it.reversedM <= 1.0 }.map { it.id },
            refusalFr = refusals,
            interrupted = interrupted,
            restrictedM = restrictedM,
            completeItinerary = complete,
            writesJournal = false,
            geometryInvented = false,
        )
    }

    private fun empty(publication: AtlasRun.Publication): Feed {
        val notes = mutableListOf("Aucun itinéraire reçu. Rien n'est tracé.")
        if (!publication.finished) notes += "Recherche non terminée."
        publication.stopFr?.let { notes += it }
        publication.report?.refusals?.take(3)?.forEach { notes += it.textFr }
        return Feed(
            reading = Reading(
                routeNameFr = "aucun itinéraire reçu",
                routeM = 0.0,
                verdict = FollowVerdict.INSUFFICIENT,
                followedM = 0.0,
                reversedM = 0.0,
                activeSeconds = null,
                segments = emptyList(),
                notesFr = notes.distinct(),
                ghost = null,
            ),
            routeId = null,
            points = emptyList(),
            searchPhase = publication.phase,
            searchFinished = publication.finished,
            selection = Selection.NONE,
            chosenId = null,
            alternativeIds = emptyList(),
            statedDistanceM = null,
            measuredDistanceM = 0.0,
            estimatedSeconds = null,
            estimateFormulaFr = null,
            observedSeconds = null,
            provenanceFr = null,
            provenanceEstablished = false,
            missing = listOf("Aucun itinéraire reçu."),
            followedSegmentIds = emptyList(),
            unmatchedSegmentIds = emptyList(),
            refusalFr = publication.report?.refusals?.map { it.textFr }.orEmpty(),
            interrupted = publication.phase == AtlasRun.Phase.CANCELLED || publication.phase == AtlasRun.Phase.INCOMPLETE,
            restrictedM = 0.0,
            completeItinerary = false,
            writesJournal = false,
            geometryInvented = false,
        )
    }

    private fun absentChoice(publication: AtlasRun.Publication): Feed {
        val notes = mutableListOf(
            "L'identifiant ${publication.selectedId} ne figure pas parmi les itinéraires reçus. Aucun autre n'est promu.",
        )
        publication.stopFr?.let { notes += it }
        publication.report?.refusals?.take(3)?.forEach { notes += it.textFr }
        return Feed(
            reading = Reading(
                routeNameFr = "choix absent",
                routeM = 0.0,
                verdict = FollowVerdict.INSUFFICIENT,
                followedM = 0.0,
                reversedM = 0.0,
                activeSeconds = null,
                segments = emptyList(),
                notesFr = notes.distinct(),
                ghost = null,
            ),
            routeId = null,
            points = emptyList(),
            searchPhase = publication.phase,
            searchFinished = publication.finished,
            selection = Selection.NONE,
            chosenId = null,
            alternativeIds = publication.routes.map { it.id },
            statedDistanceM = null,
            measuredDistanceM = 0.0,
            estimatedSeconds = null,
            estimateFormulaFr = null,
            observedSeconds = null,
            provenanceFr = null,
            provenanceEstablished = false,
            missing = listOf("Le choix annoncé est absent des itinéraires reçus."),
            followedSegmentIds = emptyList(),
            unmatchedSegmentIds = emptyList(),
            refusalFr = publication.report?.refusals?.map { it.textFr }.orEmpty(),
            interrupted = false,
            restrictedM = 0.0,
            completeItinerary = false,
            writesJournal = false,
            geometryInvented = false,
        )
    }

    private fun segmentsOf(
        routeId: String,
        profile: AtlasSegmentEffort.Profile?,
        follow: AtlasFollow.Report?,
        established: Boolean,
        livePresent: Boolean,
    ): List<RibbonSegment> {
        val effort = profile?.segments.orEmpty()
        if (follow != null && follow.segments.isNotEmpty()) {
            return follow.segments.map { use ->
                val segment = effort.firstOrNull { AtlasContract.idOf(routeId, it) == use.segmentId }
                RibbonSegment(
                    id = use.segmentId,
                    fromM = use.fromM,
                    toM = use.toM,
                    followedM = use.followedM,
                    reversedM = use.reversedM,
                    activeSeconds = use.activeSeconds,
                    gradePercent = if (established) segment?.meanGradePercent else null,
                    causesFr = (
                        use.causes.map(::causeFr) +
                            listOfNotNull(segment?.gapFr) +
                            listOfNotNull(if (!established) "pente non affichée : altitude sans source" else null)
                        ).distinct(),
                )
            }
        }
        return effort.map { segment ->
            RibbonSegment(
                id = AtlasContract.idOf(routeId, segment),
                fromM = segment.fromM,
                toM = segment.toM,
                followedM = 0.0,
                reversedM = 0.0,
                activeSeconds = null,
                gradePercent = if (established) segment.meanGradePercent else null,
                causesFr = listOfNotNull(
                    if (!livePresent) "pas de trace observée" else "suivi non calculé",
                    segment.gapFr,
                    if (!established) "pente non affichée : altitude sans source" else null,
                ),
            )
        }
    }

    private fun ghostOf(
        live: RecordingSummary?,
        liveMarks: List<OutingMark>,
        previous: RecordingSummary?,
        previousMarks: List<OutingMark>,
        now: Long,
    ): GhostMark? {
        if (previous == null) return null
        if (live == null) {
            return GhostMark(
                GhostKind.UNMEASURED,
                null,
                null,
                "Pas de trace en cours. Aucun écart n'est calculé avec la sortie ${previous.id}.",
                previous.id,
            )
        }
        val frame = try {
            AtlasGhost.frame(live, liveMarks, previous, previousMarks, now)
        } catch (_: IllegalArgumentException) {
            return GhostMark(
                GhostKind.UNMEASURED,
                null,
                null,
                "La sortie ${previous.id} ne peut pas être comparée. Aucun écart n'est inventé.",
                previous.id,
            )
        }
        val delta = if (frame.kind == AtlasGhost.Kind.TIME_DELTA && !frame.estimated) frame.deltaSeconds else null
        return GhostMark(
            kind = GhostKind.valueOf(frame.kind.name),
            atM = frame.atDistanceM,
            deltaSeconds = delta,
            messageFr = frame.messageFr,
            referenceFr = previous.id,
        )
    }

    private fun causeFr(cause: GeoCause): String = when (cause) {
        GeoCause.PACE_OR_SPEED_ABSENT -> "allure ou vitesse absente"
        GeoCause.ELEVATION_UNKNOWN -> "altitude inconnue"
        GeoCause.ELEVATION_INCOMPLETE -> "altitude incomplète"
        GeoCause.SLOPE_TOO_STEEP -> "pente trop forte pour une allure de plat"
        GeoCause.GEOMETRY_INSUFFICIENT -> "preuve de passage insuffisante"
        GeoCause.GAP_OR_DISCONTINUITY -> "trou ou discontinuité"
        GeoCause.RELIEF_EXCLUDED -> "relief exclu de cette estimation"
        GeoCause.RELIEF_NOT_COMPARABLE -> "reliefs non comparables"
        GeoCause.OFFLINE_MAP_ABSENT -> "carte absente"
        GeoCause.ARRIVAL_NOT_RELIABLE -> "heure d'arrivée non justifiable"
    }
}
