# P0 — correction des arguments de compilation

Mandat : reprendre #106 puis #107 sans fusion automatique ; aucun contournement des dépendances ou modification de sécurité.
Base #106 vérifiée : `cd425a95737c34c7a2990cdc692a62f3d9359cc5`. #107 vérifiée : `5a20352b56abe7ac1ed65ef7aabe09d2f194355e`.

Deux corrections : `BenchmarkScreens.kt` (Batteries d'évaluation) et `CoachScreen.kt` (Planning et cours), argument nommé `modifier = Modifier.testTag(...)`. Signature de `WideButton` inchangée. La correction Benchmark existe déjà dans #107 ; elle sera conservée lors du raccord.

Vérification exécutée : `git diff --check`, contrôle des deux appels et de la signature. Pas de compilation revendiquée : cache Gradle antérieurement incomplet, réseau autorisé limité à corretto.aws. La qualification indépendante du nouveau SHA est requise ; les résultats du parent ne sont pas réattribués.

Suite : banc natif PBKDF2, portage sélectif laboratoire #27 `0197fd07f7931dfbc8e5689aa5c4072e7514c7c4`, puis raccord de #107. Aucun changement de CI, SportPlanner à cette étape, APK, clé, version ou permission. SHA exact indiqué dans le commentaire de réception de la PR.
