# Vérification du lot interne 0.18.0

**509 tests automatisés réussis** : 213 moteur, 56 connecteurs et 240 Android locaux, sans échec ni test ignoré. Les nouveaux contrôles du journal passent sur les API 34, 35 et 36 ; les parcours d’interface sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 266,2 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx antérieures et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige le certificat essai 2 existant, les 22 contrôles du binaire et les 9 tests des outils de vérification ; les preuves finales sont conservées dans `evidence/verification.json`.

| Suite | Scénarios couverts |
| --- | --- |
| BenchmarkTest, moteur pur | Six protocoles, repère récent du mouvement exact, dose explicable, douleurs et matériel, récupération et absence de dette, états, horloge monotone et redémarrage, score réellement saisi, zéro/inconnu, 60/120 s, plafond, écarts, annulation/idempotence, comparaison sans poids fictif et ancien format compatible |
| BenchmarkIntegrationTest, API 34/35/36 | Reprise et export/effacement/restauration ; une seule activité et un seul score ; correction avec conservation de l’ancienne valeur ; refus d’une modification isolée sans mutation ; suppression liée ; douleur ; refus de sauvegarde incohérente ; exclusion mutuelle avec une séance et garde de révision |
| BenchmarkJourneyTest, API 34/36 | Proposition et conditions, retour depuis la fiche, préparation retrouvée après recréation ; arrêt sans score ; champs vides et comptage intermédiaire invalide refusés ; saisie puis affichage en Résultats ; correction motivée sans doublon |
| UpgradeTest, API 36 | Onze migrations des schémas 3 à 13 vers 14 à partir des fixtures ; anciens événements, paramètres et séances préservés |
| Suites antérieures | Moteur continu, machines min/max, suggestions RIR/tempo, adaptation et préparations, douleurs et carte corporelle, verrouillage, progression, cartes/GPX, Health Connect, sources et doublons, révisions et sauvegardes |

La chaîne exige les cinq tâches complètes : moteur, connecteurs, tests Android locaux, assemblage preview et lint preview. Aucun filtre, test ignoré ou réécriture des verrous n’est admis à la validation finale. Le candidat APK est contrôlé en interne et n’est pas envoyé avec ce point.

## Relecture visuelle

Les captures `52-tests-physiques-api36.png`, `53-preparation-test-api36.png`, `54-resultat-test-api36.png` et `55-score-et-comparaison-api36.png` ont été ouvertes et relues : typographie, champs vides distincts du score, navigation vers Résultats, conditions et motif d’abstention de comparaison. Le formulaire ne conserve plus une erreur après correction de la valeur. Les deux positions de `croquis-dead_hang` ont été relues : barre, bras tendus et maintien fixe ; ce schéma reste simplifié.

Le chronomètre indisponible visible dans une capture de reprise provient du compteur de démarrage absent de l’environnement simulé ; le comportement attendu est conservateur. Le moteur couvre une horloge monotone disponible, les changements de l’heure civile et un redémarrage. Le rendu est local français, 411 dp, thème clair. Il ne prouve pas le comportement d’un Galaxy ni un signal sonore en arrière-plan.

Les erreurs rencontrées pendant la préparation concernaient une assertion partielle de texte, le type d’exception attendu pour une modification isolée et l’appel d’une projection réservée aux tentatives terminées dans un test d’annulation. Les assertions ont été corrigées sans retirer les gardes ; la chaîne complète a été rejouée après ces changements. Les valeurs persistées, le refus de mutation et la trace de correction sont vérifiés explicitement.

La recette sur téléphone est regroupée dans `RECETTE-GROUPEE-0.18.md`. Aucun fournisseur Health Connect réel, appareil biométrique ou verdict Play Protect n’est vérifié ici.
