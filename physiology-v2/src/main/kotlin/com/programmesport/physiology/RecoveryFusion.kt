package com.programmesport.physiology

import java.time.LocalDate

/**
 * Poids de la fusion (PROMPT-GLM-3 §2.A.4), explicables par construction : à
 * défaut, chaque signal pèse pareil. La calibration personnelle (partie B) peut
 * les déplacer, chacun borné entre [FusionWeights.BOUND_LOW] et
 * [FusionWeights.BOUND_HIGH] fois sa valeur par défaut, puis renormalisés.
 */
data class FusionWeights(
    val sleep: Double = 1.0,
    val restingHeartRate: Double = 1.0,
    val heartRateVariability: Double = 1.0,
    val load: Double = 1.0,
) {
    companion object {
        const val BOUND_LOW = 0.5
        const val BOUND_HIGH = 2.0
        val DEFAULT = FusionWeights()
    }

    fun renormalized(): FusionWeights {
        val sum = sleep + restingHeartRate + heartRateVariability + load
        val target = DEFAULT.sleep + DEFAULT.restingHeartRate + DEFAULT.heartRateVariability + DEFAULT.load
        return FusionWeights(sleep / sum * target, restingHeartRate / sum * target, heartRateVariability / sum * target, load / sum * target)
    }

    fun describe(): String =
        "sommeil ${French.number(sleep * 100 / 4)} %, cœur au repos ${French.number(restingHeartRate * 100 / 4)} %, " +
            "variabilité ${French.number(heartRateVariability * 100 / 4)} %, charge ${French.number(load * 100 / 4)} %"
}

/** État de récupération fusionné, avec le détail des contributions (PROMPT-GLM-3 §2.A.4). */
data class FusedRecovery(
    val day: LocalDate,
    val state: RecoveryLabel,
    /** Score pondéré dans [−1 ; +1] ; null si inconnu. */
    val score: Double?,
    val weights: FusionWeights,
    /** Une ligne par signal qui a contribué, avec son sens et son poids. */
    val contributions: List<String>,
    val reasons: List<String>,
    val confidence: Confidence,
)

/**
 * Fusion de la récupération : sommeil, fréquence au repos et variabilité cardiaque
 * du matin (DailyRecovery, METHODES.md §3) plus l'équilibre de charge (METHODES §2).
 * Chaque signal connu vote −1 (défavorable), 0 (normal) ou +1 (favorable) ; un
 * signal inconnu est exclu, jamais deviné ; il faut au moins deux signaux connus.
 *
 * Le score pondéré = Σ(poids × vote) / Σ(poids des connus). États : ≤ −0,35 fatigué,
 * ≥ +0,35 frais, sinon normal — entre « un signal défavorable » (−0,25 à poids
 * égaux) et « deux » (−0,5) : il en faut presque un et demi pour basculer.
 */
object RecoveryFusion {
    const val TIRED_BELOW = -0.35
    const val FRESH_ABOVE = 0.35

    /**
     * Pente du vote de charge : l'équilibre relatif quotidien oscille au rythme
     * des séances (une veille de séance est souvent bien au-dessus de l'habitude) ;
     * un écart plein — 100 % au-dessus ou en dessous — donne seul un vote plein.
     */
    const val LOAD_VOTE_SPAN = 1.0

    fun combine(
        recovery: RecoverySnapshot,
        balance: LoadBalance,
        weights: FusionWeights = FusionWeights.DEFAULT,
        signals: BodySignalsResult? = null,
    ): FusedRecovery {
        val day = recovery.day
        val parts = mutableListOf<Triple<String, Double, Double>>() // libellé, poids, vote
        val contributions = mutableListOf<String>()
        val missing = mutableListOf<String>()

        fun voteOf(outcome: SignalOutcome): Double = when (outcome) {
            SignalOutcome.UNFAVORABLE -> -1.0
            SignalOutcome.FAVORABLE -> 1.0
            else -> 0.0
        }

        // Une donnée du jour écartée par la qualité (heure inhabituelle) ne vote
        // pas, même si la lecture du matin (mission 1) aurait pu l'utiliser.
        fun discarded(kind: SignalKind): Boolean =
            signals != null && signals.signal(when (kind) {
                SignalKind.SLEEP -> BodySignalKind.SLEEP
                SignalKind.RESTING_HEART_RATE -> BodySignalKind.RESTING_HEART_RATE
                SignalKind.HEART_RATE_VARIABILITY -> BodySignalKind.HEART_RATE_VARIABILITY
            }).dayDataDiscarded

        for (signal in recovery.signals) {
            when (signal.kind) {
                SignalKind.SLEEP -> {
                    if (signal.outcome.isCounted() && !discarded(signal.kind)) parts += Triple("sommeil", weights.sleep, voteOf(signal.outcome))
                    else if (signal.outcome == SignalOutcome.UNKNOWN || signal.outcome == SignalOutcome.DISCARDED || discarded(signal.kind)) missing.add("sommeil")
                }
                SignalKind.RESTING_HEART_RATE -> {
                    if (signal.outcome.isCounted() && !discarded(signal.kind)) parts += Triple("cœur au repos", weights.restingHeartRate, voteOf(signal.outcome))
                    else if (signal.outcome == SignalOutcome.UNKNOWN || signal.outcome == SignalOutcome.DISCARDED || discarded(signal.kind)) missing.add("cœur au repos")
                }
                SignalKind.HEART_RATE_VARIABILITY -> {
                    if (signal.outcome.isCounted() && !discarded(signal.kind)) parts += Triple("variabilité cardiaque", weights.heartRateVariability, voteOf(signal.outcome))
                    else if (signal.outcome == SignalOutcome.UNKNOWN || signal.outcome == SignalOutcome.DISCARDED || discarded(signal.kind)) missing.add("variabilité cardiaque")
                }
            }
        }
        // La charge vote par son équilibre relatif (fitness − fatigue, Morton 1990) :
        // +100 % au-dessus de l'habitude = vote −1 ; symétrique en dessous.
        if (balance.relative != null) {
            val vote = (-(balance.relative ?: 0.0) / LOAD_VOTE_SPAN).coerceIn(-1.0, 1.0)
            parts += Triple("charge récente", weights.load, vote)
        } else {
            missing.add("charge")
        }

        val reasons = mutableListOf<String>()
        if (parts.size < 2) {
            reasons.add("Trop de signaux manquent (${missing.joinToString(", ")}) : ta récupération reste inconnue.")
            return FusedRecovery(day, RecoveryLabel.UNKNOWN, null, weights, listOf("Trop de signaux manquent : récupération inconnue."), reasons,
                Confidence(ConfidenceLevel.INSUFFICIENT, emptyList()))
        }

        val weightSum = parts.sumOf { it.second }
        val score = parts.sumOf { it.second * it.third } / weightSum
        val state = when {
            score <= TIRED_BELOW -> RecoveryLabel.TIRED
            score >= FRESH_ABOVE -> RecoveryLabel.FRESH
            else -> RecoveryLabel.NORMAL
        }
        for ((label, weight, vote) in parts) {
            val possessive = if (label == "variabilité cardiaque" || label == "charge récente") "Ta" else "Ton"
            val direction = when {
                vote < -0.25 -> "pèse contre"
                vote > 0.25 -> "pèse pour"
                else -> "reste neutre"
            }
            contributions.add(
                when (vote) {
                    0.0 -> "$possessive $label $direction (poids ${French.number(weight * 100 / 4)} %)."
                    -1.0 -> "$possessive $label pèse contre (poids ${French.number(weight * 100 / 4)} %)."
                    1.0 -> "$possessive $label pèse pour (poids ${French.number(weight * 100 / 4)} %)."
                    else -> "$possessive $label $direction (poids ${French.number(weight * 100 / 4)} %, vote ${French.number(vote, 2)})."
                },
            )
        }
        reasons.add(0, "Ta récupération : ${state.french} (score ${French.number(score, 2)} sur −1 à +1).")

        var level = when (parts.size) {
            4 -> ConfidenceLevel.HIGH
            3 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
        if (recovery.confidence.level.ordinal > level.ordinal) level = recovery.confidence.level
        if (balance.confidence.level.ordinal > level.ordinal) level = balance.confidence.level

        return FusedRecovery(day, state, score, weights, contributions, reasons, Confidence(level, emptyList()))
    }

    private fun SignalOutcome.isCounted() = this == SignalOutcome.FAVORABLE || this == SignalOutcome.NORMAL || this == SignalOutcome.UNFAVORABLE

    private fun down(level: ConfidenceLevel): ConfidenceLevel =
        ConfidenceLevel.entries[minOf(level.ordinal + 1, ConfidenceLevel.INSUFFICIENT.ordinal)]
}
