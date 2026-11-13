package com.programmesport.nav

/**
 * Mesures de déplacement du guidage.
 *
 * Ce n'est pas un second enregistreur : [com.programmesport.outing.ActivityRecorder] garde la trace.
 * Ce n'est pas non plus un second curseur : la position sur le parcours reste celle de [LiveGuidance].
 *
 * Bornes reprises de l'enregistreur, pas une nouvelle physiologie :
 * un silence de plus de 30 s est un trou ([com.programmesport.outing.SampleUse.GAP]) ;
 * un pas n'est compté qu'une fois 3 m atteints à au moins 0,4 m/s ;
 * sans cette vitesse pendant 8 s, le temps n'est pas gardé pour le pas suivant.
 * Au-delà de [maxSpeedMps], le pas est un saut.
 *
 * Une durée sans déplacement démontré n'entre pas dans le temps en mouvement.
 * Une distance retrouvée après un trou, un saut ou une rupture de continuité n'entre pas
 * dans la distance mesurée, et ne fabrique pas une vitesse.
 */
class GuidanceMotion(private val maxSpeedMps: Double) {
    enum class Span {
        /** Première position, ou reprise dont l'intervalle précédent est cassé. */
        ANCHOR,
        /** Immobile, ou déplacement encore trop court. La durée n'est pas du mouvement. */
        STILL,
        /** Déplacement et durée admissibles. Les deux sont comptés ensemble. */
        MEASURED,
        /** Silence trop long. Ni la durée ni la distance retrouvée. */
        GAP,
        /** Vitesse au-delà du plafond. Ni durée ni distance. */
        JUMP,
        /** Hors parcours, ou retour ailleurs que la continuité. La corde n'est pas parcourue. */
        DISCONTINUOUS,
    }

    enum class Source { MEASURED, PLANNED }

    data class Reading(
        val movingMs: Long,
        val movingS: Long,
        val movingM: Double,
        /** Avance observée sur le parcours, refusée comme distance mesurée. */
        val recoveredUnmeasuredM: Double,
        val gapCount: Int,
        val span: Span,
        val whyFr: String,
        /** Null s'il n'y a pas au moins une seconde mesurée. Ce n'est pas l'allure prévue. */
        val measuredSpeedMps: Double?,
    )

    data class Arrival(val seconds: Long?, val source: Source?, val whyNotFr: String?)

    var movingMs: Long = 0L
        private set
    var movingM: Double = 0.0
        private set
    var recoveredUnmeasuredM: Double = 0.0
        private set
    var gapCount: Int = 0
        private set
    var span: Span = Span.ANCHOR
        private set
    var whyFr: String = "Aucune position admise."
        private set

    private var open = false
    private var pendingSinceMs: Long? = null
    private var pendingAlongM: Double? = null
    private var lastFixMs: Long? = null
    private var lastAlongM: Double? = null

    /** Coupe le seau en cours. L'intervalle suivant n'est pas mesuré. */
    fun breakAnchor() {
        open = false
    }

    fun restore(movingMs: Long, movingM: Double, recoveredUnmeasuredM: Double, gapCount: Int, alongM: Double?, lastTimeMs: Long?) {
        this.movingMs = movingMs
        this.movingM = movingM
        this.recoveredUnmeasuredM = recoveredUnmeasuredM
        this.gapCount = gapCount
        pendingAlongM = alongM
        lastAlongM = alongM
        pendingSinceMs = lastTimeMs
        lastFixMs = lastTimeMs
        open = false
        span = Span.ANCHOR
        whyFr = "Reprise après interruption : l'intervalle manquant n'est pas mesuré."
    }

    fun reading(): Reading {
        val movingS = movingMs / 1000
        val speed = if (movingS > 0 && movingM > 0.0) movingM / movingS else null
        return Reading(movingMs, movingS, movingM, recoveredUnmeasuredM, gapCount, span, whyFr, speed)
    }

    fun onFix(timeMs: Long, alongNow: Double?, onRoute: Boolean, rejoined: Boolean, paused: Boolean) {
        // This ledger is also a public pure boundary: stale/duplicate callbacks must
        // not rewrite its last timestamp, pending bucket or presentation reading.
        if (lastFixMs?.let {timeMs <= it} == true) return
        if (alongNow == null || !alongNow.isFinite() || alongNow < 0.0) {
            close(Span.DISCONTINUOUS, 0.0, false, timeMs, null, false)
            return
        }
        val silenceS = lastFixMs?.let { (timeMs - it) / 1000.0 }
        val observed = advance(pendingAlongM, alongNow)
        val step = advance(lastAlongM, alongNow)
        val bucketS = pendingSinceMs?.let { (timeMs - it) / 1000.0 } ?: 0.0
        val stepSpeed = if (silenceS != null && silenceS > 0.0) step / silenceS else 0.0
        val bucketSpeed = if (bucketS > 0.0) observed / bucketS else 0.0
        val gap = silenceS != null && silenceS > MAX_MEASURED_GAP_S
        val jump = !gap && silenceS != null && silenceS > 0.0 && stepSpeed > maxSpeedMps
        val jumpBucket = !gap && !jump && observed >= STILL_M && bucketSpeed > maxSpeedMps
        val canOpen = onRoute && !paused && alongNow != null

        if (!open || pendingSinceMs == null) {
            val kind = when {
                gap -> Span.GAP
                paused -> Span.STILL
                rejoined || !onRoute -> Span.DISCONTINUOUS
                jump || jumpBucket -> Span.JUMP
                else -> Span.ANCHOR
            }
            val recover = when {
                paused && !gap && !jump && !jumpBucket -> 0.0
                kind == Span.ANCHOR || kind == Span.GAP || kind == Span.JUMP || kind == Span.DISCONTINUOUS -> observed
                else -> 0.0
            }
            close(kind, recover, false, timeMs, alongNow, canOpen)
            return
        }
        if (gap) {
            close(Span.GAP, observed, false, timeMs, alongNow, canOpen)
            return
        }
        if (paused) {
            close(Span.STILL, 0.0, false, timeMs, alongNow, true)
            return
        }
        if (rejoined || !onRoute) {
            close(Span.DISCONTINUOUS, observed, false, timeMs, alongNow, onRoute && alongNow != null)
            return
        }
        if (jump || jumpBucket) {
            close(Span.JUMP, observed, false, timeMs, alongNow, true)
            return
        }
        if (observed >= STILL_M && bucketSpeed >= STILL_SPEED_MPS) {
            close(Span.MEASURED, 0.0, true, timeMs, alongNow, true)
            return
        }
        if (bucketSpeed < STILL_SPEED_MPS && bucketS >= STALL_RESET_S && observed < STILL_M) {
            val hold = if (pendingAlongM != null && (alongNow == null || alongNow < pendingAlongM!!)) pendingAlongM else alongNow
            close(Span.STILL, 0.0, false, timeMs, hold, true)
            return
        }
        lastFixMs = timeMs
        lastAlongM = alongNow ?: lastAlongM
        span = Span.STILL
        whyFr = "Déplacement encore trop court pour être compté."
    }

    private fun close(kind: Span, recover: Double, measure: Boolean, timeMs: Long, alongNow: Double?, openAfter: Boolean) {
        if (measure && pendingSinceMs != null) {
            val dt = timeMs - pendingSinceMs!!
            if (dt > 0) movingMs += dt
            movingM += advance(pendingAlongM, alongNow)
        } else if (recover > 0.0) recoveredUnmeasuredM += recover
        if (kind == Span.GAP) gapCount += 1
        span = kind
        whyFr = why(kind)
        pendingSinceMs = timeMs
        pendingAlongM = alongNow ?: pendingAlongM
        lastAlongM = alongNow ?: lastAlongM
        lastFixMs = timeMs
        open = openAfter
    }

    companion object {
        /** Même borne que le classement GAP de l'enregistreur. */
        const val MAX_MEASURED_GAP_S = 30.0
        /** Même plancher que l'enregistreur : en dessous, le pas n'est pas un déplacement démontré. */
        const val STILL_M = 3.0
        const val STILL_SPEED_MPS = 0.4

        /**
         * Un curseur qui n'avance pas pendant ce délai n'est plus un simple à-coup de projection.
         * Le temps est alors écarté, au lieu d'être collé au déplacement suivant.
         */
        const val STALL_RESET_S = 8.0

        fun arrival(
            remainingM: Double?,
            reading: Reading,
            plannedSpeedMps: Double?,
            minMovingM: Double = 500.0,
            minMovingS: Long = 120,
            finished: Boolean = false,
        ): Arrival {
            if (remainingM == null) return Arrival(null, null, "Position sur l'itinéraire inconnue.")
            if (finished) return Arrival(0, Source.MEASURED, null)
            if (reading.movingM >= minMovingM && reading.movingS >= minMovingS && reading.movingS > 0) {
                val speed = reading.movingM / reading.movingS
                return Arrival((remainingM / speed).toLong(), Source.MEASURED, null)
            }
            if (plannedSpeedMps != null && plannedSpeedMps > 0.0) {
                return Arrival((remainingM / plannedSpeedMps).toLong(), Source.PLANNED, null)
            }
            val lack = "Pas encore assez de mouvement mesuré (${minMovingM.toInt()} m et $minMovingS s)."
            val cut = if (reading.gapCount > 0 || reading.recoveredUnmeasuredM >= STILL_M) {
                " ${reading.recoveredUnmeasuredM.toInt()} m retrouvés sans durée mesurée" +
                    " (${reading.gapCount} coupure${if (reading.gapCount > 1) "s" else ""})."
            } else ""
            return Arrival(null, null, lack + cut + " L'arrivée reste inconnue.")
        }

        private fun why(kind: Span): String = when (kind) {
            Span.ANCHOR -> "Ancre posée : l'intervalle précédent n'est pas du temps en mouvement."
            Span.STILL -> "Arrêt : aucun déplacement démontré, la durée n'est pas comptée."
            Span.MEASURED -> "Mouvement mesuré sur un intervalle continu."
            Span.GAP -> "Coupure GPS : la durée est inconnue et la distance retrouvée n'est pas comptée."
            Span.JUMP -> "Saut GPS : la vitesse dépasse le plafond, ni temps ni distance."
            Span.DISCONTINUOUS -> "Hors continuité : la distance jusqu'au retour n'est pas un déplacement mesuré."
        }

        private fun advance(from: Double?, to: Double?): Double =
            if (from != null && to != null) (to - from).coerceAtLeast(0.0) else 0.0
    }
}
