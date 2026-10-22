# Checkpoint 43 — compilation du test Santé

SHA diagnostiqué : ec1372e7017019ad23cb7d9e9f64c64d4f6cf380, run 39330003536, deuxième tentative, job 118326859090. La résolution stricte a réussi après le premier incident POM transitoire ; les compilations de production ont passé, puis `:app-ui:compileDebugUnitTestKotlin` a échoué sur `StateRestorationTester` (lignes 57/93) et ses conséquences Compose. Aucun test Kotlin de ce lot n'a été exécuté.

Correction minimale : import explicite `androidx.compose.ui.test.junit4.StateRestorationTester` et import explicite de `createComposeRule`, comme dans les tests existants ; aucune assertion ni attente modifiée. Deux scénarios toujours présents : navigation réelle vers le rattrapage sans import implicite, puis recréation sans résultat fictif. Manifest mis à jour.

Le SHA corrigé est celui du commit portant ce checkpoint, publié sur #112. Le lot Outdoor fc698d1f est conservé, sa compilation n'est pas revendiquée ici. Prochaine action : nouveau ciblé du code compilable, sans attribuer la preuve native b1299d aux nouveaux raccords.
