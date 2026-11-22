package com.programmesport.outing

import com.programmesport.OfflineCoverage
import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.nav.LiveGuidance

/**
 * Suivi d'une sortie dont le tracé existe déjà.
 *
 * Un seul [LiveGuidance]. Les annonces et le roadbook lisent ses mises à jour.
 * Le journal d'activité n'est pas écrit ici : il reste [OutdoorUse.Session], déjà tenu par l'application.
 * Aucune géométrie n'est calculée.
 */
class OutdoorFollow internal constructor(
    val routeKey: String,
    val guidance: LiveGuidance,
    val cues: CourseCues,
    private val roadbook: RoadbookFollow,
) {
    data class Tick(
        val update: LiveGuidance.Update,
        val hearing: CourseCues.Hearing,
        val roadbook: RoadbookFollow.View,
    )

    /** Distances et identifiants. Pas de latitude. */
    data class Bundle(
        val guidance: LiveGuidance.Snapshot,
        val cues: CourseCues.Snapshot,
        val roadbook: RoadbookFollow.Snapshot,
    )

    /** La personne a lancé les annonces. Sans cela, [Tick.hearing] reste vide. */
    fun startAnnouncements() = cues.start()

    fun stopAnnouncements(): CourseCues.Hearing = cues.stop()

    fun holdGuidance() = guidance.hold()

    /**
     * Même position que celle déjà remise au journal, si l'application enregistre.
     * Cet appel ne crée pas d'échantillon d'activité.
     */
    fun onFix(lat: Double, lon: Double, timeMs: Long, accuracyM: Double?): Tick {
        val update = guidance.feed(LiveGuidance.Fix(lat, lon, timeMs, accuracyM))
        val hearing = cues.hear(update, accuracyM)
        return Tick(update, hearing, roadbook.observe(update, timeMs))
    }

    /** Après édition du roadbook. Les confirmations dont le point a bougé sont perdues, pas inventées. */
    fun replaceRoadbook(sheet: RoadbookSheet.Sheet): RoadbookFollow.View {
        require(sheet.routeKey == routeKey) { "Le roadbook ne correspond plus à l'itinéraire suivi." }
        return roadbook.retarget(sheet)
    }

    fun snapshot(): Bundle = Bundle(guidance.snapshot(), cues.snapshot(), roadbook.snapshot())

    companion object {
        /**
         * Ouvre le suivi. Null si l'instantané de guidage ne correspond plus au tracé,
         * ou si la fiche n'est pas celle de ce tracé. Rien n'est alors repris à vide.
         */
        fun open(
            route: RunningRoute,
            sheet: RoadbookSheet.Sheet,
            guidance: LiveGuidance.Snapshot? = null,
            cues: CourseCues.Snapshot? = null,
            roadbook: RoadbookFollow.Snapshot? = null,
            options: LiveGuidance.Options = LiveGuidance.Options(),
        ): OutdoorFollow? {
            if (sheet.routeKey != OfflineCoverage.geometryKey(route)) return null
            val live = if (guidance == null) LiveGuidance(route, options)
            else LiveGuidance.restore(route, guidance, options) ?: return null
            // The caller may replace its importer lists after the initial check. Authorise
            // the roadbook against the geometry actually owned by this live guidance.
            val capturedKey = live.snapshot().routeKey
            if (sheet.routeKey != capturedKey) return null
            val spoken = OutdoorGuidanceUse.guidanceCues(live, cues) // produit : OutdoorUse (engine-core) ne peut pas dépendre de ce module
            val follow = RoadbookFollow(sheet)
            if (roadbook != null) follow.restore(roadbook)
            return OutdoorFollow(capturedKey, live, spoken, follow)
        }
    }
}
