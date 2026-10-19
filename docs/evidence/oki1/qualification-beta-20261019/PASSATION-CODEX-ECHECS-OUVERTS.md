# Passation Codex — deux échecs encore ouverts

HEAD de `origin/codex/beta-convergence-20261019` revérifié le 2026-10-19T14:39:42+02:00, encore ce SHA le 2026-10-19T14:44:04+02:00 : `086d0ff3a1b985d163b5d8933026fe02c23f0d05` (2026-10-19 14:14:08 +0200, « Raccorder la trace mesurée de la PR 118 et publier la réception consolidée »).

Deux échecs restent ouverts sur ce SHA. Leurs sources sont identiques à la reproduction exécutée sur `9071f2d4`. Elles n’ont pas été rejouées telles quelles sur `086d0ff3`. Cette note ne lance aucune campagne Gradle.

## 1. `OutdoorRouteTest.durationMetadataDoesNotClaimAnOldWalkingEstimateIncludesClimb` (l. 32)

### Reproduction

SHA exécuté : `9071f2d469e4098ae42613a4323a40af0494759a`. HEAD local et distant identiques avant et après (`9071f2d4/tests-sha.txt`, `9071f2d4/tests-remote-after.txt`).

Blobs identiques entre `9071f2d4` et `086d0ff3` :

- `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorRouteTest.kt` — `1f55e022128c1d8d36a5d4c74d57c89b82be8f0a`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorRoute.kt` — `7c3ac0b0ebb5984c9f451f5d1a3d8c4cf7b34395`

Fenêtre : `2026-10-19T14:10:55+02:00` (`9071f2d4/tests-t-start`) à `2026-10-19T14:11:23+02:00` (`9071f2d4/tests-t-end`).

Commande enregistrée dans `9071f2d4/tests-command.txt` :

```
gradle --dependency-verification=strict --no-daemon --console=plain :engine-core:test :experience-2027:test :outdoor-follow:test :app-ui:testDebugUnitTest --tests *LongGpx* --tests *GeoFidelityTest --tests *RouteDurationTest --tests *OutdoorJournal* --tests *TraceDeletion* --tests *OutdoorReceptionTest --tests *OutdoorPreparationTest --tests *PlaceReceptionTest --tests *GpxImportOwnershipTest --tests *OutdoorCivilDateJourneyTest --tests *OutdoorRecordingJourneyTest --tests *SessionChangeGuardSheetTest --tests *PlanningUndoReceiptJourneyTest --tests *HealthMappingTest.manifestDeclares* --tests *OfflineMapJourneyTest.downloadClose* --tests *UiJourneyTest.lexiconSearchIgnores* --tests *OutdoorRouteTest.durationMetadata* --tests *Family12Test.everyExercise* --tests *PedagogyTest.everyPrescribed*
```

Les `--tests` sont placés après toutes les tâches : ils n’ont pas filtré `:experience-2027:test`. Cette tâche a tourné en entier. `:app-ui` n’a pas démarré.

Code retour : 1. Le journal `9071f2d4/tests.txt` se termine par `BUILD FAILED in 27s` puis `EXIT:1`. `:experience-2027:test` : 276 tests, 3 échecs.

XML `9071f2d4/xml-jvm/experience-2027/TEST-com.programmesport.experience.outdoor.OutdoorRouteTest.xml` : `tests="9"`, `failures="1"`, `timestamp="2026-10-19T12:11:22.168Z"`, `java.lang.AssertionError` sans message, `OutdoorRouteTest.kt:32`.

### Cause

`c77c63b4b8737dc1941f996640f35960c9bfca04` (2026-10-17 23:44:31 +0200) ne met plus « méthode non documentée » dans la note du fait Durée. Au SHA `086d0ff3`, `OutdoorRoute.kt` lignes 111-112 écrit :

```
add(RouteFact("Durée", seconds?.let { HumanDuration.seconds(it.toLong()) } ?: "non estimée",
    reading?.duration?.textFr ?: "Estimation enregistrée ; voir les limites du calcul."))
```

`OutdoorInputs.planReading` y est `com.programmesport.outing.OutdoorUse.Plan?` (ligne 46). Sans lecture, la note est le texte fixe « Estimation enregistrée ; voir les limites du calcul. ». `RouteDuration.decide` (`RouteDuration.kt` ligne 73 sur ce SHA) ne réécrit pas ce `noteFr`. L’assertion de la ligne 32 échoue en premier. Les lignes 34 et 35 lisent le même `noteFr` : « montée » après `RouteDuration.apply`, « indisponible » quand `durationEstimateSeconds` est null. Ce `noteFr` ne reprend pas `route.notes`.

### Garantie attendue par le test encore actif

`durationMetadataDoesNotClaimAnOldWalkingEstimateIncludesClimb` (`OutdoorRouteTest.kt` lignes 27-35) attend trois contenus dans `noteFr` du fait « Durée » :

1. un tracé de marche sans lecture contient « méthode non documentée » ;
2. après `RouteDuration.apply`, la note contient « montée » ;
3. si `durationEstimateSeconds` est null, la note contient « indisponible ».

### Correctif déjà écrit dans L-CL-26

Branche `origin/claude/youthful-faraday-jfif52`. Son HEAD au moment de cette note est `f8ffce658cd8e9d283d9a83f771c6176640d1b83` (2026-10-19 12:19:12 +0000), lot L-CL-27. Le code de la durée est celui de `4a091c2d7e250d2687ce0ac4dd3c5fd567dbade2` (2026-10-19 03:41:16 +0000). `9f16d8d3` et `57cdb1b8` en sont ancêtres. Les blobs Outdoor cités plus bas sont identiques entre `4a091c2d` et `f8ffce65`.

- `9f16d8d3899aa48c419c264d47aaf679e918bc00` (2026-10-18 19:44:24 +0000) crée `RouteFigures.kt`, blob alors `b9140e035c376d850824ed83e6873b38e3264d5e`, en même temps que le guidage.
- `57cdb1b8b4a2c8874d7f651d80806364ce70ba7b` (2026-10-19 00:33:44 +0000, CV-OUTDOOR-4, 5, 6) étend `RouteFigures`. Blob ensuite `842fb5792ff618517b82cde0d950a2dc94910de3`, inchangé jusqu’à `f8ffce65`. `OutdoorRoute.kt` de ce commit est déjà `114cb734dd2c0255b5a91afe42e44066724d1293`.

`RouteFigures.kt` n’importe pas `GeoCause` et n’appelle pas `RouteDuration.decide`. `missingCause` lit les phrases françaises du moteur. `uncertainFr` renvoie « durée approximative » quand la cause est inconnue.

Le fichier de test à `4a091c2d` retire `durationMetadata…`. Il le remplace par `routeFactsSayTheNatureOfEachValue` et `durationNotesGoToTheDiagnostic`. Ce dernier attend, sans lecture, la note « durée approximative », et le passage des notes de durée du parcours vers le diagnostic (`notesFr` les filtre). C’est le contrat CV-OUTDOOR-5/6. Retirer l’ancienne méthode remplace ce contrat. Ce n’est pas une désactivation du test.

### Fichiers et blobs à recevoir

État `4a091c2d`, identique à `f8ffce65`. Jeu minimal du fait Durée et de son verrou :

| Fichier | Blob `4a091c2d` | Blob `086d0ff3` |
| --- | --- | --- |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorRoute.kt` | `114cb734dd2c0255b5a91afe42e44066724d1293` | `7c3ac0b0ebb5984c9f451f5d1a3d8c4cf7b34395` |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/RouteFigures.kt` | `842fb5792ff618517b82cde0d950a2dc94910de3` | absent |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorRouteTest.kt` | `9f9b748e415badb134f7284ea70c8f854dfe406c` | `1f55e022128c1d8d36a5d4c74d57c89b82be8f0a` |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/RouteFiguresTest.kt` | `dd03c012b56f4f5ce2ee48c10041b9460f0b1508` | absent |

Le blob `b9140e03` de `9f16d8d3` seul ne porte pas la formulation reçue. Le blob à prendre est `842fb579`.

### Risque de type

Sur `086d0ff3`, `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt` passe un `OutdoorUse.Plan` :

- lignes 60-64 : `produceState<Pair<RunningRoute, com.programmesport.outing.OutdoorUse.Plan>?>`, puis `planReading` est le second élément ;
- ligne 611 : `OutdoorScenes.route(outdoorInputs.copy(planReading = planReading), profileCalc.value)`.

Sur `4a091c2d`, `OutdoorInputs.planReading` est `PlanReading2027?`. Reprendre `OutdoorRoute.kt` tel quel casse l’appel de la ligne 611. La KDoc de `PlanReading2027`, dans `RouteFigures.kt`, décrit l’adaptateur et ne le code pas dans `RoutePlanner.kt` : `PlanReading2027(f(plan.distance), f(plan.ascent), f(plan.duration))`, avec `f(x) = Figure2027(FigureKind2027.valueOf(x.kind.name), x.value, x.textFr)`. Sur `086d0ff3`, `OutingFigures.Kind` vaut `MEASURED`, `JUSTIFIED_ESTIMATE`, `UNCERTAIN`, `NOT_CALCULABLE`, les mêmes noms que `FigureKind2027`.

### Pièces voisines de L-CL-26, et ce qui diverge

Même commit `57cdb1b8`, durée de « Avant de partir ». Ces deux fichiers appellent `RouteFigures.planDuration` et prennent `PlanReading2027` :

| Fichier | Blob `4a091c2d` | Blob `086d0ff3` |
| --- | --- | --- |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorPreparation.kt` | `abd88ac3d06e86f5ee23688b4ea093fe19210bc2` | `af06d0f9a9488cb6b4d374f433de803bae21bc0b` |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorPreparationTest.kt` | `cd37f4b0b4bb630d905d6679cc98d35e2f942a17` | `50b8a35b775dcb9551d76f8cfc8ac5e0ffa61cfe` |

Sur #112, la lumière lit encore `durationEstimateSeconds`, et `OutdoorPreparationTest` attend « Durée estimée … ». Ces deux fichiers ne sont pas nécessaires pour compiler `OutdoorRouteTest` tant que `PrepInputs` de #112 ne touche pas le nouveau type. Les recevoir aligne la durée de la préparation sur la même lecture. Les laisser fait coexister deux formulations.

Même commit, lot position sur le tracé (CV-OUTDOOR-4), sans `RouteFigures` ni durée dans `OutdoorOuting.kt` à `4a091c2d` :

| Fichier | Blob `4a091c2d` | Blob `086d0ff3` |
| --- | --- | --- |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorOuting.kt` | `a308cdd2bc80df0daed4ae3916038f0ae3a434cc` | `8667ca267a04e1b5fdf875727cd43b9e847f16ef` |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorOutingTest.kt` | `7b3ea382b09b582b36e3328620a1660dd039a5ed` | `f9d79cf74c24bde98408f87b95181b051a461b13` |

Le diff ajoute le paramètre `recording`, le libellé « Repère » et `POSITION_BAR_FR`. Ce lot est hors du correctif de la note.

Guidage du commit `9f16d8d3`, hors note de durée. Blobs `4a091c2d` identiques à `f8ffce65` :

| Fichier | Blob `4a091c2d` | Blob `086d0ff3` |
| --- | --- | --- |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorGuidanceSession.kt` | `ca8261ff25a3e82bfe15045bc56bea54afa70122` | `36c2a5bddbaef01e67a6c4e819b384cfc4546f38` |
| `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorStages.kt` | `d2ef9dc81d28a65ccd5d35902f59f946aa338c1d` | absent |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorGuidance2027.kt` | `6fe732794b27f34bdc52b6bf30ae44698452c4d1` | `b46c4fe0a75d306e7b7c2647cbb47adc43fa19b0` |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorStages2027.kt` | `8fb20e36fc97bd82e17e671c943eb96e08cb8ad4` | absent |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorGuidance2027JourneyTest.kt` | `39a46f11bab2c1b97ab914f1fe0a6ec1d6a74646` | absent |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorGuidanceSessionTest.kt` | `14e3bccabb8bbc4d470e58f41a85706e8dc465dd` | absent |
| `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorStagesTest.kt` | `e027c2e91b08606d55bdbc1bd53cbe13d092ad20` | absent |

`experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorGuidance.kt` a le même blob des deux côtés : `13d69d478b5f4a1fb238bc5a77982ba0ecce4478`. `OutdoorGuidanceDemo.kt` (`83cc630e30de0e0d5a23e48f3ef6b8cf58cd9235`) et `OutdoorGuidanceTest.kt` (`aa4e3138ff516015c0cb4f149dd70b85c0d74a73`) sont absents de #112.

`57cdb1b8` touche aussi `docs/contracts/OUTDOOR-2027.md` : blob `5df689a1fbcacf0b1966bb483772616d19e9f00b` contre `b718abeed50206091d78f1ae8573f7fd17fb043c` sur #112. `docs/contracts/CLAUDE-WORK-RELAYS.md` y change de deux lignes (blob Claude `93349afedae0be878ae11e8f1cf74cfb1b0b9148`, #112 `fe18f08f82de8ff30aa384954dbdd5e747506395`). Un relais reste une demande de capacité, de mesure ou de validation.

L-CL-27, après `4a091c2d` jusqu’à `f8ffce65`, modifie `HANDOFF.md`, `Planning2027.kt`, `WeeklyBudget2027.kt`, `Planning2027Demo.kt`, `WeeklyBudget2027JourneyTest.kt`, `PlanningAgenda.kt`, `PlanningInput.kt`, `WeeklyBudgets.kt`, `PedagogyTest.kt`, `WeeklyBudgetsTest.kt`. Le `PedagogyTest` de cette branche diverge aussi de la PR #123. Ces fichiers restent hors de la réception de la durée.

### Recommandation

Réception sélective par Codex, blobs de `4a091c2d` (inchangés à `f8ffce65`) : les quatre fichiers du jeu minimal, plus un adaptateur au bord de `RoutePlanner.kt` qui construit `PlanReading2027` à partir de `OutdoorUse.Plan`. `OutdoorPreparation.kt` et `OutdoorPreparationTest.kt` viennent avec ce jeu si la durée « Avant de partir » doit suivre la même lecture. Le guidage, `OutdoorOuting`, L-CL-27, `CLAUDE-WORK-RELAYS.md` et le `PedagogyTest` Claude restent hors de ce lot.

### Contre-épreuve après réception

Ces commandes ne sont pas lancées ici.

Experience. Les filtres sont attachés à la tâche qui précède :

```
gradle --dependency-verification=strict --no-daemon --console=plain :experience-2027:test --tests com.programmesport.experience.outdoor.OutdoorRouteTest --tests com.programmesport.experience.outdoor.RouteFiguresTest --tests com.programmesport.experience.outdoor.OutdoorPreparationTest --tests com.programmesport.experience.outdoor.OutdoorOutingTest --tests com.programmesport.experience.outdoor.OutdoorReceptionTest
```

Si l’adaptateur touche `RoutePlanner.kt`, voisins moteur et Robolectric, chaque groupe de `--tests` attaché à sa tâche :

```
gradle --dependency-verification=strict --no-daemon --console=plain :engine-core:test --tests com.programmesport.RouteDurationTest --tests com.programmesport.OutdoorUse49ReadTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.OutdoorRoute2027JourneyTest --tests com.programmesport.adaptive.OutdoorUse49JourneyTest
```

## 2. `Family12Test.everyExerciseHasNamedEquipmentMusclesByRoleAndOwnNamesOnly` (`swim_freestyle` : muscles)

### Reproduction

Même commande, même SHA `9071f2d4`, même fenêtre, même code retour 1 que la section 1.

XML `9071f2d4/xml-jvm/experience-2027/TEST-com.programmesport.experience.pedagogy.Family12Test.xml` : `tests="10"`, `failures="1"`, `timestamp="2026-10-19T12:11:22.178Z"`, message `java.lang.AssertionError: swim_freestyle : muscles`, ligne 56.

Blobs identiques entre `9071f2d4` et `086d0ff3` :

- `experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/Family12Test.kt` — `4ca88a3d22ebe6ea2d7053c2bfd392f54f22ce7e`
- `experience-2027/src/main/kotlin/com/programmesport/experience/pedagogy/ExerciseFacts.kt` — `862e3b2ef994162efd6baeb3b2a0927807269bf9`
- `anatomy-v2/src/main/kotlin/com/programmesport/anatomy/ExerciseAnatomy.kt` — `ec52ad90e56deb1d48458a583f249d40de111df8`
- `anatomy-v2/src/test/kotlin/com/programmesport/anatomy/ExerciseAnatomyTest.kt` — `f6652b61d00d4df93ff16d3baa3cea9f9d5da620`

### Cause

`ExerciseFactsBuilder.muscles` (`ExerciseFacts.kt` ligne 85) fait `anatomy[exerciseId] ?: return null`. `ExerciseAnatomy.kt` contient 201 appels `e("…")`. Aucun n’est `swim_freestyle`. Le paquet porte cet id (`EngineTest` : 201 hors crawl, 1 crawl). `f.muscles` est donc null. L’assertion de la ligne 56 est `assertNotNull("${e.id} : muscles", f.muscles)`.

### Rien n’a été inventé

Aucune entrée musculaire n’a été ajoutée. L-CL-26 n’en ajoute pas : `ExerciseAnatomy.kt` et `ExerciseAnatomyTest.kt` ont les mêmes blobs à `4a091c2d` qu’à `086d0ff3`, et `swim_freestyle` est absent du fichier anatomique Claude (0 occurrence). La fiche `experience-2027/src/main/resources/pedagogy/swim_freestyle.json` existe à `4a091c2d` et est absente de `086d0ff3`. C’est une fiche pédagogique, pas le catalogue anatomique.

`Family12Test.kt` à `4a091c2d` a le blob `584eda0814462ae34274d5476bac3e44fb4bc785`. Le diff avec #112 est deux `!!` sur `loadFr` dans `doseComesFromTheSessionAndAMissingLoadIsSaidNeverInvented`. L’assertion muscles est inchangée. Ce fichier n’est pas un correctif du crawl.

### Décision de contenu

Elle reste ouverte. Il faut décider qui fournit l’anatomie sourcée de `swim_freestyle`. Le format déjà en vigueur est un appel dans `anatomy-v2/src/main/kotlin/com/programmesport/anatomy/ExerciseAnatomy.kt` :

```
e(id, pattern, primaires, secondaires, stabilisateurs, j = articulations)
```

Les abréviations de muscles passent par la table `M`, les articulations par la table `J`, le patron par `MovementPattern`. `bike_easy` et `rower`, voisins cardio, utilisent `CYCLICAL_CARDIO`. Ce constat ne choisit pas le patron du crawl. Il n’y a pas de fichier JSON d’anatomie pour cet id.

### `ExerciseAnatomyTest`

Écrit, non exécuté dans cette session. Méthode `chaque exercice du catalogue de Work a son anatomie, et rien d autre` : égalité des ensembles entre les id du paquet et `anatomy.exercises.exerciseIds`, puis `assertEquals(201, anatomy.exercises.exerciseIds.size)`.

Une entrée réelle fait échouer ce 201. Aujourd’hui l’égalité des ensembles échouerait aussi, parce que le paquet contient déjà `swim_freestyle`. Le jour où l’entrée sourcée est ajoutée, le verrou de taille suit le catalogue réel (202) dans le même changement, et l’égalité des ensembles reste. `Family12` garde `assertNotNull` sur `muscles`. Pas de désactivation, pas d’assouplissement de ce test.

### Contre-épreuve une fois le contenu fourni

Non lancée ici. Les filtres sont attachés à chaque tâche :

```
gradle --dependency-verification=strict --no-daemon --console=plain :anatomy-v2:test --tests com.programmesport.anatomy.ExerciseAnatomyTest :experience-2027:test --tests com.programmesport.experience.pedagogy.Family12Test.everyExerciseHasNamedEquipmentMusclesByRoleAndOwnNamesOnly
```

## 3. PR à recevoir à côté de ces deux échecs

### #123 — quatre tests périmés

[#123](https://github.com/paulhug/programme-sport/pull/123), branche `oki1/fix-tests-perimes-20261019`, commit `a3f6690700556fd3b59c853aca9b01ee0447b0bb`, base `086d0ff3`.

Quatre fichiers :

- `app-ui/src/test/kotlin/com/programmesport/adaptive/HealthMappingTest.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OfflineMapJourneyTest.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/UiJourneyTest.kt`
- `experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/PedagogyTest.kt`

`UiJourneyTest.lexiconSearchIgnoresAccentsAndReturnsFromTheLinkedExercise` n’a été rejoué qu’en exécution filtrée (1/1, XML `2026-10-19T12:30:38.598Z`). La classe porte `@Config(sdk = [34, 35, 36])` sur `086d0ff3`. La classe complète reste à rejouer au SHA de réception.

### #124 — GPX long

[#124](https://github.com/paulhug/programme-sport/pull/124), branche `oki1/fix-long-gpx-troncon-court`, commit `5ab53fbe8e38ed242f650f4fbc1d1cfae735f667`, base `086d0ff3`.

Fichiers : `engine-core/src/main/kotlin/com/programmesport/LongGpx.kt`, `engine-core/src/test/kotlin/com/programmesport/LongGpxReceptionSafetyTest.kt`, `app-ui/src/test/kotlin/com/programmesport/adaptive/LongGpxSafJourneyTest.kt`.

Le XML SAF 2/2 lu alors (`tests=2`, `failures=0`, `2026-10-19T12:28:27.774Z`) a été écrasé par la campagne des tests périmés. Il n’est pas dans le dépôt. Le journal qui fait foi est `docs/evidence/oki1/qualification-beta-20261019/correctif-gpx/saf4.txt` : les deux méthodes `LongGpxSafJourneyTest` démarrées, aucune ligne FAILED, `BUILD SUCCESSFUL in 51s`, `EXIT:0` (fenêtre du reçu 14:27:42–14:28:33 +0200). À rejouer au SHA de réception.
