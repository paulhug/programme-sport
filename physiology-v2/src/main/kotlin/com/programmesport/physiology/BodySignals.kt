package com.programmesport.physiology

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Signaux du corps suivis par leurs lignes de base personnelles (METHODES.md §7). */
enum class BodySignalKind { SLEEP, RESTING_HEART_RATE, HEART_RATE_VARIABILITY, STEPS }

/** Position de la valeur récente dans la zone habituelle de la personne. */
enum class ZonePosition { ABOVE, WITHIN, BELOW, UNKNOWN }

/**
 * Un signal comparé à la zone habituelle de la personne : moyenne glissante et
 * dispersion sur une fenêtre sourcée (PROMPT-GLM-3 §2.A.2). Jamais une norme de
 * population ; jamais de devinette : sans référence exploitable, tout est inconnu.
 */
data class SignalZone(
    val kind: BodySignalKind,
    /** Valeur évaluée (jour, ou moyenne 7 jours pour la VFC) ; null = inconnue. */
    val recent: Double?,
    /** Comment la valeur est construite, en clair (« la moyenne de tes 7 derniers jours »). */
    val recentDescription: String,
    /** Jours distincts de la référence effectivement exploités. */
    val baselineDays: Int,
    val zoneLow: Double?,
    val zoneHigh: Double?,
    val position: ZonePosition,
    /** Jours consécutifs hors zone jusqu'au jour évalué (0 si dans la zone). */
    val unusualDaysStreak: Int,
    val reasons: List<String>,
    /** La donnée du jour a été écartée par la qualité (ex. heure inhabituelle) : elle ne vote pas. */
    val dayDataDiscarded: Boolean = false,
)

/**
 * Qualité de la donnée (PROMPT-GLM-3 §2.A.3) : chaque note dit la règle appliquée.
 * En cas de doute, la donnée est écartée et listée — jamais remplacée.
 */
data class BodySignalsResult(
    val day: LocalDate,
    val signals: List<SignalZone>,
    val qualityNotes: List<String>,
    val missing: List<String>,
) {
    fun signal(kind: BodySignalKind): SignalZone = signals.single { it.kind == kind }
}

/**
 * Lignes de base personnelles des signaux du corps (PROMPT-GLM-3, partie A).
 *
 * Fenêtres (METHODES.md §7) :
 * - sommeil : la nuit du jour contre les 28 nuits précédentes ;
 * - fréquence au repos : la mesure du matin contre les 28 jours précédents ;
 * - variabilité cardiaque : la moyenne des 7 derniers jours de ln(RMSSD) — au moins
 *   5 jours mesurés sur 7 (compliance, Plews 2014) — contre les 28 jours
 *   précédents (dans la fourchette 28–60 jours de la littérature) ;
 * - pas : la journée contre les 28 jours précédents (contexte, hors fusion).
 *
 * La zone habituelle est la moyenne ± 1 écart-type de la référence de la personne.
 */
object BodySignals {
    const val REFERENCE_DAYS = 28
    const val MIN_REFERENCE_DAYS = 14
    const val HRV_SHORT_DAYS = 7
    const val HRV_SHORT_MIN_DAYS = 5

    /** Écart maximum à l'heure habituelle de mesure (Plews 2013 : mesure au réveil, régulière). */
    const val UNUSUAL_HOUR_SPAN = 3

    /** Une « sieste » : segment de sommeil de moins de 3 heures pour le même réveil. */
    const val NAP_MAX_SECONDS = 3L * 3600L

    /** Écart relatif au-delà duquel deux nuits du même réveil sont un probable doublon. */
    const val DUPLICATE_NIGHT_RELATIVE = 0.30

    /** Bornes de validité (METHODES.md §3) et pas : [0, 100 000]. */
    const val STEPS_MIN = 0.0
    const val STEPS_MAX = 100000.0

    fun evaluate(inputs: PhysiologyInputs, moment: PhysiologyMoment): BodySignalsResult {
        val day = moment.day
        val notes = mutableListOf<String>()
        val missing = mutableListOf<String>()

        val sleep = sleepSignal(inputs.nights, day, notes, missing)
        val rhr = restingHrSignal(inputs.restingHeartRates, day, notes, missing)
        val hrv = hrvSignal(inputs.hrv, day, notes, missing)
        val steps = stepsSignal(inputs.steps, day, notes, missing)

        return BodySignalsResult(day, listOf(sleep, rhr, hrv, steps), notes.distinct(), missing.distinct())
    }

    // — Sommeil —

    private fun sleepSignal(nights: List<SleepNightInput>, day: LocalDate, notes: MutableList<String>, missing: MutableList<String>): SignalZone {
        val valid = { s: Long -> s in DailyRecovery.SLEEP_MIN_SECONDS..DailyRecovery.SLEEP_MAX_SECONDS }
        val sameDay = nights.filter { it.wakeDay == day && valid(it.asleepSeconds) }
        // Qualité : nuits multiples pour le même réveil — la plus longue fait foi,
        // les autres sont écartées (sieste courte, ou probable doublon de sources).
        val main = sameDay.maxByOrNull { it.asleepSeconds }
        sameDay.sortedByDescending { it.asleepSeconds }.drop(1).forEach { other ->
            if (other.asleepSeconds < NAP_MAX_SECONDS) {
                notes.add("Sommeil du $day : une sieste de ${French.hoursMinutes(other.asleepSeconds)} n'entre pas dans la nuit principale.")
            } else if (abs(other.asleepSeconds - (main?.asleepSeconds ?: 0)) / (main?.asleepSeconds ?: 1).toDouble() < DUPLICATE_NIGHT_RELATIVE) {
                notes.add("Sommeil du $day : deux mesures proches de la même nuit (montre et téléphone ?), la plus longue fait foi.")
            } else {
                notes.add("Sommeil du $day : un second segment de ${French.hoursMinutes(other.asleepSeconds)} ce réveil-là est écarté, la nuit principale fait foi.")
            }
        }
        val ref = referenceSleep(nights, day)
        if (main == null) {
            missing.add("Pas de sommeil pour cette nuit.")
            return unknown(BodySignalKind.SLEEP, "la nuit", ref.size)
        }
        if (ref.size < MIN_REFERENCE_DAYS) {
            missing.add("Sommeil : pas assez de nuits de référence (${French.accord(ref.size, "nuit")} sur $MIN_REFERENCE_DAYS).")
            return SignalZone(BodySignalKind.SLEEP, main.asleepSeconds.toDouble(), "la nuit", ref.size, null, null, ZonePosition.UNKNOWN, 0,
                listOf("Ta nuit : ${French.hoursMinutes(main.asleepSeconds)}. Pas encore de zone habituelle (${French.accord(ref.size, "nuit")} sur $MIN_REFERENCE_DAYS)."))
        }
        val mean = ref.average()
        val sd = maxOf(sdOf(ref), 15.0 * 60) // plancher : 15 minutes de dispersion
        val low = mean - sd
        val high = mean + sd
        val value = main.asleepSeconds.toDouble()
        val position = when {
            value < low -> ZonePosition.BELOW
            value > high -> ZonePosition.ABOVE
            else -> ZonePosition.WITHIN
        }
        val streak = sleepStreak(nights, day, low)
        val phrase = when (position) {
            ZonePosition.BELOW -> "Ta nuit : ${French.hoursMinutes(main.asleepSeconds)}, sous ta zone habituelle (${French.hoursMinutes(low.toLong())} à ${French.hoursMinutes(high.toLong())})."
            ZonePosition.ABOVE -> "Ta nuit : ${French.hoursMinutes(main.asleepSeconds)}, au-dessus de ta zone habituelle (${French.hoursMinutes(low.toLong())} à ${French.hoursMinutes(high.toLong())})."
            ZonePosition.WITHIN -> "Ta nuit : ${French.hoursMinutes(main.asleepSeconds)}, dans ta zone habituelle (${French.hoursMinutes(low.toLong())} à ${French.hoursMinutes(high.toLong())})."
            ZonePosition.UNKNOWN -> "Ta nuit : ${French.hoursMinutes(main.asleepSeconds)}."
        }
        return SignalZone(BodySignalKind.SLEEP, value, "la nuit", ref.size, low, high, position, streak, listOf(phrase))
    }

    /** Nuits principales des 28 réveils précédant le jour (une par jour, la plus longue). */
    private fun referenceSleep(nights: List<SleepNightInput>, day: LocalDate): List<Double> =
        (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }.mapNotNull { d ->
            nights.filter { it.wakeDay == d && it.asleepSeconds in DailyRecovery.SLEEP_MIN_SECONDS..DailyRecovery.SLEEP_MAX_SECONDS }
                .maxByOrNull { it.asleepSeconds }?.asleepSeconds?.toDouble()
        }

    /** Jours consécutifs, en remontant depuis le jour évalué, où la nuit est sous la zone. */
    private fun sleepStreak(nights: List<SleepNightInput>, day: LocalDate, low: Double): Int {
        var streak = 0
        var d = day
        while (true) {
            val night = nights.filter { it.wakeDay == d }.maxByOrNull { it.asleepSeconds }?.asleepSeconds?.toDouble() ?: break
            if (night < low) streak++ else break
            d = d.minusDays(1)
        }
        return streak
    }

    // — Fréquence au repos —

    private fun restingHrSignal(values: List<RestingHrInput>, day: LocalDate, notes: MutableList<String>, missing: MutableList<String>): SignalZone {
        val valid = { v: Double -> v in DailyRecovery.RHR_MIN_BPM..DailyRecovery.RHR_MAX_BPM }
        val refDays = (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }
        val refHours = refDays.mapNotNull { d -> values.filter { it.day == d && valid(it.bpm) }.mapNotNull { it.hour }.singleOrNull() }
        val usualHour = refHours.sorted().getOrNull(refHours.size / 2)
        val usable = { m: RestingHrInput -> valid(m.bpm) && (m.hour == null || usualHour == null || abs(m.hour - usualHour) <= UNUSUAL_HOUR_SPAN) }
        val today = values.filter { it.day == day && valid(it.bpm) }
        val kept = today.filter(usable)
        today.filterNot(usable).forEach {
            notes.add("Fréquence au repos du $day mesurée à ${it.hour} h, très loin de ton heure habituelle (${usualHour ?: "?"} h) : mesure écartée.")
        }
        if (kept.isEmpty()) {
            missing.add(if (today.isEmpty()) "Pas de fréquence au repos aujourd'hui." else "Fréquence au repos d'aujourd'hui écartée (heure inhabituelle).")
            return SignalZone(BodySignalKind.RESTING_HEART_RATE, null, "la mesure du matin", countRef(values, refDays, valid, usable), null, null, ZonePosition.UNKNOWN, 0,
                emptyList(), dayDataDiscarded = today.isNotEmpty())
        }
        val value = kept.map { it.bpm }.average()
        val ref = refDays.mapNotNull { d -> values.filter { it.day == d && valid(it.bpm) }.filter(usable).map { it.bpm }.takeIf { it.isNotEmpty() }?.average() }
        if (ref.size < MIN_REFERENCE_DAYS) {
            missing.add("Fréquence au repos : pas assez de jours de référence (${French.accord(ref.size, "jour")} sur $MIN_REFERENCE_DAYS).")
            return SignalZone(BodySignalKind.RESTING_HEART_RATE, value, "la mesure du matin", ref.size, null, null, ZonePosition.UNKNOWN, 0,
                listOf("Ta fréquence au repos : ${French.number(value)} bpm. Pas encore de zone habituelle (${French.accord(ref.size, "jour")} sur $MIN_REFERENCE_DAYS)."))
        }
        val mean = ref.average()
        val sd = maxOf(sdOf(ref), DailyRecovery.RHR_SD_FLOOR_BPM)
        return zoneOf(BodySignalKind.RESTING_HEART_RATE, value, "la mesure du matin", ref.size, mean, sd, highIsUnusual = true,
            streak = hrStreak(values, day, mean + sd, usable), unit = "bpm")
    }

    /** Jours consécutifs au-dessus de la borne haute (fatigue qui s'installe). */
    private fun hrStreak(values: List<RestingHrInput>, day: LocalDate, high: Double, usable: (RestingHrInput) -> Boolean): Int {
        var streak = 0
        var d = day
        while (true) {
            val dayValues = values.filter { it.day == d }.filter(usable)
            if (dayValues.isEmpty()) break
            if (dayValues.map { it.bpm }.average() > high) streak++ else break
            d = d.minusDays(1)
        }
        return streak
    }

    private fun countRef(values: List<RestingHrInput>, refDays: List<LocalDate>, valid: (Double) -> Boolean, usable: (RestingHrInput) -> Boolean): Int =
        refDays.count { d -> values.filter { it.day == d && valid(it.bpm) }.filter(usable).isNotEmpty() }

    // — Variabilité cardiaque —

    private fun hrvSignal(values: List<HrvInput>, day: LocalDate, notes: MutableList<String>, missing: MutableList<String>): SignalZone {
        val valid = { v: Double -> v in DailyRecovery.HRV_MIN_MS..DailyRecovery.HRV_MAX_MS }
        val refDays = (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }
        val refHours = refDays.mapNotNull { d -> values.filter { it.day == d && valid(it.rmssdMs) }.mapNotNull { it.hour }.singleOrNull() }
        val usualHour = refHours.sorted().getOrNull(refHours.size / 2)
        val usable = { m: HrvInput -> valid(m.rmssdMs) && (m.hour == null || usualHour == null || abs(m.hour - usualHour) <= UNUSUAL_HOUR_SPAN) }
        val today = values.filter { it.day == day && valid(it.rmssdMs) }
        val kept = today.filter(usable)
        today.filterNot(usable).forEach {
            notes.add("Variabilité cardiaque du $day mesurée à ${it.hour} h, très loin de ton heure habituelle (${usualHour ?: "?"} h) : mesure écartée.")
        }
        // Moyenne courte : 7 derniers jours de ln(RMSSD), au moins 5 jours mesurés
        // sur 7 (compliance, Plews 2014) — le jour évalué compte.
        val shortDays = (0..HRV_SHORT_DAYS - 1L).map { day.minusDays(it) }
        val shortLn = shortDays.mapNotNull { d -> values.filter { it.day == d && valid(it.rmssdMs) }.filter(usable).map { ln(it.rmssdMs) }.takeIf { it.isNotEmpty() }?.average() }
        val refLn = refDays.mapNotNull { d -> values.filter { it.day == d && valid(it.rmssdMs) }.filter(usable).map { ln(it.rmssdMs) }.takeIf { it.isNotEmpty() }?.average() }
        // Une mesure du jour écartée pour heure inhabituelle ne vote pas, même si
        // la moyenne 7 jours pourrait vivre sans elle (cohérence des couches).
        val discardedToday = kept.isEmpty() && today.isNotEmpty()
        if (shortLn.size < HRV_SHORT_MIN_DAYS) {
            missing.add("Variabilité cardiaque : seulement ${French.accord(shortLn.size, "jour")} de mesure sur les $HRV_SHORT_DAYS derniers ($HRV_SHORT_MIN_DAYS attendus).")
            return SignalZone(BodySignalKind.HEART_RATE_VARIABILITY, null, "la moyenne de tes $HRV_SHORT_DAYS derniers jours", refLn.size, null, null, ZonePosition.UNKNOWN, 0,
                listOf("Ta variabilité cardiaque : ${French.accord(shortLn.size, "jour")} de mesure sur les $HRV_SHORT_DAYS derniers, trop peu pour la moyenne hebdomadaire."), discardedToday)
        }
        if (refLn.size < MIN_REFERENCE_DAYS) {
            missing.add("Variabilité cardiaque : pas assez de jours de référence (${French.accord(refLn.size, "jour")} sur $MIN_REFERENCE_DAYS).")
            return SignalZone(BodySignalKind.HEART_RATE_VARIABILITY, shortLn.average(), "la moyenne de tes $HRV_SHORT_DAYS derniers jours", refLn.size, null, null, ZonePosition.UNKNOWN, 0,
                listOf("Ta variabilité cardiaque des $HRV_SHORT_DAYS derniers jours : environ ${French.number(kotlin.math.exp(shortLn.average()))} ms. Pas encore de zone habituelle (${French.accord(refLn.size, "jour")} sur $MIN_REFERENCE_DAYS)."), discardedToday)
        }
        val mean = refLn.average()
        val sd = maxOf(sdOf(refLn), DailyRecovery.HRV_SD_FLOOR_LN)
        val value = shortLn.average()
        val position = when {
            value < mean - sd -> ZonePosition.BELOW
            value > mean + sd -> ZonePosition.ABOVE
            else -> ZonePosition.WITHIN
        }
        val display = kotlin.math.exp(value)
        val displayMean = kotlin.math.exp(mean)
        val phrase = when (position) {
            ZonePosition.BELOW -> "Ta variabilité cardiaque des $HRV_SHORT_DAYS derniers jours : environ ${French.number(display)} ms, sous ta zone habituelle (autour de ${French.number(displayMean)} ms)."
            ZonePosition.ABOVE -> "Ta variabilité cardiaque des $HRV_SHORT_DAYS derniers jours : environ ${French.number(display)} ms, au-dessus de ta zone habituelle (autour de ${French.number(displayMean)} ms)."
            ZonePosition.WITHIN -> "Ta variabilité cardiaque des $HRV_SHORT_DAYS derniers jours : environ ${French.number(display)} ms, dans ta zone habituelle (autour de ${French.number(displayMean)} ms)."
            ZonePosition.UNKNOWN -> "Ta variabilité cardiaque des $HRV_SHORT_DAYS derniers jours : environ ${French.number(display)} ms."
        }
        return SignalZone(BodySignalKind.HEART_RATE_VARIABILITY, value, "la moyenne de tes $HRV_SHORT_DAYS derniers jours", refLn.size,
            mean - sd, mean + sd, position, if (position == ZonePosition.BELOW) 1 else 0, listOf(phrase), discardedToday)
    }

    // — Pas (contexte) —

    private fun stepsSignal(values: List<StepsInput>, day: LocalDate, notes: MutableList<String>, missing: MutableList<String>): SignalZone {
        val valid = { v: Double -> v in STEPS_MIN..STEPS_MAX }
        val today = values.filter { it.day == day && valid(it.count) }
        val refDays = (1..REFERENCE_DAYS.toLong()).map { day.minusDays(it) }
        val ref = refDays.mapNotNull { d -> values.filter { it.day == d && valid(it.count) }.map { it.count }.takeIf { it.isNotEmpty() }?.average() }
        if (today.isEmpty()) {
            missing.add("Pas de pas comptés aujourd'hui.")
            return unknown(BodySignalKind.STEPS, "la journée", ref.size)
        }
        if (ref.size < MIN_REFERENCE_DAYS) {
            return SignalZone(BodySignalKind.STEPS, today.single().count, "la journée", ref.size, null, null, ZonePosition.UNKNOWN, 0,
                listOf("Tes pas : ${French.number(today.single().count)}. Pas encore de zone habituelle (${French.accord(ref.size, "jour")} sur $MIN_REFERENCE_DAYS)."))
        }
        val mean = ref.average()
        val sd = maxOf(sdOf(ref), 500.0) // plancher : 500 pas de dispersion
        return zoneOf(BodySignalKind.STEPS, today.single().count, "la journée", ref.size, mean, sd, highIsUnusual = false, streak = 0, unit = "pas")
    }

    // — outils —

    private fun zoneOf(
        kind: BodySignalKind,
        value: Double,
        recentDescription: String,
        refCount: Int,
        mean: Double,
        sd: Double,
        highIsUnusual: Boolean,
        streak: Int,
        unit: String,
    ): SignalZone {
        val low = mean - sd
        val high = mean + sd
        val position = when {
            value < low -> ZonePosition.BELOW
            value > high -> ZonePosition.ABOVE
            else -> ZonePosition.WITHIN
        }
        val phrase = when (position) {
            ZonePosition.BELOW -> "Ton ${labelOf(kind)} : ${French.number(value)} $unit, sous ta zone habituelle (${French.number(low)} à ${French.number(high)} $unit)."
            ZonePosition.ABOVE -> "Ton ${labelOf(kind)} : ${French.number(value)} $unit, au-dessus de ta zone habituelle (${French.number(low)} à ${French.number(high)} $unit)."
            ZonePosition.WITHIN -> "Ton ${labelOf(kind)} : ${French.number(value)} $unit, dans ta zone habituelle (${French.number(low)} à ${French.number(high)} $unit)."
            ZonePosition.UNKNOWN -> "Ton ${labelOf(kind)} : ${French.number(value)} $unit."
        }
        return SignalZone(kind, value, recentDescription, refCount, low, high, position, streak, listOf(phrase))
    }

    private fun labelOf(kind: BodySignalKind): String = when (kind) {
        BodySignalKind.RESTING_HEART_RATE -> "cœur au repos"
        BodySignalKind.STEPS -> "total de pas"
        BodySignalKind.SLEEP -> "sommeil"
        BodySignalKind.HEART_RATE_VARIABILITY -> "variabilité cardiaque"
    }

    private fun unknown(kind: BodySignalKind, recentDescription: String, refCount: Int) =
        SignalZone(kind, null, recentDescription, refCount, null, null, ZonePosition.UNKNOWN, 0, emptyList())

    private fun sdOf(values: List<Double>): Double {
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    }
}
