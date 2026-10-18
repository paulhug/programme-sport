package com.programmesport.experience.planning

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Les mots du planning (décision §A.5) : heures sur 24 h (« 18:30 – 20:00 »), durées « 1 h 30 », dates locales courtes
 * (« mer. 22 oct. »). Jamais d'identifiant, de nom d'énumération ni d'instant ISO. Écrits à la main plutôt que lus de la
 * locale de la machine : le même texte sur tous les appareils et dans les tests.
 */
object PlanningWords {
    private val DAYS = arrayOf("lun.", "mar.", "mer.", "jeu.", "ven.", "sam.", "dim.")
    private val DAYS_LONG = arrayOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")
    private val MONTHS = arrayOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
    private val ISO_DATE = Regex("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b")

    const val TODAY = "Aujourd'hui"
    const val TOMORROW = "Demain"
    const val YESTERDAY = "Hier"

    /** « 18:30 ». */
    fun hm(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60 % 24, minuteOfDay % 60)

    fun hm(t: LocalTime): String = hm(t.hour * 60 + t.minute)

    /**
     * « 18:30 – 20:00 », d'un bloc (espaces insécables : la plage ne se coupe jamais au tiret, même à 200 %) ; une fin
     * après minuit reste une heure (« 23:30 – 00:30 »).
     */
    fun range(start: LocalTime, minutes: Int): String = "${hm(start)} – ${hm(start.plusMinutes(minutes.toLong()))}"

    /** « 45 min », « 1 h », « 1 h 30 », « 1 h 05 ». */
    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}"
    }

    /** Une durée mesurée en secondes, arrondie à la minute (« 52 min ») ; moins d'une minute reste dite. */
    fun measured(seconds: Long): String = if (seconds < 30) "moins d'une minute" else duration(((seconds + 30) / 60).toInt())

    /** « mer. 22 oct. ». */
    fun shortDate(d: LocalDate): String = "${DAYS[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

    /** « mar. » */
    fun shortDay(d: LocalDate): String = DAYS[d.dayOfWeek.value - 1]

    /** « jeudi » */
    fun weekday(d: LocalDate): String = DAYS_LONG[d.dayOfWeek.value - 1]

    /** Jour ISO 1..7 → « mardi ». */
    fun weekday(iso: Int): String = DAYS_LONG[(iso - 1).coerceIn(0, 6)]

    /** Titre d'un jour de l'agenda : « Hier », « Aujourd'hui », « Demain », puis « mer. 22 oct. ». */
    fun dayTitle(d: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, d)) {
        -1L -> YESTERDAY
        0L -> TODAY
        1L -> TOMORROW
        else -> shortDate(d)
    }

    /**
     * Un moment proche d'un autre jour : « mar. 18:30 » à moins d'une semaine de [reference], sinon « mar. 3 nov. 18:30 »
     * (le jour seul deviendrait ambigu).
     */
    fun moment(d: LocalDate, minuteOfDay: Int, reference: LocalDate): String =
        if (kotlin.math.abs(ChronoUnit.DAYS.between(reference, d)) <= 6) "${shortDay(d)} ${hm(minuteOfDay)}"
        else "${shortDate(d)} ${hm(minuteOfDay)}"

    /** « Ce matin », « Cet après-midi », « Ce soir » selon l'heure de début. */
    fun partOfDay(minuteOfDay: Int): String = when {
        minuteOfDay < 12 * 60 -> "Ce matin"
        minuteOfDay < 18 * 60 -> "Cet après-midi"
        else -> "Ce soir"
    }

    /**
     * Une raison du moteur, dite telle quelle, à une exception près : ses dates ISO (« le 2026-10-21 ») deviennent des
     * dates locales (« le mer. 21 oct. »), parce qu'aucun instant ISO ne s'affiche (§A.5). Rien d'autre n'est réécrit.
     */
    fun humanizeDates(text: String): String = ISO_DATE.replace(text) { m ->
        runCatching { shortDate(LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())) }
            .getOrDefault(m.value)
    }

    internal fun localDate(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    internal fun localTime(at: Long, zone: ZoneId): LocalTime = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()
    internal fun minuteOfDay(at: Long, zone: ZoneId): Int = localTime(at, zone).let { it.hour * 60 + it.minute }
}
