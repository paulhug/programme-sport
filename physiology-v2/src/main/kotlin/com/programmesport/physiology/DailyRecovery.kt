package com.programmesport.physiology

import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.sqrt

/** État de récupération du jour (METHODES.md §3). Un état, jamais un diagnostic. */
enum class RecoveryLabel { FRESH, NORMAL, TIRED, UNKNOWN;

    /** Libellé français utilisé dans les textes. */
    val french: String
        get() = when (this) {
            FRESH -> "frais"
            NORMAL -> "normal"
            TIRED -> "fatigué"
            UNKNOWN -> "inconnu"
        }
}

enum class SignalKind { RESTING_HEART_RATE, HEART_RATE_VARIABILITY, SLEEP }

enum class SignalOutcome { FAVORABLE, NORMAL, UNFAVORABLE, UNKNOWN, DISCARDED }

data class SignalReading(
    val kind: SignalKind,
    val outcome: SignalOutcome,
    /** Jours distincts de la référence personnelle (0 si inconnu ou écarté). */
    val referenceDays: Int,
    val reasons: List<String>,
)

data class RecoverySnapshot(
    val day: LocalDate,
    val state: RecoveryLabel,
    val signals: List<SignalReading>,
    val reasons: List<String>,
    val confidence: Confidence,
    val used: List<String>,
    val missing: List<String>,
)

/**
 * Récupération du jour : fréquence au repos, variabilité cardiaque et sommeil comparés
 * à la référence personnelle des 28 jours précédant le jour évalué (METHODES.md §3).
 * Une mesure absente est inconnue ; une valeur impossible est écartée ; jamais remplacée.
 */
object DailyRecovery {
    const val REFERENCE_DAYS = 28
    const val MIN_REFERENCE_DAYS = 14

    const val RHR_MIN_BPM = 30.0
    const val RHR_MAX_BPM = 150.0
    const val HRV_MIN_MS = 5.0
    const val HRV_MAX_MS = 300.0
    const val SLEEP_MIN_SECONDS = 600L
    const val SLEEP_MAX_SECONDS = 24L * 3600L

    /** Planchers de dispersion (anti division par zéro), METHODES.md §3. */
    const val RHR_SD_FLOOR_BPM = 1.0
    const val HRV_SD_FLOOR_LN = 0.1

    /** Seuil du signal en écarts-types (|z| ≥ 1). */
    const val Z_SIGNAL = 1.0

    /** Borne de nuit adulte (7 h, Hirshkowitz 2015) et écarts à la référence personnelle. */
    const val SHORT_NIGHT_SECONDS = 7L * 3600L
    const val SHORT_DIFF_MINUTES = 30.0
    const val VERY_SHORT_DIFF_MINUTES = 60.0
    const val LONG_DIFF_MINUTES = 45.0

    fun evaluate(inputs: PhysiologyInputs, moment: PhysiologyMoment): RecoverySnapshot {
        val day = moment.day
        val rhr = restingSignal(inputs.restingHeartRates.map { it.day to it.bpm }, day)
        val hrv = hrvSignal(inputs.hrv.map { it.day to it.rmssdMs }, day)
        val sleep = sleepSignal(inputs.nights, day)
        val signals = listOf(rhr, hrv, sleep)

        val known = signals.filter { it.outcome != SignalOutcome.UNKNOWN && it.outcome != SignalOutcome.DISCARDED }
        val favorable = known.count { it.outcome == SignalOutcome.FAVORABLE }
        val unfavorable = known.count { it.outcome == SignalOutcome.UNFAVORABLE }
        val state = when {
            known.size < 2 -> RecoveryLabel.UNKNOWN
            unfavorable >= 2 -> RecoveryLabel.TIRED
            favorable >= 2 && unfavorable == 0 -> RecoveryLabel.FRESH
            else -> RecoveryLabel.NORMAL
        }

        val reasons = mutableListOf<String>()
        reasons += signals.flatMap { it.reasons }
        if (state == RecoveryLabel.UNKNOWN) {
            reasons += when (known.size) {
                0 -> "Pas assez de mesures ce matin : ton état de récupération est inconnu."
                else -> "Une seule mesure exploitable ce matin : pas de conclusion, ton état de récupération est inconnu."
            }
        }

        val used = mutableListOf<String>()
        val missing = mutableListOf<String>()
        var level = when (known.size) {
            3 -> ConfidenceLevel.HIGH
            2 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.INSUFFICIENT
        }
        val confidenceReasons = mutableListOf<String>()
        if (signals.any { it.outcome == SignalOutcome.DISCARDED }) {
            confidenceReasons.add("Au moins une valeur impossible a été écartée ce matin.")
            level = down(level)
        }
        val weakestKnown = known.map { it.referenceDays }.filter { it in MIN_REFERENCE_DAYS..20 }.minOrNull()
        if (state != RecoveryLabel.UNKNOWN && weakestKnown != null) {
            confidenceReasons.add("Référence courte : ${French.accord(weakestKnown, "jour")} sur $REFERENCE_DAYS pour une mesure.")
            level = down(level)
        }

        if (rhr.outcome.isExploitable()) used.add("Fréquence au repos : référence de ${French.accord(rhr.referenceDays, "jour")}.")
        if (hrv.outcome.isExploitable()) used.add("Variabilité cardiaque : référence de ${French.accord(hrv.referenceDays, "jour")}.")
        if (sleep.outcome.isExploitable()) used.add("Sommeil : référence de ${French.accord(sleep.referenceDays, "nuit")}.")
        if (rhr.outcome == SignalOutcome.UNKNOWN) missing.add("Pas de fréquence au repos ce matin.")
        if (hrv.outcome == SignalOutcome.UNKNOWN) missing.add("Pas de variabilité cardiaque ce matin.")
        if (sleep.outcome == SignalOutcome.UNKNOWN) missing.add("Pas de sommeil enregistré pour cette nuit.")
        if (rhr.outcome == SignalOutcome.DISCARDED) missing.add("Fréquence au repos : valeur impossible écartée ce matin.")
        if (hrv.outcome == SignalOutcome.DISCARDED) missing.add("Variabilité cardiaque : valeur impossible écartée ce matin.")
        if (sleep.outcome == SignalOutcome.DISCARDED) missing.add("Sommeil : valeur impossible écartée.")
        for (s in listOf("Fréquence au repos" to rhr, "Variabilité cardiaque" to hrv, "Sommeil" to sleep)) {
            val (label, signal) = s
            if (signal.referenceDays in 1 until MIN_REFERENCE_DAYS && signal.outcome != SignalOutcome.DISCARDED) {
                val unit = French.accord(signal.referenceDays, if (signal.kind == SignalKind.SLEEP) "nuit" else "jour")
                missing.add("$label : pas assez d'historique ($unit sur $MIN_REFERENCE_DAYS).")
            }
        }

        return RecoverySnapshot(day, state, signals, reasons, Confidence(level, confidenceReasons), used, missing)
    }

    private fun SignalOutcome.isExploitable() = this != SignalOutcome.UNKNOWN && this != SignalOutcome.DISCARDED

    /** Jours de référence distincts à partir de mesures quotidiennes déjà agrégées par jour. */
    private fun dailyValues(values: List<Pair<LocalDate, Double>>, day: LocalDate, valid: (Double) -> Boolean): Pair<Double?, List<Double>> {
        val today = values.filter { it.first == day }.map { it.second }.filter(valid)
        val ref = (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }.mapNotNull { d ->
            values.filter { it.first == d }.map { it.second }.filter(valid).takeIf { it.isNotEmpty() }?.average()
        }
        return (if (today.isEmpty()) null else today.average()) to ref
    }

    private fun sdOf(values: List<Double>): Double {
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    }

    private fun restingSignal(values: List<Pair<LocalDate, Double>>, day: LocalDate): SignalReading {
        val valid = { v: Double -> v in RHR_MIN_BPM..RHR_MAX_BPM }
        val hadSome = values.any { it.first == day }
        val (value, ref) = dailyValues(values, day, valid)
        if (value == null) {
            return SignalReading(
                SignalKind.RESTING_HEART_RATE,
                if (hadSome) SignalOutcome.DISCARDED else SignalOutcome.UNKNOWN,
                0,
                if (hadSome) listOf("Fréquence au repos annoncée hors bornes possibles : valeur écartée.") else emptyList(),
            )
        }
        if (ref.size < MIN_REFERENCE_DAYS) {
            return SignalReading(
                SignalKind.RESTING_HEART_RATE, SignalOutcome.UNKNOWN, ref.size,
                listOf("Ta fréquence au repos : ${French.number(value)} bpm. Pas assez d'historique pour la comparer (${French.accord(ref.size, "jour")} sur $MIN_REFERENCE_DAYS)."),
            )
        }
        val mean = ref.average()
        val z = (value - mean) / maxOf(sdOf(ref), RHR_SD_FLOOR_BPM)
        val outcome = when {
            z >= Z_SIGNAL -> SignalOutcome.UNFAVORABLE
            z <= -Z_SIGNAL -> SignalOutcome.FAVORABLE
            else -> SignalOutcome.NORMAL
        }
        val phrase = when (outcome) {
            SignalOutcome.UNFAVORABLE -> "Ta fréquence au repos : ${French.number(value)} bpm, contre ${French.number(mean)} en moyenne sur tes $REFERENCE_DAYS derniers jours : plus haute que d'habitude."
            SignalOutcome.FAVORABLE -> "Ta fréquence au repos : ${French.number(value)} bpm, contre ${French.number(mean)} en moyenne : plus basse que d'habitude."
            else -> "Ta fréquence au repos : ${French.number(value)} bpm, comme d'habitude (${French.number(mean)} bpm en moyenne)."
        }
        return SignalReading(SignalKind.RESTING_HEART_RATE, outcome, ref.size, listOf(phrase))
    }

    private fun hrvSignal(values: List<Pair<LocalDate, Double>>, day: LocalDate): SignalReading {
        val valid = { v: Double -> v in HRV_MIN_MS..HRV_MAX_MS }
        val hadSome = values.any { it.first == day }
        val (value, refRaw) = dailyValues(values, day, valid)
        if (value == null) {
            return SignalReading(
                SignalKind.HEART_RATE_VARIABILITY,
                if (hadSome) SignalOutcome.DISCARDED else SignalOutcome.UNKNOWN,
                0,
                if (hadSome) listOf("Variabilité cardiaque annoncée hors bornes possibles : valeur écartée.") else emptyList(),
            )
        }
        // Décision en ln(RMSSD) (Plews 2013) ; affichage en ms brutes.
        val refLn = refRaw.map { ln(it) }
        if (refLn.size < MIN_REFERENCE_DAYS) {
            return SignalReading(
                SignalKind.HEART_RATE_VARIABILITY, SignalOutcome.UNKNOWN, refLn.size,
                listOf("Ta variabilité cardiaque : ${French.number(value)} ms. Pas assez d'historique pour la comparer (${French.accord(refLn.size, "jour")} sur $MIN_REFERENCE_DAYS)."),
            )
        }
        val mean = refLn.average()
        val z = (ln(value) - mean) / maxOf(sdOf(refLn), HRV_SD_FLOOR_LN)
        val outcome = when {
            z <= -Z_SIGNAL -> SignalOutcome.UNFAVORABLE
            z >= Z_SIGNAL -> SignalOutcome.FAVORABLE
            else -> SignalOutcome.NORMAL
        }
        val displayMean = refRaw.average()
        val phrase = when (outcome) {
            SignalOutcome.UNFAVORABLE -> "Ta variabilité cardiaque : ${French.number(value)} ms, contre ${French.number(displayMean)} en moyenne sur tes $REFERENCE_DAYS derniers jours : plus basse que d'habitude."
            SignalOutcome.FAVORABLE -> "Ta variabilité cardiaque : ${French.number(value)} ms, contre ${French.number(displayMean)} en moyenne : plus haute que d'habitude."
            else -> "Ta variabilité cardiaque : ${French.number(value)} ms, comme d'habitude (${French.number(displayMean)} ms en moyenne)."
        }
        return SignalReading(SignalKind.HEART_RATE_VARIABILITY, outcome, refLn.size, listOf(phrase))
    }

    private fun sleepSignal(nights: List<SleepNightInput>, day: LocalDate): SignalReading {
        val valid = { s: Long -> s in SLEEP_MIN_SECONDS..SLEEP_MAX_SECONDS }
        val hadSome = nights.any { it.wakeDay == day }
        val tonight = nights.filter { it.wakeDay == day && valid(it.asleepSeconds) }.maxByOrNull { it.asleepSeconds }
        if (tonight == null) {
            return SignalReading(
                SignalKind.SLEEP,
                if (hadSome) SignalOutcome.DISCARDED else SignalOutcome.UNKNOWN,
                0,
                if (hadSome) listOf("Sommeil annoncé hors bornes possibles : valeur écartée.") else emptyList(),
            )
        }
        // Une seule nuit par jour de réveil : la plus longue s'il y en a plusieurs.
        val ref = (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }.mapNotNull { d ->
            nights.filter { it.wakeDay == d && valid(it.asleepSeconds) }.maxByOrNull { it.asleepSeconds }?.asleepSeconds
        }
        val seconds = tonight.asleepSeconds
        if (ref.size < MIN_REFERENCE_DAYS) {
            return SignalReading(
                SignalKind.SLEEP, SignalOutcome.UNKNOWN, ref.size,
                listOf("Ta nuit : ${French.hoursMinutes(seconds)}. Pas assez d'historique pour la comparer (${French.accord(ref.size, "nuit")} sur $MIN_REFERENCE_DAYS)."),
            )
        }
        val mean = ref.average()
        val diffMinutes = (seconds - mean) / 60.0
        val unfavorable = (seconds < SHORT_NIGHT_SECONDS && diffMinutes <= -SHORT_DIFF_MINUTES) || diffMinutes <= -VERY_SHORT_DIFF_MINUTES
        val favorable = !unfavorable && diffMinutes >= LONG_DIFF_MINUTES
        val outcome = when {
            unfavorable -> SignalOutcome.UNFAVORABLE
            favorable -> SignalOutcome.FAVORABLE
            else -> SignalOutcome.NORMAL
        }
        val phrase = when (outcome) {
            SignalOutcome.UNFAVORABLE -> "Ta nuit a été courte : ${French.hoursMinutes(seconds)}, contre ${French.hoursMinutes(mean.toLong())} en moyenne."
            SignalOutcome.FAVORABLE -> "Ta nuit a été plus longue que d'habitude : ${French.hoursMinutes(seconds)}, contre ${French.hoursMinutes(mean.toLong())} en moyenne."
            else -> "Ta nuit : ${French.hoursMinutes(seconds)}, comme d'habitude (${French.hoursMinutes(mean.toLong())} en moyenne)."
        }
        return SignalReading(SignalKind.SLEEP, outcome, ref.size, listOf(phrase))
    }

    private fun down(level: ConfidenceLevel): ConfidenceLevel =
        ConfidenceLevel.entries[minOf(level.ordinal + 1, ConfidenceLevel.INSUFFICIENT.ordinal)]
}
