# Compléments au cahier des charges 1.9.1

Demandes du 15 septembre 2026. Le cahier des charges initial et le prompt de lancement restent applicables. Ces demandes s’y ajoutent ; elles ne réduisent ni le périmètre de la V1 ni ses critères de validation.

1. Enrichir les fiches des exercices et des échauffements : installation, déroulé précis, posture, respiration, comptage, erreurs, variantes et croquis pédagogiques.
2. Ajouter un bouton distinct « Voir l’exercice en détail » près de chaque exercice concerné. Son nom seul ne doit pas déclencher de navigation. La fiche s’ouvre dans l’onglet Exercices.
3. Permettre le retour à l’endroit d’origine : séance, aperçu ou bibliothèque, avec position de lecture et saisies non validées conservées. Consulter une fiche ne valide aucune série et n’interrompt pas implicitement un repos.
4. Afficher les minuteurs en secondes entières, conversion minutes / secondes sous le nombre, sans limite d’affichage à 59 secondes. Couvrir le repos et les exercices prescrits en durée, y compris l’échauffement. Fin du minuteur et validation du réalisé restent distinctes.
5. Ajouter si possible un planificateur cartographique : départ choisi, distance ou durée et allure, boucles proposées, terrain et type de séance. Une durée est estimée, un tracé doit suivre un réseau réellement calculé. Fractionné, Luc Léger et côtes nécessitent des terrains adaptés ; aucune précision de 20 mètres ni accessibilité du terrain ne peut être certifiée par une simple carte.

Le noyau sportif et le journal restent disponibles hors ligne. Les opérations de carte en ligne sont facultatives et explicitement déclenchées ; cette demande n’implique pas un suivi GPS permanent.

## Compléments du retour sur la v0.2

6. Onglet Carte directement visible dans la navigation principale.
7. Fonds IGN, photos aériennes, relief ombré et courbes de niveau, en plus d’OpenStreetMap.
8. Import et export des traces GPX ; conserver les segments et les parcours ouverts sans raccord artificiel.
9. Croquis plus lisibles, notamment la traction scapulaire : coudes allongés, mains fixes, petite amplitude scapulaire. Agrandissement et lecture des positions clés.
10. Bibliothèque élargie : musculation, machines, charges libres, poids du corps, crosstraining, cardio, gainage et échauffement. Le contenu ajouté reste utilisable dans le créateur de séance, sous contrôle du matériel.
11. Annuler une validation accidentelle ; réinitialiser un exercice ou une séance, avec recalcul des contributions et conservation de l’audit.

Livraison 0.3 : 66 exercices, 35 croquis, 6 séances de base, 20 entrées de matériel. Les annexes n’ont pas toutes été reprises intégralement ; le périmètre V1 ouvert reste conservé.

## Compléments du retour sur la v0.3

12. Zoom et dézoom au pincement à deux doigts, centrés entre les doigts ; conserver les boutons.
13. Ajouter deux boucles : rechercher jusqu’à cinq parcours distincts, sans présenter des doublons comme alternatives.
14. Trois activités : course, marche, vélo, avec profils réseau et estimation de durée adaptés.
15. Améliorer les croquis et en fournir un pour chaque exercice, échauffements compris.
16. Élargir fortement la bibliothèque de musculation et CrossFit, avec variantes explicites et guides détaillés.
17. Lexique du jargon, recherches et exemples : supination, antéversion, WOD, EMOM et autres termes.

Livraison 0.4 : 200 exercices et variantes illustrés, 104 termes, 46 entrées de matériel à confirmer. Aucun catalogue fini ne couvre toutes les combinaisons de variantes ; le périmètre et les annexes initiales restent suivis.

## Compléments du retour sur la v0.4

18. Porter la distance maximale demandée à vélo de 50 à 200 km.
19. Simplifier l’allure prévue en temps par kilomètre : champ en minutes/km, sans obligation de saisir un séparateur minutes:secondes. Virgule française et point décimal acceptés ; conversion visible pour éviter de confondre 5,5 minutes et 5 minutes 5 secondes.

Livraison 0.4.1 : limites cohérentes entre formulaire, calcul, lecture des réponses, journal et GPX ; ancien format d’allure encore accepté et préférences existantes préservées. Ces ajouts conservent toutes les demandes précédentes.

## Reprise après « réessaye et continue »

Livraison 0.4.2 : réessais réseau conservés, résultats de boucle progressifs, choix stable pendant le tri, arrêt et relance explicites, erreurs du service expliquées. L’APK d’essai 2 est séparé de l’installation précédente pour préserver son journal malgré la perte de l’ancienne clé de signature. Toutes les exigences initiales et complémentaires sont maintenues.

0.4.3 répare la poursuite après une tentative vélo interrompue, l’annulation locale et la relance après résultat partiel. Le dernier réessai réseau et la distinction entre réponse réelle antérieure et replay de tests sont consignés dans `CORRECTIFS-0.4.3.md`. Le cahier des charges et toutes les demandes complémentaires restent en vigueur.

## Compléments cartographiques et matériel (0.5.0)

20. Ajouter en option les pentes, la carte Topo 25 et les tracés de randonnée hivernale.
21. Réparer les boucles absentes ou perdues à la relance ; conserver les réparations du calcul long à vélo et expliquer les tentatives incomplètes.
22. Sortir le matériel disponible du Profil et le rendre accessible dans un autre onglet.

Livraison : couches Pentes et Randonnée hivernale directement dans la carte ; Topo 25 par ouverture du visualiseur officiel, le flux intégré restant conditionné à un accès autorisé. Collection de propositions conservée entre recherches identiques, visualisation simultanée et détails des tentatives. Matériel dans Exercices → Matériel, sans migration des valeurs. Ces ajouts restent cumulatifs avec le cahier des charges initial.

## Poursuite après validation du progrès (0.6.0)

Le message « Continue comme ça » confirme la poursuite du cahier des charges cumulatif. Ce lot ajoute le suivi des exercices et l’édition précise du réalisé déjà autorisés par les exigences initiales ; il ne retire ni les demandes cartographiques ni les exigences ouvertes de la V1.

## Poursuite 0.7.0

Le retour « Ça me semble correct. Continue » confirme la poursuite du périmètre initial. Ce lot raccorde une partie supplémentaire du moteur de progression et de reprise aux prescriptions ; les ajouts précédents restent cumulatifs.

## Poursuite 0.8.0

L’instruction de continuer conduit au parcours de prise de repères et à son bilan, dans le cadre initial inchangé. Les corrections cartographiques et les ajouts antérieurs restent inclus. Le suivi des exigences et des limites demeure dans COUVERTURE.md ; aucune conformité complète V1 n’est annoncée.

## Rectification de la cible de vérification

L’utilisateur précise que l’audit porte sur **0.7**, et demande de réaliser les manques éventuels sans lui renvoyer cette version. Le contrôle porte sur les engagements 0.7 et les corrections sont intégrées au code courant, sans retirer les ajouts ultérieurs. Aucun nouveau connecteur ne remplace cet audit.


## Compléments Android 14, Health et graphiques (0.11.0)

23. Lire intégralement `Message_Work_Android_14_Minimum.PDF` (version transmise après échec de la pièce Word) et l’ajouter aux instructions précédentes. Seul le minimum Android est remplacé : API 34 ; préserver cible stable récente, données, signature, architecture et sécurité. Étape minimale validée et sauvegardée avant les autres modifications.
24. Tenir compte du retour utilisateur positif sur la connexion Health, sans le confondre avec une preuve de tous les imports. Renforcer la vigilance aux doublons entre Samsung Health et autres sources.
25. Enrichir Progression : formes variées, poids, masses, taux, valeurs brutes et statistiques min/max/moyenne. Séries d’unités et provenances explicites ; aucune donnée manquante inventée.
26. Continuer les sauvegardes et remettre périodiquement une bêta ; vérifier les points d’entrée et la sécurité. Aucune garantie de risque nul ni déclaration de V1 complète.

La 0.10.2 a validé isolément le minimum Android avec 313 tests et 17 contrôles APK. Le lot suivant 0.11.0 ajoute les graphiques et la révision des doublons. Les tâches préexistantes, notamment la synchronisation automatique, restent au suivi.

## Priorité Samsung et camembert (0.12.0)

27. Conserver Health Connect comme canal et privilégier les données dont l’origine est Samsung Health en cas de doublon avec Strava ou une autre source. Ne pas appliquer cette préférence au pesage ; conserver les apports uniques des autres sources. Préserver faits bruts, corrections et décisions de séparation.
28. Ajouter un camembert à Progression, avec la signification des parts, effectifs, pourcentages et filtres explicites.

La préférence est propre à l’application : elle ne modifie pas les priorités système Android ni les données des applications sources. Voir `SAMSUNG-CAMEMBERT-0.12.0.md`.

## Complément 0.12.1 — alerte Play Protect

29. Vérifier la version récemment bloquée par Play Protect, corriger les problèmes constatés, conserver les sauvegardes et poursuivre les instructions antérieures.

Comparaison des APK 0.11/0.12, nouvelle analyse des dépendances, réduction des composants historiques, contrôle des archives et de la fraîcheur des avis, diagnostic local. Le signalement utilisateur reste ouvert tant que le texte exact et le verdict de Play Protect ne sont pas identifiés ; les contrôles locaux ne sont pas une validation Google.

## 30 — Capture Play Protect et poursuite des instructions

La capture reçue après 0.12.1 correspond à une demande d’analyse d’application inconnue. Aucun verdict malveillant ou certification Google n’est visible. Le message différent de la précédente version n’est connu que par la description utilisateur. L’utilisateur confirme pouvoir continuer ; poursuivre le cahier initial, les sauvegardes et les contrôles de sécurité, sans contournement de Play Protect. Prochain lot : lectures Health Connect facultatives et horaires configurables, aperçu avant confirmation conservé.


## Complément utilisateur — rythme des bêtas et captures de reprise (16 septembre 2026)

Les neuf captures correspondent aux travaux de la 0.13.0, y compris les derniers correctifs de concurrence. Sources et APK comparés aux empreintes de la construction finale : identiques, 395 tests et 22 contrôles APK réussis. Continuer le cahier des charges sans refaire ce lot.

Ne plus proposer une nouvelle bêta pour des correctifs minimes ou invisibles, notamment un seul patch de sécurité. Sauvegarder et vérifier ces changements, puis les regrouper avec une fonction concrète nécessitant un essai utilisateur. Les demandes initiales et les compléments restent cumulatifs.

Prochain lot choisi dans les exigences ouvertes : §83, adaptation explicite d’une séance en cours, avec §82 (prescription complète), §96 (restrictions) et §101.10 (conventions de charge et conservation du réalisé).

## Complément — suggestions lors de l’adaptation (0.15 en cours)

L’utilisateur demande des séries/répétitions/repos/charges proposées selon la séance et ses données, puis acceptées ou modifiées ; aucune valeur au hasard. Expliquer comment saisir le RIR cible et le tempo. Ce complément ne remplace aucune exigence initiale. Les bêtas restent réservées aux fonctions significatives à tester.


## Lot 0.16 — bornes et recette groupée

L’utilisateur demande de saisir seulement les charges minimale et maximale affichées des machines puis la charge précise de l’exercice, sans liste exhaustive de graduations. Cette précision remplace pour ces machines l’ancienne obligation de liste de paliers ; elle ne permet pas d’inférer un incrément de progression. Les autres conventions de charge et la séparation prévu/réalisé demeurent.

Ne pas lui renvoyer une bêta pour ce petit changement. Regrouper plusieurs intégrations importantes et transmettre une seule liste des parcours à vérifier lors d’une prochaine grande bêta. Le lot en préparation inclut aussi la préparation spécifique des nouveaux mouvements contrôlés à dose facile et le verrouillage facultatif prévu au cahier des charges. Aucun APK de ce lot n’est envoyé pendant son intégration.


## Retour de la bêta 0.22 — 17 septembre 2026

L’utilisateur demande une ergonomie et une esthétique plus lisibles, des accès trouvables dès le premier usage, la carte corporelle et les programmes de préparation Luc Léger/Cooper/5/10/15/21/30/42 km. Il rapporte le problème récurrent de saisie minimum/maximum (`2 ; 50` traité comme deux poids), une recherche « course » restant sur Squat, et la nécessité de découvrir un terrain sans connaître déjà un parc.

Les corrections d’accès, de charges, de recherche et de palette sont traitées dans le lot 0.23. Les tests guidés sont accessibles ; les plans progressifs complets pour les huit cibles restent une demande ouverte distincte, non remplacée par un simple lien vers les tests.

Le retour valide selon l’utilisateur l’exportation/récupération chiffrées, le verrouillage/déverrouillage et la protection des captures avec verrou activé. Le diagnostic identifie bien la 0.22.0/code 30 sur Android 16. La capture Play Protect montre « Impossible de terminer l’analyse » avec demande de vérifier Internet : la réouverture sans alerte ne prouve pas l’analyse réussie. Voir RETOUR-BETA-0.22-2026-09-17.md pour les faits et leur portée.

## Retour après 0.23 — 17 septembre 2026

L’utilisateur confirme une analyse Play Protect réussie malgré le délai, le son du Cooper, la recherche et l’ergonomie satisfaisants. Ces points sont consignés comme essais rapportés sur son téléphone ; aucune nouvelle empreinte APK n’est jointe. La carte corporelle doit permettre de choisir cuisse et adducteurs. Il demande plusieurs versions internes avec sauvegardes régulières avant la prochaine bêta.

Lot 0.24 : onze zones corporelles supplémentaires et raccordement aux restrictions, avec conservation des anciens signalements et des côtés. Lot 0.25 : objectifs dédiés aux huit épreuves de course, saisie adaptée et suivi descriptif à partir des résultats comparables. Lot 0.26 : prochaines séances adaptatives d’endurance, de soutien et spécifiques, sans calendrier fini ni dette. Ces trois lots sont regroupés dans la bêta 0.26.

## Retour 0.26 et rythme des remises

L’utilisateur demande une échéance JJ/MM/AAAA, la création évidente pour toutes les distances prédéfinies ou libres, la suppression des programmes/objectifs et cinq à six lots avant une nouvelle bêta. Capture Play Protect : analyse inachevée malgré Internet fonctionnel. La demande de distance libre remplace la restriction antérieure pour les objectifs personnels ; elle ne change pas les tests standardisés. Six lots regroupés en 0.27, sans prétendre corriger le service Google à distance.


## Confirmation du caractère cumulatif de l’extension Coach — 17 septembre 2026

L’utilisateur précise : « Ceci n’annule pas les directives mais les complète ». Le document `specification/Directives-complementaires-Coach-multisport.md` conserve le texte intégral du complément et son origine. Le cahier des charges, les annexes, les demandes antérieures et leurs critères restent applicables. Le report expressément demandé des intégrations Google/Samsung Calendar est limité à ce point ; la trajectoire glissante s’affiche dans l’application.

Coach multisport commun, objectifs fusionnés, horizon de 4–5 séances, priorités distinctes de l’intensité, explications, projections prudentes et grosses bêtas complètent le périmètre. Leur inscription ne vaut pas déclaration d’implémentation complète. Les correctifs 0.27.1 et tous les écarts ouverts de l’audit restent conservés.


## Développement du complément Coach autorisé

Le message « Alors vas y! » autorise la mise en œuvre du complément cumulatif. Le lot0.28 réutilise le moteur existant et regroupe la trajectoire commune, les objectifs par exercice, les priorités séparées de l’intensité, le Coach analytique et les correctifs0.27.1. Voir LOT-0.28.0.md pour la portée et les limites ; aucun besoin antérieur n’est supprimé. La politique de grosses bêtas, des validations internes et des checkpoints réguliers reste applicable.
