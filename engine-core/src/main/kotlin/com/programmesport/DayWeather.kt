package com.programmesport

import kotlinx.serialization.json.*

/**
 * IA-5 — la météo du jour dans le brief du matin (Open-Meteo, gratuit, sans clé). La position part arrondie au
 * dixième de degré (environ 10 km) et seulement après l'accord de la personne. Aucun réseau ici.
 */
data class DayWeather(val minC: Double, val maxC: Double, val rainMm: Double?, val rainChance: Int?, val windKmh: Double?, val code: Int?) {

    /** La ligne affichée, et donnée telle quelle à l'IA qui rédige la phrase d'ouverture. */
    fun lineFr(): String = buildString {
        append("Météo ici aujourd'hui : ${sky(code)}, ${deg(minC)} à ${deg(maxC)} °C")
        rainChance?.let { append(", risque de pluie $it %") }
        windKmh?.let { append(", vent jusqu'à ${it.toInt()} km/h") }
    }

    /** Une vigilance seulement quand la prévision la justifie ; jamais une consigne d'entraînement. */
    fun cautionFr(): String? = when {
        code != null && code in 95..99 -> "Orages prévus."
        maxC >= 30 -> "Chaleur prévue."
        (windKmh ?: 0.0) >= 50 -> "Vent fort prévu."
        (rainChance ?: 0) >= 70 -> "Pluie probable."
        maxC <= 0 -> "Gel prévu."
        else -> null
    }

    companion object {
        const val SOURCE_FR = "Source : Open-Meteo, position arrondie à environ 10 km."

        /** Compact view of our existing cached sentence; the full sentence remains the detail. */
        fun compactLineFr(line: String): String {
            val prefix = "Météo ici aujourd'hui : "
            if (!line.startsWith(prefix)) return line
            val parts = line.removePrefix(prefix).split(", ")
            val temperature = parts.getOrNull(1)?.takeIf { it.endsWith("°C") } ?: return line
            val wind = parts.firstOrNull { it.startsWith("vent jusqu'à ") }?.replace("vent jusqu'à ", "vent ")
            return listOfNotNull(parts.first().replaceFirstChar { it.uppercase() }, temperature, wind).joinToString(" · ")
        }

        fun url(at: GeoPoint): String {
            require(at.valid())
            fun r(v: Double) = "%.1f".format(java.util.Locale.ROOT, Math.round(v * 10) / 10.0)
            return "https://api.open-meteo.com/v1/forecast?latitude=${r(at.lat)}&longitude=${r(at.lon)}" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,weather_code" +
                "&timezone=auto&forecast_days=1"
        }

        /** null si la réponse ne porte pas la journée demandée : rien n'est inventé. */
        fun parse(text: String, today: java.time.LocalDate): DayWeather? = runCatching {
            val daily = Json.parseToJsonElement(text).jsonObject["daily"]?.jsonObject ?: return null
            fun col(k: String) = (daily[k] as? JsonArray)?.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
            if (col("time") != today.toString()) return null
            val hi = col("temperature_2m_max")?.toDoubleOrNull() ?: return null
            val lo = col("temperature_2m_min")?.toDoubleOrNull() ?: return null
            if (hi < -60 || hi > 60 || lo > hi) return null
            DayWeather(lo, hi, col("precipitation_sum")?.toDoubleOrNull(), col("precipitation_probability_max")?.toDoubleOrNull()?.toInt()?.coerceIn(0, 100),
                col("wind_speed_10m_max")?.toDoubleOrNull(), col("weather_code")?.toDoubleOrNull()?.toInt())
        }.getOrNull()

        private fun deg(v: Double) = Math.round(v).toString()
        fun sky(code: Int?) = when (code) {
            0 -> "ciel clair"; 1, 2 -> "peu nuageux"; 3 -> "couvert"; 45, 48 -> "brouillard"; in 51..57 -> "bruine"; in 61..67 -> "pluie"
            in 71..77 -> "neige"; in 80..82 -> "averses"; 85, 86 -> "averses de neige"; in 95..99 -> "orages"; else -> "temps indéterminé"
        }
    }
}
