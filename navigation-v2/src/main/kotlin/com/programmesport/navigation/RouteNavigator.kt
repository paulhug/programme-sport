package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Suivi d'un itinéraire à partir de positions datées (contrat docs/contracts/NAVIGATION-V2.md).
 *
 * Principe : la position retenue est choisie par CONTINUITÉ, pas par simple proximité. Entre deux
 * positions, on ne peut avancer que de ce que permet une vitesse plausible ; un endroit traversé
 * deux fois (Ceillac sur le trek public, un aller-retour) garde donc le passage en cours. Changer
 * de partie de l'itinéraire (raccourci, reprise ailleurs) exige plusieurs positions concordantes.
 *
 * Invariants :
 * - aucune géométrie inventée : progression, étapes et guidage viennent des points du tracé ; deux
 *   tronçons non reliés le restent ; le retour sur le parcours est une direction, pas un chemin ;
 * - aucune horloge lue, aucun réseau, aucun journal : le temps vient des positions ;
 * - hors tracé, la progression n'avance pas ;
 * - une position imprécise, invalide ou en retard est comptée et signalée, jamais utilisée en silence.
 *
 * Non thread-safe : un navigateur par session, appelé depuis un seul fil (celui qui reçoit les positions).
 */
class RouteNavigator(
    val route: RunningRoute,
    val config: NavigationConfig = NavigationConfig.forTravel(route.travel),
    val index: RouteIndex = RouteIndex(route),
    /** Point de départ attendu le long du parcours (reprendre une navigation interrompue). */
    startHintM: Double = 0.0,
) {
    val waypoints: List<WaypointPlacement> = placeWaypoints(route, index, config)
    /** Écarts réels entre la fin d'un tronçon et le début du suivant (m), calculés une fois. */
    val legGaps: List<Double> = index.legs.zipWithNext { a, b -> RouteIndex.haversine(a.points.last(), b.points.first()) }

    private var lastSeen: PositionFix? = null
    private var lastUsed: PositionFix? = null
    private var progress: Double? = null
    private var hint = startHintM.coerceIn(0.0, index.lengthM)
    private var status = TrackStatus.WAITING
    private var signal = SignalState.NONE
    private var offCount = 0
    private val votes = mutableListOf<RouteIndex.RoutePosition>()
    private var travelled = 0.0
    private var anchor: GeoPoint? = null
    /** Repère le long du parcours pour la distance vécue : un pas ne compte que s'il dépasse le bruit. */
    private var alongAnchor: Double? = null
    private val reached = HashSet<Int>()
    private val skipped = HashSet<Int>()
    private var finished = false
    private var lastPoint: GeoPoint? = null
    /** Vitesse le long du parcours (m/s), moyenne glissante : sert à prévoir où l'on doit être. */
    private var pace: Double? = null
    private var lastPace: PositionFix? = null
    /** Dernière position où la progression a réellement avancé : la fenêtre d'avance grandit tant qu'on stagne. */
    private var advanceFix: PositionFix? = null
    private var lastState: NavigationState = snapshot(FixOutcome.NONE, null, null, null, null, emptyList())

    val state: NavigationState get() = lastState

    /** Une nouvelle position. Renvoie l'état complet après traitement. */
    fun update(fix: PositionFix): NavigationState {
        val events = mutableListOf<NavigationEvent>()
        val accuracyOk = fix.accuracyM == null || (fix.accuracyM.isFinite() && fix.accuracyM >= 0)
        if (!fix.point.valid() || !accuracyOk) return keep(FixOutcome.REJECTED_INVALID)
        lastSeen?.let { previous ->
            val dt = elapsedMs(previous, fix) ?: return keep(FixOutcome.REJECTED_CLOCK_MISMATCH)
            if (dt < 0) return keep(FixOutcome.REJECTED_OUT_OF_ORDER)
            if (dt == 0L) return keep(FixOutcome.DUPLICATE)
        }
        if (signal == SignalState.LOST) events += NavigationEvent.SignalBack
        lastSeen = fix
        if (fix.approximate) {
            signal = SignalState.IMPRECISE
            // Même règle que Work : une position approximative montre où l'on est et à quelle
            // distance du tracé, mais ne fait ni avancer ni reculer la progression.
            val nearest = index.nearest(fix.point)
            return publish(FixOutcome.APPROXIMATE_ONLY, null, nearest?.offsetM, null, null, events, fix.point)
        }
        val accuracy = fix.accuracyM ?: config.unknownAccuracyM
        if (accuracy == null) {
            signal = SignalState.IMPRECISE
            val nearest = index.nearest(fix.point)
            return publish(FixOutcome.REJECTED_NO_ACCURACY, null, nearest?.offsetM, null, null, events, fix.point)
        }
        if (accuracy > config.rejectAccuracyM) {
            signal = SignalState.IMPRECISE
            return publish(FixOutcome.REJECTED_IMPRECISE, null, lastState.distanceToRouteM, null, null, events, fix.point)
        }
        signal = SignalState.GOOD

        val credit = minOf(accuracy, config.accuracyCreditM)
        val onT = config.onRouteM + credit
        val offT = config.offRouteM + credit
        val reason = { offset: Double? -> StatusReason(offset, onT, offT, fix.accuracyM) }
        val candidates = index.candidates(fix.point, maxOf(config.searchRadiusM, offT))
        val sinceUsed = lastUsed?.let { elapsedMs(it, fix) }
        val current = progress
        lastUsed = fix

        // 1. Acquisition (première position, ou reprise après une longue interruption).
        if (current == null || (sinceUsed != null && sinceUsed > config.longGapMs)) {
            val from = current ?: hint
            // Passages à portée ; le premier qui suit le point de départ attendu, et dans ce passage
            // le point le plus proche (un endroit traversé deux fois garde l'ordre du parcours).
            val usable = candidates.filter { it.offsetM <= offT }
            val good = usable.filter { it.offsetM <= (usable.minOf { c -> c.offsetM }) + onT }
            val passes = passes(good, 2 * offT)
            val chosen = (passes.firstOrNull { pass -> pass.last().distanceM >= from - config.backtrackM } ?: passes.minByOrNull { pass -> abs(pass.first().distanceM - from) })
                ?.minByOrNull { it.offsetM }
            if (chosen != null) {
                votes.clear()
                // Reprise après une longue interruption, loin de là où l'on était : c'est un recalage
                // (les étapes entre les deux ne sont pas annoncées comme atteintes).
                val plausible = current == null || abs(chosen.distanceM - current) <= config.maxSpeedMps * (sinceUsed ?: 0L) / 1000.0 + accuracy + 10.0
                if (current != null && !plausible) relocate(current, chosen.distanceM, events)
                return accept(chosen, fix, onT, offT, reason(chosen.offsetM), events, previous = current, relocated = current != null && !plausible)
            }
            return leave(fix, candidates, offT, reason, events)
        }

        // 2. Suivi : seul un passage atteignable depuis la dernière position RETENUE est candidat
        // (après un détour, on peut rejoindre l'itinéraire plus loin sans « saut »).
        val dtS = ((advanceFix?.let { elapsedMs(it, fix) } ?: sinceUsed) ?: 0L) / 1000.0
        // Avancée possible : vitesse maximale plausible × temps, plus la précision annoncée. Une marge
        // plus large ferait sauter la progression sur la branche suivante d'un lacet.
        val maxAdvance = config.maxSpeedMps * dtS + accuracy + 10.0
        // Reculer le long du parcours n'est permis que dans la marge du bruit : au-delà, c'est un
        // recalage à confirmer. Sinon, juste après un demi-tour, le passage « aller » (même chemin,
        // juste derrière) aspirerait la progression à reculons.
        val low = current - maxOf(config.backtrackM, accuracy)
        val high = current + maxAdvance
        val inWindow = candidates.filter { it.distanceM in low..high }
        // Proximité ET position attendue d'après la vitesse récente : 1 m d'écart au tracé pèse comme
        // 4 m d'écart à la position attendue. Départage le chemin commun d'un aller-retour et les
        // branches voisines d'un lacet (réglage mesuré par NavigationBench).
        val dtPace = (lastPace?.let { elapsedMs(it, fix) } ?: 0L) / 1000.0
        val expected = current + (fix.speedMps ?: pace ?: 0.0).coerceIn(0.0, config.maxSpeedMps) * dtPace
        val best = inWindow.minByOrNull { it.offsetM + 0.25 * abs(it.distanceM - expected) }
        if (best != null && best.offsetM <= offT) {
            votes.clear()
            return accept(best, fix, onT, offT, reason(best.offsetM), events, previous = current)
        }

        // 3. Sur une AUTRE partie de l'itinéraire : on ne saute qu'après confirmation.
        val elsewhere = candidates.filter { it.distanceM !in low..high && it.offsetM <= onT }.minByOrNull { it.offsetM }
        if (elsewhere != null) {
            val previousVote = votes.lastOrNull()
            if (previousVote == null || abs(elsewhere.distanceM - previousVote.distanceM) > maxAdvance + 2 * onT) votes.clear()
            votes += elsewhere
            if (votes.size >= config.relocateConfirmFixes) {
                votes.clear()
                relocate(current, elsewhere.distanceM, events)
                return accept(elsewhere, fix, onT, offT, reason(elsewhere.offsetM), events, previous = current, relocated = true)
            }
            status = TrackStatus.REACQUIRING
            offCount = 0
            return publish(FixOutcome.USED, null, elsewhere.offsetM, reason(elsewhere.offsetM), rejoinFrom(fix.point, candidates), events, fix.point)
        }
        votes.clear()
        return leave(fix, candidates, offT, reason, events)
    }

    /**
     * Le temps passe sans position (fil de l'écran, toutes les secondes par exemple). `nowMonotonicNanos`
     * doit venir de la même horloge que [PositionFix.monotonicNanos] quand celle-ci est fournie.
     */
    fun tick(nowMillis: Long? = null, nowMonotonicNanos: Long? = null): NavigationState {
        val seen = lastSeen ?: return lastState
        val age = when {
            nowMonotonicNanos != null && seen.monotonicNanos != null -> (nowMonotonicNanos - seen.monotonicNanos) / 1_000_000
            nowMillis != null && seen.timeMillis != null -> nowMillis - seen.timeMillis
            else -> return lastState
        }
        val events = mutableListOf<NavigationEvent>()
        val next = when {
            age >= config.lostAfterMs -> SignalState.LOST
            age >= config.staleAfterMs -> SignalState.STALE
            else -> signal
        }
        if (next == SignalState.LOST && signal != SignalState.LOST) events += NavigationEvent.SignalLost
        if (next == signal && events.isEmpty()) return lastState
        signal = next
        lastState = lastState.copy(signal = signal, events = events)
        return lastState
    }

    private fun relocate(from: Double, to: Double, events: MutableList<NavigationEvent>) {
        events += NavigationEvent.Relocated(from, to)
        waypoints.forEach { w ->
            val d = w.distanceM ?: return@forEach
            if (d in minOf(from, to)..maxOf(from, to) && w.order !in reached) skipped += w.order
        }
    }

    private fun accept(
        at: RouteIndex.RoutePosition,
        fix: PositionFix,
        onT: Double,
        offT: Double,
        reason: StatusReason,
        events: MutableList<NavigationEvent>,
        previous: Double?,
        relocated: Boolean = false,
    ): NavigationState {
        val jitter = maxOf(10.0, fix.accuracyM ?: config.unknownAccuracyM ?: 10.0)
        val p = if (!relocated && previous != null && at.distanceM < previous && previous - at.distanceM < jitter) previous else at.distanceM
        if (previous != null && !relocated) {
            val dt = lastPace?.let { elapsedMs(it, fix) }?.let { it / 1000.0 }
            if (dt != null && dt > 0) {
                val v = ((p - previous) / dt).coerceIn(0.0, config.maxSpeedMps)
                pace = pace?.let { it * 0.7 + v * 0.3 } ?: v
            }
        } else if (relocated) pace = null
        lastPace = fix
        if (previous == null || relocated || p > previous + 0.5) advanceFix = fix
        // Distance vécue sur le tracé : l'avancée le long de l'itinéraire (le bruit latéral ne s'additionne pas).
        // Après un recalage, le trajet réel entre les deux points est inconnu : il n'est pas compté.
        val step = alongAnchor?.let { abs(p - it) }
        if (relocated || step == null) alongAnchor = p
        else if (step > maxOf(10.0, fix.accuracyM ?: config.unknownAccuracyM ?: 10.0)) { travelled += step; alongAnchor = p }
        anchor = fix.point
        progress = p
        val wasOff = status == TrackStatus.OFF_ROUTE
        status = if (at.offsetM <= onT) TrackStatus.ON_ROUTE else TrackStatus.DRIFTING
        offCount = 0
        if (wasOff) events += NavigationEvent.BackOnRoute
        waypoints.forEach { w ->
            val d = w.distanceM ?: return@forEach
            if (w.order !in reached && w.order !in skipped && p >= d - config.waypointReachedM) {
                reached += w.order; events += NavigationEvent.WaypointReached(w)
            }
        }
        if (!finished && p >= index.lengthM - config.waypointReachedM) { finished = true; events += NavigationEvent.Finished }
        return publish(FixOutcome.USED, at.copy(distanceM = p), at.offsetM, reason, null, events, fix.point)
    }

    private fun leave(
        fix: PositionFix,
        candidates: List<RouteIndex.RoutePosition>,
        offT: Double,
        reason: (Double?) -> StatusReason,
        events: MutableList<NavigationEvent>,
    ): NavigationState {
        travel(fix.point, fix.accuracyM ?: config.unknownAccuracyM ?: 10.0)
        val rejoin = rejoinFrom(fix.point, candidates)
        val offset = rejoin?.straightLineM
        offCount++
        val confirmed = offCount >= config.offRouteConfirmFixes || progress == null
        if (confirmed && status != TrackStatus.OFF_ROUTE && status != TrackStatus.WAITING) events += NavigationEvent.LeftRoute
        status = if (confirmed) TrackStatus.OFF_ROUTE else TrackStatus.DRIFTING
        return publish(FixOutcome.USED, null, offset, reason(offset), rejoin, events, fix.point)
    }

    /** Point du tracé visé pour revenir : de préférence devant la progression, sinon le plus proche. */
    private fun rejoinFrom(at: GeoPoint, candidates: List<RouteIndex.RoutePosition>): RejoinHint? {
        val from = progress ?: hint
        val ahead = candidates.filter { it.distanceM >= from - config.backtrackM }.minByOrNull { it.offsetM }
        val target = ahead ?: index.nearest(at) ?: return null
        return RejoinHint(target, target.offsetM, bearing(at, target.point), target.distanceM >= from - config.backtrackM)
    }

    /** Hors tracé, distance à vol d'oiseau entre positions : on n'ajoute un pas que s'il dépasse le bruit de la mesure. */
    private fun travel(at: GeoPoint, accuracy: Double) {
        val a = anchor
        if (a == null) { anchor = at; return }
        val d = RouteIndex.haversine(a, at)
        if (d > maxOf(10.0, 1.5 * accuracy)) { travelled += d; anchor = at }
    }

    private fun keep(outcome: FixOutcome): NavigationState {
        lastState = lastState.copy(lastOutcome = outcome, events = emptyList())
        return lastState
    }

    private fun publish(
        outcome: FixOutcome,
        match: RouteIndex.RoutePosition?,
        offset: Double?,
        reason: StatusReason?,
        rejoin: RejoinHint?,
        events: List<NavigationEvent>,
        point: GeoPoint?,
    ): NavigationState {
        if (point != null) lastPoint = point
        lastState = snapshot(outcome, match, offset, reason, rejoin, events)
        return lastState
    }

    private fun snapshot(
        outcome: FixOutcome,
        match: RouteIndex.RoutePosition?,
        offset: Double?,
        reason: StatusReason?,
        rejoin: RejoinHint?,
        events: List<NavigationEvent>,
    ): NavigationState {
        val p = progress ?: 0.0
        val leg = match?.leg ?: progress?.let { index.legAt(it)?.index }
        val next = waypoints.firstOrNull { w -> w.distanceM != null && w.order !in reached && w.order !in skipped }
            ?.let { NextWaypoint(it, (it.distanceM!! - p).coerceAtLeast(0.0)) }
        val ahead = if (leg == null) emptyList() else (leg until legGaps.size).filter { legGaps[it] > config.junctionToleranceM }
            .map { LegGap(it, it + 1, legGaps[it], (index.legs[it].endM - p).coerceAtLeast(0.0)) }
        val gap = ahead.firstOrNull()?.takeIf { it.fromLeg == leg && it.remainingInLegM <= GAP_NOTICE_M }
        val fix = lastSeen
        return NavigationState(
            status = status, signal = signal, lastOutcome = outcome, match = match,
            lastFixPoint = lastPoint, lastFixTimeMillis = fix?.timeMillis,
            accuracyM = fix?.accuracyM, progressM = p, routeLengthM = index.lengthM, travelledM = travelled,
            distanceToRouteM = offset, reason = reason ?: StatusReason(offset, config.onRouteM, config.offRouteM, fix?.accuracyM),
            next = next, legIndex = leg, legGap = gap, junctionsAhead = ahead, rejoin = rejoin, events = events, finished = finished,
        )
    }

    companion object {
        /** Le raccord non prouvé est annoncé à partir de cette distance restante dans le tronçon. */
        const val GAP_NOTICE_M = 300.0

        /** Écart de temps entre deux mesures : horloge monotone si les deux l'ont, sinon heure de mesure ; `null` si aucune commune. */
        fun elapsedMs(a: PositionFix, b: PositionFix): Long? = when {
            a.monotonicNanos != null && b.monotonicNanos != null -> (b.monotonicNanos - a.monotonicNanos) / 1_000_000
            a.timeMillis != null && b.timeMillis != null -> b.timeMillis - a.timeMillis
            else -> null
        }

        /** Regroupe des projections triées le long du parcours en passages (écart le long du parcours < `gapM`). */
        fun passes(sorted: List<RouteIndex.RoutePosition>, gapM: Double): List<List<RouteIndex.RoutePosition>> {
            val out = mutableListOf<MutableList<RouteIndex.RoutePosition>>()
            sorted.sortedBy { it.distanceM }.forEach { c ->
                val last = out.lastOrNull()
                if (last != null && c.distanceM - last.last().distanceM < gapM) last += c else out += mutableListOf(c)
            }
            return out
        }

        /** Cap initial (degrés, 0 = nord, sens horaire) de `a` vers `b`. */
        fun bearing(a: GeoPoint, b: GeoPoint): Double {
            val f1 = a.lat * PI / 180; val f2 = b.lat * PI / 180; val dl = (b.lon - a.lon) * PI / 180
            val y = sin(dl) * cos(f2)
            val x = cos(f1) * sin(f2) - sin(f1) * cos(f2) * cos(dl)
            return (atan2(y, x) * 180 / PI + 360) % 360
        }

        /**
         * Place chaque étape sur la géométrie, DANS L'ORDRE : une étape revisitée (Ceillac au départ
         * et à l'arrivée) prend le premier passage qui suit l'étape précédente. Trop loin du tracé :
         * non placée (distance `null`), jamais rattachée de force.
         */
        fun placeWaypoints(route: RunningRoute, index: RouteIndex, config: NavigationConfig): List<WaypointPlacement> {
            var previous = 0.0
            return route.waypoints.mapIndexed { order, w ->
                val options = index.candidates(w.point, config.waypointMaxOffsetM).filter { it.offsetM <= config.waypointMaxOffsetM }
                // Premier passage après l'étape précédente : projections contiguës le long du parcours ;
                // dans ce passage, le point le plus proche de l'étape.
                val chosen = passes(options.filter { it.distanceM >= previous - 1.0 }, 2 * config.waypointMaxOffsetM).firstOrNull()?.minByOrNull { it.offsetM }
                if (chosen != null) previous = chosen.distanceM
                WaypointPlacement(order, w.id, w.label, chosen?.distanceM, chosen?.offsetM)
            }
        }
    }
}
