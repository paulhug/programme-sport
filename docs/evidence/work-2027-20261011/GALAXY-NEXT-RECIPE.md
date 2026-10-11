# Protocole de recette physique ultérieure — aucun lancement maintenant

Candidat à identifier par SHA Work exact lors de la prochaine livraison consolidée. Version actuelle
0.46.0/code56 inchangée ; aucune APK/Release de ce cycle. Ce protocole ne constitue aucune validation.

| Parcours | Manipulation sur appareil | Preuve attendue et limite |
| --- | --- | --- |
| G46-MAP-02, premier fix | Activer volontairement la localisation Outdoor ; observer acquisition puis suivi. Ouvrir le diagnostic local, comparer au point connu ou à une référence lue au même endroit. | Permission, fournisseur, âge monotone, précision Android, marker transmis, projection et caméra séparés. Référence et coordonnées restent dans la fenêtre protégée, sans export. Un aller-retour numérique correct ne prouve pas l’alignement du fond. |
| G46-MAP-02, caméra | Pan → carte libre → recentrer → suivre ; rotation/boussole puis reprise après pause. Refuser ou retirer permission, désactiver/réactiver fournisseur. | Fix périmé jamais présenté comme récent ; aucun suivi sans demande. Caméra libre distincte du GPS. L’écart réel doit être observé physiquement avant clôture. |
| G46-MAP-05, raster | Ouvrir le diagnostic avant les déplacements de carte. Alterner fond autorisé, fond distant désactivé, reprise, réseau absent puis rétabli. Pincer et déplacer la carte ; vérifier le mode offline déjà autorisé. | Style chargé, images SDK complètes/incomplètes et comptes transport sont des témoins distincts. Noter seulement les constats et comptes non sensibles. HTTP 200/304 ≠ fond visible. Aucun URL/XYZ, screenshot privé, journal de position ou accès IGN/OSM supplémentaire. |
| G46-MAP-01, préparation/sortie | Lire relief et confiance par segment ; sélectionner un passage, ouvrir la sortie puis revenir et modifier une étape. | Une seule carte, géométrie courante seulement ; annulation/périmé/inconnu explicites. Vérifier terrain réellement praticable avant acceptation ; aucun candidat Grok intégré ici. |
| Historique Santé cinq ans | Depuis une vraie métrique, tout l’historique → année → mois → jour → point original → retour. Changer de source, puis recommencer le drill-down. Corriger/exclure un point et relire. | Sources jamais mélangées ; retour à la période et à la source choisies. Source/révision/date/unité/précision de l’original intactes. Absence ≠ zéro. Totaux seulement sur journées reçues couvertes sans anomalies ; exhaustivité fournisseur non attestée. Mesurer ready/cold/warm/mémoire SQLCipher localement, aucun export d’archive. |
| Synchronisation | Lire maintenant, ouvrir les éléments à revoir, pause, reprise puis déconnexion. Recréer l’écran et reprendre après pause de l’app. | Effet réel du contrôleur ; arrêt sans effacer les données confirmées ; aucune confirmation/import auto. Présentation « en pause »/« non connecté »/« à revoir » honnête. |
| Gemma réel | Avec poids déjà autorisés/installés, vérifier l’échelle fichier/reçu/moteur/modèle/réponse. Questions ordinaires : film, voyage, histoire ; reprise de sujet après plusieurs jours. Changer de modèle ou relancer le processus et répéter. | Aucun sport ou accès Santé/action spontanés. Inférence prouvée par une vraie réponse dans la session du modèle courant ; historique et taille du fichier insuffisants. Échec mémoire/chaleur/cancel/processus explicite. Aucun téléchargement forcé ni modèle publié par ce cycle. |
| Vignettes et guides | Recycler listes/recherche/éditeur, changer de thème, ouvrir les cinq fiches. Ouvrir puis fermer la 3D, vues/phases/lectures/faute ; drag horizontal, défilement vertical, tempo puis pause. | Figure et libellé du bon exercice ; 3D fermée au départ ; 2D disponible. Mesurer coût d’image et contraste sombre sur GPU réel. Aucune validation professionnelle de cinématique revendiquée. |
| Entraînement/Progrès | Même plan depuis Today, accueil, aperçu et Assistant ; parcourir partition et régularité du journal. | Une durée d’affichage commune ; prescription et runtime réels intacts. Jour sans donnée dit sans donnée, pas repos inventé. |
| Accessibilité/reprise | 360 dp, police 200 %, thème sombre/clair, TalkBack, mouvement réduit, clavier, rotation, arrière-plan, puis vraie mort OS. | Toutes commandes et textes utiles accessibles sans gestes. Test hôte/recréation simulée ≠ TalkBack ou mort réelle de processus. Confidentialité des fenêtres/récents effectivement vérifiée. |

Pour SQLCipher/migrations/restore/effacement natifs, utiliser d’abord la fixture jetable SYNTHÉTIQUE
existante (`tools/native-durability`) sur un runner accéléré disponible ; aucun dataset utilisateur
modifié pour provoquer une corruption ou une migration. `/dev/kvm` absent ici : sources instrumentées
compilées, aucune exécution ART qualifiée, aucun nouvel essai TCG.

Les constats autorisés restent locaux et sans valeurs privées ; le propriétaire n’a aucune session
intermédiaire à effectuer. Une nouvelle livraison nécessite un lot produit consolidé ultérieur.
