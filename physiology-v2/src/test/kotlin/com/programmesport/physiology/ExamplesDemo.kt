package com.programmesport.physiology

import java.time.LocalDate

/**
 * Les trois journées types de programme-sport-v2/jumeau/EXEMPLES.md. La démo imprime
 * ce que le moteur sort, mot pour mot ; ExamplesLockTest verrouille les phrases.
 *
 * Données synthétiques, déterministes, sans aucune donnée réelle d'une personne.
 */
object ExamplesDemo {
    val day = LocalDate.of(2026, 11, 7)

    /** Huit semaines régulières : 4 séances/semaine (lun, mar, jeu, ven), santé stable. */
    private fun regularWeeks(minutes: Long, rpe: Double): List<SessionLogInput> {
        val out = mutableListOf<SessionLogInput>()
        var weekStart = day.minusDays(56)
        while (weekStart.dayOfWeek.value != 1) weekStart = weekStart.plusDays(1)
        while (!weekStart.isAfter(day.minusDays(1))) {
            for (wd in setOf(1, 2, 4, 5)) {
                val s = weekStart.plusDays((wd - 1).toLong())
                if (!s.isAfter(day.minusDays(1))) out += SessionLogInput("s-$s", s, minutes * 60, rpe)
            }
            weekStart = weekStart.plusDays(7)
        }
        return out
    }

    private fun health(morningRhr: Double, morningHrv: Double, nightSeconds: Long): Triple<List<RestingHrInput>, List<HrvInput>, List<SleepNightInput>> {
        val rhr = (0..55L).map { RestingHrInput(day.minusDays(it), if (it == 0L) morningRhr else 54.0) }
        val hrv = (0..55L).map { HrvInput(day.minusDays(it), if (it == 0L) morningHrv else 48.0) }
        val nights = (0..55L).map { SleepNightInput(day.minusDays(it), if (it == 0L) nightSeconds else 7L * 3600 + 30 * 60) }
        return Triple(rhr, hrv, nights)
    }

    /** Jour FRAIS : entraînement régulier, FC au repos basse, VFC haute, nuit longue. */
    fun fresh(): PhysiologyInputs {
        val (rhr, hrv, nights) = health(morningRhr = 50.0, morningHrv = 60.0, nightSeconds = 8L * 3600 + 15 * 60)
        return PhysiologyInputs(regularWeeks(60, 6.0), nights, rhr, hrv)
    }

    /** Jour FATIGUÉ : entraînement régulier, mais nuit courte, FC au repos haute, VFC basse. */
    fun tired(): PhysiologyInputs {
        val (rhr, hrv, nights) = health(morningRhr = 59.0, morningHrv = 34.0, nightSeconds = 5L * 3600 + 40 * 60)
        return PhysiologyInputs(regularWeeks(60, 6.0), nights, rhr, hrv)
    }

    /** Jour INCONNU : rien dans le journal. */
    fun unknown(): PhysiologyInputs = PhysiologyInputs()

    /**
     * Journée « signaux du corps à la baisse » : nuit courte, cœur au repos haut,
     * VFC des 7 derniers jours en baisse, pas bien en dessous de la zone — mais
     * tout le reste de la santé est régulier depuis huit semaines.
     */
    fun bodySignalsLow(): PhysiologyInputs {
        val days = 8L * 7
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            if (d.dayOfWeek.value in setOf(1, 3, 5)) SessionLogInput("s-$d", d, 3600, 6.0) else null
        }
        val nights = (0..days).map { i -> SleepNightInput(day.minusDays(i), if (i == 0L) 5L * 3600 + 20 * 60 else 7L * 3600 + 20 * 60) }
        val rhr = (0..days).map { i -> RestingHrInput(day.minusDays(i), if (i == 0L) 60.0 else 54.0, 6) }
        val hrv = (0..days).map { i -> HrvInput(day.minusDays(i), if (i < 7L) 34.0 else 48.0, 6) }
        val steps = (0..days).map { i -> StepsInput(day.minusDays(i), if (i == 0L) 3200.0 else 9000.0) }
        return PhysiologyInputs(sessions, nights, rhr, hrv, steps)
    }

    /**
     * Journée « tout dans la zone, mais la qualité de donnée travaille » : une
     * sieste et un doublon de source sur la même nuit, une mesure de cœur au repos
     * prise à 22 h (écartée), le reste régulier.
     */
    fun bodySignalsQuality(): PhysiologyInputs {
        val days = 8L * 7
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            if (d.dayOfWeek.value in setOf(1, 3, 5)) SessionLogInput("s-$d", d, 3600, 6.0) else null
        }
        val nights = (1..days).map { SleepNightInput(day.minusDays(it), 7L * 3600 + 20 * 60) } +
            SleepNightInput(day, 7L * 3600 + 30 * 60) + SleepNightInput(day, 7L * 3600 + 15 * 60) + SleepNightInput(day, 40 * 60)
        val rhr = (1..days).map { RestingHrInput(day.minusDays(it), 54.0, 6) } + RestingHrInput(day, 54.0, 22)
        val hrv = (0..days).map { HrvInput(day.minusDays(it), 48.0, 6) }
        return PhysiologyInputs(sessions, nights, rhr, hrv)
    }

    /**
     * Journée calculée à partir d'un JOURNAL RÉEL DE TEST (entrées du journal V1,
     * types de domain-model) : huit semaines de séances guidées (lun, mar, jeu, ven)
     * de 60 min à l'effort 6, import Health Connect quotidien (FC au repos 54 bpm,
     * VFC 48 ms, sommeil agrégé ignoré) ; ce matin : FC au repos 50, VFC 60.
     */
    fun realJournal(): JournalTranslation {
        val paris = java.time.ZoneId.of("Europe/Paris")
        fun at(d: LocalDate, hour: Int) = d.atTime(hour, 0).atZone(paris).toInstant().toEpochMilli()
        val entries = mutableListOf<com.programmesport.Entry>()
        var seq = 0
        // Séances guidées passées : Activity terminées (SessionReducer.activity).
        for (i in 1..56L) {
            val d = day.minusDays(i)
            if (d.dayOfWeek.value in setOf(1, 2, 4, 5)) {
                val activity = com.programmesport.Activity(
                    id = "seance-$d", sport = "musculation", at = at(d, 18), zone = paris.id,
                    duration = 3600L, rpe = 6.0,
                    sources = listOf(com.programmesport.Source(com.programmesport.Origin.MANUAL, "séance guidée", "seance-$d", at(d, 19))),
                    state = com.programmesport.ActivityState.COMPLETED,
                )
                entries += com.programmesport.Entry(
                    id = "e-a-${seq++}", entity = "seance-$d", kind = "activity",
                    at = at(d, 18), recorded = at(d, 19), zone = paris.id,
                    payload = com.programmesport.Codec.json.encodeToString(activity),
                )
            }
        }
        // Import Santé quotidien : FC au repos, VFC (instants de mesure), sommeil
        // agrégé découpé à minuit (ignoré par l'adaptateur, listé).
        for (i in 0..55L) {
            val d = day.minusDays(i)
            val rhr = if (i == 0L) 50.0 else 54.0
            val hrv = if (i == 0L) 60.0 else 48.0
            fun obs(metric: String, value: Double, unit: String, entity: String) =
                com.programmesport.Observation(
                    id = "o-$entity", metric = metric, value = value, unit = unit,
                    at = at(d, 6), zone = paris.id,
                    source = com.programmesport.Source(com.programmesport.Origin.IMPORTED, "Health Connect · samsung", "hc-$entity", at(d, 6)),
                )
            for ((metric, value, unit) in listOf(Triple("rhr", rhr, "bpm"), Triple("hrv", hrv, "ms"), Triple("sleep", 7.5, "h"))) {
                val entity = "$metric-$d"
                entries += com.programmesport.Entry(
                    id = "e-o-${seq++}", entity = entity, kind = "observation",
                    at = at(d, 6), recorded = at(d, 7), zone = paris.id,
                    payload = com.programmesport.Codec.json.encodeToString(obs(metric, value, unit, entity)),
                )
            }
        }
        return JournalAdapter.fromJournal(entries, paris)
    }

    private fun print(title: String, inputs: PhysiologyInputs, extraMissing: List<String> = emptyList()) {
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        println("=== $title — samedi 7 novembre 2026 ===")
        println("État de récupération : " + evaluation.recovery.state.french + " (confiance " + when (evaluation.confidence.level) {
            ConfidenceLevel.HIGH -> "haute"
            ConfidenceLevel.MEDIUM -> "moyenne"
            ConfidenceLevel.LOW -> "basse"
            ConfidenceLevel.INSUFFICIENT -> "insuffisante"
        } + ")")
        if (evaluation.balance.difference != null) {
            println("Charge récente (7 jours) : ${French.number(evaluation.balance.acute!!)} UA ; habituelle (42 jours) : ${French.number(evaluation.balance.chronic!!)} UA ; équilibre : ${French.number(evaluation.balance.difference!!)} UA.")
        }
        println("Recommandation : " + evaluation.advice.label.french)
        println("Raisons de l'état :")
        evaluation.recovery.reasons.forEach { println("  - $it") }
        println("Raisons de la recommandation :")
        evaluation.advice.reasons.forEach { println("  - $it") }
        if (evaluation.used.isNotEmpty()) {
            println("Données utilisées :")
            evaluation.used.forEach { println("  - $it") }
        }
        if (evaluation.missing.isNotEmpty() || extraMissing.isNotEmpty()) {
            println("Données manquantes :")
            (evaluation.missing + extraMissing).forEach { println("  - $it") }
        }
        println()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        print("JOUR FRAIS", fresh())
        print("JOUR FATIGUÉ", tired())
        print("JOUR INCONNU", unknown())
        val real = realJournal()
        print("JOURNÉE RÉELLE (journal de test)", real.inputs, real.ignored)
        printSignals("SIGNALS DU CORPS À LA BAISSE", bodySignalsLow())
        printSignals("SIGNALS DU CORPS, QUALITÉ DE DONNÉE", bodySignalsQuality())
    }

    private fun printSignals(title: String, inputs: PhysiologyInputs) {
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        println("=== $title — samedi 7 novembre 2026 ===")
        println("État de récupération (fusion) : ${evaluation.fusion.state.french}" +
            (evaluation.fusion.score?.let { " (score ${French.number(it, 2)} sur −1 à +1)" } ?: "") + ".")
        evaluation.signals.signals.forEach { s -> s.reasons.forEach { println("  $it") } }
        if (evaluation.signals.qualityNotes.isNotEmpty()) {
            println("Qualité de la donnée :")
            evaluation.signals.qualityNotes.forEach { println("  - $it") }
        }
        println("Fusion :")
        evaluation.fusion.contributions.forEach { println("  - $it") }
        val proposition = SessionProposition.propose(evaluation, PlannedSession(day, 60, 5.0), listOf(PlannedSession(day, 60, 5.0)), null)
        println("Proposition : ${proposition.option.french}")
        proposition.reasons.forEach { println("  - $it") }
        proposition.careNotice?.let { println("  - $it") }
        println()
    }
}
