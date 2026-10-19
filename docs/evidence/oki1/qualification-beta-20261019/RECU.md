# Reçu Oki1 — qualification bêta #112

Agent de qualification indépendant. Aucune modification poussée sur `codex/beta-convergence-20261019` ni sur `grok/qualif-*`.

## 1. SHA qualifié

SHA retenu : `086d0ff3a1b985d163b5d8933026fe02c23f0d05`

Message : « Raccorder la trace mesurée de la PR 118 et publier la réception consolidée » (2026-10-19 14:14:08 +0200).

Vérification du HEAD distant `origin/codex/beta-convergence-20261019` : encore ce SHA à **2026-10-19T14:31:17+02:00**. Il l’était déjà au fetch précédant la compilation de ce SHA (14:17:14 +0200) et à la fin de ses tests (14:19:36 +0200).

Le HEAD a bougé pendant la session. Les campagnes ci-dessous sont attachées au SHA réellement exécuté.

| Moment (Paris) | SHA distant observé | Ce qui a été exécuté sur l’arbre local |
| --- | --- | --- |
| Début de reprise, 14:06 | `9071f2d469e4098ae42613a4323a40af0494759a` | Compilation puis JVM et Robolectric de ce SHA |
| Avant cette reprise | `83cacc950ac1bca70cb5475aac946ebc93d36772` | Compilation et chemins planning / objectifs. À la fin de cette campagne le distant était déjà `fc12fb1f` ; les tests ont tourné sur l’arbre local `83cacc95` |
| 14:17–14:19 | `086d0ff3a1b985d163b5d8933026fe02c23f0d05` | Compilation et trace mesurée |

Référence antérieure, non rejouée ici : reçu `docs/evidence/grok/qualif-codex-pr112-57461b2c/RECU.md` au SHA `57461b2c` (compilation stricte 17 modules, JVM 476/479, Robolectric 261/266). Ces totaux ne sont pas des résultats de cette session.

Gradle 9.6.0, `--dependency-verification=strict --no-daemon`. `JAVA_HOME` = Corretto 17.0.20.1. `SPORT_TEST_JAVA_HOME` = Corretto 21.0.12.1 pour Robolectric. Les heures des XML JUnit sont en UTC.

## 2. Huit échecs hérités

Les six fichiers de test et le manifeste sont identiques entre `57461b2c`, `83cacc95`, `9071f2d4` et `086d0ff3`. Reproduction exécutée au SHA `9071f2d4` (campagne Robolectric 14:12:57–14:13:38 +0200, `TZ=Europe/Paris`, EXIT 1 ; campagne JVM 14:10:55–14:11:23 +0200, EXIT 1). Les sources n’ont pas été rejouées telles quelles sur `086d0ff3`.

Le filtre `--tests` de la campagne JVM était placé après toutes les tâches : il n’a pas restreint `:engine-core:test` ni `:experience-2027:test`. Ces deux tâches ont donc tourné en entier. `:app-ui` n’a pas démarré, la construction s’étant arrêtée sur Experience.

| Échec | Reproduction | Cause | Garantie attendue | Fautif | Correction | Avant → après |
| --- | --- | --- | --- | --- | --- | --- |
| `HealthMappingTest.manifestDeclares…` | `9071f2d4`, 1/1, l.155. Liste obtenue : `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE_LOCATION` | Le filtre `contains("LOCATION")` prend aussi la permission du type de service. La permission réelle est dans le manifeste depuis `67660fab` (2026-10-18 00:18 +0200). Le test exige plus bas `FOREGROUND_SERVICE_LOCATION` et `FOREGROUND_SERVICE_TYPE_LOCATION` (`cd425a95`) | Service GPS Outdoor au premier plan, type `location`, sur Android 14+. Cette permission reste. `ACCESS_BACKGROUND_LOCATION` reste absent | Test périmé | [#123](https://github.com/paulhug/programme-sport/pull/123). Le filtre ne garde que `ACCESS_*_LOCATION`. Les assertions de service au premier plan sont inchangées. L-CL-26 retire ces assertions et interdit `FOREGROUND_SERVICE` : non repris | Avant : échec XML l.155. Après : 1/1, XML `2026-10-19T12:30:30.373Z`, EXIT 0 de la commande du dossier `correctif-tests-perimes` |
| `OfflineMapJourneyTest.downloadClose…` | `9071f2d4`, 1/1, l.63. Texte : `Transfert estimé : 0,0 Mio · 2 extraits · 1 sections` | Libellé de sections depuis `cab0c601` (2026-10-18 11:57 +0200). Le test cherche encore `2 objets` | Compter les extraits répétés par section, pas des objets uniques. La phrase de couverture « sections le long du tracé » reste | Test périmé | [#123](https://github.com/paulhug/programme-sport/pull/123) : `2 extraits` et `1 sections`. Le panneau n’est pas réécrit. L-CL-26 revient à « objets » et à un rectangle : non repris | Avant : échec sur `2 objets`. Après : 1/1, XML `2026-10-19T12:30:33.783Z` |
| `UiJourneyTest.lexiconSearchIgnoresAccents…` | Au reçu `57461b2c` : 3 échecs, méthodes `[34]`, `[35]` et non suffixée (XML `tests=36`, `failures=3`, `2026-10-19T01:06:07.765Z`). Ici, filtre de méthode sur `9071f2d4` : 1 exécution, l.420, nœud `exercise-sketch` présent | `chinup` est `show: AUTHORED` depuis `dbf91c6c` (L-CL-24, 2026-10-18 14:26 +0200). Le registre dit la figure admise, avec défauts mineurs encore listés | Afficher le croquis admis et ne pas afficher le croquis retiré | Test périmé | [#123](https://github.com/paulhug/programme-sport/pull/123) : `exercise-sketch` présent, `exercise-sketch-withdrawn` absent. L-CL-26 accepte l’un ou l’autre : non repris | Avant : 1 échec sur cette exécution filtrée. Après : 1/1, XML `2026-10-19T12:30:38.598Z`. La classe complète à trois SDK n’a pas été rejouée |
| `OutdoorRouteTest.durationMetadata…` | `9071f2d4`, Experience 9 tests, 1 échec, l.32, `AssertionError` sans message | `c77c63b4` (2026-10-17 23:44 +0200) ne met plus « méthode non documentée », la montée ni « indisponible » dans `noteFr`. `RouteDuration.decide`, ajouté ensuite, ne réécrit pas ce texte | Dire la nature de l’estimation. La formulation de remplacement est déjà chez Claude | Production, par rapport au test encore actif | Aucune, justifié. L-CL-26, branche `claude/youthful-faraday-jfif52`, checkpoint `f11af17c`, code `4a091c2d`, commits `9f16d8d3` et `57cdb1b8` (`RouteFigures`). Pas sur #112. Non réimplémenté | Avant : échec l.32. Après : non modifié |
| `Family12Test.everyExercise…` | `9071f2d4`, 10 tests, 1 échec, l.56, `swim_freestyle : muscles` | Seul exercice du paquet sans entrée dans `ExerciseAnatomyCatalogV2`. `muscles()` renvoie null, sans déduction | Un muscle nommé quand le catalogue anatomique le porte. Ne pas inventer le crawl | Production incomplète | Aucune, justifié. L-CL-26 ajoute une fiche pédagogique, pas l’anatomie. `ExerciseAnatomyTest` (écrit, taille 201) n’a pas été exécuté | Avant : échec l.56. Après : non modifié |
| `PedagogyTest.everyPrescribed…` | `9071f2d4`, 5 tests, 1 échec, l.58, attendu 201, obtenu 202 | Le paquet a 202 exercices, crawl inclus (`c77c63b4`). Les autres assertions de la méthode passaient. La couverture a une entrée par exercice du paquet | Recenser le paquet réel, garder les 5 guides complets, les fiches essentielles et l’ordre | Test périmé | [#123](https://github.com/paulhug/programme-sport/pull/123) : 202, présence de `swim_freestyle`, les autres assertions inchangées. L-CL-26 reste à 201 parce que le paquet Claude n’a pas le crawl | Avant : 201 contre 202. Après : 1/1, XML `2026-10-19T12:30:03.460Z` |

Les deux lignes encore ouvertes (durée du parcours, muscles de `swim_freestyle`) et le rappel des PR #123 et #124 sont dans [PASSATION-CODEX-ECHECS-OUVERTS.md](PASSATION-CODEX-ECHECS-OUVERTS.md). HEAD de #112 revérifié `086d0ff3a1b985d163b5d8933026fe02c23f0d05` le 2026-10-19T14:39:42+02:00, encore ce SHA le 2026-10-19T14:44:04+02:00.

Commande d’après, sur l’arbre devenu `a3f6690700556fd3b59c853aca9b01ee0447b0bb` (base `086d0ff3`), `TZ=Europe/Paris`, 14:29:20–14:30:45 +0200 :

```
gradle --dependency-verification=strict --no-daemon --console=plain --continue :experience-2027:test --tests com.programmesport.experience.pedagogy.PedagogyTest.everyPrescribedExerciseHasMoreThanTheCatalogueSheet :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.HealthMappingTest.manifestDeclaresArchiveReadFamiliesAndSeparateHistoryBackgroundCapabilities --tests com.programmesport.adaptive.OfflineMapJourneyTest.downloadCloseDisableNetworkReopenAndZoomThePersistedZoneFromItsHub --tests com.programmesport.adaptive.UiJourneyTest.lexiconSearchIgnoresAccentsAndReturnsFromTheLinkedExercise
```

EXIT 0. Quatre méthodes, une exécution chacune, 0 échec. Dossier `correctif-tests-perimes/`.

## 3. SHA intermédiaires exécutés

### `83cacc95` — objectifs réalisés et planning

Compilation stricte `:engine-core:compileKotlin`, `:engine-core:compileTestKotlin`, `:app-ui:compileDebugKotlin`, `:app-ui:compileDebugUnitTestKotlin`. 13:54:04–13:57:26 +0200. EXIT 0.

JVM moteur, XML conservé, 15 classes, **147 tests, 0 échec** : `FreeRunGoalProgressTest` 13, `RunSessionsOnDemandTest` 14, `SessionOnDemandQualificationTest` 3, `SportPlannerAndroidReceptionTest` 6, `SportPlannerCivilTimePolicyTest` 8, `SportPlannerContradictionsStructureTest` 3, `SportPlannerContradictoryExceptionsTest` 9, `SportPlannerDstTest` 17, `SportPlannerHorizonPastSlotsTest` 14, `SportPlannerPreferredDaysEvidenceTest` 11, `SportPlannerPreferredDaysTest` 18, `SportPlannerTest` 13, `SportPlannerWeeklyBudgetsTest` 12, `StructuredAvailabilityTest` 5, `StructuredAvailabilityZoneTest` 1.

Robolectric du même filtre, hôte en UTC : le journal Gradle dit **50 tests, 1 échec**, `PlanningUndoReceiptJourneyTest.addEditMoveCancelRestoreThenUndoKeepReceiptsAndWriteOnceEach`. L’archive XML app-ui de ce passage est incomplète (un seul fichier recopié). Rejeu de cette seule méthode : EXIT 1 en UTC, EXIT 0 avec `TZ=Europe/Paris` (BUILD SUCCESSFUL in 17s). La clé de ligne est le minuit Europe/Paris du 2026-11-04 (`1793746800000`) ; le fuseau du processus était UTC. La méthode sœur qui fixe `zoneId = Europe/Paris` faisait déjà partie des tests verts. Ce n’est pas une régression du planificateur reçu.

Même filtre Robolectric, `TZ=Europe/Paris`, 50 tests, 1 échec : `SessionChangeGuardSheetTest.closingTheSheetCancelsTheConsultationAndWritesNothing`, `ComposeTimeoutException` après 10000 ms, l.169. XML Paris : les dix autres classes du filtre sont à 0 échec, dont `PlanningUndoReceiptJourneyTest` 3/3, `RunningGoalRealizedRunsTest` 10/10, `FreeRunGoalJourneyTest` 1/1, `SportConvergenceJourneyTest` 3/3. La même classe `SessionChangeGuardSheetTest` est **7/7** au SHA `9071f2d4` sous `TZ=Europe/Paris`. Une occurrence, non reproduite au SHA suivant. Pas un défaut produit établi. Codex signalait déjà ce cas comme instable.

Ces chiffres sont ceux de `83cacc95`. Ils ne qualifient pas `086d0ff3`.

### `9071f2d4` — GPX multipartie, confirmations, journal

Première commande de compilation, `:connectors:compileKotlin`, EXIT 1 en 6 s : tâche ambiguë (debug/release). Erreur de commande, pas un échec de sources.

Compilation réelle, tâches `compileDebugKotlin` pour `:connectors` et `:app-ui`, plus moteur, Experience et `outdoor-follow`. 14:08:33–14:10:44 +0200. EXIT 0. BUILD SUCCESSFUL in 2m 11s.

JVM entier, parce que le filtre n’était pas attaché à ces tâches :

- `:engine-core:test` : **1565 tests, 0 échec, 0 erreur, 178 classes**. Index `9071f2d4/INDEX-engine-core.tsv`. Horodatages XML autour de `2026-10-19T12:11:10Z`.
- `:experience-2027:test` : **276 tests, 3 échecs, 44 classes**. Les trois échecs sont les trois lignes Experience du tableau. `TraceDeletionReceptionTest` 3/3, `OutdoorReceptionTest` 2/2, `OutdoorPreparationTest` 3/3.

Robolectric et `outdoor-follow`, filtre attaché à chaque tâche, `TZ=Europe/Paris`, 14:12:57–14:13:38 +0200, EXIT 1.

- `PlaceReceptionTest` 3/3.
- `GpxImportOwnershipTest` 2/2, `OutdoorCivilDateJourneyTest` 2/2, `OutdoorJournalJourneyTest` 13/13, `OutdoorJournalUiTest` 5/5, `OutdoorRecordingJourneyTest` 3/3, `PlanningUndoReceiptJourneyTest` 3/3, `SessionChangeGuardSheetTest` 7/7, `TraceDeletionReceptionJourneyTest` 1/1.
- Échecs : les trois Robolectric du tableau, plus `LongGpxSafJourneyTest` 2/2. Message : `IllegalArgumentException: Tronçon trop court pour être relu sans inventer de points`, `LongGpx.plan` l.276, appelé par `beginLongExport`. Total app-ui de cette commande : **41 tests, 5 échecs**.

`LongGpxTest` 9/9, `LongGpxReceptionSafetyTest` 4/4 et `GeoFidelityTest` 6/6 font partie des 1565. Le parcours Android n’était pas couvert par eux : la fixture a 20 001 points espacés d’environ 0,8 m, donc un reste d’un point sous la limite de 20 000, et la tranche de reprise fait moins d’un mètre. `GpxImport` refuse un fichier entier sous un mètre ; le `require` refusait déjà la tranche. L’export lançait l’exception au lieu de terminer.

Correctif de production, [#124](https://github.com/paulhug/programme-sport/pull/124), commit `5ab53fbe8e38ed242f650f4fbc1d1cfae735f667`, base `086d0ff3` (blob `LongGpx.kt` identique à `9071f2d4`). La coupure recule pour qu’il reste assez de points réels ; aucun point n’est inventé ni retiré. Contre-épreuve JVM ajoutée. Le parcours SAF appelle `pumpDueMainTask()` pendant l’attente, comme les autres parcours, et ne compte pas `editorial_shown` / `editorial_favorite` comme une activité créée (`Snapshot.emptyExceptTodayEditorial`). Les assertions de géométrie, de voyage, d’import et de partie manquante restent.

Après, même base, `TZ=Europe/Paris` :

- Commande moteur + SAF du dossier `correctif-gpx`, 14:20:18–14:21:32 +0200, EXIT 1 : le moteur est vert (`LongGpxReceptionSafetyTest` 5/5 dont la nouvelle méthode, `LongGpxTest` 9/9, `GeoFidelityTest` 6/6, XML `2026-10-19T12:21:30Z`) ; le SAF échoue encore sur l’attente, avant le pompage du looper.
- SAF seul ensuite, 14:27:42–14:28:33 +0200, EXIT 0, BUILD SUCCESSFUL in 51s. Les deux méthodes sont démarrées, aucune ligne FAILED. Le XML lu alors (`tests=2`, `failures=0`, `2026-10-19T12:28:27.774Z`) a été écrasé par la campagne des tests périmés ; il n’est pas dans ce dossier. Le journal `saf4.log` y est.

### `086d0ff3` — trace mesurée

Compilation stricte `:engine-core:compileKotlin`, `:engine-core:compileTestKotlin`, `:app-ui:compileDebugKotlin`, `:app-ui:compileDebugUnitTestKotlin`. 14:17:14–14:19:15 +0200. EXIT 0. BUILD SUCCESSFUL in 2m 1s.

Tests, 14:19:15–14:19:36 +0200, `TZ=Europe/Paris`, EXIT 0. BUILD SUCCESSFUL in 20s.

- JVM : `MeasuredTraceGeometryTest` 3, `MeasuredTraceTest` 9, `OutdoorRecordingJournalTest` 8. **20/20**.
- Robolectric : `ActivityFormIntegrityJourneyTest` 2, `MapCameraInsetTest` 5, `MapLibreStyleTest` 6, `MapNativeLifetimeTest` 4, `MeasuredTraceMapStyleTest` 2, `OutdoorJournalUiTest` 5. **24/24**.

Ce sont des tests JVM et Robolectric. Pas une exécution MapLibre sur GPU, pas un processus arrêté, pas un instrumenté, pas un Galaxy. Le banc autonome Codex (3 méthodes + comparaison d’octets) n’est pas repris comme un résultat Gradle.

`OutdoorJournalUiTest` a changé d’une assertion (« trace indisponible sur cet appareil ») entre `9071f2d4` et ce SHA. Le 5/5 ci-dessus est celui du texte nouveau. Le 5/5 de `9071f2d4` est celui du texte précédent.

## 4. Instrumenté et Samsung

Émulateur : non. `/dev/kvm` est présent. Il n’y a pas de binaire `emulator`, pas d’image système, pas de `sdkmanager`. `adb` démarre et `adb devices` ne liste aucun appareil. Aucune persistance SQLCipher, aucun arrêt de processus, aucun parcours Outdoor instrumenté n’a été lancé sur `83cacc95`, `9071f2d4` ou `086d0ff3`. Aucun Galaxy physique n’est revendiqué.

Réception instrumentée précédente, non finalisée. Le reçu `57461b2c` contient encore la ligne littérale `INSTRUMENTE_PLACEHOLDER`. Les seuls artefacts sont le commit `e71f1c6b` de `grok/qualif-codex-pr112-64ea8d08`, dossier `docs/evidence/grok/qualif-codex-pr112-64ea8d08/instr-24f471a6-essai1-crash/`. Ils qualifient le SHA `24f471a6`, pas les SHA de cette session. Fichiers : `LISEZMOI.txt` (293 octets), `bench-t-start` (26), `bench.out` (0), `boot-completed` (26), `natif-t-start` (26), `natif.out` (161), `natif/instrument.txt` (397), `natif/results.json` (943), `natif/testrunner.txt` (0), `qemu.txt` (2). L’émulateur `grok-ps34` a été tué par le watchdog QEMU pendant l’installation. Aucun cas terminé, aucun résultat compté. L’essai suivant a été arrêté avant exécution parce que le HEAD avait bougé.

Samsung : AAR officiel absent de la machine. Emplacement historique, hors Git : `1.1.0/libs/samsung-health-data-api-1.1.0.aar`, 501 608 octets, SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`, ZIP `7a51440d840e099769b150c6414365bc43eecb61c01fa5bf6d0e54e09c2b663f` (`docs/samsung-health/SDK-ADAPTER.md`). Propriété `-PsamsungSdkAar` ou `SAMSUNG_SDK_AAR`. Rien n’a été téléchargé. La variante n’a pas été désactivée et n’a pas été compilée. Aucune clé de signature créée.

## 5. Verdict par lot

| Lot | Verdict |
| --- | --- |
| Objectifs réalisés et planning 29/31/33 | Exécutés sur `83cacc95` seulement. Moteur 147/147. Robolectric 49/50 en UTC à cause du fuseau du processus ; la méthode rejouée passe en `Europe/Paris`. Une expiration unique de `SessionChangeGuardSheetTest`, non reproduite à `9071f2d4`. Non reporté sur `086d0ff3` |
| GPX multipartie | Moteur vert, y compris dans les 1565. Parcours SAF en échec sur le SHA reçu : export interrompu par une tranche trop courte. Correctif en PR séparée, SAF 2/2 ensuite. Pas instrumenté |
| Confirmations de suppression et journal Outdoor | JVM et Robolectric ciblés verts à `9071f2d4`, journal UI rejoué vert à `086d0ff3`. Pas de mort de processus |
| Trace mesurée #118 | Compilation EXIT 0 et 20+24 tests verts sur `086d0ff3`. Pas GPU, pas appareil |
| Huit échecs hérités | Quatre tests périmés proposés en PR. Durée : correctif déjà dans L-CL-26, non réimplémenté. Muscles du crawl : trou de catalogue, rien n’est inventé. Permission de localisation du service : conservée |
| Samsung, instrumenté, Galaxy | Bloqués. Variante Samsung laissée en place |

La bêta n’est pas reçue comme prête pour une recette physique.

## 6. PR ouvertes pour cette qualification

Base : `codex/beta-convergence-20261019`. Brouillons créés le 2026-10-19, HEAD distant encore `086d0ff3` à 14:34:36 +0200.

- [#125](https://github.com/paulhug/programme-sport/pull/125) — `oki1/qualification-beta-20261019` : ce reçu, depuis `086d0ff3`.
- [#124](https://github.com/paulhug/programme-sport/pull/124) — `oki1/fix-long-gpx-troncon-court`, commit `5ab53fbe` : production `LongGpx` et parcours SAF.
- [#123](https://github.com/paulhug/programme-sport/pull/123) — `oki1/fix-tests-perimes-20261019`, commit `a3f66907` : quatre tests périmés.

La passation Codex des deux échecs encore ouverts est [PASSATION-CODEX-ECHECS-OUVERTS.md](PASSATION-CODEX-ECHECS-OUVERTS.md).

Les journaux Gradle sont versés en `.txt` à côté des commandes : `docs/evidence/**/*.log` est ignoré par le dépôt.
