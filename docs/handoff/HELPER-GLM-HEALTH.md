# HELPER-GLM-HEALTH — correction produit des rouges Santé (mission GLM)

- Branche : `helper/glm-health`, base `origin/claude/sharp-knuth-ox64hf@384978f84` (« docs(handoff): prompt GLM rouges Santé »).
- Mission : corriger le **code produit** (jamais les tests) pour P2, P4, P5, P6. P1 et P9 sont traités par Claude, hors périmètre ici.
- Diagnostic source : [HELPER-HEALTH](HELPER-HEALTH.md).
- Interdits respectés : aucun stockage chiffré, schéma, sauvegarde, permission, signature ; fichiers épinglés `tools/v2/quality` (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) non modifiés ; jeux SYNTHETIC uniquement.
- Environnement local (Windows) : même commande que la consigne, avec en plus `-Dorg.gradle.java.home` (JBR Android Studio) et `TMP/TEMP=C:\rt`, requis par Robolectric sous Windows.

## État des cas

| Cas | Classe | État | Notes |
| --- | --- | --- | --- |
| P5 | HealthHistoryCatchUpJourneyTest | à vérifier | le propriétaire a posé `MANUAL_IMPORT_REQUIRES_CONFIRMATION=false` : revérifier d'abord, peut-être déjà vert |
| P2 | HealthBackfillV2PersistenceTest | à vérifier | un seul test ciblé : `aConfirmedPartialImportStillDoesNotClaimItsWholePeriod` |
| P4 | HealthFactsReadingTest | à vérifier | 3 échecs attendus (lecture « limitée ») |
| P6 | HealthMeasuresCaptureTest | à vérifier | 3 tests, étape `health-line-steps` |

## Journal

- Création de la branche et de ce document ; état des lieux en cours (une classe à la fois).
