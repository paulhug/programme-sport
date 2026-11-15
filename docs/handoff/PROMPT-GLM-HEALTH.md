Mission GLM (repo paulhug/programme-sport) — rouges Santé restants.

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/glm-health. PUBLIE TON AVANCEMENT RÉGULIÈREMENT : un commit et un push au moins toutes les 30 minutes, même partiel, avec la mise à jour de docs/handoff/HELPER-GLM-HEALTH.md (état de chaque cas : en cours, corrigé ou arrêté, avec la raison). Claude surveille cette branche et fusionne au fil de l'eau. Pousse sur helper/glm-health et sur aucune autre branche.

Tu corriges le code produit, jamais les tests : aucun test affaibli, ignoré, ralenti ou supprimé. Commence par lancer chaque classe seule sur la base et note l'état exact. Le diagnostic détaillé de chaque cas est dans docs/handoff/HELPER-HEALTH.md (sections P2, P4, P5 et P6).

Cas :
- P2 — HealthBackfillV2PersistenceTest.aConfirmedPartialImportStillDoesNotClaimItsWholePeriod
- P4 — HealthFactsReadingTest
- P5 — HealthHistoryCatchUpJourneyTest.manualPreparationNeverReplaysTheOldAutomaticChoiceOrActiveTicket. Note : le propriétaire a abandonné la confirmation manuelle de l'import Health Connect (MANUAL_IMPORT_REQUIRES_CONFIRMATION=false). Revérifie d'abord ce cas, il est peut-être déjà vert.
- P6 — HealthMeasuresCaptureTest (3 tests, étape health-line-steps)

Ne traite pas P1 ni P9 : Claude s'en occupe.

Commande, une seule exécution Gradle à la fois :
./gradlew -q :app-ui:testDebugUnitTest --tests '*NomDeLaClasse' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Avant de marquer un cas corrigé, relance les classes Santé voisines du fichier produit modifié : HealthPlatformStoreTest, HealthDense*, HealthArchive*, HealthDashboard*. Si un cas exige de modifier un test ou de prendre une décision produit, arrête-toi sur ce cas, explique-le dans le document et passe au suivant.

INTERDITS :
- toucher au stockage chiffré, aux schémas (tables, migrations, SCHEMA_VERSION), aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties (uniquement des jeux SYNTHETIC).
