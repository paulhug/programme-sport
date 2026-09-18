# Vérification du lot interne 0.17.0

**484 tests automatisés réussis** : 202 moteur, 56 connecteurs et 226 Android locaux, sans échec ni test ignoré. Les douleurs et migrations sont testées sur les API 34, 35 et 36 ; les nouveaux parcours de progression sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 200,56 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx déjà présentes et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige la même signature essai 2, les 22 contrôles de sécurité du binaire et les 9 tests des outils de vérification. Les résultats détaillés sont conservés dans `evidence/verification.json`.

| Suite | Scénarios couverts |
| --- | --- |
| PerformanceReviewTest | Dates indépendantes des records, médiane récente, invariance à l’ordre et aux copies, exclusion des futures/échauffements, dernier résultat inconnu, charges/matériels/côtés séparés, changement de prescription, repos inconnus, e1RM historique distincte |
| PainFollowupTest | Date de réévaluation sans levée de restriction, priorité des alertes, anciens champs inconnus, bornes des nouveaux champs |
| QualityReviewTest | Indices identiques au moteur, absence de double comptage, absence de preuve correctement représentée, échauffement sans référence de travail |
| PainFollowupJourneyTest, API 34/35/36 | Côté gauche/droit en vue avant/arrière, absence de présélection, recréation avec brouillon, sélection par liste, date de fin et précisions repliées conservées |
| PainFollowupIntegrationTest, API 34/35/36 | Pause atomique, révisions et nouveaux champs après export/effacement/restauration, refus d’une entrée invalide sans mutation |
| PerformanceReviewJourneyTest, API 34/36 | Résultats datés distincts, médiane, navigation de la qualité au bon mouvement et retour avec qualité conservée |
| UpgradeTest, API 36 | Dix migrations des schémas 3 à 12 vers 13, mêmes événements bruts, séance et suivi santé conservés ; anciennes listes, bornes et anciennes douleurs préservées |
| Suites antérieures | Machines min/max, adaptation et échauffements, verrouillage, suggestions RIR/tempo, cartes et GPX, imports Health Connect, dédoublonnage, corrections et sauvegardes |

Les tests de répétitions inconnues utilisent une durée renseignée, car une série sans aucune dose est déjà rejetée par le journal. Les assertions d’absence de moyenne et de référence fictives restent requises.

La chaîne impose les cinq tâches complètes, sans filtre ni neutralisation de test, ainsi que la vérification stricte des dépendances. Le candidat APK sert uniquement aux contrôles internes. Les contrôles de signature, de sécurité et de correspondance des sources sont consignés dans evidence/verification.json.

Aucun Galaxy ni fournisseur Health Connect réel n’est connecté ici. Les essais de biométrie, de fond Android et d’ergonomie sur téléphone restent regroupés dans `RECETTE-GROUPEE-0.17.md`.

Les rendus `47-douleur-avant-api36.png`, `48-douleur-arriere-api36.png`, `49-reperes-dates-api36.png`, `50-comparaison-recente-api36.png` et `51-suivi-qualite-api36.png` ont été relus : sélection et latéralité, typographie, séparation des repères, barres et navigation. Périmètre : rendu local français, largeur 411 dp, thème clair. Les tests de progression ont été actualisés pour lire les nouveaux libellés et le texte fusionné des boutons Compose ; leurs assertions de valeur et de retour sont conservées.
