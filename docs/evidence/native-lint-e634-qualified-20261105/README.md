# Compilation AndroidTest / Lint e634 — deux originaux séparés

Source `e6343a768fe5929f7a01b36ebab5352fb3c80241`, arbre `9b67d6f2950d9b821ec6db8c957f99658b1238e7`.

| Tentative | Clôture OS brute | Verdict et portée |
|---|---|---|
| attempt-1-infra | 2026-11-05T11:16:42.332908+00:00 · OS1 | Gradle ne démarre aucune tâche : FileLockContentionHandler / usable wildcard IP sous sandbox réseau isolée. GateFalse conservé ; ni compilation AndroidTest ni Lint exécuté. |
| attempt-2-network | 2026-11-05T11:25:49.615441+00:00 · OS0 | Reprise Root avec permission réseau supplémentaire : compilation AndroidTest et Lint réellement EXECUTED, 0 erreur / 98 Warning / 8 Hint, gateTrue. Source, SDK, helpers identiques ; observer clos/frais et rapport Lint frais selon les contrôles reçus. |

Même run.py et init Gradle byte-exacts, mêmes tâches ; changement d'autorisation d'exécution documenté dans INFRA-RETRY-REASON et reçu B. La première tentative reste rouge d'infrastructure, non convertie en succès ni additionnée à la seconde. Les deux reçus B originaux sont inclus ; la contre-réception réelle F est distincte et reste à joindre par Root.

**Tests unitaires NON SÉLECTIONNÉS**, aucun ancien JUnit réutilisé. Compilation ne vaut ni callback APP, ni rendu GL, ni preuve physique S21, APK/signature, visa esthétique ou qualification globale. Aucun nouveau lancement réalisé pour cet archivage.

Archive de fichiers réguliers triés : OS/SUMMARY, snapshots source/SDK/helpers, observateurs, logs, LintXML et reçus B, tous membres relus/hashés. Aucun cache pyc ni dossier de build embarqué ; les chemins d'origine du manifeste sont de la provenance, pas des destinations Git. Originaux inchangés et dossiers des deux tentatives séparés.
