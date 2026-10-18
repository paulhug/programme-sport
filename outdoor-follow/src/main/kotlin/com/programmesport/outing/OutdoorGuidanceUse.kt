package com.programmesport.outing

import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.nav.GuidanceMotion
import com.programmesport.nav.LiveGuidance
import java.time.LocalDate

/**
 * Ajouts G52 à G55 de l'`OutdoorUse` du laboratoire (75a1eb37), repris tels quels.
 * Ils sont posés à côté de l'`OutdoorUse` produit (engine-core) sans le remplacer : la session Android,
 * `OutingStore` et `ActivityRecorder` du produit restent la seule source du journal (G55-WORK.md).
 */
object OutdoorGuidanceUse {
    /** Arrivée à partir d'une lecture de guidage. [plannedSpeedMps] ne sert que si la mesure ne suffit pas. Ce n'est pas la distance du journal. */
    fun guidanceArrival(
        remainingM: Double?,
        reading: GuidanceMotion.Reading,
        plannedSpeedMps: Double?,
        minMovingM: Double = 500.0,
        minMovingS: Long = 120,
        finished: Boolean = false,
    ): GuidanceMotion.Arrival = GuidanceMotion.arrival(remainingM, reading, plannedSpeedMps, minMovingM, minMovingS, finished)

    /** Annonces d'un guidage déjà ouvert ; ne relit pas le GPS. [resumed] vient de [CourseCues.snapshot]. */
    fun guidanceCues(
        guidance: LiveGuidance,
        resumed: CourseCues.Snapshot? = null,
        options: CourseCues.Options = CourseCues.Options(),
    ): CourseCues {
        val cues = CourseCues(guidance.maneuvers, options)
        val snap = guidance.snapshot()
        when {
            resumed != null -> cues.restore(resumed)
            snap.alongM != null && snap.state == LiveGuidance.State.PAUSED -> cues.continueFrom(snap.alongM)
        }
        return cues
    }

    fun roadbook(route: RunningRoute, kind: OutdoorKind, id: String = route.id): Roadbook = Roadbook.open(route, kind, id)

    fun roadbook(plan: CoursePlan): Pair<RunningRoute, Roadbook>? = Roadbook.open(plan)

    fun roadbookSheet(route: RunningRoute, book: Roadbook, today: LocalDate): RoadbookSheet.Sheet = RoadbookSheet.build(route, book, today)

    fun roadbookFollow(sheet: RoadbookSheet.Sheet): RoadbookFollow = RoadbookFollow(sheet)

    /** Guidage, annonces et roadbook d'un tracé déjà tenu. Null si la fiche ou l'instantané ne correspondent pas. N'ouvre pas de journal. */
    fun follow(
        route: RunningRoute,
        sheet: RoadbookSheet.Sheet,
        guidance: LiveGuidance.Snapshot? = null,
        cues: CourseCues.Snapshot? = null,
        roadbook: RoadbookFollow.Snapshot? = null,
        options: LiveGuidance.Options = LiveGuidance.Options(),
    ): OutdoorFollow? = OutdoorFollow.open(route, sheet, guidance, cues, roadbook, options)
}
