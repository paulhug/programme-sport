package com.programmesport.experience.training

import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.number

/** Exact recorded load for a factual reader; preserves the domain's convention and never recalculates a load. */
object SessionRecordedEvidence {
    fun loadFr(load: Load): String {
        val kg = load.kg
        val label = if (kg == null) load.label() else
            load.label().replace("${number(kg)} kg", "${recordedNumberFr(kg)} kg")
        val tare = load.tare
        return if (load.kind == LoadKind.BAR_TOTAL && tare != null)
            "$label ; tare enregistrée : ${recordedNumberFr(tare)} kg"
        else label
    }
}
