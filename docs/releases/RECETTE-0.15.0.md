# Recette 0.15.0

**429 tests automatisés réussis** : 179 moteur, 56 connecteurs et 194 Android locaux, sans échec ni test ignoré. Les neuf scénarios de l’éditeur et les six scénarios de conservation/restauration passent sur les API 34, 35 et 36. Les huit migrations de schémas publiés 3 à 10 vers 11 passent sur l’API 36. Le nouvel écran du tempo a été relu.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances. Android Lint : 0 erreur ; 1 recommandation(s) de style UseKtx, déjà documentée(s). Le conditionnement contrôle l’empreinte des sources, la signature, le manifeste et les résultats des tests ; le rapport complet est dans `docs/evidence/verification.json`.

| Suite | Scénarios utiles |
| --- | --- |
| LiveSuggestionsTest | Dose restante, déterminisme, protocole identifié, volume déjà ajouté, référence du même mouvement, charge indisponible, dernier résultat incomplet, reprise et bloc, douleur, allure, trace proposée/acceptée, entrées tempo |
| LiveEditJourneyTest, API 34/35/36 | Proposition préremplie, modification d’une répétition, aide du tempo, aperçu sans écriture, application et conservation de la proposition originale ; remplacement, annulation et ordre existants |
| LiveEditIntegrationTest, API 34/35/36 | Proposition et valeur acceptée distinctes après export/effacement/restauration ; conservation du repos et des résultats ; aperçu périmé refusé |
| UpgradeTest, API 36 | Migrations des schémas publiés 3 à 10 vers 11 ; journal brut et checkpoint santé conservés |

La recette physique doit contrôler lisibilité des champs, clavier numérique, retour depuis les aides, proposition sur les données personnelles, reprise après arrêt forcé et sauvegarde du journal. Les tests Android locaux utilisent Robolectric ; aucun fournisseur Health Connect réel ni Galaxy n’est relié ici.
