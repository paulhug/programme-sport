# HANDOFF — checkpoint interne 0.29.1, 18 septembre 2026

## Point de reprise reconnu

**État actuel : 0.29.1 / code 39, checkpoint interne vérifié. Dernière bêta reconnue : 0.29.0 / code 38, essai 2.** Aucun dépôt Git ni commit n’a été livré ; les références sont les checkpoints et leurs empreintes. Ne pas demander une recette de cette maintenance isolée.

Avant toute suite, lire ce fichier, `docs/BILAN.md`, `docs/OUTILLAGE-REPRISE-2026-09-18.md`, `CHANGELOG.md`, `docs/COUVERTURE.md`, puis les références dans `docs/specification/`. La passation originale complète est conservée dans `docs/releases/HANDOFF-0.29.0.md` ; ses décisions fonctionnelles et contraintes restent applicables. Son instruction d’arrêt concernait l’ancien fil clôturé, pas la reprise autorisée ici. Les historiques de versions ne remplacent pas cet état courant.

## Référence 0.29 préservée

Intégrité vérifiée avant tout code : 1 911 fichiers dont 280 sources compilées, empreinte `85f0ab9fcbb48c2d4230565b055626902592897754b74297a0bb952ee7d7fb2f`. Dernier APK bêta : `Programme-Sport-0.29.0-essai2.apk`, SHA-256 `263164500d15a17045b5292265576ac7f9479e74f7ea3151ab54e941f9abde66`. Aucun écart entre sources et passation ; aucun fichier original modifié. Les anciennes références 0.28 dans le README étaient historiques et son en-tête courant est clarifié. Aucun dossier `/handoff/` distinct ; les supports initiaux sont dans `docs/handoff-support/`.

Les dix lots 0.29 restent terminés : séparation des sources d’analyse, révisions d’objectifs, besoins et contributions multisports, raisons d’abstention, parseur local avec confirmation atomique, préférence limitée à 24 h, budget de séances entières, recherche/statuts/tri, explication des changements et calculs hors interface avec rejet des résultats obsolètes. Ne pas les refaire.

## Lot repris et terminé

Priorité 1 de la passation : remédiation de l’outillage. Versions, nuances des avis amont et portée des audits dans `docs/OUTILLAGE-REPRISE-2026-09-18.md`. Nouveau gate d’inventaire OSV, verrous préparés séparément, strict conservé. Libellé de tri corrigé sans modifier l’ordre actif puis priorité. Aucune refonte ni décision fonctionnelle rouverte.

Validation finale exécutée le 18 septembre 2026 en 451.52 s, avec vérification stricte, `--no-build-cache --rerun-tasks`, sans filtre ni réécriture : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Assemblage Preview et Lint réussis ; zéro erreur Lint et les trois avertissements historiques (EmptySuperCall, UseKtx × 2). Les vingt tests Python et les 22 contrôles APK ont réussi lors du conditionnement final.

Audits OSV actualisés : **124 coordonnées runtime et 134 coordonnées d’outillage**, aucun avis retourné à la date du contrôle. Ce résultat n’est pas une garantie d’absence de vulnérabilité inconnue. Inventaire lié par SHA-256 au build final. Les 844 entrées d’empreintes préexistantes sont inchangées ; les 105 nouveaux artefacts ont été comparés aux octets du cache et aux empreintes publiées par les dépôts éditeurs. Aucune exception globale de confiance.

Les huit bibliothèques natives sont identiques octet pour octet à la 0.29.0 ; leurs segments ELF et l’alignement ZIP 16 Ko du nouvel APK ont été contrôlés. Aucun essai natif sur appareil n’a été rejoué. Identité essai 2 et certificat attendu conservés ; le conditionnement a vérifié la signature, le manifeste et le binaire exact.

- Sources compilées SHA-256 : `5ce9798ad7431e122bdb6b812ffe44e93fa6564dda1ced52909822379bbc2b93`.
- APK interne SHA-256 : `b63540f42dab7bbbd2cc9ff5d5d32f0a6f29820e9aaa34ca95fcd97df9cceef5`.
- APK interne : 39816778 octets, 0.29.1 / code 39.

Preuves : `docs/evidence/current-build/`, `tooling-advisories/`, `dependency-advisories/`, `reprise-2026-09-18/` et `verification.json`. Les tentatives préparatoires sont distinctes du gate final. Les preuves finales 0.29.0 de référence sont archivées dans `reprise-2026-09-18/reference-0.29/`.

## Identité et données

Application `com.programmesport.adaptive.preview`, certificat SHA-256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Moteur sportif 0.29.0, Room 16, pack 1.6.0. Journal et sauvegardes inchangés. Ne jamais désinstaller, réinitialiser ni introduire de migration destructive. La clé privée d’essai doit rester hors projet et hors archives ; sa référence de récupération est dans la passation originale.

## Prochain lot exact

**Reprendre la priorité 2 : couverture normative et périodisation**, en confrontant les paragraphes du cahier V1.9.1 et du complément Coach aux fonctions existantes. Construire la suite conditionnelle jusqu’aux échéances sans semaine fixe, dette ou données inventées. Ne pas déclarer la périodisation complète déjà livrée. Conserver prescriptions complètes, journal traçable et moteur déterministe local.

Priorités suivantes inchangées : fatigue anatomique/asymétries ; intégrations réellement accessibles et pack distant signé ; accessibilité et mémoire/gros historiques. Google/Samsung Calendar reste reporté. Aucune promesse Samsung direct ou Strava sans accès et intégration réelle. Les bêtas futures restent regroupées et substantielles ; les retours téléphone pourront être incorporés plus tard.

## Bugs, simulations et essais ouverts

Le défaut de libellé identifié est corrigé. Les sept anciennes coordonnées d’outillage ne sont plus celles résolues par la fabrication/Lint ; les audits historiques restent archivés. Aucun autre crash confirmé nouveau n’a été découvert dans ce lot.

Restent ouverts : grammaire locale restreinte ; durée estimée hors transitions ; affichage limité à 100 révisions d’objectif et 20 contributions ; pagination exhaustive/mémoire ; périodisation ; fatigue anatomique/asymétries ; Samsung direct, Strava, pack distant signé. Les tests Robolectric en mémoire et les fixtures de fournisseurs ne constituent pas des validations réelles. Aucun nouveau test Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif ou Play Protect. Les 11 tests natifs 0.21 et retours téléphone anciens sont historiques. `release_go=false`, V1 non déclarée complète.

## Reproduire la validation

Restaurer le banc épinglé avec `tools/restore_android_toolchain.py` ; adapter les variables `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN`, `SPORT_BUILD_DIR` et `SPORT_PREVIEW_KEYSTORE` décrites dans la passation originale. Ne pas dépendre des anciens chemins `/tmp`.

```bash
python3 tools/build_isolated.py :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview :toolingInventory --no-build-cache --rerun-tasks
python3 tools/audit_dependencies.py --output docs/evidence/dependency-advisories
python3 tools/audit_dependencies.py --tooling-inventory docs/evidence/current-build/tooling-coordinates.tsv --output docs/evidence/tooling-advisories
SPORT_INTERNAL_CHECKPOINT=1 python3 tools/package_delivery.py
```

La préparation explicite de nouveaux verrous utilise `:prepareDependencyLocks :toolingInventory --write-locks --write-verification-metadata sha256` et exige revue des empreintes avant le gate final. Elle ne remplace jamais le build strict. Les entrées historiques non enregistrées, vides ou correspondant à `kotlinInternalAbiValidation`, sont conservées ; toute autre disparition avec dépendances bloque la maintenance. Aucun avis ni verrou ne doit être masqué pour faire réussir un contrôle.
