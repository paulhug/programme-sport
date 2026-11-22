package com.programmesport

data class NextSetLoadProposal(val load: Load? = null, val factsFr: List<String> = emptyList(),
    val unavailableFr: String? = null)

/** Advice from this exercise's last set only; it can seed an explicit actual-set draft, never record a result. */
object NextSetLoad {
    fun propose(previous: SetResult, step: Step, inventory: List<Equipment>): NextSetLoadProposal {
        fun unavailable(message: String) = NextSetLoadProposal(unavailableFr = message)
        if (!ResultValidation.valid(previous)) return unavailable("Vérifie le réalisé avant de proposer la charge suivante.")
        if (previous.step != step.id || previous.exercise != step.exercise || previous.perSide != step.perSide ||
            previous.block != step.block || previous.ordinal !in 1 until step.sets)
            return unavailable("Il faut une série de cette étape et une série suivante à effectuer.")
        if (previous.context != "normal")
            return unavailable("Vérifie les contraintes avant de reprendre ; arrête en cas de douleur.")
        if (step.reps != null && previous.reps == null ||
            step.seconds != null && previous.seconds == null ||
            step.distanceM != null && previous.distanceM == null)
            return unavailable("Complète le réalisé avant de proposer la charge suivante.")
        val load = previous.load
        val kg = load.kg
        if (!load.valid() || kg == null || !kg.isFinite() || kg <= 0 ||
            load.kind in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN))
            return unavailable("La dernière charge n'est pas chiffrée dans une convention comparable.")
        if (load.equipment != step.load.equipment ||
            step.load.kind != LoadKind.EQUIPMENT_UNKNOWN && load.copy(kg = step.load.kg) != step.load)
            return unavailable("La charge précédente ne correspond pas au matériel et à la convention de cette étape.")
        val rir = previous.rir
        val rpe = previous.rpe
        if (rir?.let { it !in 0..10 } == true || rpe?.let { !it.isFinite() || it !in 0.0..10.0 } == true)
            return unavailable("Vérifie l'effort de la série avant de proposer la charge suivante.")
        val gear = inventory.firstOrNull { it.id == load.equipment && it.confirmed && it.valid() }
            ?: return unavailable("Confirme le matériel de cette charge pour proposer la série suivante.")
        if (!gear.allows(load))
            return unavailable("La convention de charge du matériel a changé : vérifie-la avant de continuer.")
        val shortDose = step.reps?.let { target -> previous.reps?.let { it < target } } == true ||
            step.seconds?.let { target -> previous.seconds?.let { it < target } } == true ||
            step.distanceM?.let { target -> previous.distanceM?.let { it < target } } == true
        val difficult = previous.techniqueOk == false || rir?.let { it <= 1 } == true ||
            rpe?.let { it >= 9 } == true || shortDose
        val facts = listOfNotNull("Dernière série : ${load.label()}.",
            rir?.let { "$it répétitions en réserve enregistrées." },
            rpe?.let { "Effort enregistré : ${number(it)}/10." },
            if (previous.techniqueOk == false) "Tu as signalé une technique dégradée." else null,
            if (shortDose) "La dose réalisée est inférieure à celle prévue." else null)
        if (!difficult) {
            if (rir == null && rpe == null)
                return unavailable("Note l'effort ressenti pour proposer une charge ; la charge réalisée reste visible.")
            return NextSetLoadProposal(load,facts + "Conserve cette charge pour la série suivante ; aucune hausse n'est déduite de cette seule série.")
        }
        val lower = gear.values.filter { it.isFinite() && it > 0 && it < kg && it >= (load.tare ?: 0.0) &&
            it >= (gear.minKg ?: 0.0) && it <= (gear.maxKg ?: Double.POSITIVE_INFINITY) }.maxOrNull()
            ?: return unavailable("Aucune charge inférieure confirmée dans ton matériel. Réduis la dose ou passe cette étape ; arrête en cas de douleur.")
        val proposed = load.copy(kg = lower)
        if (!proposed.valid()) return unavailable("Aucune charge inférieure valide n'est disponible.")
        return NextSetLoadProposal(proposed,facts + listOf(
            "Charge inférieure disponible : ${proposed.label()}.",
            "Proposition pour la suite uniquement : vérifie la technique et les contraintes avant de confirmer ; arrête en cas de douleur."))
    }
}
