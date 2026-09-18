# Recette 0.14.0

**415 tests automatisés réussis** : 169 moteur, 56 connecteurs et 190 Android locaux, sans échec ni test ignoré. Les six scénarios d’interface d’adaptation et les six scénarios d’intégration passent sur les API 34, 35 et 36. Migrations, export/restauration, annulation et reprise vérifiés. Les captures de l’aperçu et du guidage ont été relues.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances. Android Lint : 0 erreur ; 1 recommandation de style UseKtx déjà documentée, sans rapport avec une exposition de sécurité. Le conditionnement exige ensuite les contrôles du binaire, de sa signature et des sources ; les résultats complets accompagnent les sources dans `docs/evidence/verification.json`. Voir également `SECURITE-0.14.0.md`.

## Scénarios couverts

| Suite | Vérification |
| --- | --- |
| LiveSessionEditingTest | Remplacement après une série, repos et pause, sérialisation, idempotence, annulation, conservation des cibles/réalisé, absence de crédit ajouté sans réalisé, limites d’ordre et prérequis, matériel/restrictions/allures, rejeu des données falsifiées |
| LiveEditIntegrationTest — API 34/35/36 | Versions brutes conservées, export/restauration, annulation après restauration, garde transactionnelle et absence d’écriture sur aperçu périmé |
| LiveEditJourneyTest — API 34/35/36 | Choix du mouvement et de la dose, aperçu sans écriture, application et annulation, changement d’ordre, conservation d’une saisie après fermeture sans application |
| UpgradeTest | Chaîne des schémas publiés 3 à 9 vers 10 ; conservation des données JSON et du checkpoint opaque de version 9 |
| Suites précédentes | Moteur, progression, Health/Samsung/doublons, sauvegardes, cartes, GPX, timers, lexique et navigation |
| Sécurité de livraison | Sources correspondant à la construction, dépendances vérifiées strictement, avis complets et récents, manifeste et signature du binaire, garde des archives |

## À vérifier physiquement

Sur Galaxy : adaptation avec clavier ouvert, grande police, thème sombre, fermeture et réouverture, repos/minuteur pendant verrouillage, sauvegarde et restauration. Aucun appareil ou fournisseur Health Connect réel n’est relié à l’environnement ; aucune certification Google ou absence absolue de vulnérabilité n’est revendiquée.
