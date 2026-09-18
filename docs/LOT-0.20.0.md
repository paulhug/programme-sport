# Lot interne 0.20.0 — courses longues et Luc Léger

## Demande retenue

Distances fixes : 5, 10, 15, 21, 30 et 42 km. Les suggestions de distances plus courtes ont été abandonnées à la demande de l’utilisateur. Cooper 12 min et Luc Léger 20 m sont conservés. Les profils 21 et 42 représentent respectivement 21 000 et 42 000 mètres exacts ; leurs résultats ne sont pas des résultats certifiés de semi-marathon ou marathon officiel.

Les six profils possèdent des identifiants distincts et un meilleur temps minimal. Le score reste daté, propre au parcours, à la surface, aux conditions et à la préparation. Une distance partielle reste un relevé libre. Saisie du temps en secondes, min:ss ou h:mm:ss ; aucune distance n’est déduite du chronomètre. Résultats et sauvegardes acceptent les distances longues. La borne technique du champ de distance est 100 000 m ; le Cooper garde sa borne technique antérieure de 20 000 m.

Le repère de départ doit être une course continue facile de moins de 28 jours, durée/distance/RPE connus, couvrant au moins la distance du profil. Une allure plus lente de 60 s/km au maximum peut être retenue. Cette règle logicielle évite de convertir un simple 5 km en allure de 42 km ; elle n’est ni une validation physiologique individuelle ni un programme de préparation à une première course longue. Sans données suffisantes, le moteur s’abstient. Les autres relevés sportifs restent disponibles dans le journal.

## Luc Léger 20 m

Le principe documenté est un parcours de 20 m, un départ à 8,5 km/h et des augmentations de 0,5 km/h par minute. Source primaire : Léger, Mercier, Gadoury et Lambert, 1988, DOI [10.1080/02640418808729800](https://doi.org/10.1080/02640418808729800), résumé [PubMed](https://pubmed.ncbi.nlm.nih.gov/3184250/), consulté le 17 septembre 2026. L’application n’en déduit pas automatiquement une VO2max ou une VMA.

Les consignes de terrain retiennent deux lignes mesurées sur sol plat non glissant et un arrêt après deux retards consécutifs. [Fiche publiée par Shirley Ryan AbilityLab](https://www.sralab.org/rehabilitation-measures/20-meter-shuttle-run), consultée le 17 septembre 2026. Un observateur peut aider au comptage. La familiarisation et les étapes préparatoires suivent aussi le cahier des charges §31/43.

La bande audio originale et sa table détaillée de navettes ne sont pas reproduites. L’application produit sa propre cadence PCM locale, version `ps-leger20-8p5-nearest60-v1` : vitesse 8 + 0,5 × palier, nombre de navettes arrondi à l’entier le plus proche de 60 secondes (demi-entier vers le haut), changement seulement à une ligne, et plafond logiciel de 21 paliers. Le nombre de navettes des onze premiers paliers est 7, 8, 8, 8, 9, 9, 10, 10, 10, 11, 11. Cette convention et ce plafond sont des choix explicites de l’implémentation, pas une attribution à une bande officielle. Comparer seulement cette même version. Toute modification de cadence exigera un nouvel identifiant.

Un compte à rebours de 3 secondes précède le bip long de départ. Les bips de ligne sont espacés de 72/v secondes, avec chronologie cumulée avant arrondi milliseconde. Le changement de palier est plus long et plus aigu. Le WAV mono 16 kHz, 16 bits est généré dans le cache privé, sans téléchargement ni copie d’enregistrement tiers, et le fichier temporaire est supprimé après préparation ou erreur. Aucun microphone, réglage forcé du volume, service de fond ou alarme exacte n’est ajouté.

L’audio conserve la priorité sonore pendant le test. Refus de priorité ou volume nul empêchent le départ. Appel, perte de priorité, sortie de l’écran et verrouillage arrêtent la cadence. L’écran est maintenu allumé pendant le test visible. Une reprise sans lecteur actif est signalée comme interruption ; aucun bip ancien n’est rejoué. Les faits audio ont une écriture atomique distincte des choix d’interface : un échec tardif après saisie peut encore classer le score libre, sans créer une deuxième activité. Une correction de nombre ne peut effacer cette interruption.

La préparation comporte les treize étapes de course et quatre changements de direction sur 20 m. Le score demande le palier et la dernière navette réussie dans ce palier, séparément ; rien n’est rempli depuis le minuteur. Le total et la distance des navettes comptées sont calculés depuis ces deux valeurs déclarées. Durée réellement courue, RPE et FC maximale sont renseignables ; les absences restent inconnues. Le statut standardisé interne vérifie préparation, conditions, audio, temps et cohérence des navettes avec la chronologie, sans prétendre avoir observé l’exécution sportive.

## Données et vérification

Application 0.20.0/code27, moteur 0.20.0, schéma16, pack1.6.0 : 201 exercices, 104 termes, 6 séances, 15 protocoles dont 14 guidés. Migration 15→16 sans modification des événements existants. Les essais antérieurs 5 km/Cooper gardent leurs versions et leurs résultats. La limite de réexamen retient la plus longue des deux fenêtres, précédente et suivante, pour éviter de raccourcir l’espacement après une course longue en choisissant une navette.

Tests détaillés et résultats : RECETTE.md. Recette physique différée : RECETTE-GROUPEE-0.20.md. Les réglages de volume, la latence de sortie, les appels et le comportement réel du Galaxy restent à vérifier lors de la prochaine grande bêta. Aucun verdict Play Protect ni essai matériel n’est revendiqué.
