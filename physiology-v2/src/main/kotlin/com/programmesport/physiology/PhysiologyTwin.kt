package com.programmesport.physiology

import java.time.LocalDate

/**
 * Lecture du matin par le jumeau physiologique : assemble charge, forme/fatigue/
 * équilibre, récupération du jour et recommandation d'intensité (PROMPT-GLM §5).
 *
 * Pureté : mêmes entrées, mêmes sorties ; le moment du calcul est un paramètre ;
 * aucun réseau, aucune horloge, aucune écriture.
 */
data class PhysiologyEvaluation(
    val day: LocalDate,
    val balance: LoadBalance,
    val recovery: RecoverySnapshot,
    val advice: Advice,
    /** Confiance d'ensemble : la plus basse des composantes publiées (METHODES.md §5). */
    val confidence: Confidence,
    val used: List<String>,
    val missing: List<String>,
    /** Charges par jour de la fenêtre chronique (42 jours), les plus récentes en dernier. */
    val loads: List<DayLoad>,
    /** Lignes de base personnelles des signaux du corps (mission 3, partie A). */
    val signals: BodySignalsResult,
    /** Récupération fusionnée : signaux du matin + charge, poids explicables. */
    val fusion: FusedRecovery,
)

object PhysiologyTwin {

    fun evaluate(inputs: PhysiologyInputs, moment: PhysiologyMoment): PhysiologyEvaluation {
        val dailyLoads = TrainingLoad.dailyLoads(inputs.sessions)
        val dataDays = buildSet {
            dailyLoads.values.forEach { if (it.countedSessions > 0) add(it.day) }
            inputs.restingHeartRates.forEach { add(it.day) }
            inputs.hrv.forEach { add(it.day) }
            inputs.nights.forEach { add(it.wakeDay) }
        }
        val balance = FitnessFatigue.evaluate(dailyLoads, dataDays, moment)
        val recovery = DailyRecovery.evaluate(inputs, moment)
        val advice = IntensityAdvice.decide(recovery, balance)

        val parts = mutableListOf<Confidence>()
        if (balance.acute != null || balance.chronic != null) parts += balance.confidence
        if (recovery.state != RecoveryLabel.UNKNOWN) parts += recovery.confidence
        val overall = if (parts.isEmpty()) Confidence.INSUFFICIENT else Confidence.lowest(parts)

        val used = balance.used + recovery.used
        val missing = balance.missing + recovery.missing

        val windowStart = moment.day.minusDays(FitnessFatigue.CHRONIC_DAYS.toLong())
        val loads = dailyLoads.values.filter { !it.day.isBefore(windowStart) }

        val signals = BodySignals.evaluate(inputs, moment)
        val fusion = RecoveryFusion.combine(recovery, balance, FusionWeights.DEFAULT, signals)

        return PhysiologyEvaluation(moment.day, balance, recovery, advice, overall, used, missing, loads, signals, fusion)
    }
}
