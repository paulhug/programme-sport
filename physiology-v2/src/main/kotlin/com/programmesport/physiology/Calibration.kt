package com.programmesport.physiology

import java.time.LocalDate

/**
 * Un matin rejoué : ce que le jumeau annonçait, et la réalité des jours suivants
 * (PROMPT-GLM-3 §3.B). Le rejeu ne regarde jamais le futur : chaque évaluation
 * n'utilise, par construction, que les données antérieures ou du matin même.
 */
data class CalibrationDay(
    val day: LocalDate,
    val announced: RecoveryLabel,
    /** Votes individuels des signaux ce matin-là (libellé fusion → vote [−1 ; 1]). */
    val votes: Map<String, Double>,
    /** Première séance réalisée dans les 7 jours suivants : effort ressenti. */
    val nextSessionRpe: Double?,
    /** … et si elle s'est terminée. */
    val nextSessionFinished: Boolean?,
    /** Nuit du lendemain (secondes). */
    val nextNightSeconds: Long?,
)

/** Accord d'un état annoncé avec la réalité (mesures simples, expliquées). */
data class StateAgreement(
    val state: RecoveryLabel,
    val mornings: Int,
    val withNextSession: Int,
    val meanNextRpe: Double?,
    val unfinishedSessions: Int,
    val meanNextNightSeconds: Double?,
)

/**
 * Rapport de calibration : mesures d'accord en clair et ajustement prudent des
 * poids de fusion. Pas de score magique : des différences moyennes, avec leurs
 * tailles d'échantillon.
 */
data class CalibrationReport(
    val daysEvaluated: Int,
    val agreement: List<StateAgreement>,
    /** Mesures d'accord, mot pour mot. */
    val lines: List<String>,
    val defaultWeights: FusionWeights,
    val adjustedWeights: FusionWeights,
    /** Pourquoi les poids sont ajustés, ou pourquoi ils restent par défaut. */
    val adjustmentReason: String,
    /** Ce que le jumeau apprend de cette personne, mot pour mot. */
    val learned: List<String>,
)

object Calibration {
    /** Seuils d'ajustement (PROMPT-GLM-3 §3.B.3), écrits et justifiés dans METHODES.md §8. */
    const val MIN_HISTORY_DAYS = 84L
    const val MIN_SESSIONS = 24
    const val MIN_EVALUATIONS = 30

    /** Un signal ne pèse ajusté que s'il discrimine sur au moins ce nombre de matins. */
    const val MIN_GROUP_DAYS = 5

    /** 1 point d'écart de RPE prédit = 25 % de poids en plus (règle expliquée). */
    const val WEIGHT_PER_RPE_POINT = 0.25

    /**
     * Rejoue le jumeau chaque matin de [from] à [until] (inclus) et note la réalité
     * qui a suivi : effort de la première séance réalisée dans les 7 jours,
     * séance terminée ou non, nuit du lendemain.
     */
    fun replay(inputs: PhysiologyInputs, from: LocalDate, until: LocalDate): List<CalibrationDay> {
        // Séances vécues (terminées, écourtées ou abandonnées), par jour : la
        // réalité regarde tout ce qui a été tenté, pas seulement ce qui compte
        // dans la charge.
        val realized = inputs.sessions
            .filter { it.status in setOf(com.programmesport.ActivityState.COMPLETED, com.programmesport.ActivityState.PARTIAL, com.programmesport.ActivityState.ABANDONED) }
            .sortedWith(compareBy({ it.day }, { it.id }))
            .groupBy { it.day }
        val nightsByDay = inputs.nights.groupBy { it.wakeDay }
        val out = mutableListOf<CalibrationDay>()
        var d = from
        while (!d.isAfter(until)) {
            val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(d))
            val votes = buildMap {
                for (s in evaluation.recovery.signals) {
                    val label = when (s.kind) {
                        SignalKind.SLEEP -> "sommeil"
                        SignalKind.RESTING_HEART_RATE -> "cœur au repos"
                        SignalKind.HEART_RATE_VARIABILITY -> "variabilité cardiaque"
                    }
                    put(label, when (s.outcome) {
                        SignalOutcome.UNFAVORABLE -> -1.0
                        SignalOutcome.FAVORABLE -> 1.0
                        else -> 0.0
                    })
                }
                evaluation.balance.relative?.let { put("charge récente", (-(it) / RecoveryFusion.LOAD_VOTE_SPAN).coerceIn(-1.0, 1.0)) }
            }
            val nextDay = realized.keys.filter { !it.isBefore(d) && it <= d.plusDays(7) }.minOrNull()
            val nextSessions = nextDay?.let { realized.getValue(it) }
            val first = nextSessions?.firstOrNull()
            val nextNight = nightsByDay[d.plusDays(1)]?.maxByOrNull { it.asleepSeconds }?.asleepSeconds
            out += CalibrationDay(
                d,
                evaluation.fusion.state,
                votes,
                nextSessionRpe = first?.rpe,
                nextSessionFinished = first?.let { it.status == com.programmesport.ActivityState.COMPLETED },
                nextNightSeconds = nextNight,
            )
            d = d.plusDays(1)
        }
        return out
    }

    fun report(inputs: PhysiologyInputs, until: LocalDate): CalibrationReport {
        val firstCounted = TrainingLoad.dailyLoads(inputs.sessions).values.firstOrNull { it.countedSessions > 0 }?.day
        val knownSessions = TrainingLoad.dailyLoads(inputs.sessions).values.sumOf { it.countedSessions - it.unknownSessions }
        val historyDays = firstCounted?.let { java.time.temporal.ChronoUnit.DAYS.between(it, until) + 1 } ?: 0L

        val from = firstCounted?.plusDays(29L) ?: until // il faut 28 jours pour un premier équilibre lisible
        val days = if (firstCounted != null && !from.isAfter(until)) replay(inputs, from, until) else emptyList()

        val agreement = days.groupBy { it.announced }.map { (state, group) ->
            val withSession = group.filter { it.nextSessionRpe != null }
            StateAgreement(
                state = state,
                mornings = group.size,
                withNextSession = withSession.size,
                meanNextRpe = withSession.mapNotNull { it.nextSessionRpe }.takeIf { it.isNotEmpty() }?.average(),
                unfinishedSessions = group.count { it.nextSessionFinished == false },
                meanNextNightSeconds = group.mapNotNull { it.nextNightSeconds }.takeIf { it.isNotEmpty() }?.average(),
            )
        }.sortedBy { it.state.ordinal }

        val lines = buildList {
            fun stateLine(a: StateAgreement, other: StateAgreement) {
                if (a.meanNextRpe != null && other.meanNextRpe != null) {
                    val gap = a.meanNextRpe - other.meanNextRpe
                    add(
                        "Quand le jumeau disait « ${a.state.french} » (${French.accord(a.withNextSession, "matin")} avec séance dans la semaine), l'effort ressenti de la séance suivante était en moyenne de ${French.number(a.meanNextRpe, 1)} sur 10 ; " +
                            "quand il disait « ${other.state.french} » (${French.accord(other.withNextSession, "matin")}), ${French.number(other.meanNextRpe, 1)}. " +
                            "Écart : ${French.points(gap)}.",
                    )
                }
            }
            val byState = agreement.associateBy { it.state }
            byState[RecoveryLabel.TIRED]?.let { t -> byState[RecoveryLabel.NORMAL]?.let { n -> stateLine(t, n) } }
            byState[RecoveryLabel.FRESH]?.let { f -> byState[RecoveryLabel.NORMAL]?.let { n -> stateLine(f, n) } }
            byState[RecoveryLabel.TIRED]?.let { t -> byState[RecoveryLabel.FRESH]?.let { f -> stateLine(t, f) } }
            for (a in agreement) {
                if (a.mornings >= MIN_GROUP_DAYS && a.unfinishedSessions > 0) {
                    add(
                        "Après ${French.accord(a.mornings, "matin")} « ${a.state.french} », ${French.accord(a.unfinishedSessions, "séance suivante non terminée", "séances suivantes non terminées")}.",
                    )
                }
            }
        }

        // — Ajustement prudent —
        val evaluatedWithSession = days.count { it.nextSessionRpe != null }
        val enough = historyDays >= MIN_HISTORY_DAYS && knownSessions >= MIN_SESSIONS && evaluatedWithSession >= MIN_EVALUATIONS
        if (!enough) {
            val why = mutableListOf<String>()
            if (historyDays < MIN_HISTORY_DAYS) why.add("${French.accord(historyDays.toInt(), "jour")} d'historique ($MIN_HISTORY_DAYS attendus)")
            if (knownSessions < MIN_SESSIONS) why.add("${French.accord(knownSessions, "séance")} à charge connue ($MIN_SESSIONS attendues)")
            if (evaluatedWithSession < MIN_EVALUATIONS) why.add("${French.accord(evaluatedWithSession, "matin")} ${if (evaluatedWithSession > 1) "évaluables" else "évaluable"} ($MIN_EVALUATIONS attendus)")
            return CalibrationReport(
                days.size, agreement, lines, FusionWeights.DEFAULT, FusionWeights.DEFAULT,
                "Poids par défaut conservés : pas assez d'historique (${why.joinToString(", ")}).",
                listOf("Pas assez d'historique pour personnaliser les poids : les valeurs par défaut restent (25 % chaque signal)."),
            )
        }

        fun discrimination(label: String): Double? {
            // Écart d'effort vécu entre les matins où le signal pesait contre et
            // tous les autres matins avec séance : c'est la seule comparaison qu'un
            // journal réel alimente assez souvent (les matins « pour » sont rares).
            val against = days.filter { (it.votes[label] ?: 0.0) <= -0.5 && it.nextSessionRpe != null }
            val others = days.filter { (it.votes[label] ?: 0.0) > -0.5 && it.nextSessionRpe != null }
            if (against.size < MIN_GROUP_DAYS || others.size < MIN_GROUP_DAYS) return null
            return against.mapNotNull { it.nextSessionRpe }.average() - others.mapNotNull { it.nextSessionRpe }.average()
        }

        val default = FusionWeights.DEFAULT
        fun tuned(base: Double, delta: Double?): Double =
            (base * (1.0 + (delta ?: 0.0) * WEIGHT_PER_RPE_POINT)).coerceIn(base * FusionWeights.BOUND_LOW, base * FusionWeights.BOUND_HIGH)

        val dSleep = discrimination("sommeil")
        val dRhr = discrimination("cœur au repos")
        val dHrv = discrimination("variabilité cardiaque")
        val dLoad = discrimination("charge récente")
        val adjusted = FusionWeights(
            sleep = tuned(default.sleep, dSleep),
            restingHeartRate = tuned(default.restingHeartRate, dRhr),
            heartRateVariability = tuned(default.heartRateVariability, dHrv),
            load = tuned(default.load, dLoad),
        ).renormalized()

        val learned = mutableListOf<String>()
        learned.add("Ce que le jumeau apprend de toi, sur ${French.accord(days.size, "matin")} rejoué${if (days.size > 1) "s" else ""} :")
        fun learnedLine(label: String, delta: Double?) {
            if (delta == null) {
                learned.add("— $label : pas assez de matins tranchés pour le juger, son poids ne change pas.")
            } else {
                learned.add("— $label : quand il pesait contre, l'effort de la séance suivante était en moyenne ${French.points(delta)} plus haut que le reste de tes séances.")
            }
        }
        learnedLine("Sommeil", dSleep)
        learnedLine("Cœur au repos", dRhr)
        learnedLine("Variabilité cardiaque", dHrv)
        learnedLine("Charge récente", dLoad)
        learned.add("Poids ajustés dans les bornes (0,5 à 2 fois la valeur par défaut), puis renormalisés : ${adjusted.describe()}.")
        val reason = "Historique suffisant (${French.accord(historyDays.toInt(), "jour")}, ${French.accord(knownSessions, "séance")}, ${French.accord(evaluatedWithSession, "matin")} évaluables) : chaque signal est pesé selon ce qu'il annonçait vraiment."
        return CalibrationReport(days.size, agreement, lines, default, adjusted, reason, learned)
    }
}
