package com.programmesport.physiology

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
