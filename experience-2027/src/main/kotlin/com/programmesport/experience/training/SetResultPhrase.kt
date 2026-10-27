package com.programmesport.experience.training

import com.programmesport.LoadKind

/** Recognized local text or keyboard input → preview only. No microphone, transport or journal. */
object SetResultPhrase {
    private val syntax = Regex("""^\s*(\d{1,3})\s*(?:répétitions?|reps?)?\s+à\s+(\d{1,6}(?:[,.]\d{1,3})?)\s*(?:kg)?\s*$""", RegexOption.IGNORE_CASE)

    /** The existing draft supplies the unit convention; a spoken kilogram never chooses it. */
    fun preview(draft: SetDraft, text: String): SetDraft? {
        if (draft.reps == null || !draft.loadAdjustable || draft.load.kind == LoadKind.EQUIPMENT_UNKNOWN) return null
        val match = syntax.matchEntire(text) ?: return null
        val reps = match.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 } ?: return null
        val kg = match.groupValues[2].replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: return null
        return draft.withReps(reps).withLoad(kg)
    }
}
