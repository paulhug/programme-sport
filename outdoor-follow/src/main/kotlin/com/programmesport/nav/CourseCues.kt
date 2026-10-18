package com.programmesport.nav

import com.programmesport.nav.LiveGuidance.Alert
import com.programmesport.nav.LiveGuidance.Maneuver
import com.programmesport.nav.LiveGuidance.ManeuverKind
import com.programmesport.nav.LiveGuidance.State
import com.programmesport.nav.LiveGuidance.Update
import kotlin.math.roundToInt

/**
 * Annonces contextuelles pendant une sortie déjà guidée.
 *
 * Ce n'est pas un second GPS et pas un second curseur : chaque appel lit un [Update]
 * déjà produit par [LiveGuidance]. Aucun recalcul, aucun nom de rue, aucun sens de circulation.
 * Une phrase n'est dite qu'en entrant dans sa zone, ou quand une alerte nouvelle apparaît.
 * Rester au même endroit ne la répète pas. Une pause, un arrêt ou une reprise ne rejoue pas l'historique.
 *
 * Une position trop imprécise, ou trop loin du fil, ne déclenche pas « maintenant ».
 * Si rien n'est assez sûr, la session reste silencieuse, ou dit l'incertitude une seule fois.
 */
class CourseCues(
    private val maneuvers: List<Maneuver>,
    private val options: Options = Options(),
) {
    data class Options(
        /** Virage annoncé une fois en dessous de cette distance, au-dessus de [nowM]. */
        val approachM: Double = 150.0,
        /** En dessous, l'instruction est immédiate, si la position le permet. */
        val nowM: Double = 30.0,
        /** Étape annoncée une fois à cette distance. */
        val waypointApproachM: Double = 300.0,
        /** Arrivée annoncée une fois à cette distance. */
        val finishApproachM: Double = 150.0,
        /** Au-delà, ne pas dire « maintenant ». */
        val nowMaxAccuracyM: Double = 20.0,
        /** Au-delà, ne pas chiffrer une approche. */
        val approachMaxAccuracyM: Double = 35.0,
    )

    enum class Priority { CRITICAL, HIGH, NORMAL }

    enum class Channel { VISUAL, SPEECH, HAPTIC }

    /** Motif, pas une vibration Android. Codex choisit l'effet. */
    enum class Haptic { TICK, CONFIRM, WARN, ARRIVE }

    enum class Kind {
        STARTED,
        APPROACH,
        NOW,
        WAYPOINT_AHEAD,
        WAYPOINT_REACHED,
        OFF_ROUTE,
        BACK_ON_ROUTE,
        LEG_GAP,
        PAUSED,
        RESUMED,
        FINISHED,
        UNCERTAIN,
        STOPPED,
    }

    data class Cue(
        /** Stable : la même clé n'est pas redite. */
        val key: String,
        val kind: Kind,
        val priority: Priority,
        /** Phrase à montrer et à lire. Pas une consigne inventée à côté. */
        val textFr: String,
        val distanceM: Int?,
        val atM: Double?,
        /** Null si l'incertitude ne doit pas devenir une flèche. */
        val maneuver: ManeuverKind?,
        val channels: Set<Channel>,
        val haptic: Haptic?,
    )

    data class Hearing(
        /** Zéro ou une annonce. Jamais la liste des manœuvres. */
        val cues: List<Cue>,
        /** Pourquoi rien n'est dit. Null quand [cues] n'est pas vide. */
        val quietFr: String?,
    )

    /**
     * Ce qui a déjà été dit. [alongM] est une distance sur le parcours, pas une coordonnée.
     * Les champs ont une valeur par défaut : un instantané plus ancien reste lisible.
     */
    data class Snapshot(
        val started: Boolean,
        val stopped: Boolean,
        val said: Set<String>,
        val alongM: Double? = null,
    )

    private var started = false
    private var stopped = false
    private val said = HashSet<String>()
    private val latch = HashMap<String, String>()
    private var pending: Cue? = null
    private var lastAlong: Double? = null

    /** La personne a lancé le guidage. Sans cet appel, la session reste muette. */
    fun start() {
        if (!stopped) started = true
    }

    /**
     * Arrêt volontaire. Une phrase, puis plus rien.
     * Les annonces déjà faites ne sont pas relues.
     */
    fun stop(): Hearing {
        pending = null
        latch.clear()
        if (stopped) return quiet("Guidage arrêté.")
        stopped = true
        started = false
        val cue = cue(
            STOP_KEY, Kind.STOPPED, Priority.HIGH, "Guidage arrêté.",
            null, null, null, speech(), null,
        )
        said += cue.key
        return Hearing(listOf(cue), null)
    }

    /** Reprise d'une session interrompue. L'historique déjà dit n'est pas rejoué. */
    fun restore(s: Snapshot) {
        pending = null
        latch.clear()
        stopped = s.stopped
        started = s.started && !s.stopped
        said.clear()
        said += s.said
        lastAlong = s.alongM
        s.alongM?.let { swallowPassed(it) }
    }

    /**
     * Guidage déjà repris, sans instantané d'annonces.
     * Le départ n'est pas redit. Les manœuvres déjà dépassées non plus.
     */
    fun continueFrom(alongM: Double) {
        if (stopped) return
        pending = null
        started = true
        said += START_KEY
        lastAlong = alongM
        swallowPassed(alongM)
    }

    fun snapshot() = Snapshot(started, stopped, said.toSet(), lastAlong)

    fun hear(update: Update, accuracyM: Double? = null): Hearing {
        if (stopped) return quiet("Guidage arrêté.")
        if (!started) return quiet("Guidage non lancé.")
        if (update.alerts.any { it == Alert.FIX_IGNORED_LOW_ACCURACY || it == Alert.FIX_IGNORED_INVALID || it == Alert.FIX_IGNORED_TIME }) {
            return quiet("Position refusée : pas d'instruction.")
        }
        val along = update.alongM
        if (along != null && lastAlong != null && along - lastAlong!! > options.approachM) swallowPassed(along)
        if (along != null) swallowPassed(along)

        val fresh = ArrayList<Cue>()
        offerAlerts(update, fresh)
        val finishing = update.state == State.FINISHED || Alert.FINISHED in update.alerts
        if (!finishing && update.state == State.ON_ROUTE && START_KEY !in said) {
            fresh += cue(
                START_KEY, Kind.STARTED, Priority.NORMAL, "Guidage lancé. Suivez l'itinéraire.",
                null, along, null, speech(), null,
            )
        } else if (update.state == State.ON_ROUTE || update.state == State.FINISHED) {
            fresh += maneuverCues(update, accuracyM)
        }

        val pool = ArrayList<Cue>()
        pending?.let { if (it.key !in said) pool += it }
        fresh.forEach { if (it.key !in said && pool.none { p -> p.key == it.key }) pool += it }
        val chosen = pool.minByOrNull { rank(it.kind) }
        if (chosen == null) {
            if (along != null) lastAlong = along
            return quiet(whyQuiet(update))
        }
        said += chosen.key
        if (pending?.key == chosen.key) pending = null
        // Une alerte ponctuelle perdante reste pour la position suivante, pas les virages déjà vus.
        val leftover = fresh.filter { it.kind in ONE_SHOT && it.key !in said && it.key != chosen.key }.minByOrNull { rank(it.kind) }
        if (leftover != null && (pending == null || rank(leftover.kind) < rank(pending!!.kind))) pending = leftover
        if (along != null) lastAlong = along
        return Hearing(listOf(chosen), null)
    }

    private fun offerAlerts(u: Update, out: MutableList<Cue>) {
        fun edge(prefix: String, active: Boolean, build: (String) -> Cue) {
            if (!active) {
                latch.remove(prefix)
                return
            }
            val key = latch.getOrPut(prefix) { nextFree(prefix) }
            if (key !in said) out += build(key)
        }
        val along = u.alongM
        edge("finish", Alert.FINISHED in u.alerts || u.state == State.FINISHED) {
            cue(it, Kind.FINISHED, Priority.CRITICAL, "Vous êtes arrivé.", null, along, ManeuverKind.FINISH, spoken(Haptic.ARRIVE), Haptic.ARRIVE)
        }
        edge("off", Alert.OFF_ROUTE in u.alerts) {
            cue(it, Kind.OFF_ROUTE, Priority.CRITICAL, "Vous vous éloignez du parcours.", null, along, null, spoken(Haptic.WARN), Haptic.WARN)
        }
        edge("back", Alert.BACK_ON_ROUTE in u.alerts || Alert.REJOINED in u.alerts) {
            cue(it, Kind.BACK_ON_ROUTE, Priority.HIGH, "Vous avez retrouvé votre itinéraire.", null, along, null, spoken(Haptic.CONFIRM), Haptic.CONFIRM)
        }
        edge("pause", Alert.PAUSED in u.alerts) {
            cue(it, Kind.PAUSED, Priority.HIGH, "Guidage en pause.", null, along, null, speech(), null)
        }
        edge("resume", Alert.RESUMED in u.alerts) {
            cue(it, Kind.RESUMED, Priority.HIGH, "Guidage repris.", null, along, null, speech(), null)
        }
        edge("wp", Alert.WAYPOINT_REACHED in u.alerts) { key ->
            val wp = along?.let { a -> maneuvers.filter { it.kind == ManeuverKind.WAYPOINT && it.atM <= a + options.nowM }.maxByOrNull { it.atM } }
            val name = wp?.label?.trim()?.takeIf { it.isNotEmpty() && '\n' !in it }
            cue(
                key, Kind.WAYPOINT_REACHED, Priority.HIGH,
                if (name == null) "Étape atteinte." else "Étape $name.",
                null, wp?.atM, ManeuverKind.WAYPOINT, spoken(Haptic.CONFIRM), Haptic.CONFIRM,
            )
        }
    }

    private fun maneuverCues(u: Update, accuracyM: Double?): List<Cue> {
        if (u.state == State.PAUSED || u.state == State.OFF_ROUTE) return emptyList()
        val next = u.next ?: return emptyList()
        val dist = u.toNextM ?: return emptyList()
        val fuzzyApproach = accuracyM != null && accuracyM > options.approachMaxAccuracyM
        val fuzzyNow = accuracyM != null && accuracyM > options.nowMaxAccuracyM
        val offside = u.offsetM != null && u.offsetM > options.nowM
        val out = ArrayList<Cue>()
        fun add(c: Cue) { if (c.key !in said) out += c }
        when (next.kind) {
            ManeuverKind.FINISH -> {
                if (dist > options.nowM && dist <= options.finishApproachM) {
                    if (fuzzyApproach) add(uncertain(next)) else add(approachFinish(next, dist))
                }
            }
            ManeuverKind.WAYPOINT -> {
                if (dist > options.nowM && dist <= options.waypointApproachM) {
                    if (fuzzyApproach) add(uncertain(next)) else add(waypointAhead(next, dist))
                }
            }
            ManeuverKind.LEG_GAP -> if (dist <= options.approachM) add(legGap(next))
            else -> when {
                dist <= options.nowM && (fuzzyNow || offside) -> add(uncertain(next))
                dist <= options.nowM -> add(now(next))
                dist <= options.approachM && fuzzyApproach -> add(uncertain(next))
                dist <= options.approachM -> add(approach(next, dist))
            }
        }
        return out
    }

    private fun swallowPassed(along: Double) {
        maneuvers.forEach { m ->
            if (along > m.atM + options.nowM) {
                said += mKey(m, "approach")
                said += mKey(m, "now")
                said += mKey(m, "ahead")
                said += mKey(m, "gap")
                said += mKey(m, "uncertain")
            }
        }
    }

    private fun approach(m: Maneuver, dist: Double) = cue(
        mKey(m, "approach"), Kind.APPROACH, Priority.NORMAL,
        "Dans ${roundM(dist)} mètres, ${verb(m.kind)}.",
        roundM(dist), m.atM, m.kind, spoken(Haptic.TICK), Haptic.TICK,
    )

    private fun now(m: Maneuver) = cue(
        mKey(m, "now"), Kind.NOW, Priority.HIGH,
        "${cap(verb(m.kind))} maintenant.",
        null, m.atM, m.kind, spoken(Haptic.CONFIRM), Haptic.CONFIRM,
    )

    private fun approachFinish(m: Maneuver, dist: Double) = cue(
        mKey(m, "approach"), Kind.APPROACH, Priority.NORMAL,
        "Arrivée dans ${roundM(dist)} mètres.",
        roundM(dist), m.atM, ManeuverKind.FINISH, spoken(Haptic.TICK), Haptic.TICK,
    )

    private fun waypointAhead(m: Maneuver, dist: Double): Cue {
        val name = m.label?.trim()?.takeIf { it.isNotEmpty() && '\n' !in it }
        val text = if (name == null) "Prochaine étape à ${roundM(dist)} mètres." else "Prochaine étape, $name, à ${roundM(dist)} mètres."
        return cue(mKey(m, "ahead"), Kind.WAYPOINT_AHEAD, Priority.NORMAL, text, roundM(dist), m.atM, ManeuverKind.WAYPOINT, spoken(Haptic.TICK), Haptic.TICK)
    }

    private fun legGap(m: Maneuver) = cue(
        mKey(m, "gap"), Kind.LEG_GAP, Priority.HIGH,
        "Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé.",
        null, m.atM, ManeuverKind.LEG_GAP, speech(), null,
    )

    private fun uncertain(m: Maneuver) = cue(
        mKey(m, "uncertain"), Kind.UNCERTAIN, Priority.HIGH,
        "Position trop imprécise pour annoncer la manœuvre.",
        null, m.atM, null, speech(), null,
    )

    private fun nextFree(prefix: String): String {
        var i = 0
        while ("$prefix:$i" in said) i++
        return "$prefix:$i"
    }

    private fun whyQuiet(u: Update) = when {
        u.state == State.WAITING_START -> "En attente du parcours."
        u.state == State.PAUSED -> "En pause."
        u.state == State.OFF_ROUTE -> "Hors parcours : pas de nouvelle manœuvre."
        else -> "Rien de nouveau à annoncer."
    }

    private fun cue(
        key: String,
        kind: Kind,
        priority: Priority,
        textFr: String,
        distanceM: Int?,
        atM: Double?,
        maneuver: ManeuverKind?,
        channels: Set<Channel>,
        haptic: Haptic?,
    ) = Cue(key, kind, priority, textFr, distanceM, atM, maneuver, channels, haptic)

    private fun mKey(m: Maneuver, phase: String) = "$phase:${m.kind}:${m.atM.roundToInt()}"

    companion object {
        private const val START_KEY = "session:started"
        private const val STOP_KEY = "session:stopped"
        private val ONE_SHOT = setOf(
            Kind.FINISHED, Kind.OFF_ROUTE, Kind.BACK_ON_ROUTE, Kind.PAUSED, Kind.RESUMED, Kind.WAYPOINT_REACHED,
        )

        private fun rank(k: Kind) = when (k) {
            Kind.FINISHED -> 0
            Kind.OFF_ROUTE -> 1
            Kind.BACK_ON_ROUTE -> 2
            Kind.PAUSED -> 3
            Kind.RESUMED -> 4
            Kind.WAYPOINT_REACHED -> 5
            Kind.LEG_GAP -> 6
            Kind.UNCERTAIN -> 7
            Kind.NOW -> 8
            Kind.STOPPED -> 9
            Kind.WAYPOINT_AHEAD -> 10
            Kind.APPROACH -> 11
            Kind.STARTED -> 12
        }

        private fun verb(k: ManeuverKind) = when (k) {
            ManeuverKind.SLIGHT_LEFT -> "tournez légèrement à gauche"
            ManeuverKind.LEFT -> "tournez à gauche"
            ManeuverKind.SHARP_LEFT -> "tournez franchement à gauche"
            ManeuverKind.SLIGHT_RIGHT -> "tournez légèrement à droite"
            ManeuverKind.RIGHT -> "tournez à droite"
            ManeuverKind.SHARP_RIGHT -> "tournez franchement à droite"
            ManeuverKind.U_TURN -> "faites demi-tour"
            else -> "continuez"
        }

        private fun cap(s: String) = s.replaceFirstChar { it.uppercaseChar() }
        private fun roundM(d: Double) = ((d / 10.0).roundToInt() * 10).coerceAtLeast(10)
        private fun speech() = setOf(Channel.VISUAL, Channel.SPEECH)
        private fun spoken(h: Haptic) = setOf(Channel.VISUAL, Channel.SPEECH, Channel.HAPTIC)

        private fun quiet(why: String) = Hearing(emptyList(), why)
    }
}
