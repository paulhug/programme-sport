# Programme Sport — lot interne 0.17.0

Le point de reprise 0.16 a été retrouvé et son empreinte comparée aux sources vérifiées. Le travail se poursuit avec deux intégrations du cahier des charges : le suivi corporel des douleurs et une progression plus explicative. Ce lot reste interne ; la dernière bêta envoyée reste la 0.15.

## Douleurs et suivi

La silhouette avant/arrière permet de sélectionner une zone et son côté. Les champs par liste restent disponibles. Les précisions facultatives couvrent la sensation, le mouvement déclencheur, les notes d’un avis reçu et une date de réévaluation. Une échéance passée invite à refaire le point dans le Profil ; elle ne supprime pas la restriction et ne programme pas de notification.

Un défaut a été corrigé : modifier une douleur pouvait perdre sa date de fin précédemment enregistrée. Les révisions, les anciennes dates et les nouveaux champs sont désormais conservés. La séance reste mise en pause lors du signalement, avec ses séries et minuteurs.

## Progression

Par exercice, les résultats bruts, records historiques, meilleurs résultats des 28 derniers jours et références de travail portent leurs propres dates. La moyenne de répétitions par série et la plus longue série en durée complètent les indicateurs. La médiane récente n’est affichée que pour trois à cinq séances distinctes de même prescription et dans des conditions comparables. Un dernier résultat inconnu ou une donnée trop ancienne n’est pas remplacé par un ancien record.

La vue **Par qualité** distingue stimulus et fatigue calculés, présente les objectifs et activités contributrices, et ouvre l’analyse des mouvements concernés. Les indices logiciels ne sont pas des pourcentages de capacité. Les estimations e1RM restent historiques et ne deviennent pas des charges prescrites aujourd’hui.

## Lot groupé à venir

Les ajouts sont regroupés avec ceux de la 0.16 : machines renseignées par minimum/maximum, charges exactes au moment de l’exercice, échauffements facultatifs adaptés aux mouvements contrôlés et verrouillage natif du téléphone. Les suggestions expliquées et les aides de saisie RIR/tempo de la 0.15 sont conservées. La liste d’essais est dans `RECETTE-GROUPEE-0.17.md`. Aucun essai supplémentaire sur téléphone n’est demandé maintenant.

## Vérifications

**484 tests automatisés réussis** : 202 moteur, 56 connecteurs et 226 Android locaux, sans échec ni test ignoré. Les douleurs et migrations sont testées sur les API 34, 35 et 36 ; les nouveaux parcours de progression sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 200,56 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx déjà présentes et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige la même signature essai 2, les 22 contrôles de sécurité du binaire et les 9 tests des outils de vérification. Les résultats détaillés sont conservés dans `evidence/verification.json`.

Android minimum 14 ; application 0.17.0/code 24, moteur 0.17.0, schéma 13 et pack 1.3.0. Aucun nouveau SDK, domaine réseau ou permission ajouté dans ce lot. La signature essai 2 est conservée. Les contrôles locaux ne constituent pas une certification Play Protect ni un essai réel du Galaxy.

Les capacités actuelles estimées de toutes les qualités, les tests standardisés complets, les connexions directes Samsung/Strava et les autres exigences ouvertes restent suivis dans `COUVERTURE.md`. Détails dans `LOT-0.17.0.md`, `SECURITE-0.17.0.md` et `RECETTE.md`.
