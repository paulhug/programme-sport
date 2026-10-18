package com.programmesport.experience.outdoor

/**
 * Guidage d'une sortie (décision D3, `docs/design/ARBITRAGES-UX-2027.md`) : suivre un tracé, pas une navigation
 * routière. Le moteur de guidage (Grok, `LiveGuidance`) décide ; un adaptateur pur le traduit en [GuidanceLine] ;
 * l'écran ne fait que montrer. Une manœuvre se dit par sa géométrie et sa distance (« À gauche », « Demi-tour »,
 * « Étape : Ceillac », « Raccord non prouvé »), **jamais** par un nom de rue ou une consigne que le moteur ne donne pas.
 */
data class GuidanceLine(
    /** Prochaine manœuvre franche, ou null (ligne droite, attente du départ) : les virages légers ne s'annoncent pas. */
    val nextFr: String?,
    /** Distance jusqu'à elle (« 120 m »), seulement avec [nextFr]. */
    val toNextFr: String?,
    /**
     * Restant par le tracé (« 4,3 km »), pour la notification d'écran verrouillé : à l'écran, le titre du panneau de
     * sortie le dit déjà, la ligne ne le répète pas.
     */
    val remainingFr: String?,
    /** Arrivée estimée **avec sa source** (« ≈ 38 min d'après votre allure mesurée »)… */
    val etaFr: String?,
    /** …ou pourquoi il n'y en a pas (« Arrivée non estimée : aucune allure mesurée encore »). Exactement l'un des deux. */
    val etaWhyNotFr: String?,
    /** Hors du tracé, **confirmé par le moteur** ; null sur le tracé. */
    val offRoute: OffRouteLine?,
) {
    init {
        require(toNextFr == null || nextFr != null) { "une distance sans manœuvre" }
        require((etaFr == null) != (etaWhyNotFr == null)) { "l'arrivée estimée a sa source, ou la raison de son absence — exactement l'un des deux" }
        listOfNotNull(nextFr, toNextFr, remainingFr, etaFr, etaWhyNotFr).forEach { require(it.isNotBlank()) { "texte vide" } }
    }
}

/** Hors du tracé : une prudence, pas une erreur. Aucun chemin n'est proposé ; la direction est à vol d'oiseau. */
data class OffRouteLine(
    /** Écart au tracé (« à 90 m du tracé »). */
    val offsetFr: String,
    /** Direction du tracé à vol d'oiseau (« au nord-est »), si le moteur la donne. */
    val directionFr: String?,
    /** Recommandation du moteur pour revenir au départ (« Revenir au départ : 2,1 km par le tracé »), si elle existe. */
    val returnToStartFr: String?,
) {
    init {
        require(offsetFr.isNotBlank()) { "écart vide" }
        listOfNotNull(directionFr, returnToStartFr).forEach { require(it.isNotBlank()) { "texte vide" } }
    }
}

/** Événements de guidage qui peuvent alerter (D3 §4). */
enum class GuidanceEvent { MANEUVER, OFF_ROUTE, BACK_ON_ROUTE, SIGNAL_LOST, ARRIVAL, POSITIONS_DISCARDED }

enum class GuidanceVibration { NONE, SHORT, DOUBLE_LONG, SOFT, LONG }

/**
 * Une ligne du tableau d'alerte D3 §4. [sound] : seulement si le son est autorisé (désactivé par défaut, mode silencieux
 * et « Ne pas déranger » respectés). [voice] : seulement si la voix est activée. [atSeconds] : instants d'alerte depuis
 * l'événement (0 = tout de suite) ; au-delà, plus rien. Aucune alerte pendant un appel.
 */
data class GuidanceAlertRule(val vibration: GuidanceVibration, val sound: Boolean, val voice: Boolean, val atSeconds: List<Int>)

object OutdoorGuidance {
    const val OFF_ROUTE_FR = "Hors tracé"
    const val NO_PATH_FR = "À vol d'oiseau : aucun chemin n'est proposé."
    const val BACK_ON_ROUTE_FR = "De retour sur le tracé."
    /** Une manœuvre franche s'annonce environ 50 m avant. */
    const val MANEUVER_LEAD_M = 50
    /** Le signal n'est dit perdu qu'après 60 s sans position. */
    const val SIGNAL_LOST_AFTER_S = 60

    /** La politique par défaut (D3 §4) ; réglable dans les réglages de la sortie, jamais pendant l'effort. */
    fun rule(e: GuidanceEvent): GuidanceAlertRule = when (e) {
        GuidanceEvent.MANEUVER -> GuidanceAlertRule(GuidanceVibration.SHORT, sound = false, voice = true, atSeconds = listOf(0))
        GuidanceEvent.OFF_ROUTE -> GuidanceAlertRule(GuidanceVibration.DOUBLE_LONG, sound = true, voice = true, atSeconds = listOf(0, 120, 300))
        GuidanceEvent.BACK_ON_ROUTE -> GuidanceAlertRule(GuidanceVibration.SHORT, sound = false, voice = true, atSeconds = listOf(0))
        GuidanceEvent.SIGNAL_LOST -> GuidanceAlertRule(GuidanceVibration.SOFT, sound = false, voice = false, atSeconds = listOf(0))
        GuidanceEvent.ARRIVAL -> GuidanceAlertRule(GuidanceVibration.LONG, sound = false, voice = true, atSeconds = listOf(0))
        GuidanceEvent.POSITIONS_DISCARDED -> GuidanceAlertRule(GuidanceVibration.NONE, sound = false, voice = false, atSeconds = emptyList())
    }

    /** Nombre d'alertes dues [elapsedS] secondes après l'événement : le service compare avec celles déjà émises. */
    fun alertsDue(e: GuidanceEvent, elapsedS: Long): Int = rule(e).atSeconds.count { elapsedS >= it }

    /** « Le tracé est au nord-est. » ou null : la direction n'est jamais inventée. */
    fun directionFr(o: OffRouteLine): String? = o.directionFr?.let { "Le tracé est $it." }
}
