package com.programmesport.experience.outdoor

/**
 * Une sortie de DÉMONSTRATION pour le prototype du guidage (aucune position réelle, aucun appel au moteur) : ce que
 * `LiveGuidance.Update` + `CourseCues.hear` rendraient, fix après fix, sur une boucle synthétique de 6,4 km (virage à
 * gauche à 1 950 m, étape « Fontaine » à 2 100 m, virage à droite à 3 600 m). Les phrases sont celles de G53, mot pour
 * mot (`G53-WORK.md`, « Quand ça parle ») ; l'allure mesurée est constante (1,9 m/s) une fois 500 m parcourus.
 */
data class GuidanceDemoStep2027(val titleFr: String, val input: GuidanceInput2027?, val nowMs: Long)

object OutdoorGuidanceDemo2027 {
    const val LENGTH_M = 6_400.0
    private const val T0 = 1_792_000_000_000L
    private const val SPEED_MPS = 1.886

    private val LEFT = ManeuverInput2027(1_950.0, ManeuverKind2027.LEFT)
    private val FONTAINE = ManeuverInput2027(2_100.0, ManeuverKind2027.WAYPOINT, "Fontaine")
    private val RIGHT = ManeuverInput2027(3_600.0, ManeuverKind2027.RIGHT)
    private val FINISH = ManeuverInput2027(LENGTH_M, ManeuverKind2027.FINISH)
    private val MANEUVERS = listOf(LEFT, FONTAINE, RIGHT, FINISH)

    private val SPEECH = setOf(CueChannel2027.VISUAL, CueChannel2027.SPEECH)
    private val SPOKEN = setOf(CueChannel2027.VISUAL, CueChannel2027.SPEECH, CueChannel2027.HAPTIC)
    private const val NOT_YET = "Pas encore assez de mouvement mesuré (500 m et 120 s). L'arrivée reste inconnue."
    private const val NOTHING_NEW = "Rien de nouveau à annoncer."

    private fun cue(key: String, kind: CueKind2027, priority: CuePriority2027, text: String, atM: Double?, maneuver: ManeuverKind2027? = null,
        distanceM: Int? = null, haptic: CueHaptic2027? = null) =
        CueInput2027(key, kind, priority, text, distanceM, atM, maneuver, if (haptic != null) SPOKEN else SPEECH, haptic)

    /** Un fix sur le tracé à [alongM], [s] secondes après le départ. */
    private fun at(s: Long, alongM: Double, state: GuidanceState2027 = GuidanceState2027.ON_ROUTE, offsetM: Double = 4.0, measured: Boolean = true,
        alerts: List<GuidanceAlert2027> = emptyList(), cue: CueInput2027? = null, bearing: Double? = null, finished: Boolean = false): GuidanceInput2027 {
        val next = if (finished) null else MANEUVERS.firstOrNull { it.atM > alongM + 5.0 }
        val remaining = (LENGTH_M - alongM).coerceAtLeast(0.0)
        val eta = when { finished -> EtaInput2027(0, EtaSource2027.MEASURED); measured -> EtaInput2027((remaining / SPEED_MPS).toLong(), EtaSource2027.MEASURED); else -> null }
        return GuidanceInput2027(
            fixTimeMs = T0 + s * 1000, lengthM = LENGTH_M, state = state, alongM = alongM, remainingM = remaining, offsetM = offsetM,
            next = next, toNextM = next?.let { it.atM - alongM }, following = next?.let { n -> MANEUVERS.firstOrNull { it.atM > n.atM } },
            eta = eta, etaWhyNotFr = if (eta == null) NOT_YET else null, alerts = alerts,
            returnToStart = ReturnToStartInput2027(alongM, remaining, alongM * .8,
                "Revenir par l'itinéraire : ${alongM.toInt()} m. La distance à vol d'oiseau n'est pas un chemin."),
            bearingToRouteDeg = bearing, cue = cue, quietFr = if (cue == null) NOTHING_NEW else null,
        )
    }

    val steps: List<GuidanceDemoStep2027> = buildList {
        fun step(title: String, i: GuidanceInput2027) = add(GuidanceDemoStep2027(title, i, i.fixTimeMs))
        step("Avant le tracé", GuidanceInput2027(T0, LENGTH_M, GuidanceState2027.WAITING_START, null, null, 240.0, null, null,
            eta = null, etaWhyNotFr = "Position sur l'itinéraire inconnue.", quietFr = "En attente du parcours."))
        step("Départ", at(40, 10.0, measured = false,
            cue = cue("session:started", CueKind2027.STARTED, CuePriority2027.NORMAL, "Guidage lancé. Suivez l'itinéraire.", 10.0)))
        step("Ligne droite", at(830, 1_500.0))
        step("Virage annoncé", at(1_005, 1_830.0,
            cue = cue("approach:LEFT:1950", CueKind2027.APPROACH, CuePriority2027.NORMAL, "Dans 120 mètres, tournez à gauche.", 1_950.0,
                ManeuverKind2027.LEFT, 120, CueHaptic2027.TICK)))
        step("Position imprécise", at(1_055, 1_925.0,
            cue = cue("uncertain:LEFT:1950", CueKind2027.UNCERTAIN, CuePriority2027.HIGH, "Position trop imprécise pour annoncer la manœuvre.", 1_950.0)))
        step("Virage maintenant", at(1_060, 1_935.0,
            cue = cue("now:LEFT:1950", CueKind2027.NOW, CuePriority2027.HIGH, "Tournez à gauche maintenant.", 1_950.0, ManeuverKind2027.LEFT,
                haptic = CueHaptic2027.CONFIRM)))
        step("Étape annoncée", at(1_073, 1_960.0,
            cue = cue("ahead:WAYPOINT:2100", CueKind2027.WAYPOINT_AHEAD, CuePriority2027.NORMAL, "Prochaine étape, Fontaine, à 140 mètres.", 2_100.0,
                ManeuverKind2027.WAYPOINT, 140, CueHaptic2027.TICK)))
        step("Étape atteinte", at(1_147, 2_100.0, alerts = listOf(GuidanceAlert2027.WAYPOINT_REACHED),
            cue = cue("wp:0", CueKind2027.WAYPOINT_REACHED, CuePriority2027.HIGH, "Étape Fontaine.", 2_100.0, ManeuverKind2027.WAYPOINT,
                haptic = CueHaptic2027.CONFIRM)))
        step("Hors tracé", at(1_260, 2_100.0, GuidanceState2027.OFF_ROUTE, offsetM = 90.0, alerts = listOf(GuidanceAlert2027.OFF_ROUTE), bearing = 45.0,
            cue = cue("off:0", CueKind2027.OFF_ROUTE, CuePriority2027.CRITICAL, "Vous vous éloignez du parcours.", 2_100.0, haptic = CueHaptic2027.WARN)))
        step("Retour sur le tracé", at(1_330, 2_130.0, alerts = listOf(GuidanceAlert2027.BACK_ON_ROUTE),
            cue = cue("back:0", CueKind2027.BACK_ON_ROUTE, CuePriority2027.HIGH, "Vous avez retrouvé votre itinéraire.", 2_130.0,
                haptic = CueHaptic2027.CONFIRM)))
        step("4 s plus tard", at(1_335, 2_140.0))
        add(GuidanceDemoStep2027("Signal perdu", null, T0 + 1_410_000))
        step("Pause", at(1_700, 2_900.0, GuidanceState2027.PAUSED, alerts = listOf(GuidanceAlert2027.PAUSED),
            cue = cue("pause:0", CueKind2027.PAUSED, CuePriority2027.HIGH, "Guidage en pause.", 2_900.0)))
        step("Reprise", at(1_900, 2_930.0, alerts = listOf(GuidanceAlert2027.RESUMED),
            cue = cue("resume:0", CueKind2027.RESUMED, CuePriority2027.HIGH, "Guidage repris.", 2_930.0)))
        step("Virage à droite", at(2_190, 3_480.0,
            cue = cue("approach:RIGHT:3600", CueKind2027.APPROACH, CuePriority2027.NORMAL, "Dans 120 mètres, tournez à droite.", 3_600.0,
                ManeuverKind2027.RIGHT, 120, CueHaptic2027.TICK)))
        step("Arrivée en vue", at(3_676, 6_280.0,
            cue = cue("approach:FINISH:6400", CueKind2027.APPROACH, CuePriority2027.NORMAL, "Arrivée dans 120 mètres.", LENGTH_M,
                ManeuverKind2027.FINISH, 120, CueHaptic2027.TICK)))
        step("Arrivée", at(3_740, LENGTH_M, GuidanceState2027.FINISHED, alerts = listOf(GuidanceAlert2027.FINISHED), finished = true,
            cue = cue("finish:0", CueKind2027.FINISHED, CuePriority2027.CRITICAL, "Vous êtes arrivé.", LENGTH_M, ManeuverKind2027.FINISH,
                haptic = CueHaptic2027.ARRIVE)))
    }

    /** La session après les [count] premiers pas (les gestes de la personne s'appliquent ensuite). */
    fun replay(count: Int, prefs: AnnouncementPrefs2027 = AnnouncementPrefs2027()): GuidanceSession2027 =
        steps.take(count).fold(GuidanceSession2027(prefs)) { s, step -> step.input?.let(s::feed) ?: s }
}
