package com.programmesport.nav

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Guidage le long d'un itinéraire, côté moteur (aucun GPS, aucune carte, aucun son ici : Work fournit les positions et l'affichage).
 *
 * - Position par CONTINUITÉ ([RouteIndex.candidates] + fenêtre autour de la dernière position) : circuits, allers-retours, croisements.
 * - Hors itinéraire avec HYSTÉRÉSIS : entrée après `offEnterFixes` positions ET `offEnterS` secondes au-delà du seuil d'entrée,
 *   sortie sous un seuil plus bas ; seuils élargis par la précision annoncée. Une position imprécise n'est jamais une alerte.
 * - Prochaine manœuvre : virages DÉDUITS DE LA GÉOMÉTRIE (angle mesuré), étapes, tronçons non reliés, arrivée. Aucun nom de rue inventé.
 * - Heure d'arrivée : vitesse mesurée par [GuidanceMotion], ou allure fournie explicitement. Les deux sources restent distinctes.
 *   Une durée sans déplacement, une coupure, un saut ou un retour hors continuité ne deviennent pas cette vitesse.
 *   Sinon null, avec la raison.
 * - Pause / reprise : le temps immobile n'est pas du mouvement, y compris avant l'alerte de pause.
 *   [hold] est la pause demandée. [snapshot]/[restore] reprend un parcours sans compter l'interruption.
 * - Retour au départ : distance en revenant par l'itinéraire, en continuant une boucle, et à vol d'oiseau (signalée comme telle).
 */
class LiveGuidance private constructor(private val geometry: GuidanceRouteGeometry, val options: Options) {
    constructor(route: RunningRoute, options: Options = Options()) : this(GuidanceRouteGeometry(route), options)
    val route: RunningRoute = geometry.route
    data class Options(val baseToleranceM: Double = 25.0, val maxAccuracyM: Double = 50.0, val offEnterM: Double = 40.0, val offExitM: Double = 25.0,
                       val offEnterFixes: Int = 2, val offEnterS: Long = 8, val maxSpeedMps: Double = 30.0, val backtrackM: Double = 60.0,
                       val pauseRadiusM: Double = 15.0, val pauseAfterS: Long = 60, val resumeM: Double = 25.0,
                       val etaMinMovingM: Double = 500.0, val etaMinMovingS: Long = 120, val turnMinDeg: Double = 35.0, val finishM: Double = 30.0,
                       val plannedSpeedMps: Double? = null)
    data class Fix(val lat: Double, val lon: Double, val timeMs: Long, val accuracyM: Double? = null) {
        /** Jamais de coordonnées dans les journaux ni les messages d'erreur (D-PRIV-01). */
        override fun toString() = "Fix(timeMs=$timeMs, accuracyM=$accuracyM, position=<masquée>)"
    }
    enum class State { WAITING_START, ON_ROUTE, OFF_ROUTE, PAUSED, FINISHED }
    enum class ManeuverKind { SLIGHT_LEFT, LEFT, SHARP_LEFT, SLIGHT_RIGHT, RIGHT, SHARP_RIGHT, U_TURN, WAYPOINT, LEG_GAP, FINISH }
    data class Maneuver(val atM: Double, val kind: ManeuverKind, val angleDeg: Double? = null, val label: String? = null)
    enum class Alert { OFF_ROUTE, BACK_ON_ROUTE, PAUSED, RESUMED, WAYPOINT_REACHED, FINISHED, FIX_IGNORED_LOW_ACCURACY, FIX_IGNORED_TIME, FIX_IGNORED_INVALID, JUMP_REJECTED,
        /** v7 : retour sur l'itinéraire AILLEURS que la dernière position (raccourci, demi-tour, reprise plus loin), confirmé par 3 positions cohérentes. */
        REJOINED }
    enum class EtaSource { MEASURED, PLANNED_SPEED }
    data class Eta(val seconds: Long, val source: EtaSource)
    data class ReturnToStart(val backAlongRouteM: Double, val forwardLoopM: Double?, val straightLineM: Double, val recommendFr: String)
    data class Update(val state: State, val alongM: Double?, val remainingM: Double?, val offsetM: Double?, val next: Maneuver?, val toNextM: Double?,
                      val eta: Eta?, val etaWhyNotFr: String?, val movingS: Long, val movingM: Double, val alerts: List<Alert>, val returnToStart: ReturnToStart?,
                      val motion: GuidanceMotion.Reading)
    /** État minimal persistable (parcours interrompu : processus tué, téléphone redémarré). Les champs de fin ont une valeur par défaut : un ancien instantané reste lisible. */
    data class Snapshot(val routeKey: String, val alongM: Double?, val state: State, val movingMs: Long, val movingM: Double, val lastTimeMs: Long?,
                        val reachedWaypoints: Set<String>, val recoveredUnmeasuredM: Double = 0.0, val gapCount: Int = 0)

    private val idx = RouteIndex(this.route)
    val lengthM get() = idx.lengthM
    val maneuvers: List<Maneuver> = Maneuvers.of(this.route, idx, options.turnMinDeg)
    private val start = idx.legs.firstOrNull()?.points?.firstOrNull()
    private val end = idx.legs.lastOrNull()?.points?.lastOrNull()
    private val closedLoop = start != null && end != null && hav(start, end) < 100.0

    private var along: Double? = null; private var state = State.WAITING_START
    private var lastTime: Long? = null; private var lastProgressTime: Long? = null
    private var offCount = 0; private var offSince: Long? = null
    private var anchor: GeoPoint? = null; private var anchorTime: Long? = null
    private val ledger = GuidanceMotion(options.maxSpeedMps)
    private var announcePause = false
    private val reached = HashSet<String>()
    private val reacq = ArrayList<Double>()
    private var backwardVotes = 0
    private fun retireProjectionProof() { reacq.clear(); backwardVotes = 0 }
    private fun rejectSpatialProof(timeMs: Long) {
        retireProjectionProof()
        // A fresh refused position breaks the measurable interval. An old callback has
        // no authority to cut the current acquisition, just as it cannot move its cursor.
        if (lastTime?.let {timeMs > it} != false) ledger.breakAnchor()
    }

    fun snapshot() = Snapshot(geometry.key, along, state, ledger.movingMs, ledger.movingM, lastTime, reached.toSet(), ledger.recoveredUnmeasuredM, ledger.gapCount)

    /** Pause demandée. Le temps qui suit n'est pas du mouvement, même avant l'ancienne attente de détection. */
    fun hold() {
        retireProjectionProof()
        if (state == State.FINISHED || state == State.WAITING_START) return
        state = State.PAUSED
        announcePause = true
        ledger.breakAnchor()
    }

    fun motion(): GuidanceMotion.Reading = ledger.reading()

    fun feed(f: Fix): Update {
        val alerts = mutableListOf<Alert>()
        val p = GeoPoint(f.lat, f.lon)
        if (!p.valid()) { rejectSpatialProof(f.timeMs); return out(alerts + Alert.FIX_IGNORED_INVALID, null) }
        if (f.accuracyM != null && (!f.accuracyM.isFinite() || f.accuracyM < 0.0 || f.accuracyM > options.maxAccuracyM)) {
            rejectSpatialProof(f.timeMs); return out(alerts + Alert.FIX_IGNORED_LOW_ACCURACY, null)
        }
        val lt = lastTime
        if (lt != null && f.timeMs <= lt) { retireProjectionProof(); return out(alerts + Alert.FIX_IGNORED_TIME, null) }
        val dtS = if (lt == null) 0.0 else (f.timeMs - lt) / 1000.0
        if (dtS > GuidanceMotion.MAX_MEASURED_GAP_S) retireProjectionProof()
        val acc = f.accuracyM ?: 10.0
        if (state == State.FINISHED) { lastTime = f.timeMs; return out(alerts, null) }

        // Pause : immobile dans un petit rayon pendant assez longtemps.
        val a = anchor
        if (a == null || hav(a, p) > options.pauseRadiusM + acc / 2) { anchor = p; anchorTime = f.timeMs
            if (state == State.PAUSED && (a == null || hav(a, p) > options.resumeM)) { state = if (offCount >= options.offEnterFixes) State.OFF_ROUTE else State.ON_ROUTE; alerts += Alert.RESUMED; lastProgressTime = f.timeMs }
        } else if (state != State.PAUSED && state != State.WAITING_START && f.timeMs - anchorTime!! >= options.pauseAfterS * 1000) {
            state = State.PAUSED; alerts += Alert.PAUSED
        }

        // Rattachement par continuité.
        val tol = maxOf(options.baseToleranceM, 1.5 * acc)
        val prev = along
        val search = maxOf(tol, options.offEnterM + acc) * 2
        val cands = idx.candidates(p, search)
        val chosen: RouteIndex.RoutePosition? = if (prev == null) cands.filter { it.offsetM <= tol }.minByOrNull { it.distanceM }
        else {
            val maxAdv = options.maxSpeedMps * dtS + tol + 50.0
            val win = cands.filter { it.distanceM >= prev - options.backtrackM && it.distanceM <= prev + maxAdv }
            val best = win.minOfOrNull { it.offsetM }
            // Passages quasi aussi proches (aller-retour, croisement) : on préfère continuer dans le sens du parcours ;
            // un recul n'est retenu que s'il n'existe aucun passage vers l'avant (demi-tour réel, D-NAV-02).
            val near = if (best == null) emptyList() else win.filter { it.offsetM <= best + maxOf(8.0, acc) }
            GuidancePassages.choose(near, prev, tol, options.backtrackM)
        }
        val onGeometry = cands.filter { it.offsetM <= tol }
        val closestOffset = onGeometry.minOfOrNull { it.offsetM }
        val equallyNear = if (closestOffset == null) emptyList() else onGeometry.filter {
            it.offsetM <= closestOffset + maxOf(8.0, acc)
        }
        val separatePassages = GuidancePassages.hasSeparatePassages(equallyNear, tol, options.backtrackM)
        val ambiguousPending = prev != null && separatePassages && (chosen == null || equallyNear.none {
            abs(it.distanceM - prev) <= maxOf(2 * tol, options.backtrackM)
        })
        var rejoined = false
        // Ré-accrochage (D-NAV-01/02) : sur la géométrie mais hors de la fenêtre de continuité (raccourci, demi-tour long).
        var picked = chosen.takeUnless { ambiguousPending }
        if (prev != null && picked == null) {
            val onRoute = equallyNear
            // Three copies of an unresolved crossing are still the same ambiguity.
            if (onRoute.isEmpty() || separatePassages) reacq.clear() else {
                val ref = reacq.lastOrNull() ?: prev
                val c = onRoute.minBy { abs(it.distanceM - ref) }
                val step = options.maxSpeedMps * dtS + tol + 50.0
                if (reacq.isNotEmpty() && abs(c.distanceM - reacq.last()) > step) reacq.clear()
                reacq += c.distanceM
                if (reacq.size >= GuidancePassages.CONFIRM_FIXES) { picked = c; rejoined = true; reacq.clear() }
            }
        } else reacq.clear()
        // One backward fix is not proof that the person changed direction. Retire this
        // tentative interval instead of later turning its return into measured progress.
        var backwardPending = false
        if (!ambiguousPending && prev != null && chosen != null && chosen.distanceM < prev - GuidancePassages.NOISE_BACK_M) {
            backwardVotes++
            if (backwardVotes < GuidancePassages.CONFIRM_FIXES) { picked = null; backwardPending = true }
            else { rejoined = true; backwardVotes = 0 }
        } else backwardVotes = 0
        val chosenFinal = picked
        val offset = chosenFinal?.offsetM ?: chosen?.takeIf { backwardPending }?.offsetM ?: nearestOffset(p)
        if (prev == null) {
            if (chosenFinal == null) { lastTime = f.timeMs; return out(alerts, offset) }
            state = State.ON_ROUTE; lastProgressTime = f.timeMs
        }
        // Hystérésis hors itinéraire (seuils élargis par la précision).
        val enter = options.offEnterM + acc; val exit = options.offExitM + acc / 2
        if (ambiguousPending || backwardPending && chosen != null && chosen.offsetM <= enter) {
            // The position is on a plausible passage: do not invent an off-route alert
            // while its direction is unresolved. The motion ledger remains disconnected.
            alerts += Alert.JUMP_REJECTED
        } else if (chosenFinal == null || chosenFinal.offsetM > enter) {
            offCount++; if (offSince == null) offSince = f.timeMs
            if (state == State.ON_ROUTE && offCount >= options.offEnterFixes && f.timeMs - offSince!! >= options.offEnterS * 1000) { state = State.OFF_ROUTE; alerts += Alert.OFF_ROUTE }
            if (cands.isNotEmpty() && chosenFinal == null && prev != null && cands.any { it.offsetM <= tol }) alerts += Alert.JUMP_REJECTED
        } else if (chosenFinal.offsetM <= exit) {
            if (state == State.OFF_ROUTE) { state = State.ON_ROUTE; alerts += Alert.BACK_ON_ROUTE }
            offCount = 0; offSince = null
        }
        // Progression du curseur. La distance mesurée est décidée ensuite : un trou ne la crédite pas.
        if (chosenFinal != null && chosenFinal.offsetM <= enter) {
            along = chosenFinal.distanceM
            if (rejoined) alerts += Alert.REJOINED
        }
        if (announcePause) { alerts += Alert.PAUSED; announcePause = false }
        val placed = chosenFinal != null && chosenFinal.offsetM <= enter
        ledger.onFix(f.timeMs, along, onRoute = placed, rejoined = rejoined, paused = state == State.PAUSED && placed)
        val cur = along
        if (cur != null && placed) {
            maneuvers.filter { it.kind == ManeuverKind.WAYPOINT && it.atM <= cur + tol && it.label !in reached &&
                (prev == null || it.atM > prev - tol) &&
                (ledger.span == GuidanceMotion.Span.MEASURED || it.atM >= cur - tol) }
                .forEach { reached += it.label!!; alerts += Alert.WAYPOINT_REACHED }
            if (end != null && cur >= lengthM - options.finishM && hav(p, end) <= options.finishM + acc) { state = State.FINISHED; alerts += Alert.FINISHED }
        }
        lastTime = f.timeMs
        return out(alerts, offset, p)
    }

    private fun nearestOffset(p: GeoPoint): Double? = idx.candidates(p, 500.0).minOfOrNull { it.offsetM }

    private fun out(alerts: List<Alert>, offset: Double?, p: GeoPoint? = null): Update {
        val cur = along
        val next = cur?.let { c -> maneuvers.firstOrNull { it.atM > c + 5.0 } }
        val remaining = cur?.let { (lengthM - it).coerceAtLeast(0.0) }
        val movingS = ledger.movingMs / 1000
        val arrival = GuidanceMotion.arrival(
            remaining, ledger.reading(), options.plannedSpeedMps, options.etaMinMovingM, options.etaMinMovingS, state == State.FINISHED,
        )
        val eta = arrival.seconds?.let { seconds ->
            Eta(seconds, if (arrival.source == GuidanceMotion.Source.PLANNED) EtaSource.PLANNED_SPEED else EtaSource.MEASURED)
        }
        val why = arrival.whyNotFr
        val rts = if (cur != null && p != null && start != null) {
            val fwd = if (closedLoop) remaining!! else null
            val back = cur
            ReturnToStart(back, fwd, hav(p, start), when {
                fwd != null && fwd < back -> "Boucle : continuer est plus court (${fwd.toInt()} m) que revenir sur vos pas (${back.toInt()} m)."
                else -> "Revenir par l'itinéraire : ${back.toInt()} m. La distance à vol d'oiseau n'est pas un chemin."
            })
        } else null
        return Update(state, cur, remaining, offset, next, next?.let { it.atM - cur!! }, eta, why, movingS, ledger.movingM, alerts, rts, ledger.reading())
    }

    companion object {
        fun routeKey(r: RunningRoute): String = com.programmesport.OfflineCoverage.geometryKey(r)
        /** Reprise d'un parcours interrompu ; refus si l'itinéraire a changé depuis l'instantané. */
        fun restore(route: RunningRoute, s: Snapshot, options: Options = Options()): LiveGuidance? {
            val geometry = GuidanceRouteGeometry(route)
            if (geometry.key != s.routeKey) return null
            return LiveGuidance(geometry, options).also { g -> g.along = s.alongM; g.state = if (s.state == State.FINISHED) State.FINISHED else if (s.alongM == null) State.WAITING_START else State.PAUSED
                g.ledger.restore(s.movingMs, s.movingM, s.recoveredUnmeasuredM, s.gapCount, s.alongM, s.lastTimeMs); g.lastTime = s.lastTimeMs; g.reached += s.reachedWaypoints }
        }
        internal fun hav(a: GeoPoint, b: GeoPoint): Double {
            val r = 6_371_008.8; val dLat = Math.toRadians(b.lat - a.lat); val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).let { it * it } + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).let { it * it }
            return 2 * r * atan2(sqrt(h), sqrt(1 - h))
        }
    }
}

/** Manœuvres déduites de la géométrie (angle mesuré sur ±25 m), étapes situées le long du parcours, tronçons non reliés, arrivée. */
internal object Maneuvers {
    fun of(route: RunningRoute, idx: RouteIndex, minDeg: Double): List<LiveGuidance.Maneuver> {
        val out = mutableListOf<LiveGuidance.Maneuver>()
        val step = 10.0; val arm = 25.0
        idx.legs.forEach { leg ->
            if (leg.index > 0) out += LiveGuidance.Maneuver(leg.startM, LiveGuidance.ManeuverKind.LEG_GAP, label = "Tronçon non relié")
            var d = leg.startM + arm; var lastTurn = -1e9
            while (d <= leg.endM - arm) {
                val a = idx.pointAt(d - arm)!!.point; val m = idx.pointAt(d)!!.point; val b = idx.pointAt(d + arm)!!.point
                val t = turn(a, m, b)
                if (abs(t) >= minDeg) {
                    // Sommet local du virage : on garde l'angle le plus fort dans une fenêtre de 2 × arm.
                    val last = out.lastOrNull()
                    if (last != null && d - lastTurn < 2 * arm && last.angleDeg != null) { if (abs(t) > abs(last.angleDeg)) out[out.size - 1] = LiveGuidance.Maneuver(d, kind(t), t) }
                    else out += LiveGuidance.Maneuver(d, kind(t), t)
                    lastTurn = d
                }
                d += step
            }
        }
        // Étapes : position par continuité dans l'ordre du parcours (une étape repassée n'est pas rattachée à l'aller).
        var cursor = 0.0
        route.waypoints.forEach { w ->
            val c = idx.candidates(w.point, 50.0).filter { it.distanceM >= cursor - 1 }.minByOrNull { it.distanceM }
            if (c != null) { out += LiveGuidance.Maneuver(c.distanceM, LiveGuidance.ManeuverKind.WAYPOINT, label = w.label); cursor = c.distanceM }
        }
        if (idx.lengthM > 0) out += LiveGuidance.Maneuver(idx.lengthM, LiveGuidance.ManeuverKind.FINISH)
        return out.sortedBy { it.atM }
    }
    private fun bearing(a: GeoPoint, b: GeoPoint): Double {
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat); val dl = Math.toRadians(com.programmesport.map.GeoWrap.deltaLon(a.lon, b.lon))
        return Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)))
    }
    /** Angle de virage signé, positif à droite. */
    fun turn(a: GeoPoint, m: GeoPoint, b: GeoPoint): Double { var t = bearing(m, b) - bearing(a, m); while (t > 180) t -= 360; while (t < -180) t += 360; return t }
    private fun kind(t: Double) = when {
        abs(t) >= 160 -> LiveGuidance.ManeuverKind.U_TURN
        t >= 110 -> LiveGuidance.ManeuverKind.SHARP_RIGHT; t >= 60 -> LiveGuidance.ManeuverKind.RIGHT; t > 0 -> LiveGuidance.ManeuverKind.SLIGHT_RIGHT
        t <= -110 -> LiveGuidance.ManeuverKind.SHARP_LEFT; t <= -60 -> LiveGuidance.ManeuverKind.LEFT; else -> LiveGuidance.ManeuverKind.SLIGHT_LEFT
    }
}
