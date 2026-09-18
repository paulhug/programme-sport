package com.programmesport

import kotlin.math.roundToInt

/** User input is in minutes/km. Stored values remain whole seconds/km for compatibility. */
object PaceInput {
    fun range(travel: TravelMode): IntRange {
        require(travel != TravelMode.BIKE) { "À vélo, renseignez une vitesse en km/h" }
        return if (travel == TravelMode.WALK) 240..3600 else 120..1800
    }

    fun rangeLabel(travel: TravelMode) =
        if (travel == TravelMode.WALK) "Allure de marche : 4 à 60 min/km"
        else "Allure de course : 2 à 30 min/km"

    fun parseMinutes(text: String, travel: TravelMode = TravelMode.RUN): Int? {
        val input = text.trim()
        if (input.isEmpty()) return null
        val bounds = range(travel)
        val formatError = "Saisissez le temps pour 1 km en minutes, par exemple 5 ou 5,5."
        require(input.length <= 32) { formatError }
        val seconds =
            if (':' in input) {
                // Accept previously used values (including restored drafts), without requiring this
                // format.
                require(Regex("[0-9]+:[0-9]{1,2}").matches(input)) { formatError }
                val parts = input.split(':')
                val minutes = requireNotNull(parts[0].toIntOrNull()) { formatError }
                val remainder = requireNotNull(parts[1].toIntOrNull()) { formatError }
                require(remainder in 0..59) {
                    "Après les deux-points, les secondes vont de 00 à 59."
                }
                minutes.toDouble() * 60 + remainder
            } else {
                require(Regex("[0-9]+([.,][0-9]+)?").matches(input)) { formatError }
                requireNotNull(input.replace(',', '.').toDoubleOrNull()) { formatError } * 60
            }
        require(seconds.isFinite() && seconds >= bounds.first && seconds <= bounds.last) {
            rangeLabel(travel)
        }
        return seconds.roundToInt()
    }

    fun minutesText(seconds: Int): String = number(seconds / 60.0)

    fun explanation(seconds: Int): String =
        "${seconds / 60} min ${if (seconds % 60 == 0) "" else "${seconds % 60} s "}pour parcourir 1 km"
}
