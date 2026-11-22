package com.programmesport

import kotlin.math.ceil

object WaterNeed {
    fun liters(effortHours: Double, tempC: Double?, ascentM: Double): Double {
        require(effortHours >= 0) { "La durée d'effort doit être positive ou nulle" }
        var rateLh = 0.5
        if (tempC != null && tempC > 25) rateLh += 0.25
        if (tempC != null && tempC > 32) rateLh += 0.5
        val raw = effortHours * rateLh + ascentM / 300.0 * 0.1
        return ceil((raw - 1e-9) / 0.25) * 0.25
    }
}
