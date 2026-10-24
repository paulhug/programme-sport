# Réception consolidée du préflight Preview après le run 94

Base distante vérifiée : `4824acb4ff72e6f56604320312555ee4b61ba671`. Source Experience approuvée inchangée : `733c0eb507aff00b165edb1a2a7e0db15001f4df` et visa réel Claude ce2dadaa. Aucun code Kotlin, SDK, clé, secret, permission ou contenu modifié. Les 1 678 fichiers Kotlin présents correspondent aux blobs distants. Aucun nouveau banc ni test ajouté.

## Corrections techniques

- Imports : modules lus dans settings.gradle.kts ; source sets et racines Kotlin supplémentaires lus dans app-ui/build.gradle.kts ; helpers test/androidTest séparés de main ; imports implicites Kotlin ; membres Java identifiés par l'import exact de leur classe, y compris les alias. Modifier.padding, rememberSaveable, extensions Compose et mauvais paquet restent contrôlés. Les 13 diagnostics du run 94 disparaissent.
- Exhaustivité : une ligne contenant plusieurs étiquettes séparées par des virgules appartient bien à la même branche when. SessionOnDemand.kt était déjà exhaustif ; aucun Kotlin retouché.
- Provenance : quatre fichiers techniques admis uniquement par chemin/SHA256 exact, inscrits à la fois dans le workflow et le reçu. Suppression de l'ancienne permission non épinglée de check_preview_pipeline.py. Le SHA applicatif revu et le visa restent inchangés.
- Réserve UI maintenue : Health2027.kt:522 annonce une action vide sur la pastille de source déjà sélectionnée. Ce défaut mineur d'accessibilité n'est pas déclaré corrigé ; report après bêta selon le cadrage propriétaire. Le constat reste visible INFO uniquement pour le fichier entier à son empreinte exacte, cette ligne et FilterChip(selected=true). Les autres actions vides restent bloquantes. Aucun changement d'interface ni nouveau visa Claude supposé.

## Contrôles réellement exécutés

Les **18 commandes exactes** de l'étape « Contrôles statiques locaux (app-ui) » du workflow réussissent. Sorties, durées et limites dans [preflight-94.json](preflight-94.json). Régressions existantes des deux analyseurs : 19/19 et 21/21. Contrôles de sécurité de dépôt : 15/15 ; CI : 61/61. La fixture ZIP historique originale manquante a été récupérée par le connecteur puis vérifiée par son SHA Git et SHA256, sans changer les tests ni la dérogation historique. Le contrôle de chaîne CI ne trouve aucune anomalie.

Le script de verrou Claude extrait du workflow a été exécuté avec de vrais objets commit/arbre Git récupérés et vérifiés, sur un brouillon local des mêmes chemins techniques. Les nouveaux octets admis passent ; fichier Kotlin supplémentaire, outil non admis, ancien outil non épinglé, chacun des quatre outils altéré, liste synthétique altérée et reçu forgé sont refusés. Les variantes de la réserve UI (autres octets, autre chemin, selected=false) restent ERROR. Ces manipulations locales ne publient ni fausse revue ni faux résultat Android.

## Limites avant le prochain run

Quatre scénarios historiques V2 restent ignorés dans ce clone faute de leurs anciens commits : 24 exécutés et réussis sur 28, pas 28 verts. L'historique complet n'est pas reconstitué localement ; le scan intégral a réussi sur le run 94, et le scanner reste inchangé. Tous les fichiers du nouveau lot sont scannés directement. Les six tuiles Open Data absentes localement ne servent pas au préflight statique.

Le checkout complet, le SDK officiel (déjà reçu dans le run 94 : 501608 octets, SHA256 f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654), Gradle/Android Lint, les suites obligatoires, la signature historique et les audits de l'APK restent exigés par la chaîne. Aucune compilation, signature ou APK de ce lot revendiquée. Ne pas réutiliser les anciens runs : le prochain workflow_dispatch doit désigner le nouveau HEAD exact. Version 0.48.0/58 et package Preview inchangés.
