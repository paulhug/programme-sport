# Réception durable du Full21ea clos — 5 novembre 2026

Source : `21ea99cfdf97c11ba44af0f06c3619d0308dd854`.
Originaux conservés sans modification : `/workspace/qualification-full-v1-current-20261105/evidence`.

Le Full hôte comporte **6 793 cas frais : 6 789 réussis, 4 échecs, 0 ignoré**. Code OS **1**, clôture `2026-11-05T01:52:35.885824+00:00`. Le verdict original `gatePassed=false` demeure inchangé. Les quatre échecs sont trois cas `OutdoorRasterReliabilityTest` et un cas `Health2027JourneyTest`; leurs XML et traces originaux sont archivés. Aucun correctif ultérieur ne transforme ce résultat en succès.

Source, SDK et helpers inchangés selon les reçus originaux. Compilation AndroidTest et Lint réellement `EXECUTED`; Lint : 0 erreur/fatal, 98 avertissements, 8 hints. Cela ne prouve aucune exécution Android native ou physique. Les six opt-ins historiques réussissent et les cinq groupes d’exports sont présents.

L’observateur conserve littéralement `gateComplete=false`, `cause="test-timeout"`, `interruption=null`, `unfinishedTests=[]` et sa note de portée partielle. Le champ `allNineFreshExecuted=false` du résumé est conservé, tout comme les neuf rapports de modules marqués frais et le résultat app-ui `FAILED`. Cette réception ne réinterprète ni la cause de l’observateur ni le gate.

`full21ea-original-evidence.tar.gz` contient 1 294 fichiers originaux : XML JUnit des neuf modules, logs, événements/résultat observateur, manifeste source avant/après/gel, SDK, helpers/runners, code OS, Lint, opt-ins et manifestes d’exports/exclusions. Les entrées utilisent uniquement le préfixe relatif `full21ea-original/`, sans lien symbolique ni répertoire `build` ou traversée `..`. Aucun fichier généré de réception n’est substitué aux originaux.

Les corps d’exports volumineux PNG/SVG restent hors archive, à leurs emplacements d’origine. `export-manifest.json`, archivé à l’octet près, conserve les chemins absolus, tailles et SHA256 : candidate3d 28, illustration-audit 1 649, outdoor-captures 8, empty 34, grid 90. La réception n’a pas recalculé les empreintes de ces corps externes et ne garantit pas leur persistance après nettoyage de `/tmp`; leurs références restent consultables dans l’archive.

L’archive a été relue intégralement : chaque contenu correspond au manifeste de réception; les 1 293 empreintes présentes dans le manifeste d’origine ont aussi été comparées, puis tous les originaux réempreintés. `manifest.json` décrit les fichiers et limites, `SHA256SUMS` épingle archive et manifeste. Vérification : `sha256sum -c SHA256SUMS` depuis ce dossier.

Aucun Gradle, ADB, APK, rejeu, publication CI, visa physique ou visa final n’a été effectué par cette réception. Le reçu physique installé f220 et les correctifs préparés après ce Full restent distincts. Ce dossier est hors dépôt racine; il est prêt à une réception documentaire sélective par l’intégrateur.
