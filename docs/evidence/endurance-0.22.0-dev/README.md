# Preuves course/ruck et restauration du banc — 0.22.0

17 septembre 2026. Le nom de ce dossier conserve « dev » pour la continuité des preuves, mais la validation finale est maintenant complète. L’application est **0.22.0/code 30** ; ce n’est pas l’ancien APK renommé.

## Résultat final

- 592 tests applicatifs : 255 moteur, 66 connecteurs, 271 Android locaux ; zéro échec, erreur ou test ignoré.
- Dix tests EnduranceProgress et quatre invocations UI course/ruck sur API 34/36.
- Cinq tâches Gradle complètes forcées, strictes et sans filtre en 333,55 s.
- Lint zéro erreur/trois avertissements existants ; 22 contrôles APK ; signature essai 2 attendue.
- 14 tests des outils : neuf sécurité + cinq restauration.
- APK : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.
- Sources compilées : `fc42e686e18cbfe78613b03b87e31fd08b5cf25248d2b7018ae6a44010eaac9b`.

Résultats bruts complets : `../current-build/`, XML sous `../`, `../verification.json`, `../apk-security.json`, `../apk-signature.txt` et `../lint-results-preview.xml`.

## Historique conservé

La première compilation ciblée avait six tests métier réussis, puis se trouvait bloquée par la perte des outils temporaires. Le diagnostic « domaines officiels inaccessibles » était trop général : la récupération a réussi avec des délais adaptés. Les six archives officielles sont désormais épinglées et vérifiées dans `restored-toolchain.json`. Guide : `../../RESTAURATION-BANC-0.22.md`.

La première suite complète avait 591 succès sur 592 : un test de remise à zéro cliquait sur une notification recouvrant le bouton. `first-full-build/reset-snackbar-diagnostic.xml` montre le bouton entre y=342–390 et la notification entre y=318–390. Le test attend maintenant son expiration normale, puis conserve les assertions de formulaire fermé et de champ vide. Le passage ciblé et la suite complète réussissent.

## Fichiers spécifiques

- `restored-toolchain.json` : versions, URL éditeur et empreintes vérifiées.
- `tool-tests.txt` : quatorze tests d’outils réussis.
- `unchanged-encryption-sources.json` : huit fichiers identiques au checkpoint natif 0.21.
- `apk-encryption-checks.json` : quatre bibliothèques fournisseur identiques, licence, absence du code de test, alignements ELF/ZIP 16 Kio du nouvel APK.
- `first-full-build/` : échec initial et diagnostic, conservés comme tels.

La suite native 0.21 (11/11 séparés + 11/11 groupés) n’a pas été réexécutée en 0.22. La recette Galaxy, Play Protect et la V1 complète restent ouverts : `release_go=false`.
