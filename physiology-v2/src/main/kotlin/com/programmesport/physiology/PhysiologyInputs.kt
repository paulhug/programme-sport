package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.LocalDate

/**
 * Le moment du calcul est un paramètre explicite, jamais une horloge : le moteur est
 * déterministe et pur (mêmes entrées, mêmes sorties). `day` est le jour civil évalué,
 * lu le matin : la charge du jour même n'existe pas encore, la série s'arrête à la
 * veille.
 */
data class PhysiologyMoment(val day: LocalDate)

/**
 * Une séance du journal, déjà ramenée à son jour civil et à ses deux données de charge
 * (METHODES.md §1). La durée est la durée d'effort mesurée si la source l'atteste,
 * sinon la durée déclarée — ce choix appartient à l'adaptateur du journal.
 *
 * `averageHeartRateBpm` est acceptée mais non utilisée par la charge sRPE ; elle est
 * réservée à un éventuel TRIMP documenté (QUESTIONS.md n° 12).
 */
data class SessionLogInput(
    val id: String,
    val day: LocalDate,
    val durationSeconds: Long?,
    val rpe: Double?,
    val status: ActivityState = ActivityState.COMPLETED,
    val averageHeartRateBpm: Double? = null,
)

/** Une nuit, indexée par le jour du réveil ; `asleepSeconds` est le temps de sommeil. */
data class SleepNightInput(val wakeDay: LocalDate, val asleepSeconds: Long)

/** Fréquence cardiaque au repos mesurée ce jour-là (bpm). */
data class RestingHrInput(val day: LocalDate, val bpm: Double)

/** Variabilité cardiaque RMSSD mesurée ce jour-là (ms), le matin. */
data class HrvInput(val day: LocalDate, val rmssdMs: Double)

/** Entrées brutes du jumeau : journal d'entraînement + mesures Santé. */
data class PhysiologyInputs(
    val sessions: List<SessionLogInput> = emptyList(),
    val nights: List<SleepNightInput> = emptyList(),
    val restingHeartRates: List<RestingHrInput> = emptyList(),
    val hrv: List<HrvInput> = emptyList(),
)
