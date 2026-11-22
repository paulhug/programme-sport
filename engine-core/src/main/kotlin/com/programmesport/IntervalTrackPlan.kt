package com.programmesport

import java.util.Locale

data class IntervalRep(val distanceM: Int, val targetSecondsPerKm: Int, val recoverySeconds: Int)

object IntervalTrackPlan {
    fun laps(reps: List<IntervalRep>, trackLengthM: Int = 400): List<String> {
        require(trackLengthM in 200..500) { "La piste doit faire entre 200 et 500 m" }
        return reps.mapIndexed { index, rep ->
            val tours = rep.distanceM.toDouble() / trackLengthM
            val toursText =
                if (tours == Math.floor(tours)) tours.toLong().toString()
                else String.format(Locale.ROOT, "%.2f", tours).trimEnd('0').trimEnd('.')
            val tourWord = if (tours == 1.0) "tour" else "tours"
            val seconds = Math.round(rep.distanceM / 1000.0 * rep.targetSecondsPerKm)
            "${index + 1}. ${rep.distanceM} m ($toursText $tourWord) en ${formatClock(seconds)} — récup ${formatClock(rep.recoverySeconds.toLong())}"
        }
    }

    private fun formatClock(totalSeconds: Long): String =
        String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
