package com.programmesport.adaptive

import java.math.BigDecimal

/** Editing a different field must preserve the exact observed value and instant. */
internal object ObservationFormValues {
    fun editableValue(value: Double): String =
        if (value.toRawBits() == (-0.0).toRawBits()) "-0"
        else BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')

    fun measuredAt(oldAt: Long?, initialText: String, currentText: String, parse: (String) -> Long): Long =
        if (oldAt != null && currentText == initialText) oldAt else parse(currentText)
}
