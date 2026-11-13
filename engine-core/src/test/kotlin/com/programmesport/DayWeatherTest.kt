package com.programmesport

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DayWeatherTest {
    private val today = LocalDate.of(2026, 11, 1)
    private fun reply(date: String = "2026-11-01", hi: String = "18.6", code: Int = 2, prob: Int = 20, wind: Double = 24.3) =
        """{"daily":{"time":["$date"],"temperature_2m_max":[$hi],"temperature_2m_min":[11.4],"precipitation_sum":[0.2],"precipitation_probability_max":[$prob],"wind_speed_10m_max":[$wind],"weather_code":[$code]}}"""

    @Test fun theLineSaysOnlyWhatTheForecastSays() {
        val w = DayWeather.parse(reply(), today)!!
        assertEquals("Météo ici aujourd'hui : peu nuageux, 11 à 19 °C, risque de pluie 20 %, vent jusqu'à 24 km/h", w.lineFr())
        assertEquals("Peu nuageux · 11 à 19 °C · vent 24 km/h", DayWeather.compactLineFr(w.lineFr()))
        assertNull(w.cautionFr())
    }

    @Test fun anotherDayOrABrokenReplyGivesNothing() {
        assertNull(DayWeather.parse(reply(date = "2026-10-31"), today))
        assertNull(DayWeather.parse("{}", today)); assertNull(DayWeather.parse("pas du json", today))
        assertNull(DayWeather.parse(reply(hi = "99"), today))
    }

    @Test fun cautionsFollowTheForecast() {
        assertEquals("Orages prévus.", DayWeather.parse(reply(code = 95), today)!!.cautionFr())
        assertEquals("Pluie probable.", DayWeather.parse(reply(prob = 80), today)!!.cautionFr())
        assertEquals("Vent fort prévu.", DayWeather.parse(reply(wind = 62.0), today)!!.cautionFr())
        assertEquals("Chaleur prévue.", DayWeather.parse(reply(hi = "31.0"), today)!!.cautionFr())
    }

    @Test fun thePositionLeavesRoundedToTenKilometres() {
        val url = DayWeather.url(GeoPoint(43.29651, 5.36978))
        assertTrue(url, url.contains("latitude=43.3&longitude=5.4")); assertFalse(url.contains("43.29"))
    }
}
