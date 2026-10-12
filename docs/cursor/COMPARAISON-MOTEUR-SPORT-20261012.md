# Moteur sportif — une version adoptée

12 octobre 2026. Assemblage `cursor/android-convergence-2027`. Le cycle 10 (PR #37) nomme un seul SHA : `525746d286df6ce9e21462ed87dfc2e57f9972c1`. C'est celui qui est dans l'application. La note précédente, qui demandait d'attendre, est dépassée par ce verdict.

## Ce que l'audit a dit

L-ML-07 `f6b78daf0f7cb355d9cfb83495ef60e00afbcd03` : **PRÊT À INTÉGRER** (cycle 9). Plafond 150 min et grip sans `attempt`. JVM.

L-ML-08 `68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216` : **PRÊT À INTÉGRER**, couvert et dépassé par `525746d`. Frontière à 21 km, base = plus longue sortie démontrée.

L-ML-09 `321195fcea3d24340c053bd007963ee7bc28f8b9` : **PRÊT À INTÉGRER**, couvert par `525746d`. Sept états, `PARTIAL`, `ABANDONED`, `corrected`.

L-ML-10 `525746d286df6ce9e21462ed87dfc2e57f9972c1` : **PRÊT À INTÉGRER**. L'audit le désigne comme le SHA sportif à adopter. 78 tests discriminants JVM sur le moteur de laboratoire. Ce compte n'est pas une validation Android.

`f6b78da` seul aurait posé une frontière à 30 km que L-ML-08 remplace. Il n'est pas copié comme commit. Son comportement utile est celui que `525746d` a conservé, avec la frontière à 21 km.

## Ce qui est dans l'application

`SessionReducer.activity`, `RunningPrograms.easyPlan`, `GripPrograms` appelé depuis `Coach.build`, `ActivityFacts`, les libellés, et le filtre `Snapshot.input`. La séance productive reste `Training2027` et `LocalStore`. `SportLoop` n'est pas appelé. Les écrans du laboratoire ne sont pas repris.

Preuve produit : `docs/cursor/PREUVE-SPORT-CONSOLIDE-20261012.md`. JVM `SportConsolidationTest` 7/7. Robolectric `SportJournalJourneyTest` 6/6 sur SQLite de framework, fichier fermé puis rouvert. SQLCipher et Galaxy restent à part.

## Anomalie intrinsèque, pour Mistral Sport

`easyPlan` ne consulte pas `ActivityState`. Le filtre retient une course de contexte `normal`, RPE 1 à 6, sans charge portée, sans série, sans cible, durée 60 s à 86 400 s, dans les 28 jours. Une activité `ABANDONED` qui a encore cette forme est utilisée si on la passe au moteur. Le test produit `auditedEngineStillCountsAnAbandonedContinuousRunWhenItIsPassedDirectly` fixe ce fait : 80 min abandonnées donnent 80 min.

L'application ne la passe pas : `Snapshot.input` garde `ActivityFacts.isObserved` (`COMPLETED` et `PARTIAL`). Un abandon guidé a les cibles du plan et pas de RPE, donc il est déjà hors filtre. Aucun second moteur n'est écrit pour compenser.

## Réserve sur les compteurs

L-CL-13 (`b688db1`, PR #42) a confirmé un défaut dans le moteur de laboratoire adopté : `SportHistory.volume()` et `weeklyVolumes()` peuvent compter une `PARTIAL` comme une séance terminée, et `JournalScenes.journal()` peut présenter une partielle comme réalisée. Ces trois classes ne sont pas dans l'assemblage. Aucun correctif parallèle n'est écrit dans `ActivityFacts` ni ailleurs. L-ML-11 est le lot dédié. Tant qu'il n'est pas qualifié puis appliqué en différentiel, les statistiques ne sont pas validées pour la bêta. L'intégration de `525746d` reste acquise.

## Outdoor et première utilisation

Le cycle 13 (PR #41) remplace `1adc3c2` par `15d8b15ecab08b74e5a512d438eb3be7996a05d4`. C'est la référence raccordée. Le détail est `docs/cursor/PREUVE-OUTDOOR-PREMIERE-FOIS-20261012.md`. L-CL-11 est branché sur Aujourd'hui, mémoire locale hors journal. L-CL-12 reste **CORRECTION DEMANDÉE** pour l'écran : le Host distingue `TooDense` et `Refused`, et ce diff attend une relecture. L'écran Claude n'est pas importé. L-CL-13 n'est pas intégré.
