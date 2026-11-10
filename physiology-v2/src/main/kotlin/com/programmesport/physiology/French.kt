package com.programmesport.physiology

import java.time.LocalDate
import java.util.Locale

/** Mise en forme française des durées et des nombres des raisons (tutoiement, phrases courtes). */
object French {

    /** Nombre arrondi à `decimals` chiffres, virgule décimale française, sans séparateur de milliers. */
    fun number(value: Double, decimals: Int = 0): String {
        if (!value.isFinite()) return "inconnu"
        val factor = Math.pow(10.0, decimals.toDouble())
        val rounded = Math.round(value * factor) / factor
        val text = String.format(Locale.ROOT, "%.${decimals}f", rounded)
        return text.replace('.', ',')
    }

    /** Accord correct d'un compte : « 1 jour », « 2 jours », « 1 nuit », « 3 séances ». */
    fun accord(count: Int, singular: String, plural: String = singular + "s"): String =
        "$count " + (if (count <= 1) singular else plural)

    /** « 1,3 point », « 2 points » : en français, le pluriel commence à 2. */
    fun points(value: Double, decimals: Int = 1): String {
        val text = number(value, decimals)
        val rounded = Math.abs(Math.round(value * Math.pow(10.0, decimals.toDouble())) / Math.pow(10.0, decimals.toDouble()))
        return text + if (rounded >= 2.0) " points" else " point"
    }

    /** Date en mots : « mardi 17 novembre ». */
    fun dateWords(day: LocalDate): String {
        val weekday = when (day.dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> "lundi"
            java.time.DayOfWeek.TUESDAY -> "mardi"
            java.time.DayOfWeek.WEDNESDAY -> "mercredi"
            java.time.DayOfWeek.THURSDAY -> "jeudi"
            java.time.DayOfWeek.FRIDAY -> "vendredi"
            java.time.DayOfWeek.SATURDAY -> "samedi"
            java.time.DayOfWeek.SUNDAY -> "dimanche"
        }
        val month = when (day.month) {
            java.time.Month.JANUARY -> "janvier"
            java.time.Month.FEBRUARY -> "février"
            java.time.Month.MARCH -> "mars"
            java.time.Month.APRIL -> "avril"
            java.time.Month.MAY -> "mai"
            java.time.Month.JUNE -> "juin"
            java.time.Month.JULY -> "juillet"
            java.time.Month.AUGUST -> "août"
            java.time.Month.SEPTEMBER -> "septembre"
            java.time.Month.OCTOBER -> "octobre"
            java.time.Month.NOVEMBER -> "novembre"
            java.time.Month.DECEMBER -> "décembre"
        }
        return "$weekday ${day.dayOfMonth} $month"
    }

    /**
     * Durée en « 5 h 40 », « 7 h 05 », « 45 min ». Arrondie à la minute la plus proche ;
     * l'arrondi est une mise en forme, le calcul garde toujours les secondes exactes.
     */
    fun hoursMinutes(totalSeconds: Long): String {
        val minutes = Math.round(totalSeconds / 60.0).toInt()
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours <= 0 -> "${rest} min"
            else -> "$hours h " + String.format(Locale.ROOT, "%02d", rest)
        }
    }
}
