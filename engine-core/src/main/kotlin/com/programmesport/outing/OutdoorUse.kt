package com.programmesport.outing

import java.time.Instant
import com.programmesport.GeoPoint
import com.programmesport.OutingFigures
import com.programmesport.RouteMath
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteVariantSearch
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode

/** G49 50a70b13: Grok plan readings and recording session in the Android product.
 * The Session uses the same ActivityRecorder, backed by the platform's encrypted journal.
 * Offline, import and CoursePlan APIs remain outside this selective product port.
 */
object OutdoorUse {
    data class Activity(
        val recordedM: Double,
        val movingMs: Long,
        val elapsedMs: Long?,
        val ascentM: Double?,
        val elevationPartial: Boolean?,
        val paceSecondsPerKm: Double?,
        val averageSpeedMps: Double?,
        val gaps: Set<RecordingRecovery.Gap>,
        val sampleUses: Map<SampleUse, Int>,
        /** Affiché à côté, jamais recopié dans [recordedM]. */
        val plannedM: Double?,
    )

    class Session(
        val id: String,
        val kind: OutdoorKind,
        val plannedM: Double?,
        private val journal: OutingStore? = null,
    ) {
        private val recorder = ActivityRecorder(id, kind)
        private val marks = ArrayList<OutingMark>()
        val phase: RecorderPhase get() = recorder.phase
        fun summary(): RecordingSummary = recorder.summary()
        fun metrics(): RecordingMetrics = recorder.metrics()
        companion object {
            fun restore(saved: RecordingSummary, marks: List<OutingMark>, plannedM: Double?, journal: OutingStore): Session =
                Session(saved.id, saved.kind, plannedM, journal).also {
                    it.recorder.restore(saved.samples, saved.phase, marks)
                    it.marks.addAll(marks)
                }
        }

        fun start(at: Instant) {
            recorder.start(at)
            mark(OutingMarkKind.START, at)
        }

        fun pause(at: Instant) {
            check(recorder.phase == RecorderPhase.RECORDING)
            // A refused canonical PAUSE must leave the live recorder able to accept
            // positions or retry. After persistence, this checked transition cannot fail.
            mark(OutingMarkKind.PAUSE, at)
            recorder.pause(at)
        }

        fun resume(at: Instant) {
            check(recorder.phase == RecorderPhase.PAUSED)
            mark(OutingMarkKind.RESUME, at)
            recorder.resume(at)
        }

        /** Existing journal mark, same recording identity and phase; no time/distance is invented across a lost source. */
        fun interruptAcquisition(at:Instant):OutingMark {
            check(recorder.phase==RecorderPhase.RECORDING)
            mark(OutingMarkKind.INTERRUPT,at)
            recorder.breakContinuity()
            return marks.last()
        }

        fun accept(lat: Double, lon: Double, time: Instant, accuracyM: Double?, elevationM: Double?): GpsSample {
            val sample = recorder.accept(lat, lon, time, accuracyM, elevationM)
            journal?.appendJournal(id, sample)
            return sample
        }

        /** Si l'arrêt arrive pendant une pause, le recorder ferme l'horloge sans marque RESUME inventée. */
        fun stop(at: Instant): Activity {
            check(recorder.phase == RecorderPhase.RECORDING || recorder.phase == RecorderPhase.PAUSED)
            mark(OutingMarkKind.STOP, at)
            val saved = recorder.stop(at)
            journal?.saveRecording(saved)
            return activity(saved, marks.toList(), plannedM)
        }

        private fun mark(kind: OutingMarkKind, at: Instant) {
            val written = OutingMark(kind, at.toEpochMilli(), recorder.sampleCount)
            journal?.appendMark(id, written)
            marks += written
        }
    }

    fun activity(saved: RecordingSummary, marks: List<OutingMark> = emptyList(), plannedM: Double? = null): Activity {
        val recovered = RecordingRecovery.from(saved, marks)
        return Activity(
            recovered.distanceM,
            recovered.movingMs,
            recovered.elapsedMs,
            recovered.ascentM,
            recovered.elevationPartial,
            recovered.paceSecondsPerKm,
            recovered.averageSpeedMps,
            recovered.gaps,
            saved.samples.groupingBy { it.use }.eachCount(),
            plannedM,
        )
    }


    data class Plan(
        val distance: OutingFigures.Figure,
        val ascent: OutingFigures.Figure,
        val duration: OutingFigures.Figure,
    )

    data class Mode(
        val travel: TravelMode,
        val mode: RunMode,
        val constraints: List<String>,
        val durationFr: String,
    )

    fun plan(route: RunningRoute): Plan {
        val report = OutingFigures.assess(route.withAscentFromProfile())
        return Plan(report.distance, report.ascent, report.duration)
    }

    fun modes(): List<Mode> = listOf(
        Mode(TravelMode.WALK, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.WALK),
            "Marche : 4 km/h ou allure saisie, plus 1 min par 10 m, seulement si le dénivelé est connu et la géométrie n'est pas trop lâche."),
        Mode(TravelMode.RUN, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.RUN),
            "Trail : pas de durée d'allure plate dès que le relief est inconnu ou important."),
        Mode(TravelMode.RUN, RunMode.EASY, RouteMath.footConstraints(RunMode.EASY, TravelMode.RUN),
            "Course facile : allure saisie. Refusée quand la montée pèse au moins la moitié du temps de plat."),
        Mode(TravelMode.RUN, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.RUN),
            "Course sur route : repère hors relief. La demande bannit sentier, chemin et escalier."),
        Mode(TravelMode.BIKE, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.BIKE),
            "Vélo : distance / vitesse, hors relief. Aucune contrainte piétonne."),
    )

    /**
     * Nature déjà portée par le tracé. Pas un routage.
     * [RouteNetworkRank.Reading.sentierLeads] faux : ne pas intituler le tracé sentier de montagne.
     * La durée et le dénivelé restent [plan].
     */
    fun ground(route: RunningRoute): RouteNetworkRank.Reading = RouteNetworkRank.read(route)

    /** Classement de géométries déjà reçues. [RouteNetworkRank.Report.substitutes] reste faux. */
    fun network(variants: List<RouteNetworkRank.Named>, travel: TravelMode, mode: RunMode): RouteNetworkRank.Report =
        RouteNetworkRank.rank(variants, travel, mode)

    /**
     * Sondes à envoyer, dans l'ordre, sans réseau. Work exécute [RouteVariantSearch.Plan.probes],
     * s'arrête sur [variantNext], puis lit [variantRead]. Au plus deux demandes, jamais une ligne droite de remplacement.
     */
    fun variantPlan(request: RouteRequest, points: List<GeoPoint>, legCount: Int = 1): RouteVariantSearch.Plan =
        RouteVariantSearch.plan(request, points, legCount)

    fun variantNext(
        plan: RouteVariantSearch.Plan,
        replies: List<RouteVariantSearch.Raw>,
        elapsedMs: Long,
        cancelled: Boolean = false,
    ): RouteVariantSearch.Next = RouteVariantSearch.next(plan, replies, elapsedMs, cancelled)

    fun variantRead(
        request: RouteRequest,
        plan: RouteVariantSearch.Plan,
        replies: List<RouteVariantSearch.Raw>,
        at: Long,
        stop: RouteVariantSearch.Stop,
    ): RouteVariantSearch.Outcome = RouteVariantSearch.interpret(request, plan, replies, at, stop)

    private fun RunningRoute.withAscentFromProfile(): RunningRoute {
        if (ascentM != null) return this
        val legs = segments.filter { it.size >= 2 }.ifEmpty { listOf(points) }
        val gains = legs.map { RouteMath.ascent(it) }
        if (gains.isEmpty() || gains.any { it == null }) return this
        return copy(ascentM = gains.sumOf { it!! })
    }
}
