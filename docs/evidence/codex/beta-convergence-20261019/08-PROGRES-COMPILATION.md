# P0 — borne de Progrès

Mission : réparer uniquement la référence `from` absente, avant réception de nouveaux ports.
Base vérifiée : 95e88ee48193cf71ced0470ea4f1b4465d6a5475.
Diagnostic reçu : 24f471a683729f266200845ad124c74df8d835f1.

Changement : restauration du début de jour civil affiché comme instant pour `exerciseLines`. Aucun changement du filtre des activités, des données persistées ou des moteurs. Manifest de provenance actualisé explicitement.

Contrôles exécutés : `git diff --check`, analyse PSI de ProgressUniverse.kt, `python3 tools/beta-convergence/verify-assembly.py` (résultats dans la sortie de livraison).
Compilation Gradle non exécutée pour ce SHA : le banc local échoue avant les tâches sur FileLockContentionHandler / wildcard IP ; voir GRADLE-OFFLINE.txt. Aucun résultat du diagnostic Oki n’est attribué à ce commit.

Suite : contre-épreuves des bornes civiles, puis qualification indépendante Oki du SHA publié dans la PR #112. Pas de fusion, APK, signature ou changement de sécurité.
