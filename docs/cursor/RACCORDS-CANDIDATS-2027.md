# Raccords préparés — candidats non admis

12 octobre 2026. Branche d'assemblage `cursor/android-convergence-2027`. Code produit arrêté à `b51a5998db864155b4aab536bdaf74df1363c4d8`.

Ce fichier décrit les branchements à faire le jour où Mistral Audit écrit PRÊT À INTÉGRER sur le SHA nommé. Aucun de ces branchements n'est appliqué. Les écrans déjà assemblés (`PlaceSearch2027`, `LongRoutes2027`, `OfflineZones2027`, `RoutePlanner`, `OutdoorPlanningBinding`, `NativeMap`) restent tels quels.

Registre : `handoff/experience-2027` à `e89d1999eeea895029a90bb6e6d6e7fa621c56e4`. Audit : `409077c7910f905223c0c64a58d31d1742af07ff`, cycle 4.

## L-ML-04 — digest, lab `2e6cba8a`

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` sur `mistral/sport-hardening-2027` | fiche du propriétaire. JVM annoncés par l'auteur : `DigestCollisionsTest` 4/4, suite 1 514/1 514. Cursor ne les a pas rejoués |
| Audité | aucune sur ce SHA. Ancêtre audité `325a32273bbad1860f88338d0b3156eec456730e` : BLOQUÉ | SPORT-S-01 et SPORT-S-02 restent ouverts |
| Intégré | aucune | |

Fichiers en jeu, le jour d'une phrase d'audit qui nomme ce SHA :

- Laboratoire : `engine-core/src/main/kotlin/com/programmesport/SportDecisions.kt` (`inputsDigest`, encodage longueur-préfixe, ligne `g-target:`) et `engine-core/src/test/kotlin/com/programmesport/DigestCollisionsTest.kt`.
- Produit : `experience-2027/src/main/kotlin/com/programmesport/experience/engines/SportDecisions.kt` est le contrat d'explication. Il porte un champ `inputsDigest` nullable. Ce n'est pas la fonction de digest du laboratoire. On ne le remplace pas par le fichier du lab.
- L'explicateur produit (`DecisionExplainer`, `TrajectoryExplainer`) traite déjà un digest différent comme une décision périmée. L'auteur dit que le changement d'empreinte expire les décisions stockées. Ce comportement se conserve.
- Les copies sous `tools/lab-compatibility/candidates/sport/` sont des instantanés antérieurs (`881530f` et autres). Elles ne deviennent pas la source.

Une phrase PRÊT À INTÉGRER sur le digest n'emporte pas les écrans UI du même tip. L'auteur présente `2e6cba8a` comme candidat unique des familles 1 à 13 et de leur UI. L'audit devra dire, SHA nommé, si la phrase couvre le digest seul ou aussi ces écrans. En attendant, le laboratoire reste dans le laboratoire.

Parent utile déjà livré et toujours non audité : L-ML-03 `91d7f064c9f80378f4b948da772625ddb4a13ceb`. Le tip de branche a ensuite été `1dcf7cdc697fcf9cac2d6cd8402e1fa5049a5ffe`, puis `91d7f06`, puis `2e6cba8a`.

## L-GK-08 — verrou, lab `50c70cfc`

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` sur `grok/outdoor-finalisation-2027` | fiche : `StoreLockSymlinkTest` 2/2 JVM, `ArchiveAndLockQualifTest` 3/3 JVM, par Grok. Cursor ne les a pas rejoués |
| Audité | aucune. Cycle 4 vu `31be421d049dd0f527a3abfaf40bff9ddabfff41` : CORRECTIONS DEMANDÉES (MA4-01) | GEO-S-01 reste ouvert |
| Intégré | aucune | |

Fichiers du jour d'admission :

- `osm-topology-lab/src/main/kotlin/com/programmesport/place/StoreLock.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/place/StoreLockSymlinkTest.kt`

Le produit n'a pas de `StoreLock` vivant. Une copie de candidat existe sous `tools/lab-compatibility/candidates/place/`. On ne la promeut pas. Le texte de GEO-S-01 reste dans `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` : un `.lock` qui est un lien crée sa cible extérieure ; un remplacement du verrou par un fichier neuf à chaque appel casserait l'exclusion, qui a besoin du même inode.

Ce commit laisse ouverts : la campagne de localisation instrumentée rouge de `0a588e9` (0 position), MA4-01 sur `bb26a071` (non réaudité), R13 et R26.

## L-CL-07 — `ListRow`, app `2dbbe2a0` — réponse à RV-14

| Niveau | SHA | État |
| --- | --- | --- |
| Livré | `2dbbe2a0cc58757830758e837d3cfae0749085a5` sur `claude/youthful-faraday-jfif52` | auteur : le test de parcours passe sur le nouveau `ListRow`, banc desktop 59/59. Cursor ne les a pas rejoués |
| Audité | aucune | |
| Intégré | aucune | |

État assemblé aujourd'hui : `DesignSystem.kt`, fonction `ListRow`, titre et sous-titre en `maxLines = 2` avec `TextOverflow.Ellipsis`. C'est le défaut RV-14 vu sur les rendus de R10 et R12. `PlaceSearch2027` et `OfflineZones2027` passent leurs faits par ce composant.

Le jour où l'audit nomme `2dbbe2a0` :

1. Reporter le hunk de `ListRow` dans `app-ui/src/main/kotlin/com/programmesport/adaptive/DesignSystem.kt`. La signature reste. Les appels existants restent.
2. Reporter `DesignSystemJourneyTest.kt`.
3. Laisser `PlaceSearch2027.kt`, `LongRoutes2027.kt`, `OfflineZones2027.kt` et `RoutePlanner.kt` inchangés par ce report.
4. Refaire les captures R10 et R12 : 360 dp × 200 % et 411 dp × 100 %, clair et sombre.

Hors du report : le commit `6c470f24899b91891dee517049514779638b0e21` (« report simulé des lots post-audit sur la base Cursor `1d77615` ») est sur la branche Claude, entre L-CL-06 et L-CL-07. Il ne se cherry-pick pas.

## RV-13, RV-15, RV-16 — chez Grok, revue L-CL-08

Revue `cf031a070d5d091da49ee58b0f315f51781f2ea2`. R10, R11 et R12 ne sont pas validés esthétiquement. Ce n'est ni Validé Android ni Validé Galaxy. Les PNG relus sont `docs/cursor/revue-outdoor-r10-r12/`.

| ID | Où c'est assemblé | Correctif préparé | Qui l'écrit |
| --- | --- | --- | --- |
| RV-13 | `LongRoutes2027.kt` : deux `OutlinedButton` « Monter » et « Descendre », hauteur minimale 48 dp. À 360 dp × 200 %, « Descendre » se coupe | remplacer cette paire par `ActionPair` (`LargeText2027.kt`, déjà dans le produit) | Grok, sur sa branche. Cursor reprend le SHA une fois qualifié |
| RV-14 | `ListRow` | L-CL-07 | Claude livré, Cursor après qualification |
| RV-15 | lecture R10, guillemet fermant seul en fin de ligne | espaces insécables dans les guillemets | Grok |
| RV-16 | `PlaceSearch2027.kt` passe `SportIcons.Search` en tête de chaque lieu. `SportIcons.Routes` existe déjà | l'icône de lieu devient `SportIcons.Routes` | Grok |

Après un SHA Grok qualifié qui couvre RV-13, et après le report qualifié de L-CL-07, Cursor refait les quatre jeux de captures (360×200 et 411×100, clair et sombre) pour le passage 3 de Claude. RV-15 et RV-16 suivent le même SHA Grok s'il les contient. Cursor n'anticipe pas ce SHA : il n'existe pas encore.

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
