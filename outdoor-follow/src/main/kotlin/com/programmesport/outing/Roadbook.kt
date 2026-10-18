package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.OfflineCoverage
import com.programmesport.OutingFigures
import com.programmesport.RunningRoute
import com.programmesport.SunlightWindows
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.nav.GuidanceMotion
import com.programmesport.nav.LiveGuidance
import com.programmesport.offline.OfflinePreparation
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Roadbook d'une sortie déjà tracée. Ce n'est pas un calculateur d'itinéraire,
 * pas un second GPS et pas le journal d'activité.
 *
 * Les points nommés sont des annotations de la personne. Aucun commerce, aucune fontaine
 * et aucun refuge ne sont vérifiés ici. Un point qui ne tombe pas sur le tracé n'est pas
 * relié par une ligne droite.
 *
 * L'itinéraire d'origine n'est pas modifié. Une édition ne recalcule que la fiche.
 */
data class Roadbook(
    val id: String,
    val routeKey: String,
    val kind: OutdoorKind,
    val departUtcMillis: Long? = null,
    val effort: Effort? = null,
    val points: List<Point> = emptyList(),
    val attachM: Double = ATTACH_M,
) {
    init {
        require(id.isNotBlank() && id.length <= 64)
        require(attachM in 5.0..80.0) { "Le rattachement doit rester court : au-delà, ce serait un raccord inventé." }
        require(points.map { it.id }.distinct().size == points.size)
        require(points.none { it.id == TRACE_START || it.id == TRACE_FINISH })
    }

    /** Vitesse explicitement déclarée. Le mode dit à quel effort elle appartient. */
    data class Effort(val mode: TravelMode, val speedMps: Double) {
        init {
            require(speedMps in 0.3..20.0) { "Vitesse hors de la plage tenue (0,3 à 20 m/s)." }
        }
    }

    enum class Role { START, STAGE, PAUSE, SUPPLY, CHECKPOINT, FINISH }

    /**
     * Point déclaré. Les coordonnées servent au rattachement ; elles ne sortent pas dans [toString].
     */
    data class Point(
        val id: String,
        val role: Role,
        val name: String,
        val lat: Double,
        val lon: Double,
        val note: String? = null,
        val pauseSeconds: Long? = null,
    ) {
        init {
            require(id.isNotBlank() && id.length <= 64 && id != TRACE_START && id != TRACE_FINISH)
            require(name.isNotBlank() && name.length <= 80)
            require(note == null || note.length <= 240)
            require(GeoPoint(lat, lon).valid()) { "Point invalide" }
            require(pauseSeconds == null || pauseSeconds in 0..86_400) { "Pause hors de la plage tenue." }
        }

        override fun toString() = "Point(id=$id, role=$role, name=$name, pauseSeconds=$pauseSeconds, position=<masquée>)"
    }

    fun declare(point: Point): Roadbook {
        require(points.none { it.id == point.id }) { "Identifiant déjà utilisé." }
        require(points.size < MAX_POINTS) { "Trop de points pour un seul roadbook." }
        return copy(points = points + point)
    }

    fun replace(point: Point): Roadbook {
        val at = points.indexOfFirst { it.id == point.id }
        require(at >= 0) { "Point absent." }
        val next = points.toMutableList()
        next[at] = point
        return copy(points = next)
    }

    fun remove(id: String): Roadbook = copy(points = points.filterNot { it.id == id })

    fun depart(utcMillis: Long?): Roadbook = copy(departUtcMillis = utcMillis)

    fun effort(mode: TravelMode, speedMps: Double): Roadbook = copy(effort = Effort(mode, speedMps))

    fun clearEffort(): Roadbook = copy(effort = null)

    companion object {
        const val ATTACH_M = 40.0
        const val MAX_POINTS = 32
        const val TRACE_START = "trace-start"
        const val TRACE_FINISH = "trace-finish"

        fun open(route: RunningRoute, kind: OutdoorKind, id: String = route.id): Roadbook =
            Roadbook(id.ifBlank { route.id }.ifBlank { "roadbook" }, OfflineCoverage.geometryKey(route), kind)

        /** Même géométrie que [OfflinePreparation.storedOnce]. Les répétitions ne sont pas dupliquées. */
        fun open(plan: CoursePlan): Pair<RunningRoute, Roadbook>? {
            val route = OfflinePreparation.storedOnce(plan) ?: return null
            return route to open(route, plan.kind, plan.id)
        }
    }
}

/**
 * Fiche calculée. Pure : la [Roadbook] et la [RunningRoute] restent intactes.
 * Refus si la clé de géométrie ne correspond pas.
 */
object RoadbookSheet {
    enum class Attach { ON_TRACE, NOT_ON_TRACE }

    data class PointRow(
        val id: String,
        val role: Roadbook.Role,
        val name: String,
        val personalFr: String,
        val attach: Attach,
        val alongM: Double?,
        val offsetM: Double?,
        val arriveUtcMillis: Long?,
        val leaveUtcMillis: Long?,
        val sunlightFr: String,
        val attachFr: String,
    )

    data class Leg(
        val fromId: String,
        val toId: String,
        val distanceM: Double?,
        val cumulativeM: Double?,
        val ascent: OutingFigures.Figure,
        val descent: OutingFigures.Figure,
        val moving: OutingFigures.Figure,
        val limitsFr: String,
    )

    data class Sheet(
        val routeKey: String,
        val kind: OutdoorKind,
        val points: List<PointRow>,
        val legs: List<Leg>,
        val trace: OfflinePreparation.Trace,
        val mapTiles: OfflinePreparation.MapTiles,
        val mapsFr: String,
        val refusedFr: List<String>,
    )

    fun build(route: RunningRoute, book: Roadbook, today: LocalDate): Sheet {
        require(OfflineCoverage.geometryKey(route) == book.routeKey) { "L'itinéraire ne correspond plus au roadbook." }
        val index = RouteIndex(route)
        val profile = RouteProfile(index)
        val offline = OfflinePreparation.assess(route, today = today)
        val snapped = snapAll(index, book)
        val spans = spans(book, profile, snapped)
        val clock = clocks(book, snapped, spans)
        val rows = snapped.map { row(it, clock) }
        val legs = spans.map { legOf(book, it) }
        val refused = snapped.filter { it.declared && it.attach == Attach.NOT_ON_TRACE }.map { refused(it) }
        return Sheet(
            book.routeKey, book.kind, rows, legs, offline.trace, offline.map,
            maps(offline), refused,
        )
    }

    private data class Snap(
        val id: String,
        val role: Roadbook.Role,
        val name: String,
        val note: String?,
        val pauseSeconds: Long?,
        val declared: Boolean,
        val attach: Attach,
        val alongM: Double?,
        val offsetM: Double?,
        val lat: Double?,
        val lon: Double?,
        val orderBroken: Boolean,
    )

    private data class Clock(val arrive: Long?, val leave: Long?)

    private fun snapAll(index: RouteIndex, book: Roadbook): List<Snap> {
        val user = book.points.map { snap(index, book.attachM, it) }
        val hasStart = user.any { it.attach == Attach.ON_TRACE && it.role == Roadbook.Role.START && (it.alongM ?: 1e9) <= book.attachM }
        val hasFinish = user.any {
            it.attach == Attach.ON_TRACE && it.role == Roadbook.Role.FINISH &&
                index.lengthM - (it.alongM ?: 0.0) <= book.attachM
        }
        val start = index.pointAt(0.0)
        val finish = index.pointAt(index.lengthM)
        val all = mutableListOf<Snap>()
        if (!hasStart && start != null) all += trace(Roadbook.TRACE_START, Roadbook.Role.START, "Départ du tracé", 0.0, start.point)
        all += user
        if (!hasFinish && finish != null) all += trace(Roadbook.TRACE_FINISH, Roadbook.Role.FINISH, "Arrivée du tracé", index.lengthM, finish.point)
        return markOrder(all)
    }

    private fun snap(index: RouteIndex, attachM: Double, point: Roadbook.Point): Snap {
        val at = GeoPoint(point.lat, point.lon)
        val near = index.locate(at, attachM)
        val far = if (near == null) index.locate(at, 2_000.0) else null
        return Snap(
            point.id, point.role, point.name, point.note, point.pauseSeconds, true,
            if (near == null) Attach.NOT_ON_TRACE else Attach.ON_TRACE,
            near?.distanceM, near?.offsetM ?: far?.offsetM, near?.point?.lat, near?.point?.lon, false,
        )
    }

    private fun trace(id: String, role: Roadbook.Role, name: String, along: Double, point: GeoPoint) =
        Snap(id, role, name, null, null, false, Attach.ON_TRACE, along, 0.0, point.lat, point.lon, false)

    private fun markOrder(points: List<Snap>): List<Snap> {
        var cursor = -1.0
        return points.map { p ->
            val along = p.alongM
            val broken = p.attach == Attach.ON_TRACE && along != null && along + 15.0 < cursor
            if (p.attach == Attach.ON_TRACE && along != null && !broken) cursor = along
            p.copy(orderBroken = broken)
        }
    }

    private data class Span(
        val from: Snap,
        val to: Snap,
        val distance: Double?,
        val cumulative: Double?,
        val relief: Relief,
        val moving: Long?,
    )

    private fun spans(book: Roadbook, profile: RouteProfile, points: List<Snap>): List<Span> {
        var sum = 0.0
        var open = true
        return points.zipWithNext().map { (a, b) ->
            val distance = distanceOf(a, b)
            val relief = relief(profile, a, b, distance)
            val cumulative = if (distance != null && open) {
                sum += distance
                sum
            } else {
                open = false
                null
            }
            Span(a, b, distance, cumulative, relief, movingSeconds(book, distance, relief))
        }
    }

    private fun clocks(book: Roadbook, points: List<Snap>, spans: List<Span>): Map<String, Clock> {
        val out = HashMap<String, Clock>()
        var cursor = book.departUtcMillis
        var open = cursor != null
        points.forEachIndexed { i, p ->
            val arrive = if (i == 0) {
                if (open) cursor else null
            } else {
                val moving = spans[i - 1].moving
                if (open && cursor != null && moving != null) cursor!! + moving * 1000 else {
                    open = false
                    null
                }
            }
            val pauseKnown = pauseSeconds(p)
            val leave = if (arrive != null && open && pauseKnown != null) arrive + pauseKnown * 1000 else {
                if (pauseKnown == null) open = false
                null
            }
            if (leave != null) cursor = leave
            out[p.id] = Clock(arrive, leave)
        }
        return out
    }

    private fun pauseSeconds(p: Snap): Long? = when {
        p.pauseSeconds != null -> p.pauseSeconds
        p.role == Roadbook.Role.PAUSE -> null
        else -> 0L
    }

    private fun movingSeconds(book: Roadbook, distance: Double?, relief: Relief): Long? {
        val effort = book.effort ?: return null
        if (distance == null) return null
        if (!family(book.kind, effort.mode)) return null
        return when (effort.mode) {
            TravelMode.WALK -> if (relief.qualified) (distance / effort.speedMps + relief.ascentM * OutingFigures.CLIMB_SECONDS_PER_METRE).roundToLong() else null
            TravelMode.BIKE -> (distance / effort.speedMps).roundToLong()
            TravelMode.RUN -> if (relief.known && relief.ascentM <= 30.0) (distance / effort.speedMps).roundToLong() else null
        }
    }

    private fun legOf(book: Roadbook, span: Span): Leg = Leg(
        span.from.id, span.to.id, span.distance, span.cumulative,
        span.relief.ascent, span.relief.descent, movingFigure(book, span), limits(book, span),
    )

    private fun refused(p: Snap): String {
        val gap = p.offsetM?.toInt()
        return if (gap == null) "${p.name} n'est pas sur le tracé. Aucun raccord n'est ajouté."
        else "${p.name} est à $gap m du tracé. Cet écart n'est pas un chemin, et aucun raccord n'est ajouté."
    }

    private data class Relief(val ascentM: Double, val descentM: Double, val qualified: Boolean, val known: Boolean, val ascent: OutingFigures.Figure, val descent: OutingFigures.Figure)

    private fun relief(profile: RouteProfile, from: Snap, to: Snap, distance: Double?): Relief {
        val emptyAscent = OutingFigures.Figure(OutingFigures.Kind.NOT_CALCULABLE, null, "Dénivelé non calculé sur ce tronçon.")
        val emptyDescent = OutingFigures.Figure(OutingFigures.Kind.NOT_CALCULABLE, null, "Dénivelé négatif non calculé sur ce tronçon.")
        val none = Relief(0.0, 0.0, false, false, emptyAscent, emptyDescent)
        if (distance == null) return none
        val samples = profile.legs.flatMap { it.samples }.filter { it.distanceM + 1e-6 >= from.alongM!! && it.distanceM <= to.alongM!! + 1e-6 }
        if (samples.size < 2) return none
        val gap = samples.zipWithNext().maxOf { (a, b) -> b.distanceM - a.distanceM }
        val (up, down) = RouteProfile.hysteresis(samples.map { it.elevationM })
        val (kind, text) = when {
            gap > OutingFigures.BROKEN_M -> OutingFigures.Kind.UNCERTAIN to
                "Altitudes séparées de ${gap.toInt()} m. Le total n'est pas le relief du chemin."
            gap > OutingFigures.LOOSE_M -> OutingFigures.Kind.UNCERTAIN to
                "Altitudes espacées de ${gap.toInt()} m. Total utilisable, pas une estimation serrée."
            else -> OutingFigures.Kind.JUSTIFIED_ESTIMATE to
                "Hystérésis de 3 m sur les altitudes reçues. Ce n'est pas un levé du sentier."
        }
        return Relief(
            up, down, kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE, true,
            OutingFigures.Figure(kind, up, "Dénivelé positif : $text"),
            OutingFigures.Figure(kind, down, "Dénivelé négatif : $text La descente n'entre pas dans le temps."),
        )
    }

    private fun movingFigure(book: Roadbook, span: Span): OutingFigures.Figure {
        val effort = book.effort
        val distance = span.distance
        if (distance == null) return OutingFigures.Figure(OutingFigures.Kind.NOT_CALCULABLE, null, "Distance absente : le temps n'est pas calculé.")
        if (effort == null) return OutingFigures.Figure(OutingFigures.Kind.NOT_CALCULABLE, null, "Aucune allure déclarée.")
        if (!family(book.kind, effort.mode)) {
            val why = when {
                book.kind == OutdoorKind.BIKE || book.kind == OutdoorKind.MTB ->
                    "Une allure de marche ou de course n'est pas une durée de vélo."
                effort.mode == TravelMode.BIKE -> "Une vitesse de vélo n'est pas une durée de marche."
                else -> "Cette allure n'est pas celle de la sortie déclarée."
            }
            return OutingFigures.Figure(OutingFigures.Kind.NOT_CALCULABLE, null, why)
        }
        val seconds = span.moving
        return when (effort.mode) {
            TravelMode.WALK -> if (seconds == null) OutingFigures.Figure(
                OutingFigures.Kind.NOT_CALCULABLE, null,
                "Allure déclarée sur le plat. Le relief de ce tronçon ne permet pas une durée de marche ou de montagne.",
            ) else OutingFigures.Figure(
                OutingFigures.Kind.JUSTIFIED_ESTIMATE, seconds.toDouble(),
                "Allure déclarée ${pace(effort.speedMps)}, plus 1 min par 10 m montés. Pauses, descente, terrain, météo et charge non modélisés.",
            )
            TravelMode.BIKE -> OutingFigures.Figure(
                OutingFigures.Kind.UNCERTAIN, seconds?.toDouble(),
                "Vitesse vélo déclarée, hors relief. Ce n'est pas une durée de marche ni de montagne.",
            )
            TravelMode.RUN -> if (seconds == null) OutingFigures.Figure(
                OutingFigures.Kind.NOT_CALCULABLE, null,
                "Allure de course déclarée. Elle ne démontre pas une durée dès que le relief compte, et la règle de marche n'est pas appliquée.",
            ) else OutingFigures.Figure(
                OutingFigures.Kind.UNCERTAIN, seconds.toDouble(),
                "Allure de course déclarée. Le relief de ce tronçon reste faible. La montée n'est pas modélisée comme une marche.",
            )
        }
    }

    private fun limits(book: Roadbook, span: Span): String {
        val from = span.from
        val to = span.to
        val relief = span.relief
        val bits = mutableListOf<String>()
        if (from.orderBroken || to.orderBroken) bits += "L'ordre déclaré ne suit pas le tracé."
        if (from.attach != Attach.ON_TRACE || to.attach != Attach.ON_TRACE) bits += "Un point n'est pas sur le tracé."
        if (!relief.known) bits += "Relief absent sur ce tronçon."
        else if (!relief.qualified) bits += "Relief trop lâche pour une durée."
        if (book.effort == null) bits += "Allure non déclarée."
        if (to.role == Roadbook.Role.PAUSE && to.pauseSeconds == null) bits += "Pause annoncée sans durée : les heures suivantes ne sont pas calculées."
        bits += "La descente, la charge, le terrain et la météo ne sont pas dans le temps."
        return bits.joinToString(" ")
    }

    private fun distanceOf(from: Snap, to: Snap): Double? {
        if (from.orderBroken || to.orderBroken) return null
        if (from.attach != Attach.ON_TRACE || to.attach != Attach.ON_TRACE) return null
        val a = from.alongM ?: return null
        val b = to.alongM ?: return null
        if (b + 1.0 < a) return null
        return (b - a).coerceAtLeast(0.0)
    }

    private fun family(kind: OutdoorKind, mode: TravelMode): Boolean = when (kind) {
        OutdoorKind.BIKE, OutdoorKind.MTB -> mode == TravelMode.BIKE
        OutdoorKind.RUN -> mode == TravelMode.RUN
        OutdoorKind.WALK, OutdoorKind.HIKE, OutdoorKind.TRAIL, OutdoorKind.LONG_DISTANCE -> mode == TravelMode.WALK
    }

    private fun pace(mps: Double): String {
        val secPerKm = (1000.0 / mps).roundToLong()
        val min = secPerKm / 60
        val sec = secPerKm % 60
        return "%d:%02d /km".format(min, sec)
    }

    private fun row(p: Snap, clock: Map<String, Clock>): PointRow {
        val c = clock[p.id]
        val personal = if (p.declared) {
            "Annotation personnelle. Aucune ressource de terrain n'a été vérifiée." +
                (p.note?.let { " $it" } ?: "")
        } else "Extrémité du tracé. Ce n'est pas une ressource vérifiée."
        val attachFr = when {
            p.orderBroken -> "L'ordre déclaré place ce point avant le précédent sur le tracé. Aucun retour n'est inventé."
            p.attach == Attach.NOT_ON_TRACE -> "Hors tracé. L'écart n'est pas un chemin."
            else -> "Rattaché au tracé, à ${p.offsetM?.toInt() ?: 0} m."
        }
        return PointRow(
            p.id, p.role, p.name, personal, p.attach, p.alongM, p.offsetM,
            c?.arrive, c?.leave, sunlight(p, c?.arrive), attachFr,
        )
    }

    private fun sunlight(p: Snap, arrive: Long?): String {
        if (arrive == null || p.lat == null || p.lon == null) return "Horaire absent : le jour et la nuit ne sont pas conclus."
        val day = SunlightWindows.dayWindow(p.lat, p.lon, arrive)
        val rise = day.sunriseUtcMillis
        val set = day.sunsetUtcMillis
        val limit = " Prévision astronomique seulement : ni visibilité, ni météo, ni sécurité en montagne."
        val daylight = rise != null && set != null && if (rise <= set) arrive in rise..set else arrive >= rise || arrive <= set
        return when {
            day.polarDay -> "Jour polaire au passage prévu.$limit"
            day.polarNight -> "Nuit polaire au passage prévu.$limit"
            daylight -> "Passage prévu de jour (astronomique).$limit"
            rise != null && set != null -> "Passage prévu de nuit (astronomique).$limit"
            else -> "Lever ou coucher non conclu.$limit"
        }
    }

    private fun maps(report: OfflinePreparation.Report): String {
        val trace = if (report.trace == OfflinePreparation.Trace.ON_DEVICE) "La géométrie du tracé est sur l'appareil."
        else "La géométrie retenue n'est pas celle de l'appareil."
        val map = when (report.map) {
            OfflinePreparation.MapTiles.VERIFIED -> "Les cartes locales demandées ont été lues."
            OfflinePreparation.MapTiles.PARTIAL -> "Les cartes locales ne couvrent qu'une partie du tracé."
            OfflinePreparation.MapTiles.NOT_INSTALLED -> "Les cartes locales ne sont pas installées."
            OfflinePreparation.MapTiles.UNUSABLE -> "Les cartes locales présentes sont inutilisables."
        }
        return "$trace $map L'une ne prouve pas l'autre. Aucun recalcul hors ligne n'est fait."
    }
}

/**
 * Progression observée pendant la sortie. Confirme une étape seulement si le curseur
 * l'a franchie dans un intervalle continu. Un saut, un raccourci ou une coupure ne la valident pas.
 * N'écrit aucune activité.
 */
class RoadbookFollow(private var sheet: RoadbookSheet.Sheet) {
    enum class State { AHEAD, REACHED, SKIPPED_UNCONFIRMED }

    data class StageNow(
        val id: String,
        val name: String,
        val state: State,
        val plannedArriveUtc: Long?,
        val observedAtMs: Long?,
        val deltaSeconds: Long?,
        val textFr: String,
    )

    data class View(
        val cursorM: Double?,
        val confirmedM: Double,
        val nextId: String?,
        val remainingM: Double?,
        val remainingFr: String,
        val stages: List<StageNow>,
        val balanceFr: String,
    )

    data class Snapshot(
        val confirmedM: Double = 0.0,
        val reached: Map<String, Long> = emptyMap(),
        val reachedAlong: Map<String, Double> = emptyMap(),
        val skipped: Set<String> = emptySet(),
    )

    private var confirmedM = 0.0
    private val reached = LinkedHashMap<String, Long>()
    private val reachedAlong = HashMap<String, Double>()
    private val skipped = HashSet<String>()
    private var cursor: Double? = null

    fun observe(update: LiveGuidance.Update, atMs: Long): View {
        val along = update.alongM
        cursor = along ?: cursor
        if (along == null) return view()
        val trust = trusted(update.motion.span, along)
        if (!trust) {
            attached().filter { it.alongM != null && it.alongM > confirmedM + 15.0 && it.alongM <= along + 5.0 }
                .forEach { markSkipped(it.id) }
            if (along > confirmedM) confirmedM = along
            return view()
        }
        attached().filter {
            val at = it.alongM ?: return@filter false
            at <= along + 15.0 && at >= confirmedM - 20.0 && it.id !in skipped
        }.forEach { confirm(it.id, it.alongM!!, atMs) }
        if (along > confirmedM) confirmedM = along
        return view()
    }

    fun snapshot() = Snapshot(confirmedM, reached.toMap(), reachedAlong.toMap(), skipped.toSet())

    fun restore(s: Snapshot) {
        confirmedM = s.confirmedM
        reached.clear(); reached.putAll(s.reached)
        reachedAlong.clear(); reachedAlong.putAll(s.reachedAlong)
        skipped.clear(); skipped += s.skipped
        cursor = null
    }

    /** Après une édition du roadbook : garde seulement les confirmations dont le point et sa distance n'ont pas bougé. */
    fun retarget(next: RoadbookSheet.Sheet): View {
        sheet = next
        val alongOf = next.points.associate { it.id to it.alongM }
        val keep = reached.keys.filter { id ->
            val now = alongOf[id]
            val was = reachedAlong[id]
            now != null && was != null && abs(now - was) <= 15.0
        }.toSet()
        reached.keys.toList().filter { it !in keep }.forEach { reached.remove(it); reachedAlong.remove(it) }
        skipped.retainAll { alongOf[it] != null }
        return view()
    }

    fun view(): View {
        val stages = sheet.points.filter { it.attach == RoadbookSheet.Attach.ON_TRACE && it.alongM != null }.map { p ->
            val state = when {
                p.id in reached -> State.REACHED
                p.id in skipped || (p.alongM!! + 15.0 < confirmedM && p.id !in reached) -> State.SKIPPED_UNCONFIRMED
                else -> State.AHEAD
            }
            val observed = reached[p.id]
            val planned = p.arriveUtcMillis
            val delta = if (observed != null && planned != null) (observed - planned) / 1000 else null
            StageNow(p.id, p.name, state, planned, observed, delta, stageText(p.name, state, delta))
        }
        val next = stages.firstOrNull { it.state == State.AHEAD }?.let { s -> sheet.points.first { it.id == s.id } }
        val remaining = if (cursor != null && next?.alongM != null) (next.alongM - cursor!!).coerceAtLeast(0.0) else null
        val remainingFr = when {
            cursor == null -> "Position sur le tracé inconnue."
            next == null -> "Plus d'étape à venir sur le roadbook."
            else -> "Prochaine étape, ${next.name}, dans ${remaining!!.toInt()} m sur le tracé prévu. Ce n'est pas la distance du journal."
        }
        return View(cursor, confirmedM, next?.id, remaining, remainingFr, stages, balance(stages))
    }

    private fun trusted(span: GuidanceMotion.Span, along: Double): Boolean = when (span) {
        GuidanceMotion.Span.MEASURED -> true
        GuidanceMotion.Span.STILL, GuidanceMotion.Span.ANCHOR -> along - confirmedM <= 25.0
        GuidanceMotion.Span.GAP, GuidanceMotion.Span.JUMP, GuidanceMotion.Span.DISCONTINUOUS -> false
    }

    private fun attached() = sheet.points.filter { it.attach == RoadbookSheet.Attach.ON_TRACE && it.alongM != null }

    private fun confirm(id: String, along: Double, atMs: Long) {
        if (id in skipped || id in reached) return
        reached[id] = atMs
        reachedAlong[id] = along
    }

    private fun markSkipped(id: String) {
        if (id in reached) return
        skipped += id
    }

    private fun stageText(name: String, state: State, delta: Long?): String = when (state) {
        State.REACHED -> when {
            delta == null -> "$name confirmée. L'heure prévue manque : l'écart n'est pas inventé."
            delta > 60 -> "$name confirmée, en retard de ${delta / 60} min."
            delta < -60 -> "$name confirmée, en avance de ${-delta / 60} min."
            else -> "$name confirmée, à l'heure prévue (à une minute près)."
        }
        State.SKIPPED_UNCONFIRMED -> "$name non confirmée : le curseur l'a dépassée sans franchissement continu. L'horaire constaté n'est pas inventé."
        State.AHEAD -> "$name encore à venir."
    }

    private fun balance(stages: List<StageNow>): String {
        val reachedN = stages.count { it.state == State.REACHED }
        val skippedN = stages.count { it.state == State.SKIPPED_UNCONFIRMED }
        val aheadN = stages.count { it.state == State.AHEAD }
        val comparable = stages.mapNotNull { it.deltaSeconds }
        val drift = if (comparable.isEmpty()) "Aucun écart d'horaire comparable."
        else {
            val sum = comparable.sum()
            if (sum >= 0) "Écart cumulé des étapes comparables : ${sum / 60} min de retard."
            else "Écart cumulé des étapes comparables : ${-sum / 60} min d'avance."
        }
        return "$reachedN confirmée(s), $skippedN non confirmée(s), $aheadN à venir. $drift Le journal d'activité n'est pas modifié."
    }
}
