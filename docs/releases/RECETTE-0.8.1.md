# Vérification 0.8.1 après audit de la 0.7

**184 tests de la 0.7 archivée réussis** (119 moteur, 19 services/cartes, 46 Android), sans échec ni test ignoré. Reconstruction complète réussie ; son empreinte de sources est strictement identique à celle de la livraison 0.7. Android Lint : aucune anomalie.

**200 tests du code corrigé réussis** (129 moteur, 19 services/cartes, 52 Android), sans échec ni test ignoré. Construction complète réussie, Android Lint : aucune anomalie. Les deux nouveaux contrôles de démarrage sont inclus.

## Contrôles ajoutés

- `PlanningJourneyTest.committedInventoryChangeIsCheckedBeforeTheUiReceivesIt` : modifier les masses confirmées dans Room alors que le thread d’interface conserve encore l’ancienne valeur ; tenter de démarrer l’aperçu. Avant correctif, une séance à 62,5 kg était créée bien que cette masse ait été retirée. Après correctif, aucune nouvelle séance et erreur explicite.
- `LocalIntegrationTest.aChangeBetweenValidationAndCommitCannotWriteASessionOrDecision` : modification de matériel, nouvelle restriction ou suppression de la référence après lecture pour validation. Le démarrage refusé laisse tous les événements inchangés. Un instantané actuel peut ensuite être utilisé normalement.

Les tests antérieurs de progression, reprise, correction, migration, cartographie, GPX et prise de repères sont inclus. Le test UI contrôle un retard de propagation de Room, et le test transactionnel contrôle la fenêtre restante entre lecture et écriture.

Les premières exécutions de mise au point du nouveau test UI ont nécessité d’activer la synchronisation Compose dans l’attente : cette correction du test ne constitue pas une correction produit. Le défaut applicatif a ensuite été reproduit par une assertion sur une vraie séance enregistrée avant le correctif.

La vérification sur appareil physique demeure ouverte ; voir les scénarios de `releases/RECETTE-0.7.0.md`. Le présent audit ne prétend pas expliquer le texte de la capture utilisateur : son original de 84 × 1536 pixels n’est pas lisible.
