package com.programmesport.experience.training

import com.programmesport.Equipment

/** Inventory assistance for a live declaration, never a conversion of its saved convention. */
object LiveSetLoadSteps {
    fun noticeFr(draft: SetDraft, inventory: List<Equipment>): String? {
        if (!draft.loadAdjustable) return null
        val gear = inventory.singleOrNull { it.id == draft.load.equipment }
        return if (gear != null && gear.valid() && gear.confirmed && gear.kind == draft.load.kind && gear.tare == draft.load.tare) null
        else "Les paliers actuels ne décrivent pas un matériel confirmé dans la convention de cette série. Saisis directement la charge réellement utilisée ; aucune conversion n’est faite."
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
