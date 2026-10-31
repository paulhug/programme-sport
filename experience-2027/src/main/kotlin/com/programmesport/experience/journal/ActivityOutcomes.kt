package com.programmesport.experience.journal

import java.util.Locale

/*
 * Présentation des états d'une activité (fidélité du journal, L-ML-09 du laboratoire Mistral, SHA consolidé `525746d`).
 *
 * Lue par le NOM de l'état (`ActivityState.name`) : la même présentation sert le modèle actuel (PLANNED, COMPLETED,
 * CANCELLED) et le modèle à sept états une fois intégré, sans dupliquer `ActivityFacts` ni toucher au modèle. La
 * sémantique est celle d'`ActivityFacts` ; le vocabulaire est celui du journal (`JournalScenes.stateFr`).
 *
 * Règles de présentation :
 *  - une séance n'est « réalisée » que si elle est COMPLETED ; les compteurs de séances ne comptent qu'elle ;
 *  - PARTIAL : ses séries réellement faites restent visibles et comptées dans les volumes, jamais la séance ;
 *  - ABANDONED : ni séance ni volume, mais une ligne de journal consultable (jamais effacée de l'histoire) ;
 *  - PLANNED, PROPOSED : des intentions, jamais présentées comme une réalisation ;
 *  - une correction se dit (« corrigée ») sans changer l'état.
 */
enum class ActivityOutcome(
    /** Libellé d'état, identique au journal (minuscule, à placer après le nom de l'activité). */
    val labelFr: String,
    /** Compte comme séance réalisée (compteurs, « N séances »). */
    val countsAsSession: Boolean,
    /** Ses séries sont des faits (volumes, pratique d'un exercice, jours actifs). */
    val setsAreFacts: Boolean,
    /** Une intention : jamais un fait. */
    val intent: Boolean,
    /** Ligne visible dans l'histoire des activités passées (le journal ne cache pas un abandon). */
    val inHistory: Boolean,
) {
    PLANNED("prévue", false, false, true, false),
    PROPOSED("proposée", false, false, true, false),
    STARTED("commencée", false, false, false, true),
    COMPLETED("réalisée", true, true, false, true),
    PARTIAL("partiellement réalisée", false, true, false, true),
    ABANDONED("abandonnée", false, false, false, true),
    CANCELLED("annulée", false, false, false, false);

    /** Libellé en tête de phrase (« Partiellement réalisée »). */
    val titleFr: String get() = labelFr.replaceFirstChar { it.uppercase(Locale.FRANCE) }

    /** Ce que l'état veut dire pour les totaux, une phrase (lecture d'une ligne, TalkBack). */
    val meaningFr: String get() = when (this) {
        PLANNED -> "Séance prévue : une intention, pas une réalisation."
        PROPOSED -> "Séance proposée : une proposition n'est pas une réalisation."
        STARTED -> "Séance commencée sans fin enregistrée : rien n'est compté au-delà de ce qui a été validé."
        COMPLETED -> "Séance réalisée."
        PARTIAL -> "Séance arrêtée avec des séries faites : elles comptent dans tes volumes ; la séance ne compte pas comme réalisée."
        ABANDONED -> "Séance arrêtée sans série faite : rien n'est compté, rien n'est à rattraper."
        CANCELLED -> "Séance annulée : elle ne compte dans aucun total."
    }

    companion object {
        /** L'état par son nom ; null pour un nom inconnu (jamais deviné). */
        fun of(stateName: String): ActivityOutcome? = entries.firstOrNull { it.name == stateName }

        /** Une séance guidée close : terminée, ou arrêtée avec ou sans séries faites. */
        fun ofGuidedSession(finishedNormally: Boolean, setsDone: Int): ActivityOutcome = when {
            finishedNormally -> COMPLETED
            setsDone > 0 -> PARTIAL
            else -> ABANDONED
        }

        /** Badge de correction, dit à côté de l'état, jamais à sa place. */
        const val CORRECTED_FR = "corrigée"

        /**
         * Compteur de séances sur une période, sans fusionner les états : « 2 séances guidées réalisées cette semaine ·
         * 1 partielle ». Un abandon sans série n'est pas compté (il reste dans l'histoire, ligne par ligne) ; une
         * période sans rien ne parle pas de « réalisée ».
         */
        fun countFr(outcomes: List<ActivityOutcome>, periodFr: String, one: String = "séance", many: String = "séances"): String {
            val done = outcomes.count { it.countsAsSession }
            val partial = outcomes.count { it == PARTIAL }
            val head = when {
                done > 1 -> "$done $many réalisées $periodFr"
                done == 1 -> "1 $one réalisée $periodFr"
                partial > 0 -> "Aucune $one réalisée entièrement $periodFr"
                outcomes.any { it.inHistory } -> "Aucune $one réalisée $periodFr"
                else -> "Aucune $one $periodFr"
            }
            return head + if (partial > 0) " · $partial partielle${if (partial > 1) "s" else ""}" else ""
        }
    }
}
