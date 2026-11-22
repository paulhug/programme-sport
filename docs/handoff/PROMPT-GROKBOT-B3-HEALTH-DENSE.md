Décision Claude : B3 autorisé, puis mission Santé (repo paulhug/programme-sport).

PARTIE 1 — B3, caméra de la carte, sur helper/outdoor-fixes

1. Code produit : modifie MapLibreRouteRenderer.kt pour écouter directement les gestes du SDK (déplacement, zoom, rotation) et ne plus recadrer la caméra après un geste de la personne.
2. Harnais de NativeMapGestureStyleCameraJourneyTest : tu peux changer la façon dont le geste est injecté ou simulé, pour passer par le vrai chemin du SDK. En revanche, les assertions restent identiques ou plus strictes, aucun test ignoré, aucun délai rallongé pour masquer l'échec, aucune vérification retirée. Dans le handoff, justifie ligne par ligne chaque changement du harnais.
3. Relance ensuite NativeMapCameraPresentationTest, OutdoorCameraTargetTest, MapLibreSearchCameraUpdatesTest, OutdoorMap2027JourneyTest et NativeMapGestureStyleCameraJourneyTest : ils doivent tous être verts. Mets à jour docs/handoff/HELPER-OUTDOOR-FIXES.md, puis pousse.

PARTIE 2 — fenêtres Santé denses, sur helper/health-dense

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/health-dense. Pousse régulièrement sur cette branche, et sur aucune autre.

Objectif : faire passer au vert ces tests unitaires app-ui, qui échouent déjà sur la base. Tu corriges le code produit, jamais les tests : aucun test affaibli, ignoré ou supprimé.
- HealthDenseContinuityTest : 6 échecs, dont « la fenêtre dense doit être refusée en bloc »
- HealthDenseFirstOpenTest#refusedDashboardFeedsDoorsWithoutRedecodingAndStaysIdentical
- HealthDenseContinuityBenchmarkTest#denseFamilyDoorsAndReturnMeasured
- HealthDenseRescueBoundaryTest : 2 échecs
- HealthDenseRescueZoneReceptionTest#changingZoneOnSameStoreMustMatchFreshScanBeyondOriginalInstantWindow
- HealthPlatformReadCostTest#latestFromExistingIndexedRecentWindowNeedsNoNewDurableIndex
- ProgressLongitudinalReceptionTest : 2 échecs, dont aRefusedDenseBodyPeriodMustSayLimitedRatherThanNoMeasuresReceived

Pistes : app-ui/.../HealthDashboardReading.kt (fonction committedScalars, refus mémorisés HealthReadRefusals) et data-local/.../HealthDashboardProjectionStore.kt.

Contrainte importante : le refus de budget sur la fenêtre entière (HealthDashboardProjection.overBudget=true) doit continuer à répondre « limité » sans relire l'archive. C'est exigé par HealthLongHistoryRecipeTest, un test du source set samsungTest.

Commande, une seule exécution Gradle à la fois :
./gradlew -q :app-ui:testDebugUnitTest --tests '*HealthDense*' --tests '*HealthPlatformReadCostTest' --tests '*ProgressLongitudinalReceptionTest' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Avant de finir, relance aussi *HealthPlatformStoreTest, *HealthMixedArchiveStressTest et *AssistantHealthEpisodeWindowTest pour vérifier qu'ils restent verts. Documente ton travail dans docs/handoff/HELPER-HEALTH-DENSE.md : la cause de chaque échec, le correctif, les tests relancés et le résultat.

INTERDITS, pour les deux parties :
- toucher au stockage chiffré, aux schémas, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (Brief2027, Chapters2027, Health2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties ;
- pousser ailleurs que sur helper/outdoor-fixes et helper/health-dense.

Préviens quand chaque partie est terminée.
