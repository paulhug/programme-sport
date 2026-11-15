# HELPER-GLM-HEALTH — correction produit des rouges Santé (mission GLM)

- Branche : `helper/glm-health`, base `origin/claude/sharp-knuth-ox64hf@384978f84` (« docs(handoff): prompt GLM rouges Santé »).
- Mission : corriger le **code produit** (jamais les tests) pour P2, P4, P5, P6. P1 et P9 sont traités par Claude, hors périmètre ici.
- Diagnostic source : [HELPER-HEALTH](HELPER-HEALTH.md).
- Interdits respectés : aucun stockage chiffré, schéma, sauvegarde, permission, signature ; fichiers épinglés `tools/v2/quality` (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) non modifiés ; jeux SYNTHETIC uniquement.
- Environnement local (Windows) : même commande que la consigne, avec en plus `-Dorg.gradle.java.home` (JBR Android Studio) et `TMP/TEMP=C:\rt`, requis par Robolectric sous Windows.

## État des cas

| Cas | Classe | État | Notes |
| --- | --- | --- | --- |
| P5 | HealthHistoryCatchUpJourneyTest | **arrêté (décision produit)** | rouge à la revérification (`IllegalStateException: attempt to re-open an already-closed object`, écriture du ticket `HealthConnectDurableImport.execute` L382 après fermeture de la base de test). Le propriétaire a tranché ce matin même : commit `e20a7d6f3` (2026-11-15 08:52) « abandon de P5 sur décision du propriétaire, l'import manuel Health Connect publie les familles complètes » — `MANUAL_IMPORT_REQUIRES_CONFIRMATION=false`. Le test exige toujours l'arrêt en REVIEW sans écriture ultérieure (run REVIEW non confirmé, familles non publiées, aucune écriture après les assertions) ; il contredit la décision produit et ne peut pas passer sans être réécrit. Pas de modification produit possible ici : arrêt conforme à la consigne. |
| P2 | HealthBackfillV2PersistenceTest | **corrigé** | 11/11 verts. `HealthDataStore.apply` : la confirmation globale d'un run publie aussi une famille partiellement lue (au moins une tâche complète suffit) ; la publication par famille (`confirmFamily`, `selectedFamilies`) exige toujours toutes les tâches complètes. Refus maintenu quand rien n'est publiable et aucun reçu n'existe. Le refus venait de `a2077d5ff` (07/11) ; aucun test n'exigeait ce refus global. |
| P4 | HealthFactsReadingTest | **corrigé** | 6/6 verts. Racine : `HealthEpisodeViews.singleViews` (créé `058e54d4b`, 13/11) refusait la preuve de redondance pour une copie exacte (même id, mêmes observations) d'un événement dont l'identité est `unresolved` — deux nuits jumelles de deux producteurs (comparaison ambiguë, jamais fusionnées) publiées par deux jours civils rendaient toute la fenêtre `ambiguous` → projection `complete=false` → refus dense. Correction : une copie exacte est toujours une redondance prouvée ; une vue PARTIELLE (sous-ensemble strict, id différent) d'un événement non résolu n'est toujours pas collapsée (contrat du test unitaire inchangé, `HealthEpisodeViewsTest` 5/5). |
| P6 | HealthMeasuresCaptureTest | à vérifier | 3 tests, étape `health-line-steps` |

## Journal

- Création de la branche et de ce document ; état des lieux en cours (une classe à la fois).
- P5 revérifié sur la base : rouge (écriture du ticket après fermeture de la base). Décision produit déjà actée par le propriétaire (`e20a7d6f3`, abandon de P5, publication automatique des familles complètes) : cas arrêté sans modification produit, conformément à la consigne.
- P2 corrigé dans `HealthDataStore.apply` (éligibilité de la confirmation globale) : 11/11 verts.
- P4 corrigé dans `HealthEpisodeViews.singleViews` (domain-model) : `HealthFactsReadingTest` 6/6 verts, `HealthEpisodeViewsTest` (domain-model) 5/5 verts. Revalidation des voisins Santé en cours. Revalidation des voisins : `HealthArchiveBackfillOwnershipTest` 10/10, `HealthDenseContinuityTest` 8/8, `HealthDenseContinuityBenchmarkTest` 1/1, `HealthDenseRescueZoneReceptionTest` 1/1, `HealthDenseRescueBoundaryTest` 2/2, `HealthDenseHistory2027Test` 3/3, `HealthDenseFirstOpenTest` 4/4, `HealthDenseConvergenceBenchmarkTest` 1/1 ; `HealthArchiveBackfillTest` 4/5 (l'échec restant est P1, hors périmètre, signature inchangée) ; `HealthPlatformStoreTest` 19/25 (6 échecs préexistants identiques sans le correctif) ; `HealthDashboardBeforeRelay` n'est pas une classe de tests (aucun test trouvé par le filtre). Aucune régression.
