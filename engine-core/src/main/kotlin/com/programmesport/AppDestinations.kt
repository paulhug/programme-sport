package com.programmesport

/**
 * Les destinations de l'application, déclarées une fois.
 *
 * ## Le défaut trouvé à l'audit du cycle 0.38
 *
 * Il y avait deux listes : celle du chercheur de fonctions (`FeatureNavigation.features`,
 * avec les titres montrés à l'utilisateur) et le `when (feature)` de `MainActivity`, qui
 * décide ce qui s'ouvre. Rien ne vérifiait qu'elles parlent des mêmes identifiants, et le
 * `when` n'avait **pas de branche `else`** : un identifiant absent ne produisait ni erreur ni
 * message, seulement un écran qui ne change pas. Toutes les surfaces ouvertes se fermaient,
 * l'utilisateur restait où il était, et rien n'indiquait que quoi que ce soit avait échoué.
 *
 * C'est la même famille que « Carte corporelle ouvre Parcours », signalée à la recette : une
 * entrée dont le libellé ne correspond pas à ce qu'elle fait. La 0.37 avait d'ailleurs déjà
 * renommé un identifiant (`running-program`) pour cette raison, sans rien mettre en place
 * pour empêcher la prochaine dérive.
 *
 * La liste vit donc ici, dans le module déterministe, avec un test qui la fige et un contrôle
 * statique (`tools/check_destinations.py`) qui compare ces identifiants aux branches réelles
 * du routage. Deux listes qui doivent coïncider sans que rien ne le vérifie finissent
 * toujours par diverger.
 */
object AppDestinations {

    /**
     * @param id identifiant de routage, celui que `MainActivity.selectFeature` reçoit
     * @param keywords mots supplémentaires par lesquels on peut chercher cette destination
     */
    data class Destination(
        val id: String,
        val title: String,
        val description: String,
        val keywords: String = "",
    )

    val all: List<Destination> = listOf(
        Destination("training", "Entraînement", "Prochaine séance, trajectoire, programmes et Outdoor"),
        Destination("exercises", "Bibliothèque d’exercices", "Techniques, matériel et historique de force"),
        Destination("coach", "Coach multisport",
            "Trajectoire actuelle · objectifs, priorités, analyses et projections"),
        Destination("assistant", "Assistant sportif",
            "Comprendre, comparer et expliquer les données utiles ; confirmer les enregistrements"),
        Destination("tests", "Course et tests",
            "Luc Léger, Cooper, 5, 10, 15, 21, 30 et 42 km · objectifs, préparation et résultats"),
        // « corps » n'est pas contenu dans « corporelle » : le champ de recherche propose
        // pourtant cet exemple depuis toujours, et ne trouvait rien. Les mots-clés existent
        // pour ces cas-là.
        Destination("body", "Carte corporelle",
            "Silhouette avant / arrière · cuisses, adducteurs, douleurs et restrictions",
            keywords = "corps douleur zone blessure"),
        // « fichiers GPX/FIT » : FIT n'a jamais eu d'analyseur, et le GPX produit des
        // parcours, pas des activités. Un format annoncé sans analyseur envoie chercher une
        // fonction qui n'existe pas — le même défaut que la carte d'import du cycle 0.37.
        Destination("health", "Santé",
            "Archive locale · activités, nuits, mesures, dates et provenance",
            keywords="sante sommeil frequence cardiaque historique archive samsung health connect"),
        Destination("sync", "Centre de synchronisation",
            "Vérifier les sources · Health Connect, activités TCX, traces GPX et traçabilité",
            keywords = "synchronisation import fichier tcx gpx health connect samsung"),
        Destination("goal-projects", "Programmes d’objectifs",
            "Regrouper plusieurs objectifs · héritage, exceptions et progression"),
        Destination("programs", "Ambitions",
            "Exprimer une ambition, relire son chemin et choisir une séance",
            keywords = "programmes objectifs chemin cap préparation"),
        Destination("running-program", "Programme de course adaptatif",
            "Séances suivantes · endurance, spécifique, appuis, mollets, tronc et mobilité"),
        Destination("equipment", "Matériel et charges",
            "Minimum et maximum, haltères, machines et barre", keywords = "poids min max"),
        Destination("roadmap", "Feuille de route adaptative",
            "Phases, jalons prévisionnels, qualités limitantes et risques"),
        Destination("builder", "Composer une séance",
            "Musculation et renforcement · exercices, séries et charges"),
        Destination("ambition-new", "Créer un programme",
            "Un objectif en une phrase : perdre du poids, tractions, développé couché, course…",
            keywords = "ambition programme objectif creer nouveau"),
        Destination("routes", "Carte et parcours",
            "Étapes et destinations, lieux, relief, zones hors ligne et terrains",
            keywords = "outdoor itineraire trajet course a pied velo carte hors ligne lac refuge"),
        Destination("fiches", "Fiches terrain",
            "Hors ligne · eau buvable, feu, orientation, orage, froid, chaleur, bivouac, tiques, ampoules, secours",
            keywords = "eau potable filtrer feu orientation perdu boussole orage foudre froid hypothermie chaleur bivouac tente tiques ampoules secours urgence survie hors ligne"),
        Destination("progress", "Suivre ma progression",
            "Journal, graphiques, course et marche chargée"),
        Destination("profile", "Profil · Paramètres",
            "Corps, douleurs, verrouillage, sauvegardes et synchronisation"),
        Destination("assistant-settings", "Assistant / IA",
            "Modèle local, processeur, mémoire et relais cloud de l'Assistant",
            keywords = "ia modele gemma telecharger installer gpu cpu processeur memoire"),
        Destination("settings", "Paramètres",
            "Entraînement, corps, Assistant, confidentialité, données et diagnostics",
            keywords = "parametres reglages preferences profil gestion des donnees effacer reinitialiser verrouillage"),
        Destination("backup", "Sauvegarde et restauration",
            "Journal sportif et Santé réunis · créer une sauvegarde ou restaurer un ancien fichier",
            keywords = "sauvegarde sauvegardes sauvegarder restauration restaurer backup fichier mot de passe"),
    )

    val ids: Set<String> = all.map { it.id }.toSet()

    // Home is a deliberate selection of destinations, not the first eight search results.
    // Adding Santé to the catalogue otherwise silently removed the running programme shortcut.
    // Assistant already has its own card and tab; saved goal programmes belong to Programmes.
    val quickAccess: List<Destination> = listOf(
        "coach", "programs", "tests", "running-program", "body", "health", "routes", "sync",
    ).map { id -> all.single { it.id == id } }

    fun byId(id: String): Destination? = all.firstOrNull { it.id == id }

    /** Texte comparé lors d'une recherche : titre, description et mots-clés. */
    fun haystack(destination: Destination): String =
        destination.title + " " + destination.description + " " + destination.keywords

    init {
        require(ids.size == all.size) { "Deux destinations portent le même identifiant." }
    }
}
