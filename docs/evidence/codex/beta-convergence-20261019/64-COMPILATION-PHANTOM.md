# Checkpoint64 — réception définitive de la tentative2 et correction de l'import

Mission : recevoir le run39399511354 relancé par le propriétaire après correction du plafond GitHub Actions, puis poursuivre PHANTOM. Base distante/local : `bf35ec975c8ef1a3e7b863a77b670d01d3bb1126` ; **SHA réellement compilé par la tentative2 : `e57a2c3f25854bf7b439033d08099f6bce40200e`**.

## Conclusion corrigée

Le premier refus n'est plus de cause inconnue : le propriétaire a transmis l'annotation exacte « The job was not started because recent account payments have failed or your spending limit needs to be increased. » et constaté `Usage blocked` avec plafond nul. Il a augmenté le plafond puis relancé. Cette preuve est attribuée au propriétaire ; le connecteur n'a pas fourni directement l'annotation. La phrase alternative de GitHub ne permet pas de conclure à un échec de paiement en plus du plafond observé.

Tentative2, job118551424605, runner1000000605 : **échec terminal à la compilation des tests**, après exécution effective de Gradle strict. `app-ui:compileDebugKotlin` et `compileDebugJavaWithJavac` passent ; `compileDebugUnitTestKotlin` échoue à `UsabilityControlSheetTest.kt:5:33`, `Unresolved reference 'assertDoesNotExist'`. Le journal se termine par `BUILD FAILED in 9m 32s`, 86 tâches exécutées et absence de rapport de test. Aucun test JVM/Robolectric/ART exécuté ; les sources instrumentées n'ont pas atteint leur étape. Ce n'est plus un échec sans runner et ce n'est pas une qualification verte.

Preuve structurée : `64-RESULTAT-TENTATIVE2.json`. [Tentative2](https://github.com/paulhug/programme-sport/actions/runs/39399511354/attempts/2), [job](https://github.com/paulhug/programme-sport/actions/runs/39399511354/job/118551424605). Les reçus62/63 sont conservés comme historiques de leurs premières tentatives.

## Correctif minimal

Dans `app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlSheetTest.kt`, retrait de **la seule ligne d'import** `androidx.compose.ui.test.assertDoesNotExist`. Les trois appels `SemanticsNodeInteraction.assertDoesNotExist()` restent présents, ainsi que toutes les autres assertions et tous les tests. Aucun code produit, signature Compose, dépendance ou workflow modifié. Provenance du fichier actualisée.

Contrôles locaux exécutés : inspection du diff d'une suppression, vérification des trois appels conservés, `python tools/beta-convergence/verify-assembly.py`, `git diff --check`. Aucun nouveau Gradle local : environnement précédemment bloqué, sans nouvelle installation. Le futur SHA doit être compilé et testé ; le succès partiel du SHAe57a2c3f n'est pas transféré au correctif.

## Reprise

Le push du correctif demande le même ciblé de16 classes sur un **nouveau SHA**, sans relancer le vieux code fautif. Lire d'abord compilation puis résultats nommés ; corriger les défauts démontrés avant un nouveau lot produit. Si le ciblé réussit, consolider les tests nécessaires sur SHA figé, puis les parcours ART existants. Samsung/Galaxy et restauration SAF physique restent distincts.

PHANTOM-01 et la restauration du checkpoint63 demeurent non qualifiés fonctionnellement. Les développements indépendants reprennent après cette réception ; pas de troisième lot produit empilé sans tests. Aucun APK utilisateur, Preview, signature, Release, permission, clé ou fusion.
