package com.programmesport.outing

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Texte de la notification d'enregistrement. Aucune coordonnée, aucun lieu, aucune longueur de parcours prévu.
 * Le fuseau de départ n'est affiché que s'il a été relevé : il n'est pas inventé après coup.
 * Cette lecture n'écrit ni le journal ni une activité.
 */
object OutingNotification {
    const val OPEN_ACTION = "com.programmesport.outdoor.OPEN_RECORDING"
    const val EXTRA_ID = "com.programmesport.outdoor.RECORDING_ID"
    /** Plus de 60 s sans position reçue. 60 s pile ne suffit pas. */
    const val LOST_AFTER_MS = 60_000L
    const val ORDINARY_REFRESH_MS = 30_000L

    const val TITLE_RECORDING = "Sortie en cours"
    const val TITLE_PAUSED = "Sortie en pause"
    const val TEXT_PAUSED = "Ouvrez l'application pour reprendre."
    const val TEXT_LOST = "Signal GPS perdu : la trace aura un trou"
    const val TEXT_ACCURACY = "Précision insuffisante : ces positions ne sont pas ajoutées à la trace."
    const val TEXT_PERMISSION = "Autorisation retirée : suivi interrompu."
    const val TEXT_SERVICE = "Service interrompu ; reprise volontaire nécessaire."
    const val TEXT_NOTIFICATIONS_OFF = "Notifications refusées : l'enregistrement continue, mais n'apparaîtra pas sur l'écran verrouillé."
    const val ACTION_OPEN = "Ouvrir"
    const val ACTION_PAUSE = "Pause"

    enum class Kind { RECORDING, PAUSED, SIGNAL_LOST, LOW_ACCURACY, PERMISSION_REVOKED, SERVICE_INTERRUPTED }
    enum class Action { OPEN, PAUSE }
    enum class Stop { NONE, PERMISSION, SERVICE }

    data class Facts(
        val outingId: String? = null,
        val retainedSamples: Int = 0,
        val movingMs: Long = 0,
        val distanceM: Double = 0.0,
        /** Présent pour prouver qu'il n'est pas affiché. Jamais une distance mesurée. */
        val plannedM: Double? = null,
        /** Présent pour prouver qu'un nom de lieu ne sort pas sur l'écran verrouillé. */
        val placeTitle: String? = null,
        val departureEpochMs: Long? = null,
        val departureZone: ZoneId? = null,
        /** Null si une position vient d'être reçue. Ce n'est pas une position inventée. */
        val silentForMs: Long? = null,
        val lastUse: SampleUse? = null,
        val paused: Boolean = false,
        val stop: Stop = Stop.NONE,
    )

    data class Card(
        val kind: Kind,
        val title: String,
        val text: String?,
        val actions: List<Action>,
        val outingId: String?,
        /** Vrai quand la ligne affiche une distance mesurée. Le premier passage est immédiat. */
        val distanceShown: Boolean = false,
    )

    fun card(facts: Facts): Card = when {
        facts.stop == Stop.PERMISSION -> Card(Kind.PERMISSION_REVOKED, TEXT_PERMISSION, null, listOf(Action.OPEN), facts.outingId)
        facts.stop == Stop.SERVICE -> Card(Kind.SERVICE_INTERRUPTED, TEXT_SERVICE, null, listOf(Action.OPEN), facts.outingId)
        facts.paused -> Card(Kind.PAUSED, TITLE_PAUSED, TEXT_PAUSED, listOf(Action.OPEN), facts.outingId)
        facts.silentForMs != null && facts.silentForMs > LOST_AFTER_MS ->
            Card(Kind.SIGNAL_LOST, TITLE_RECORDING, TEXT_LOST, listOf(Action.PAUSE, Action.OPEN), facts.outingId)
        facts.lastUse == SampleUse.LOW_ACCURACY ->
            Card(Kind.LOW_ACCURACY, TITLE_RECORDING, TEXT_ACCURACY, listOf(Action.PAUSE, Action.OPEN), facts.outingId)
        else -> Card(Kind.RECORDING, TITLE_RECORDING, measuredLine(facts), listOf(Action.PAUSE, Action.OPEN), facts.outingId, distanceKnown(facts))
    }

    /** Vrai seulement pour une distance réellement accumulée. Un seul point, ou un temps de déplacement nul, ne suffit pas. */
    fun distanceKnown(facts: Facts): Boolean =
        facts.retainedSamples >= 2 && facts.movingMs > 0 && facts.distanceM.isFinite() && facts.distanceM > 0.0

    /**
     * Publication immédiate si l'état change. Une distance qui évolue attend [ORDINARY_REFRESH_MS].
     * [lastAtMs] est l'instant de la dernière notification réellement publiée.
     */
    fun shouldPublish(lastAtMs: Long, nowMs: Long, previous: Card?, next: Card): Boolean {
        if (previous == null) return true
        if (previous.kind != next.kind || previous.actions != next.actions || previous.title != next.title) return true
        if (!previous.distanceShown && next.distanceShown) return true
        if (previous.text == next.text) return false
        if (previous.text == null || next.text == null) return true
        return nowMs - lastAtMs >= ORDINARY_REFRESH_MS
    }

    /** Un front montant par épisode. Pas de répétition tant que la perte dure. */
    fun shouldVibrate(wasLost: Boolean, nowLost: Boolean, vibrationAllowed: Boolean): Boolean =
        vibrationAllowed && nowLost && !wasLost

    fun actionLabel(action: Action): String = if (action == Action.PAUSE) ACTION_PAUSE else ACTION_OPEN

    /** L'intention « Ouvrir » ne reprend pas le GPS. L'identifiant peut manquer : l'application relit alors la sortie persistée. */
    fun openRequest(action: String?, outingId: String?): String? =
        if (action == OPEN_ACTION) outingId else null

    private fun measuredLine(facts: Facts): String? {
        val parts = ArrayList<String>(2)
        if (distanceKnown(facts)) parts += "${formatDistance(facts.distanceM)} mesurés"
        val zone = facts.departureZone
        val at = facts.departureEpochMs
        if (zone != null && at != null) parts += "départ ${CLOCK.format(Instant.ofEpochMilli(at).atZone(zone))}"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun formatDistance(meters: Double): String =
        if (meters >= 1000.0) "%.1f km".format(Locale.FRANCE, meters / 1000.0)
        else "%.0f m".format(Locale.FRANCE, meters)

    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
}
