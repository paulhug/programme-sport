package com.programmesport.experience.training

import com.programmesport.Equipment
import com.programmesport.Load
import com.programmesport.LoadKind

/** Current stock may assist a historical entry only when it still describes the recorded convention. */
object SetCorrectionLoadSteps {
    private fun compatible(load: Load, gear: Equipment): Boolean = gear.valid() && gear.kind == load.kind &&
        gear.tare == load.tare && (load.kind != LoadKind.BAR_TOTAL || gear.confirmed)

    fun noticeFr(draft: SetDraft, inventory: List<Equipment>): String? {
        if (!draft.isCorrection || !draft.loadAdjustable) return null
        val gear = inventory.singleOrNull { it.id == draft.load.equipment } ?: return null
        return if (compatible(draft.load, gear)) null else
            "Les paliers du matériel actuel ne décrivent pas la convention de cette série historique. Saisis directement la charge réellement utilisée à cette époque."
    }

    fun next(draft: SetDraft, inventory: List<Equipment>, up: Boolean): Double? {
        if (!draft.isCorrection || !draft.loadAdjustable || noticeFr(draft, inventory) != null) return null
        return LoadSteps.next(draft.load, inventory, up)
    }
}
