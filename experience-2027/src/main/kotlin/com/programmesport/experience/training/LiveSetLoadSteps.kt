package com.programmesport.experience.training

import com.programmesport.Equipment
import com.programmesport.LoadKind

/** Inventory assistance for a live declaration, never a conversion of its saved convention. */
object LiveSetLoadSteps {
    fun noticeFr(draft: SetDraft, inventory: List<Equipment>): String? {
        if (!draft.loadAdjustable) return null
        val gear = inventory.singleOrNull { it.id == draft.load.equipment }
        if (gear != null && gear.valid() && gear.confirmed && gear.kind == draft.load.kind && gear.tare == draft.load.tare) return null
        val retainedTare = draft.load.tare
        return "Les paliers actuels ne décrivent pas un matériel confirmé dans la convention de cette série. Saisis directement la charge réellement utilisée ; aucune conversion n’est faite." +
            if (draft.load.kind == LoadKind.BAR_TOTAL && retainedTare != null)
                " Tare conservée pour cette déclaration : ${recordedNumberFr(retainedTare)} kg. Elle n’est pas remplacée par celle du matériel actuel."
            else ""
    }

    fun next(draft: SetDraft, inventory: List<Equipment>, up: Boolean): Double? {
        if (draft.isCorrection || !draft.loadAdjustable || noticeFr(draft, inventory) != null) return null
        val gear = inventory.singleOrNull { it.id == draft.load.equipment } ?: return null
        val candidate = LoadSteps.next(draft.load, inventory, up) ?: return null
        return candidate.takeIf { gear.allows(draft.load.copy(kg = it)) }
    }

    /** A control rendered against older stock cannot silently accept a new convention or a new list. */
    fun prepare(draft: SetDraft, shownInventory: List<Equipment>, currentInventory: List<Equipment>, up: Boolean): SetDraft? {
        if (shownInventory != currentInventory) return null
        return next(draft, shownInventory, up)?.let(draft::withLoad)
    }
}
