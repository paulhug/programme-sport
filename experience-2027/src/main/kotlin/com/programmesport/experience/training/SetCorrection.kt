package com.programmesport.experience.training

import com.programmesport.SetResult

/** Explicit correction input. Invalid local values block Save; nothing is clamped into a fact. */
object SetCorrection {
    private val decimal = Regex("""^\d+(?:[,.]\d+)?$""")
    fun load(draft: SetDraft, text: String): SetDraft {
        if (!draft.loadAdjustable) return draft
        val value = text.trim().takeIf { decimal.matches(it) }?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
        return draft.copy(load = draft.load.copy(kg = value), loadFromPrevious = false)
    }
    fun seconds(draft: SetDraft, text: String): SetDraft = draft.copy(seconds =
        text.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0)
    fun rest(draft: SetDraft, text: String): SetDraft = draft.copy(realRest =
        text.trim().toIntOrNull()?.takeIf { it >= 0 } ?: -1)
    fun rpe(draft: SetDraft, text: String): SetDraft {
        val value = text.trim().takeIf { decimal.matches(it) }?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..10.0 }
        return value?.let(draft::withRpe) ?: draft.copy(rpe = Double.NaN)
    }

    fun prepare(source: SetDraft?, draft: SetDraft?): SetResult? {
        if (source == null || draft == null || !source.isCorrection || !draft.isCorrection || source.originAt == null ||
            source.originId != draft.originId || source.originAt != draft.originAt || source.stepId != draft.stepId ||
            source.exercise != draft.exercise || source.block != draft.block || source.ordinal != draft.ordinal ||
            source.perSide != draft.perSide ||
            !(source.load.copy(kg = draft.load.kg) == draft.load ||
                (source.load.kind == com.programmesport.LoadKind.BAND && source.load.valid() &&
                    source.load.copy(band = draft.load.band) == draft.load))) return null
        return draft.build("", 0L)
    }

    fun isCurrent(source: SetDraft?, draft: SetDraft?, currentSource: SetDraft?, currentDraft: SetDraft?, busy: Boolean): Boolean =
        !busy && source == currentSource && draft == currentDraft && prepare(source, draft) != null
}
