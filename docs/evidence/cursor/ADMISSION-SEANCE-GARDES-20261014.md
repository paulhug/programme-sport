# Admission — gardes de « Changer ma séance »

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Samsung avant : `2aab24c8d97e6ef6d046e3bfff6079130a221dd9`.
Lot repris : PR #81, `35f1b0631d8ebaf241fae46583ecd0dd29a7258c`, checkpoint `5c76b8f791a6fb055a5fb9a564b4521cd65b6ea4`.
Correctif d'admission : `80096dfa918e144b416278805e8de06a800a23ed` sur `cursor/session-recheck-clock-bf5f`.
Le moteur Sport Lab 44 n'est pas modifié.

## Contrôle avant admission

Les neuf fichiers de la PR #81 ont été relus sur cette base.

- L'aperçu et la séance acceptée partagent les mêmes étapes. Le test `theVisiblePreviewMatchesTheAcceptedPlan` compare, pour une force au poids du corps, une force avec 80 kg machine et une course, l'identité des étapes du plan accepté avec les lignes affichées : exercice, bloc, séries, répétitions, durée, repos, charge, tempo, RIR et allure.
- Une réponse ancienne ne remplace pas la demande courante. Fermer la feuille annule le calcul. Changer la durée pendant la préparation retire l'aperçu.
- Deux départs concurrents n'appellent l'écriture qu'une fois. Une proposition déjà consommée est refusée. Le dépôt refuse une seconde séance ouverte avant d'ajouter une décision : le journal d'essai reste à une séance, une décision, le même objectif.
- Douleur, matériel retiré, repère ouvert, séance ouverte et réglage « sans matériel » refusent avant l'écriture.
- Une exception d'écriture libère la réclamation et n'appelle pas la validation. Un nouvel essai peut alors écrire une fois.
- Écran 320 dp, police 1,5 : la durée, l'aperçu et « Commencer » restent atteignables par défilement (`SessionChangeCompactSheetTest`).

## Horloge de revérification

Défaut démontré. `startRefusal` rejouait le moteur à `request.at`, l'heure de la consultation. Une douleur d'épaule active à cette heure et échue à l'instant du départ laissait le plan inchangé : le départ était accepté alors que le moteur, à l'heure du départ, ne produit plus la même séance.

Correctif borné : la relecture utilise `session.started`, l'instant de l'acceptation, et la même demande (discipline, durée, sans matériel, exclusions). Les règles de prescription ne changent pas. Un départ une minute plus tard, sans fait nouveau, reste accepté. Une douleur échue entre les deux instants refuse le départ et n'écrit rien.

## Tests exécutés sur l'état admis

Java Gradle 21, toolchain Java 17, `--offline --no-daemon`.

- `SessionChangeGuardTest` : 15 tests, 0 échec, 0,254 s, `2026-10-14T18:28:48.506Z`.
- `SessionChangeCompactSheetTest` : 1 test, 0 échec, 6,179 s, `2026-10-14T18:28:42.323Z`. Robolectric, pas un Galaxy.
- `SessionChangeGuardSheetTest` 7, `SessionChangeSheetTest` 2, `SessionChangeTest` 5, `OnDemandJournalStartTest` 1 : 0 échec, `2026-10-14T18:29:16Z` à `18:29:25Z`. Room mémoire, pas SQLCipher.
- Moteur, exécuté le même jour après `cleanTest` sur un arbre qui ne modifie pas le moteur : SessionOnDemandTest 39, Qualification 3, Volume 4, Bridge 3, 0 échec, `2026-10-14T17:30:39Z`. Le second appel Gradle est resté à jour parce que ces sources n'ont pas changé.
- `TodayInteractionTest` : 7, 0 échec, `2026-10-14T17:30:38.382Z`.

Pas d'instrumentation. `adb` est absent. Pas de Galaxy. Pas d'APK.

## Retour arrière

Le point précédent de Samsung est `2aab24c8d97e6ef6d046e3bfff6079130a221dd9`. Le code qualifié, avant cette note, est `80096dfa918e144b416278805e8de06a800a23ed`.
