package com.programmesport.adaptive

import com.programmesport.Goal

/**
 * Feuilles de route réellement demandées.
 *
 * L'ordre de priorité ne choisit pas à la place de la personne : chaque objectif
 * encore suivi a son bouton. Un objectif retiré du suivi n'est pas ouvert en silence,
 * et il n'est pas retiré du journal pour autant.
 */
internal fun coachRoadmapGoals(active: List<Goal>, focusedIds: Set<String>): List<Goal> =
    active.filter { it.id in focusedIds }
