package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import com.programmesport.*

/** A range is a bound for a user-entered load, never an inferred list of machine increments. */
@Composable
fun EquipmentLoadField(
    label: String,
    value: String,
    equipment: Equipment,
    ceiling: Double? = null,
    onChange: (String) -> Unit,
) {
    if (equipment.hasRange) {
        val maximum = listOfNotNull(equipment.maxKg, ceiling).minOrNull()
        val kg = decimal(value)
        val valid =
            kg != null &&
                equipment.allows(Load(equipment.kind, kg, equipment.id, equipment.tare)) &&
                (maximum == null || kg <= maximum)
        Field(
            label,
            value,
            onChange,
            "Ex. : 52,5",
            KeyboardType.Decimal,
            "Charge précise · ${equipment.rangeLabel() ?: "bornes à vérifier"}" +
                (ceiling?.let { " · échauffement au plus ${number(it)} kg" } ?: "") +
                ". Choisissez une graduation réellement disponible.",
            value.isNotBlank() && !valid,
        )
    } else {
        Choose(
            label,
            value,
            mapOf("" to "Choisir une charge disponible") +
                (if (equipment.confirmed) equipment.values else emptyList())
                    .filter { ceiling == null || it <= ceiling }
                    .distinct()
                    .sorted()
                    .associate {
                        it.toString() to
                            Load(equipment.kind, it, equipment.id, equipment.tare).label()
                    },
            onChange,
        )
    }
}
