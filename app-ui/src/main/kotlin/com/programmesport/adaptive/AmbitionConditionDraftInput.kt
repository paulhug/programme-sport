package com.programmesport.adaptive

import com.programmesport.experience.ambition.AmbitionConditionFieldScene
import java.time.DayOfWeek
import java.time.LocalDate

internal data class AmbitionConditionDraftValue(val value: String?, val errorFr: String? = null)

/** Input syntax only. Existing C5 adapters still decide whether a method is admitted. */
internal object AmbitionConditionDraftInput {
    val decimalKeys = setOf("slope_percent", "race_distance_m", "race_duration_hours")
    private val mondayKeys = setOf("cycle_start", "fatigue_week")
    private val dateKeys = mondayKeys + "for_civil_day"

    fun read(field: AmbitionConditionFieldScene, raw: String?): AmbitionConditionDraftValue {
        if (raw.isNullOrBlank()) return AmbitionConditionDraftValue(null)
        if (field.options.isNotEmpty()) return AmbitionConditionDraftValue(raw,
            if (field.options.any { it.value == raw }) null else "Choisis une condition proposée.")
        if (field.key in decimalKeys) {
            // French decimal input has the same value; never round or infer a missing number.
            val value = raw.trim().replace(',', '.')
            val number = value.toDoubleOrNull()
            val valid = number != null && number.isFinite() && number > 0 &&
                (field.key != "slope_percent" || number <= 10)
            return AmbitionConditionDraftValue(value, if (valid) null else when (field.key) {
                "slope_percent" -> "Saisis une pente supérieure à 0 et au plus égale à 10 %."
                "race_distance_m" -> "Saisis une distance supérieure à 0, en mètres."
                else -> "Saisis une durée supérieure à 0, en heures, ou laisse-la inconnue."
            })
        }
        if (field.key in dateKeys) {
            val value = raw.trim()
            val date = runCatching { LocalDate.parse(value) }.getOrNull()
            return AmbitionConditionDraftValue(value, when {
                date == null -> "Saisis une date valide au format AAAA-MM-JJ."
                field.key in mondayKeys && date.dayOfWeek != DayOfWeek.MONDAY -> "Choisis un lundi au format AAAA-MM-JJ."
                else -> null
            })
        }
        return AmbitionConditionDraftValue(raw)
    }
}
