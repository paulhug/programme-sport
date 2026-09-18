# Point de reprise — lot interne 0.18.0

Convention utilisateur : « ?? » seul signale que l’affichage de la conversation semble interrompu. Répondre par un point concret et reprendre l’objectif en cours ; ne pas considérer ce message comme une nouvelle tâche ou une annulation.

La dernière bêta envoyée reste 0.15.0. Les lots 0.16, 0.17 et 0.18 sont regroupés. Ne pas renvoyer une petite bêta après chaque correctif ; plusieurs intégrations utiles doivent être testées ensemble.

## Base vérifiée

La 0.17 correspond exactement à son empreinte compilée 98bda9bc2433468f7d0e3b44c0168b0682a753f944c65aaa6fe2146f062ed2d0. Sa carte corporelle avant/arrière, côté et suivi de douleurs est terminée et sauvegardée. Ses 484 tests avaient réussi. Les machines min/max, charge exacte, préparations facultatives et verrou natif de 0.16 ainsi que les suggestions RIR/tempo de 0.15 sont conservés.

## Ajouts 0.18

Six tests internes guidés (§9/43 CDC1.9.1) : préparation à partir du repère facile récent exact, conditions, horloge monotone, score explicite et écarts, correction motivée, vue Résultats et médiane de tests comparables. La tentative, le score et l’activité sont liés et restaurés ensemble. Une préparation seule n’invente pas de travail ; un zéro reste nul. Toute séance/test concurrent est refusé. Les noms des nouveaux composants sont BenchmarkModel, BenchmarkEngine, BenchmarkScreens, BenchmarkTest, BenchmarkIntegrationTest et BenchmarkJourneyTest.

Application 0.18.0/code25, moteur0.18.0, schéma14, pack1.4.0 (201 exercices,104 termes,6 séances,7 protocoles dont6guidés). La migration13→14 conserve les données Room et prépare le nouveau type d’événement. Aucun nouveau SDK, domaine, permission ou composant exporté.

## Vérification finale

**509 tests automatisés réussis** : 213 moteur, 56 connecteurs et 240 Android locaux, sans échec ni test ignoré. Les nouveaux contrôles du journal passent sur les API 34, 35 et 36 ; les parcours d’interface sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 266,2 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx antérieures et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige le certificat essai 2 existant, les 22 contrôles du binaire et les 9 tests des outils de vérification ; les preuves finales sont conservées dans `evidence/verification.json`.

Empreinte des sources compilées : 48725cae9cf7e6ede3beaf10a7f61bd5d38e529e1cbf4b80000c176a5b27b11c. Candidat APK assemblé pour contrôle interne, pas envoyé. Application 0.18.0/code 25, moteur 0.18.0, schéma 14, pack 1.4.0. Les onze migrations 3–13 vers 14 et les anciennes chaînes 1/2 sont couvertes.

Les captures52–55 et les deux vues de suspension ont été relues. Les résultats détaillés et les contrôles du binaire sont dans `evidence/verification.json`. Le checkpoint intermédiaire0.18 a été sauvegardé deux fois ; il reste distinct de la source récurrente validée. Les reçus sont hors sources dans checkpoints/0.18.0 et deliverables/0.18.0-interne. Le point intermédiaire ne doit jamais remplacer la preuve d’une chaîne complète réussie.

## Environnement

Pointeurs java17-home, java21-home, android-sdk, gradle-home, ktfmt-path et build-root sous toolchain. Le build isolé garde les caches ; la clé essai2 est séparée des sources. Le conditionnement exige SPORT_INTERNAL_CHECKPOINT=1 pour ce point. Aucun processus de compilation n’est laissé actif à la fin.

## Suite

Lire COUVERTURE.md, LOT-0.18.0.md, SECURITE-0.18.0.md et RECETTE-GROUPEE-0.18.md. Prochains chantiers cohérents : tests de course/audio et calibrations spécifiques, puis capacités/projections encore ouvertes. Le guidage ne comprend pas encore la batterie complète ou un barème officiel. Le poids inconnu empêche les comparaisons standardisées ; ne pas le remplacer par une ancienne mesure.

La cartographie fine/anatomique reste ouverte au-delà des huit zones. Les connexions directes Samsung/Strava et la synchronisation multi-appareils restent non livrées ; Health Connect facultatif conserve la priorité Samsung et les contrôles de doublons. Ne déclarer ni V1 complète, ni certificat Play Protect, ni recette physique Galaxy.
