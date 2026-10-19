# Réception sélective 01 — correctifs planning Oki

Mandat : arbre Android commun indépendant, sans modification des branches sources. Base #107 `8eab4968ee14b1dfc4b4ce64618a8166c06fe003` (inclut #106 `82461af4a587ba1b3bebe72b944c81dd36d7b124`).

Source inspectée : `grok/fix-codex-pr106-82461af4-planning`, HEAD `fab9b455801a71544ed5b6a68a086190e4395177`. Reçu source : `docs/evidence/grok/fix-codex-pr106-82461af4/CHECKPOINT.md` à ce SHA ; il porte encore « en cours », décrit un témoin AVANT 4/4 échecs. Le commentaire de #106 du 19/10 à 00:58 Paris documente séparément le diagnostic `63d91d33` (1+6+4+12 cas réussis). **Ces preuves ne qualifient ni le HEAD correctif ni cette réception.**

Réception exacte de cinq fichiers : `SportPlanningScreen.kt`, `PlanningCivilCorrectionJourneyTest.kt`, `PlanningSheetReachabilityTest.kt`, `PlanningSheetSupport.kt`, `PlanningUndoReceiptJourneyTest.kt`. Aucun autre fichier de la branche Oki copié. Diff relu : états Compose avant retours anticipés, garde d'applicabilité de l'annulation, hôte du formulaire défilant, expansion sémantique et contrôle réel de visibilité. Aucun moteur, modèle, heure ni donnée modifié. Les nouveaux scénarios contrôlent les révisions, reçus, annulations et l'absence d'activité fictive.

Contrôles Codex exécutés : comparaison des cinq contenus aux blobs du SHA source, analyse syntaxique PSI de ces cinq fichiers, `git diff --cached --check`. Aucun test Gradle/JVM/JUnit/Robolectric/instrumenté exécuté pour cette réception. Le contrôle PSI ne résout pas les types Android.

État : code présent, réception technique provisoire ; qualification indépendante du correctif et de l'assemblage encore ouverte. Oki garde sa file en cours ; aucune demande de reprendre ses anciennes campagnes. Prochaine réception : correction des tests tractions, puis Santé #108 et fuseaux #109, par commits distincts.

Commande à exécuter dans l'environnement de qualification, sur le SHA exact de l'assemblage :

```sh
SPORT_TEST_JAVA_HOME=<jdk21> gradle --dependency-verification=strict --no-daemon :app-ui:testDebugUnitTest \
 --tests '*PlanningCivilCorrectionJourneyTest' --tests '*PlanningUndoReceiptJourneyTest' \
 --tests '*PlanningSheetReachabilityTest' --tests '*PlanningSheetReachabilitySmallTest' \
 --tests '*PlanningJourneyTest' --tests '*PlanningDstBoundaryTest'
```

Pas de compilation Android revendiquée. Cache local incomplet et réseau limité : aucun nouvel essai Maven/HTTP403. Aucune APK, signature, Release, CI, dépendance ou fusion.
