package com.programmesport

/**
 * Ce que contient le journal local, par catégorie, et ce qu'efface chaque catégorie.
 *
 * ## Pourquoi
 *
 * La recette demande « effacer les données de test / réinitialiser les données locales sans
 * devoir désinstaller l'application ». Seule la seconde moitié existait : un bouton « tout
 * effacer » qui ne disait ni ce qu'il allait effacer, ni combien. Créer des objectifs et des
 * programmes fictifs pour tester, puis devoir choisir entre les garder pour toujours et tout
 * perdre, n'est pas un choix raisonnable à proposer.
 *
 * Le découpage vit ici, en fonction pure, pour deux raisons : les libellés et les conséquences
 * sont testés, et surtout **aucune catégorie ne peut exister sans être nommée**. Un `kind`
 * ajouté au journal et oublié de ce fichier serait effacé sans être annoncé, ou conservé sans
 * qu'on le sache ; [uncategorisedKinds] rend ce cas détectable.
 *
 * ## Ce qui n'est jamais dans une catégorie effaçable
 *
 * Les réglages (`settings`) : les effacer déconnecterait les intégrations et remettrait les
 * garde-fous à leurs valeurs par défaut sans que personne ne l'ait demandé. La remise à zéro
 * complète, elle, est une autre action, explicitement nommée, et passe par la couche
 * d'authentification indépendante du modèle.
 */
object DataInventory {

    data class Category(
        val id: String,
        val title: String,
        /** Ce que l'utilisateur perd, dit en clair avant qu'il confirme. */
        val consequence: String,
        val kinds: Set<String>,
    )

    /**
     * Catégories effaçables, dans l'ordre où un testeur les nettoie : ce qu'il vient de
     * fabriquer d'abord, ce qui a demandé un effort à saisir ensuite.
     */
    val categories: List<Category> = listOf(
        Category("aquatic_learning", "Apprentissages aquatiques",
            "Préparations et observations pédagogiques. Les activités et mesures importées restent conservées.",
            setOf("aquatic_lesson")),
        Category(
            "workout_studio", "Modèles et brouillon du Studio",
            "Vos modèles personnels et le brouillon de séance. Les séances réalisées et leurs résultats sont conservés.",
            setOf("workout_template", "workout_draft"),
        ),
        Category(
            "goals", "Objectifs et programmes",
            "Tous vos objectifs et tous vos programmes d'objectifs. Les séances, mesures et " +
                "résultats déjà enregistrés sont conservés.",
            setOf("goal", "goal_program"),
        ),
        Category(
            "conversations", "Conversations de l'Assistant",
            "L'historique des échanges avec l'Assistant. Ce qui a été confirmé et enregistré " +
                "dans le journal reste en place.",
            setOf("assistant_turn", "conversation_meta"),
        ),
        Category(
            "activities", "Séances et activités",
            "Vos séances planifiées et réalisées, leurs importations brutes et les décisions " +
                "du moteur qui s'y rapportent.",
            setOf("activity", "raw_activity", "session", "decision"),
        ),
        Category(
            "measures", "Mesures et douleurs",
            "Vos mesures corporelles et vos signalements de douleur.",
            setOf("observation", "pain"),
        ),
        Category(
            "sport_planning", "Engagements sportifs prévus",
            "Vos cours et engagements prévus, leurs horaires et leurs exceptions. Les activités réalisées, résultats et objectifs sont conservés.",
            setOf("sport_engagement"),
        ),
        Category(
            "tests", "Tests et repères",
            "Vos résultats de tests guidés, leurs repères, vos batteries d’évaluation et leurs associations. Les engagements prévus sont conservés.",
            setOf("test", "benchmark", "assessment_battery", "battery_result_link"),
        ),
        Category(
            "routes", "Parcours et matériel",
            "Tes itinéraires enregistrés et ton matériel déclaré, avec leurs charges.",
            setOf("route", "equipment"),
        ),
        Category(
            "editorial", "Historique et favoris éditoriaux",
            "Les phrases déjà affichées et tes favoris. Les textes fournis avec l’appli sont conservés.",
            setOf("editorial_shown", "editorial_favorite"),
        ),
    )

    /** Réglages, préférences et états d'intégration : jamais effacés par catégorie. */
    val preservedKinds: Set<String> = setOf(
        "settings", "health_sync", "sync_state", "coach_prefs",
        // Compte rendu de synchronisation : un état d'intégration, pas une donnée personnelle.
        // L'effacer ferait réapparaître « jamais synchronisé » sur une source à jour.
        "sync_run",
    )

    /**
     * `kind`s présents dans [entries] qu'aucune catégorie ne revendique et que [preservedKinds]
     * ne protège pas. Un test veille à ce que cet ensemble reste vide pour les données
     * qu'écrit l'application : c'est le seul moyen qu'une catégorie ajoutée demain n'échappe
     * pas silencieusement à cet écran.
     */
    fun uncategorisedKinds(entries: List<Entry>): Set<String> {
        val known = categories.flatMap { it.kinds }.toSet() + preservedKinds
        return entries.map { it.kind }.toSet() - known
    }

    fun count(entries: List<Entry>, category: Category): Int =
        entries.count { !it.deleted && it.kind in category.kinds }

    /** Combien d'entrées chaque catégorie effacerait, dans l'ordre de [categories]. */
    fun counts(entries: List<Entry>): List<Pair<Category, Int>> =
        categories.map { it to count(entries, it) }

    fun totalErasable(entries: List<Entry>): Int =
        entries.count { !it.deleted && it.kind in categories.flatMap { c -> c.kinds }.toSet() }
}
