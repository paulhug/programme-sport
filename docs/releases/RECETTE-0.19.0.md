# Vérification du lot interne 0.19.0

528 tests applicatifs réussis : 225 moteur, 56 connecteurs et 247 Android locaux, sans échec ni test ignoré. Les neuf tests des outils de sécurité passent également.

Les cinq tâches de validation ont réussi avec vérification stricte des dépendances. Android Lint : zéro erreur, deux avertissements UseKtx déjà présents ; le nouvel avertissement de nommage a été corrigé. L’APK interne passe ses 22 contrôles statiques et sa signature correspond au certificat essai 2 sauvegardé.

| Suite | Contrôle ajouté |
| --- | --- |
| RunningBenchmarkTest | Provenance course, rejet du vélo et de données insuffisantes, allures, préparation, 12 minutes et 5 000 m, interruptions, zéro, valeurs invalides, comparaison par temps minimal, signaux sans rattrapage et cohérence du résumé d’activité |
| BenchmarkTest | Lecture des anciens tests de musculation sans champs course/son et conservation exacte du score |
| RunningBenchmarkJourneyTest, API 34/36 | Conditions, allure expliquée, activation du son, reprise de préparation, saisie réelle de distance/FC, correction motivée et restauration sans deuxième activité |
| BenchmarkAudioFocusTest, API 34/36 | Refus de priorité audio silencieux, arrêt après perte de priorité, fermeture sans reprise et volume système inchangé |
| UpgradeTest, API 36 | Migration supplémentaire 14→15 à partir du schéma sauvegardé, en plus des versions antérieures |
| Suites existantes | Historique, moteur, cartes et GPX, Health Connect et doublons, adaptations, douleurs, verrouillage, révisions et sauvegardes |

La validation finale exige les cinq tâches complètes sans filtre : moteur, connecteurs, tests Android locaux, assemblage preview et lint preview, avec vérification stricte des dépendances. Le conditionnement vérifie que le code courant est exactement celui compilé.

## Limites

Les tests Android utilisent Robolectric et le rendu natif local. Ils ne prouvent ni l’audibilité ni le comportement physique du Galaxy. La recette groupée indique les manipulations à réaliser lors de la prochaine grande bêta. Aucun verdict Google Play Protect, fournisseur Samsung direct ou séance sportive réelle n’est simulé comme une réussite.
