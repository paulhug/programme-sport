package com.programmesport.experience.outdoor

import com.programmesport.AtlasProvenance
import com.programmesport.AtlasRibbonFeed
import com.programmesport.AtlasRun
import com.programmesport.RunningRoute
import com.programmesport.outing.OutingMark
import com.programmesport.outing.RecordingSummary

/**
 * Le ruban que l'écran dessine déjà, rempli depuis [AtlasRibbonFeed].
 *
 * Une trace n'est lue que si son itinéraire est celui du parcours affiché.
 * Un aperçu, un trou ou une recherche arrêtée ne deviennent pas un choix.
 * Cette fonction n'écrit pas le journal et ne crée pas de point.
 */
object AtlasJourneyReading {
    fun read(
        route: RunningRoute,
        publication: AtlasRun.Publication?,
        live: RecordingSummary?,
        liveMarks: List<OutingMark>,
        previous: RecordingSummary?,
        previousMarks: List<OutingMark>,
        now: Long,
        liveTitle: String? = null,
        previousTitle: String? = null,
        liveRouteId: String? = route.id,
        previousRouteId: String? = route.id,
        onMap: Boolean = false,
    ): AtlasReading {
        val liveOk = live?.takeIf { liveRouteId == route.id }
        val previousOk = previous?.takeIf { liveOk != null && previousRouteId == route.id && it.id != liveOk.id }
        val attached = publication?.takeIf { route.id in it.routes.map { candidate -> candidate.id } }
        val feed = AtlasRibbonFeed.of(
            route,
            attached?.elevationPhrase,
            attached,
            liveOk,
            if (liveOk != null) liveMarks else emptyList(),
            previousOk,
            if (previousOk != null) previousMarks else emptyList(),
            now,
        )
        val source = feed.reading
        val ghost = source.ghost?.let { mark ->
            GhostMark(
                GhostKind.valueOf(mark.kind.name),
                mark.atM,
                mark.deltaSeconds,
                mark.messageFr,
                titled(mark.referenceFr, previousOk?.id, previousTitle),
            )
        }
        val status = if (!onMap) null else when (feed.selection) {
            AtlasRibbonFeed.Selection.CHOSEN -> "Itinéraire retenu par l'analyse et affiché sur la carte."
            AtlasRibbonFeed.Selection.PREVIEW -> "Affiché sur la carte pour la sortie. L'analyse ne le publie pas comme un itinéraire complet."
            AtlasRibbonFeed.Selection.NONE -> "Parcours affiché sur la carte. Il n'est pas un choix d'analyse."
        }
        val trace = liveOk?.let { "Trace : ${liveTitle?.takeIf { title -> title.isNotBlank() } ?: it.id} · ${it.id}" }
        val notes = (listOfNotNull(status) + source.notesFr + feed.missing + listOfNotNull(trace) + feed.refusalFr)
            .distinct()
        return AtlasReading(
            source.routeNameFr,
            source.routeM,
            FollowVerdict.valueOf(source.verdict.name),
            source.followedM,
            source.reversedM,
            source.activeSeconds,
            source.segments.map { segment ->
                RibbonSegment(
                    segment.id,
                    segment.fromM,
                    segment.toM,
                    segment.followedM,
                    segment.reversedM,
                    segment.activeSeconds,
                    segment.gradePercent,
                    segment.causesFr,
                )
            },
            notes,
            ghost,
        ).also {
            check(!feed.writesJournal && !feed.geometryInvented)
            check(feed.points === route.points)
            check(feed.provenanceEstablished == (feed.provenanceFr != null && AtlasProvenance.establishes(feed.provenanceFr)))
        }
    }

    private fun titled(reference: String, previousId: String?, title: String?): String =
        if (previousId != null && previousId == reference && !title.isNullOrBlank()) "$title · $previousId" else reference
}
