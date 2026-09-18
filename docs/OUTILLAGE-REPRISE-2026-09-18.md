# Reprise du 18 septembre 2026 — lot interne d’outillage

## Référence et audit initial

Référence reconnue : Programme Sport 0.29.0 / code 38, essai 2. La passation du 18 septembre contient 1 911 fichiers dont 280 sources comptées dans l’empreinte de compilation. Le vérificateur de checkpoint a réussi dans ce fil. SHA-256 des sources : `85f0ab9fcbb48c2d4230565b055626902592897754b74297a0bb952ee7d7fb2f`. SHA-256 APK : `263164500d15a17045b5292265576ac7f9479e74f7ea3151ab54e941f9abde66`. Aucun dépôt Git ni commit n’était livré. Le projet local initial de ce nouveau fil ne contenait pas le code ; le checkpoint a été retrouvé dans l’espace disponible puis copié sans modifier l’original.

HANDOFF final, état projet, changelog cumulatif, couverture, architecture/ADR, cahier V1.9.1 et complément Coach lus avant modification. Aucun dossier `/handoff/` distinct ; les documents de support se trouvent sous `docs/handoff-support/`. Les versions anciennes dans les ADR/sections de couverture sont historiques. Aucun écart d’empreinte constaté.

Les dix lots 0.29 restent acquis : sources d’analyse, révisions d’objectifs, besoins multisports, abstention, parseur local confirmé, préférence temporaire, budget de séances entières, gestion des objectifs, explication des changements, analyses hors interface. Les 696 tests archivés ne sont pas assimilés à une exécution dans ce nouveau fil.

## Travail interne 0.29.1 / code 39

Cette version de travail n’est pas une nouvelle bêta utilisateur. La dernière bêta distribuable reconnue reste 0.29.0 / code 38 jusqu’à une nouvelle validation/livraison explicite. Aucun changement de schéma Room, de moteur sportif, de pack de contenu, d’identité ou de clé de signature. L’original 0.29 reste conservé séparément.

| Composant | Base | Candidat examiné |
| --- | --- | --- |
| Kotlin JVM / Serialization / Compose | 2.3.21 | 2.4.20 ensemble |
| KSP | 2.3.12 | conservé |
| Commons Lang, fabrication/Lint | 3.16.0 | 3.20.0 |
| HttpClient, Lint | 4.5.6 | 4.5.14 |
| Bouncy Castle bcpkix/bcprov/bcutil, fabrication/Lint | 1.80.2 | 1.85 ensemble |
| jose4j, fabrication | 0.9.5 | 0.9.7 |
| JDOM, fabrication | 2.0.6 | 2.0.6.1 |

AGP 9.4.0 et Gradle 9.6.0 restent ceux du checkpoint. Les substitutions sont limitées aux configurations de fabrication et Lint. La bibliothèque Kotlin d’exécution peut évoluer par l’alignement du compilateur : le graphe réel est contrôlé séparément. Aucun contrôle d’intégrité n’est supprimé.

Sources primaires consultées : [Kotlin releases](https://kotlinlang.org/docs/releases.html), [compatibilité Gradle/Kotlin](https://kotlinlang.org/docs/gradle-configure-project.html), [KSP releases](https://github.com/google/ksp/releases), [correctif KAPT](https://github.com/JetBrains/kotlin/commit/bf51df665b458fda7c3eaf436c4d88dc119d7ec6). Kotlin 2.4.20 est stable ; la table de support complet s’arrête à AGP 9.3.1 et autorise l’emploi de versions plus récentes avec limites possibles. AGP 9.4.0 est donc conservé sous réserve des tests réels du projet, pas déclaré dans la plage de support complet de cette table.

Nuance de l’audit historique : la [fiche amont Bouncy Castle CVE-2026-5588](https://github.com/bcgit/bc-java/wiki/CVE%E2%80%902026%E2%80%905588) classe explicitement 1.80.2 parmi les versions corrigées par rétroportage. Le signalement historique OSV conservé ne suffit donc pas à affirmer que cette version est exploitable. La mise à niveau cohérente de la famille reste évaluée ; aucune preuve historique n’est effacée.

## Contrôles ajoutés

Une tâche `:toolingInventory` inventorie les composants effectivement résolus dans le classpath des plugins et dans Lint. Elle refuse les dépendances non résolues. Elle ne traite pas toutes les anciennes empreintes de `verification-metadata.xml` comme des composants encore utilisés.

L’audit OSV dispose d’un mode `--tooling-inventory`. Le rapport porte les empreintes de l’inventaire et des requêtes, la date et les réponses. Le contrôle refuse graphe incomplet, pagination non traitée, rapport périmé/futur, changement de graphe, erreur ou avis masqué. Le gate de conditionnement exige ce rapport en plus du rapport runtime et lie l’inventaire au build terminé. `:prepareDependencyLocks` est une tâche de maintenance explicite, autorisée uniquement avec `--write-locks` : elle résout aussi les configurations déjà verrouillées qui ne sont pas atteintes par les tests Debug/Preview, afin de ne pas conserver des verrous incohérents pour Release ou les tests instrumentés. Elle est exclue du gate final. Les premières tentatives de maintenance, conservées dans les preuves, ont révélé une configuration Android historique vide non enregistrée et l’ancienne configuration interne Kotlin `kotlinInternalAbiValidation`, non enregistrée par le plugin actuel. Leurs entrées historiques sont conservées, sans les confondre avec le graphe résolu. Toute autre configuration disparue contenant des dépendances bloque la tâche. La tâche résout les graphes sans sélectionner artificiellement les variantes de fichiers Android ; les fichiers effectivement construits restent contrôlés par le build strict. Procédure Gradle : [verrouillage des dépendances](https://docs.gradle.org/current/userguide/dependency_locking.html).

Contrôle OSV préliminaire des huit coordonnées candidates effectué dans ce fil : huit réponses sans avis. Ce contrôle limité ne remplace pas celui du graphe résolu. Réponse conservée sous `docs/evidence/reprise-2026-09-18/candidate-advisories.json`.

Six tests adversariaux ajoutés ; les vingt tests Python (anciens et nouveaux) ont été exécutés avec succès lors de la reprise. La validation Android finale est à distinguer du premier passage de résolution des nouvelles versions, où l’écriture intentionnelle des verrous/empreintes est permise. Ce passage préparatoire ne vaut jamais gate final ; le gate final exige mode strict, aucun filtre, aucune réécriture de verrous/empreintes et aucun cache de build.

Petit correctif UI : le libellé devient « Actifs d’abord, puis priorité », conforme au tri existant. Le tri et les objectifs restent inchangés.

## Restes fonctionnels conservés

Périodisation complète, fatigue anatomique/asymétries, pagination complète des historiques, pack distant signé, Samsung direct et Strava restent ouverts. Les essais Galaxy/Health Connect/Doze/arrêt forcé/SQLCipher natif/Play Protect ne sont pas remplacés par les tests locaux. Les constantes sportives ne sont pas réinterprétées. Google/Samsung Calendar reste reporté.

## Résultat final du lot

Validation finale exécutée le 18 septembre 2026 en 451.52 s, avec vérification stricte, `--no-build-cache --rerun-tasks`, sans filtre ni réécriture : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Assemblage Preview et Lint réussis ; zéro erreur Lint et les trois avertissements historiques (EmptySuperCall, UseKtx × 2). Les vingt tests Python et les 22 contrôles APK ont réussi lors du conditionnement final.

Audits OSV actualisés : **124 coordonnées runtime et 134 coordonnées d’outillage**, aucun avis retourné à la date du contrôle. Ce résultat n’est pas une garantie d’absence de vulnérabilité inconnue. Inventaire lié par SHA-256 au build final. Les 844 entrées d’empreintes préexistantes sont inchangées ; les 105 nouveaux artefacts ont été comparés aux octets du cache et aux empreintes publiées par les dépôts éditeurs. Aucune exception globale de confiance.

Les huit bibliothèques natives sont identiques octet pour octet à la 0.29.0 ; leurs segments ELF et l’alignement ZIP 16 Ko du nouvel APK ont été contrôlés. Aucun essai natif sur appareil n’a été rejoué. Identité essai 2 et certificat attendu conservés ; le conditionnement a vérifié la signature, le manifeste et le binaire exact.

- Sources compilées SHA-256 : `5ce9798ad7431e122bdb6b812ffe44e93fa6564dda1ced52909822379bbc2b93`.
- APK interne SHA-256 : `b63540f42dab7bbbd2cc9ff5d5d32f0a6f29820e9aaa34ca95fcd97df9cceef5`.
- APK interne : 39816778 octets, 0.29.1 / code 39.

Preuves : `docs/evidence/current-build/`, `tooling-advisories/`, `dependency-advisories/`, `reprise-2026-09-18/` et `verification.json`. Les tentatives préparatoires sont distinctes du gate final. Les preuves finales 0.29.0 de référence sont archivées dans `reprise-2026-09-18/reference-0.29/`.
