package com.programmesport

/** Personal rounds, not official rules or a contact-sport protocol. */
object CombatTraining {
    const val EXERCISE = "combat_shadow"
    fun check(steps: List<Step>, confirmed: Boolean) {
        val rounds = steps.filter { it.exercise == EXERCISE }
        if (rounds.isEmpty()) return
        require(confirmed) { "Confirmez une pratique sans contact, avec des gestes déjà appris et un espace dégagé." }
        require(rounds.all { it.load.kind == LoadKind.BODYWEIGHT && it.reps == null && it.distanceM == null &&
            (it.seconds ?: 0) in 15..180 && it.sets in 1..12 && it.rest in 30..600 }) {
            "Boxe sans contact : 1 à 12 rounds de 15 à 180 secondes, 30 à 600 secondes de repos, au poids du corps uniquement."
        }
        require(rounds.sumOf { it.sets * (it.seconds ?: 0) } <= 1800) {
            "Limite de ce parcours personnel : 30 minutes de travail sans contact. Réduisez ou séparez les séances."
        }
    }
}
