# Reçu Oki : qualification de la PR #112 au SHA exact 57461b2c

**SHA Codex testé : `57461b2c2de6181fe8929615a37bb8034aafee0d`** (`codex/beta-convergence-20261019`). Tête distante revérifiée à 03:09 (heure de Paris).

Têtes intermédiaires **dépassées et non qualifiées séparément** : `74c4b8c7` et `64ea8d08` (ne compilaient pas, voir le reçu `qualif-codex-pr112-64ea8d08`), puis `60fba80a`, `95e88ee4`, `664f8f11`, `ff5b7467` et `26453e8e`.

## Verdict

Au SHA exact, la compilation stricte passe et toutes les campagnes ciblées sur les raccords sont vertes, à l'exception de 8 échecs. Aucun ne vient d'un raccord #112 : 5 font partie des 14 hérités et 3 échecs Experience existaient déjà à `8eab4968`. Les défauts D-112-01 à D-112-04 relevés à 64ea8d08 sont **fermés dans le code de Codex** :
- D-112-01 par `664f8f11`, qui rétablit la borne `from` avec la même sémantique que le correctif #114 ;
- D-112-02 à D-112-04 par la réception, blob pour blob, des trois tests de #115.

**La bêta n'est pas prête.** Samsung n'est pas compilé, l'instrumenté est un émulateur et non un Galaxy, et des échecs hérités restent ouverts.

## Réutilisation de 64ea8d08 (`REUTILISATION-64ea8d08.txt`)

Le diff `64ea8d08..57461b2c` touche 38 fichiers de code (port Sport #113, OnDemandWords, ChainedSession, Progrès, SessionChange, tests). Il **ne touche aucun** des fichiers suivants :
- les fichiers des preuves conservées : #110 et #111 identiques blob pour blob, Outdoor #102, DST du labo #27 (`0197fd07`), pack `base-fr` et `EncryptedBackup` à `ITERATIONS = 600_000` ;
- `data-local` et `androidTest`.

**La vérification de conservation faite à 64ea8d08 est donc réutilisée telle quelle**, sans être refaite. Les campagnes JVM et Robolectric ciblées ont, elles, été **réexécutées au SHA exact**. Elles avaient été lancées avant la consigne de ne tester que le diff, et leur coût restait borné.

## Résultats par priorité et par niveau, au SHA exact 57461b2c

Gradle 9.6.0, `--dependency-verification=strict --no-daemon`. JDK 17 pour la compilation et la JVM, `SPORT_TEST_JAVA_HOME` JDK 21 pour Robolectric. Une campagne à la fois sous `/workspace/QUALIF-LOCK`. Les commandes sont dans le `command.txt` de chaque dossier et dans `run-5746.sh` et `lib.sh`. Les XML sont dans `P*/xml/`.

| Priorité | Niveau | Résultat |
|---|---|---|
| 1. Compilation | compilé | **OK** : 17 modules, unitaires, et androidTest de `data-local` et `app-ui` ; APK debug de test construites (`P1`, `P7`) |
| 1. Catalogue | JVM | `:content:test` 3/3, `EngineTest` 37/37 (dont `contentIntegrityAndCompleteness`), empreinte `base-fr` valide |
| 2. Planning | Robolectric + JVM | 28/28 : `PlanningDstBoundaryTest` 6/6, `PlanningCivilCorrectionJourneyTest` 1/1, `PlanningUndoReceiptJourneyTest` 3/3, `PlanningJourneyTest` 4/4, `PlanningSheetReachability(Small)Test` 2/2, `OutdoorPlanning2027JourneyTest` 12/12 ; JVM `SportPlanner*` 52/52 |
| 3. Tractions | Robolectric + JVM | `FirstPullupProgramJourneyTest` **16/16 sur 4 passages** ; `FirstPullupFeedbackTest` 7/7, `FirstPullupAssessmentUiTest` 3/3, `FirstPullupJournalTest` 1/1, `SportLab46PersistenceTest` 2/2, `Programs2027PlatformJourneyTest` 2/2 ; JVM `FirstTrainingTest` 8/8 |
| 4. Santé v2 | JVM | `HealthSyncTest` 26/26, `BackfillLedgerTest` 8/8, autres classes Santé Experience 68/68 |
| 4. Santé v2 | Robolectric | 47/47 : `HealthBackfillV2PersistenceTest` 9/9, `HealthBackfillHostTest` 3/3, `HealthRecentReadStoreTest` 5/5, `HealthPlatformStoreTest` 16/16, `HealthSync2027JourneyTest` 5/5, `HealthSyncIntegrationTest` 6/6, `HealthPortable*` 3/3 |
| 4. Samsung | — | **non compilé** : l'AAR officiel 1.1.0 (`-PsamsungSdkAar`) est absent de cette machine et n'est pas versionné ; rien n'a été téléchargé. `HealthConnectDataImportTest` et `SamsungPendingImportTest` (`samsungTest`) ne sont pas exécutés |
| 5. Outdoor | JVM | `OutdoorTimezoneTest` 6/6, `ActivityCivilTimeTest` 1/1, `OutdoorJournalContractTest` 4/4, `OutdoorRecordingJournalTest` 8/8, `OutdoorCivilPresentationTest` 2/2 |
| 5. Outdoor | Robolectric | `OutdoorCivilDateJourneyTest` 2/2, `OutdoorRecordingRuntimeTest` 8/8, `OutdoorTraceBackupTest` 6/6, `OutdoorRestorePublicationTest` 2/2, `EncryptedBackupIntegrationTest` 6/6, `OutdoorJournalJourneyTest` 13/13, `OutdoorGuidanceExperienceBindingTest` 1/1 |
| 6. Communs | JVM | `ConvergedSettingsTest` 1/1, `SportNamesTest` 2/2, `ProgressPeriodBoundaryTest` 3/3, `ProgressUniverseTest` 4/4, `OnDemandWordsTest` 9/9, `SessionStopTest` 3/3, `CwEngines002*` 45/45, `FreeRunGoalProgressTest` 13/13, `ActivityFormCorrectionTest` 3/3 |
| 6. Communs | Robolectric | `ActivityFormIntegrityJourneyTest` 2/2, `SportConvergenceJourneyTest` 3/3, `SportNamesConvergenceTest` 2/2, `ProgressRhythm2027JourneyTest` 2/2, `ActivityTimestampJourneyTest` 4/4, `SessionChange*` 31/31, `Training2027JourneyTest` 9/9, `OnDemandJournalStartTest` 1/1, `Multisport49HostTest` 4/4, `SportLab46LoadUiTest` 1/1 |

**Totaux :**
- **JVM 476/479** : les 3 échecs Experience existaient avant l'assemblage.
- **Robolectric 261/266** : les 5 échecs font partie des 14 hérités. Ce total compte les 4 cas de `FirstPullupProgramJourneyTest` sur 4 passages.

INSTRUMENTE_PLACEHOLDER

## Échecs classés un par un

**Les 14 hérités** (reçu Outdoor #102), comparés aux XML de `cc56fc68` :
- **8 ne se reproduisent plus** : `EnduranceProgressTest.knownDistance…`, `EngineTest.contentIntegrityAndCompleteness`, `CapacitiesJourneyTest` (1), `PedagogyInventoryPlatformTest` (2), `PedagogyResources2027Test` (1), `PerformanceReviewJourneyTest` (2).
- **1 a été fermé par réalignement de l'assertion par Codex** : `SessionChangeTest.onlyEngineSportsAreSelectable…`. Dans `60fba80a`, l'assertion attend désormais les 9 sports dotés d'un moteur au lieu de 3 ; la production n'est pas modifiée par ce test. C'est une décision de produit de Codex, à confirmer par le propriétaire.
- **5 échouent à l'identique** :
  - `HealthMappingTest.manifestDeclares…` : `FOREGROUND_SERVICE_LOCATION` en plus de la liste attendue ;
  - `OfflineMapJourneyTest.downloadClose…` : « 2 objets » ;
  - `UiJourneyTest.lexiconSearchIgnoresAccents…` ×3 : `exercise-sketch` présent.

  Ils ne sont pas attribués à #112 et ne sont pas masqués.

**Trois échecs Experience hors des 14** :
- `OutdoorRouteTest.durationMetadata…` (l. 32) ;
- `Family12Test.everyExercise…` (« swim_freestyle : muscles ») ;
- `PedagogyTest.everyPrescribed…` (201 attendus, 202 obtenus).

Ils sont identiques à `91521b3c` et à `8eab4968` (témoins dans le reçu 64ea8d08), donc antérieurs aux raccords #112. Leur origine n'a pas été bissectée.

## Défauts de cette PR

| Id | Statut à 57461b2c | Cause | Propriétaire |
|---|---|---|---|
| D-112-01 compilation `ProgressUniverse` | **fermé** (`664f8f11`) | `7a47fe1b` avait supprimé `val from` | Codex |
| D-112-02 `OutdoorCivilDateJourneyTest:44` | **fermé** (#115 reçu) | Text fusionné : il faut `useUnmergedTree` | Codex |
| D-112-03 `ActivityFormIntegrityJourneyTest:27` | **fermé** (#115 reçu) | l'assertion visait le Text et non le bouton | Codex |
| D-112-04 `HealthBackfillV2PersistenceTest:35` | **fermé** (#115 reçu) | page incomplète sans jeton dans la fixture | Codex |

Aucun nouveau défaut n'a été démontré à 57461b2c. Les PR draft #114 et #115 ne sont plus nécessaires, puisque leur contenu est reçu.

## Limites de vérification

- **Galaxy physique : non testé.** One UI, Samsung Health réel et Health Connect réel ne sont pas testés.
- La variante Samsung n'est pas compilée, faute d'AAR officiel sur la machine.
- Les campagnes visent les raccords, pas une suite générale : les classes non listées ne sont pas couvertes.
- Robolectric n'est ni ART ni SQLCipher natif. Sous TCG, les durées ne sont pas des mesures d'appareil.
- Aucune Release, signature utilisateur, APK utilisateur, fusion, ni changement de dépendance ou de secret.
