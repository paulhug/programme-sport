# Raccords

12 octobre 2026. Branche d'assemblage `cursor/android-convergence-2027`. Le report R10–R12 est `49fba88238bc07b25a084788bc42124a36737a1c`. L'empreinte reste `86ca4400`. Les paragraphes plus bas qui décrivent L-GK-10 et L-CL-07 comme non reportés sont la préparation d'avant le cycle 6. L'état après report est la section suivante.

## Ce qui est autorisé, et ce qui est entré dans l'application

| SHA | Verdict | Entrée dans l'application |
| --- | --- | --- |
| L-ML-04 `2e6cba8a` | PRÊT À INTÉGRER, sous conditions | l'empreinte seule : `SportInputDigest.inputsDigest`, retenue par Aujourd'hui, l'accueil Entraînement et le Coach, lue par l'aperçu. Pas `SportDecisions.of`. Pas les écrans. Le tip `de188529` n'hérite pas |
| L-GK-02 `50c70cfc` | PRÊT À INTÉGRER, sous conditions | aucune. `StoreLock` n'est pas une classe du produit. Les verrous du produit utilisent déjà `NOFOLLOW_LINKS`. La localisation instrumentée reste ouverte |
| L-GK-05 `5df238e3` | PRÊT À INTÉGRER, MA-09-4 ouvert | les règles d'admission citent ce SHA. Le corpus reste dans le dépôt éditorial. `DailySelector` et `screen.jsonl` ne sont pas réécrits |

## Report du cycle 6

L-GK-10 `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244` : PRÊT À INTÉGRER. Cinq fichiers repris à `49fba882`. RV-13, RV-15, RV-16 sont dans l'application. La validation esthétique reste à Claude.

L-CL-07 `2dbbe2a0cc58757830758e837d3cfae0749085a5` : PRÊT À INTÉGRER autonome. `ListRow` et `DesignSystemJourneyTest.kt` repris à `49fba882`, fichier par fichier. La branche Claude n'est pas rebasée.

L-CL-05 `f7f97200` : compilation Android isolée en échec dans `MainActivity.kt:532`. Non intégré, non corrigé sur la branche Claude.

Captures du passage 3 : `docs/cursor/revue-outdoor-r10-r12/passage3/`. Revue : `docs/cursor/REVUE-PASSAGE3-R10-R12.md`.

## Livraisons lues, non copiées

| ID | SHA | Pourquoi il reste dehors |
| --- | --- | --- |
| L-ML-05 | `de188529` | PRÊT À INTÉGRER. MA-08 clos. `git diff 2e6cba8 de188529 -- '*.kt'` est vide : rien à recopier. `3d87993` n'est pas couvert |
| L-ML-06 | `1a3c230` | fiche reçue, non auditée. `SportLoop` non appelé. La séance reste `Training2027` et `SessionReducer` |
| L-ML-07 | `f6b78da` | fiche reçue, non auditée. Plafonds de course et grip non copiés |
| L-CL-09 | `102f8289` | fiche reçue, non auditée. Les 59 échecs sont ceux de Claude |
| L-CL-10 | `9bcd1c7e` | Claude valide esthétiquement R10–R12. CL-13 `89524b4d` non copié |
| L-GK-11 | `715d2cc`, code `e13251b` | PRÊT À INTÉGRER sous conditions. `LocationIntake` dépend des types du laboratoire. L'application ne l'appelle pas. La sonde est hors produit. La campagne instrumentée attend un hôte où Android démarre |
| L-GK-12 | `05a4076` | fiche reçue, non auditée. Antiméridien non copié |
| L-GK-13 | `2e4f60e` | fiche reçue, non auditée. Ne pas confirmer un lac, une commune ou le centre de carte tant que l'audit n'a pas nommé ce SHA |

Le détail d'exécution est `docs/cursor/PREUVE-CYCLE5-20261012.md`.

## L-ML-04 — digest, lab `2e6cba8a`

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` sur `mistral/sport-hardening-2027` | audit : DigestCollisionsTest 4/4 et 1 566/0. Cursor : DigestCollisionsTest 4/4, map-v2 15/15, route-export 12/12, route-safety 8/8, avec la fixture du produit |
| Audité | `2e6cba8a`, PRÊT À INTÉGRER sous conditions | SPORT-S-01 et SPORT-S-02 clôturés sur ce SHA. Écrans non vérifiés. Tip `de188529` non couvert |
| Intégré | empreinte seulement | `SportInputDigest.kt` et l'aperçu. Preuve : `docs/cursor/PREUVE-RACCORD-DIGEST-20261012.md`. Le contrat Experience n'est pas remplacé |

La phrase du cycle 5 nomme ce SHA. Fichiers repris en partie :

- Laboratoire : `engine-core/src/main/kotlin/com/programmesport/SportDecisions.kt`, fonction `inputsDigest` seulement, et `DigestCollisionsTest.kt`.
- Produit : `engine-core/src/main/kotlin/com/programmesport/SportInputDigest.kt`. Le contrat `experience-2027/.../engines/SportDecisions.kt` n'est pas remplacé par le fichier du lab.
- L'explicateur produit traite déjà un digest différent comme une décision périmée. L'aperçu lui passe l'empreinte recalculée au même instant.
- `of`, `ofMultisport` et les écrans restent dans le laboratoire.
- Les copies sous `tools/lab-compatibility/candidates/sport/` restent des instantanés antérieurs. Elles ne deviennent pas la source.

La phrase du cycle 5 couvre le digest et le banc JVM/Robolectric. Elle dit que les écrans Compose de ce SHA n'ont pas été vérifiés. Ces écrans restent dans le laboratoire.

Parent utile déjà livré et toujours non audité : L-ML-03 `91d7f064c9f80378f4b948da772625ddb4a13ceb`. Le tip de branche a ensuite été `1dcf7cdc697fcf9cac2d6cd8402e1fa5049a5ffe`, puis `91d7f06`, puis `2e6cba8a`.

## L-GK-08 — verrou, lab `50c70cfc`

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` sur `grok/outdoor-finalisation-2027` | audit : MapStyleTest 4/4, StoreLockSymlinkTest 2/2 |
| Audité | `bb26a071` puis `50c70cfc`, PRÊT À INTÉGRER sous conditions | GEO-S-01, MA4-01, MA4-03 clôturés. Localisation instrumentée ouverte. Tip `19558d5` non couvert |
| Intégré | aucune dans l'application | |

Fichiers du jour d'admission :

- `osm-topology-lab/src/main/kotlin/com/programmesport/place/StoreLock.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/place/StoreLockSymlinkTest.kt`

Le produit n'a pas de `StoreLock` vivant. Une copie de candidat existe sous `tools/lab-compatibility/candidates/place/`. On ne la promeut pas. Le texte de GEO-S-01 reste dans `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` : un `.lock` qui est un lien crée sa cible extérieure ; un remplacement du verrou par un fichier neuf à chaque appel casserait l'exclusion, qui a besoin du même inode.

Ce commit laisse ouverte la campagne de localisation instrumentée de `0a588e9` (0 position). MA4-01 est clôturé sur `50c70cfc`. R13 et R26 ne sont pas commencés.

## L-CL-07 — `ListRow`, app `2dbbe2a0` — réponse à RV-14

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `2dbbe2a0cc58757830758e837d3cfae0749085a5` sur `claude/youthful-faraday-jfif52` | auteur : le test de parcours passe sur le nouveau `ListRow`, banc desktop 59/59. Cursor ne les a pas rejoués |
| Audité | `2dbbe2a0`, PRÊT À INTÉGRER autonome (cycle 6) | les lots L-CL-04, L-CL-05, L-CL-06 et L-CL-08 restent EN ATTENTE DE PREUVES |
| Intégré | `49fba882` | `ListRow` et `DesignSystemJourneyTest.kt` seulement |

État assemblé aujourd'hui : `DesignSystem.kt`, fonction `ListRow`, titre et sous-titre en `maxLines = 2` avec `TextOverflow.Ellipsis`. C'est le défaut RV-14 vu sur les rendus de R10 et R12. `PlaceSearch2027` et `OfflineZones2027` passent leurs faits par ce composant.

Le jour où le verdict de `2dbbe2a0` devient PRÊT À INTÉGRER :

1. Reporter le hunk de `ListRow` dans `app-ui/src/main/kotlin/com/programmesport/adaptive/DesignSystem.kt`. La signature reste. Les appels existants restent.
2. Reporter `DesignSystemJourneyTest.kt`.
3. Laisser `PlaceSearch2027.kt`, `LongRoutes2027.kt`, `OfflineZones2027.kt` et `RoutePlanner.kt` inchangés par ce report.
4. Refaire les captures R10 et R12 : 360 dp × 200 % et 411 dp × 100 %, clair et sombre.

Hors du report : le commit `6c470f24899b91891dee517049514779638b0e21` (« report simulé des lots post-audit sur la base Cursor `1d77615` ») est sur la branche Claude, entre L-CL-06 et L-CL-07. Il ne se cherry-pick pas.

## RV-13, RV-15, RV-16 — chez Grok, revue L-CL-08

Revue `cf031a070d5d091da49ee58b0f315f51781f2ea2`. R10, R11 et R12 ne sont pas validés esthétiquement. Ce n'est ni Validé Android ni Validé Galaxy. Les PNG relus sont `docs/cursor/revue-outdoor-r10-r12/`.

| ID | Où c'est assemblé | Correctif préparé | Qui l'écrit |
| --- | --- | --- | --- |
| RV-13 | `LongRoutes2027.kt` | `ActionPair` | repris de `5720ba9` à `49fba882` |
| RV-14 | `ListRow` | L-CL-07 | repris de `2dbbe2a0` à `49fba882` |
| RV-15 | lecture R10 | espaces insécables dans les guillemets | repris de `5720ba9` à `49fba882` |
| RV-16 | `PlaceSearch2027.kt` | `SportIcons.Routes` | repris de `5720ba9` à `49fba882` |

Les quatre jeux de captures du passage 3 sont dans `docs/cursor/revue-outdoor-r10-r12/passage3/`. Claude les juge. Ce n'est pas une acceptation.

## Kits Claude encore hors admission

Présents dans l'application : kit v1.1 `637c6d5525b2cc230eaf034fb9dd51d9bc5309f0`, via le lot Grok assemblé. Cycle 3 : conforme.

En attente, dans l'ordre de la branche Claude, tous non audités :

| ID | SHA | Ce qu'un raccord futur toucherait |
| --- | --- | --- |
| L-CL-04 | `d254d00158521675c182d8ea2705a6f0b398d608` | kit v1.3, R17, séances enchaînées, D1, D3, D6, D7 |
| L-CL-05 | `f7f972007f3d82f3202de1fb8385cc72b61f54d8` | `Receipt2027`, `OutdoorGuidance`, carte des muscles R22. D3 attend un adaptateur `LiveGuidance` de Grok, non livré |
| L-CL-06 | `1118c20dc7d6c05651e46c9d5a056ba6d3fc0ea0` | `TrainingPrescription.loadShown` : retirer « Poids du corps » là où la charge n'apprend rien. Touche des écrans déjà dans le produit |
| L-CL-08 | `cf031a07` | kit v1.5, règles du passage 2. Document de revue. Le code des écrans assemblés ne change pas pour absorber le kit |

Le tip `9d3c8940d9aa53042019775b7a774b061539c5a9` ne fait qu'ajouter un renvoi dans `HANDOFF.md`. Aucun raccord.

## Ordre le jour d'une qualification

1. Lire la phrase d'audit et le SHA complet. Un descendant n'hérite pas.
2. Appliquer seulement les fichiers nommés ci-dessus pour ce SHA.
3. Rejouer les tests JVM du lot sur la branche d'assemblage, puis `compileDebugAndroidTestKotlin`.
4. Lancer les instrumentés seulement si un émulateur atteint `boot_completed`.
5. Refaire les rendus demandés par la revue, puis les transmettre à Claude.
6. Écrire le même statut dans `docs/cursor/ETAT-ASSEMBLAGE-2027.md` et dans `handoff/REGISTRE-GLOBAL.md`.

Aucune APK. Aucune Release. Aucune fusion vers `main`.
