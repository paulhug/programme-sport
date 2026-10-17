package com.programmesport.outing

/**
 * Reprend un enregistrement déjà sauvé.
 * La distance et le temps de marche viennent du fichier. Ils ne sont pas recalculés.
 * L'horloge d'arrivée n'existe que si un départ et un arrêt ont été écrits à part des positions.
 * Le dénivelé n'est repris que si le rejeu des échantillons retrouve la même distance :
 * une pause sans échantillon marqué ne doit pas inventer une montée.
 */
object RecordingRecovery {
    enum class Gap { ELAPSED_NOT_IN_JOURNAL, INSTANT_SPEED_NOT_IN_JOURNAL, CLIMB_REPLAY_DISAGREES }

    data class Report(
        val id: String,
        val distanceM: Double,
        val movingMs: Long,
        /** Null si le journal n'a pas le départ et l'arrêt. Ce n'est pas zéro. */
        val elapsedMs: Long?,
        val averageSpeedMps: Double?,
        /** Toujours null : la vitesse instantanée n'est pas dans le journal. */
        val instantSpeedMps: Double?,
        val paceSecondsPerKm: Double?,
        val ascentM: Double?,
        val descentM: Double?,
        val elevationPartial: Boolean?,
        val gaps: Set<Gap>,
    )

    fun from(saved: RecordingSummary, marks: List<OutingMark> = emptyList()): Report {
        val speed = if (saved.movingMs > 0) saved.distanceM / (saved.movingMs / 1000.0) else null
        val pace = if (
            saved.kind == OutdoorKind.BIKE || saved.kind == OutdoorKind.MTB || saved.kind == OutdoorKind.LONG_DISTANCE ||
            saved.distanceM < 50.0 || saved.movingMs <= 0
        ) null else saved.movingMs / 1000.0 / (saved.distanceM / 1000.0)
        val start = marks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
        val stop = marks.lastOrNull { it.kind == OutingMarkKind.STOP }?.timeMs
        val elapsed = if (start != null && stop != null && stop >= start) stop - start else null
        val replay = ActivityRecorder(saved.id, saved.kind)
        replay.restore(saved.samples, saved.phase, marks)
        val again = replay.summary()
        val sameDistance = kotlin.math.abs(again.distanceM - saved.distanceM) <= 0.001
        val sameMoving = again.movingMs == saved.movingMs
        val climbKnown = sameDistance && sameMoving
        val gaps = linkedSetOf(Gap.INSTANT_SPEED_NOT_IN_JOURNAL)
        if (elapsed == null) gaps += Gap.ELAPSED_NOT_IN_JOURNAL
        if (!climbKnown) gaps += Gap.CLIMB_REPLAY_DISAGREES
        return Report(
            saved.id,
            saved.distanceM,
            saved.movingMs,
            elapsed,
            speed,
            null,
            pace,
            if (climbKnown) again.ascentM else null,
            if (climbKnown) again.descentM else null,
            if (climbKnown) again.elevationPartial else null,
            gaps,
        )
    }
}
