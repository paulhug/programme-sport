# Reçu Oki — qualification de la PR #112 (convergence bêta Android)

**SHA Codex qualifié : `64ea8d084c8b7e008070da59a50b505564996315`** (`codex/beta-convergence-20261019`).
Tête annoncée `74c4b8c7` vérifiée à 02:19 (heure de Paris), puis dépassée à 02:25 par `64ea8d08`, qui ne change que `docs/`, `tools/beta-convergence/` et `HANDOFF.md` : le code est identique. Le résultat à 74c4b8c7 est conservé et marqué dépassé (`depasse-74c4b8c7-P1-compilation/`).

## Verdict

**64ea8d08 n'est pas qualifiable : il ne compile pas.** `:experience-2027:compileKotlin` échoue, donc `app-ui` et toutes ses cibles (unitaires, Robolectric, androidTest) ne peuvent être construites. Aucun test JVM, Robolectric ou instrumenté ne peut être attribué au SHA Codex. **La bêta n'est pas prête.**

Tous les résultats ci-dessous, hors compilation, ont été obtenus sur des **branches diagnostiques Oki** et **ne qualifient pas 64ea8d08** :
- `grok/fix-codex-pr112-64ea8d08-progression` @ `24f471a6` : 64ea8d08 + une ligne (D-112-01), PR draft #114 ;
- `grok/fix-codex-pr112-64ea8d08-tests` @ `6932b26a` : 24f471a6 + trois assertions de tests (D-112-02 à 04), PR draft #115.

## Conservation des preuves antérieures (`conservation/CONSERVATION.txt`)

- **#110 et #111** : les commits ne sont pas ancêtres (réception par cherry-pick sélectif `64cc4b32`, `088b9a8a`), mais **les 7 fichiers de code sont identiques blob pour blob** à `9f43bf42` et `614da4bd` (`SportPlanningScreen.kt`, `PlanningCivilCorrectionJourneyTest`, `PlanningSheetReachabilityTest`, `PlanningSheetSupport`, `PlanningUndoReceiptJourneyTest`, `FirstPullupProgramJourneyTest`, `FirstTrainingTest`).
- **Outdoor #102** : `318cb3ee` est ancêtre. 52 des 61 fichiers de code sont identiques ; les 9 autres ne sont modifiés que par `cd425a95` (déjà qualifié en #106), `5a20352b`, `7a47fe1b` (date civile, deux lignes dans `OutdoorRecordingRuntime`) et `74c4b8c7` (noms de sport).
- **DST labo #27 (`0197fd07`)** : `CivilInstant.kt` d26dbaaf, `SportPlannerDstTest` 0b354096 et `SportPlannerCivilTimePolicyTest` bd25b174 sont identiques ; `SportPlanner.kt` n'a changé que par `b8855496`, déjà qualifié.
- **Pack de contenu** : l'empreinte calculée de `base-fr.json` est égale à `base-fr.sha256` (`f3a3723e…`). `EncryptedBackup.ITERATIONS = 600_000` est inchangé.

## Résultats par priorité

Environnement : Gradle 9.6.0, `--dependency-verification=strict --no-daemon`, JDK 17 pour compiler et pour la JVM, `SPORT_TEST_JAVA_HOME` JDK 21 pour Robolectric (SDK 36/34), `ANDROID_HOME=/home/box/android-sdk`. Une campagne à la fois sous `/workspace/QUALIF-LOCK`. Commandes exactes : `command.txt` de chaque dossier ; scripts `lib.sh`, `run-all.sh`, `run-2.sh`.

| Priorité | Niveau | SHA | Résultat |
|---|---|---|---|
| 1. Compilation | compilé | **64ea8d08 (Codex)** | **ÉCHEC** : `ProgressUniverse.kt:147:46 Unresolved reference 'from'` ; les 14 modules JVM hors Experience, `connectors` et `data-local` (androidTest compris) compilent |
| 1. Compilation | compilé | 24f471a6 (diag.) | OK : 17 modules, unitaires et androidTest de `data-local` et `app-ui` (117 tâches) ; APK de test debug construites |
| 1. Catalogue | JVM | 24f471a6 (diag.) | `:content:test` 3/3 (`KnowledgePacksTest`, `ContentEvidenceTest`), `EngineTest` 37/37 dont `contentIntegrityAndCompleteness` |
| 2. Planning | Robolectric | 24f471a6 (diag.) | `PlanningDstBoundaryTest` 6/6, `PlanningCivilCorrectionJourneyTest` 1/1, `PlanningUndoReceiptJourneyTest` 3/3, `PlanningJourneyTest` 4/4, `PlanningSheetReachability(Small)Test` 2/2, `OutdoorPlanning2027JourneyTest` 12/12 ; JVM `SportPlanner*` 52/52 |
| 3. Tractions | Robolectric | 24f471a6 (diag.) | `FirstPullupProgramJourneyTest` **16/16 sur 4 passages**, `FirstPullupFeedbackTest` 7/7, `FirstPullupAssessmentUiTest` 3/3, `FirstPullupJournalTest` 1/1, `SportLab46PersistenceTest` 2/2, `Programs2027PlatformJourneyTest` 2/2 ; JVM `FirstTrainingTest` 8/8 |
| 4. Santé v2 | JVM | 24f471a6 (diag.) | `HealthSyncTest` 26/26, `BackfillLedgerTest` 8/8, autres Santé Experience 68/68 |
| 4. Santé v2 | Robolectric | 24f471a6 → 6932b26a | `HealthBackfillV2PersistenceTest` 8/9 → **9/9** (D-112-04) ; `HealthBackfillHostTest` 3/3, `HealthRecentReadStoreTest` 5/5, `HealthPlatformStoreTest` 16/16, `HealthSync2027JourneyTest` 5/5, `HealthSyncIntegrationTest` 6/6, `HealthPortable*` 3/3 |
| 4. Samsung | — | — | **non compilé** : l'AAR officiel 1.1.0 (`-PsamsungSdkAar`, 501 608 octets, sha256 f5d3d83c…) est absent de cette machine (`/tmp/samsung-sdk` inexistant, aucun fichier correspondant). Il n'est pas versionné dans le dépôt ; rien n'a été téléchargé. `HealthConnectDataImportTest` et `SamsungPendingImportTest` (source `samsungTest`) ne sont donc pas exécutés |
| 5. Outdoor | JVM | 24f471a6 (diag.) | `OutdoorTimezoneTest` 6/6, `ActivityCivilTimeTest` 1/1, `OutdoorJournalContractTest` 4/4, `OutdoorRecordingJournalTest` 8/8, `OutdoorCivilPresentationTest` 2/2 |
| 5. Outdoor | Robolectric | 24f471a6 → 6932b26a | `OutdoorCivilDateJourneyTest` 1/2 → **2/2** (D-112-02) ; `OutdoorRecordingRuntimeTest` 8/8, `OutdoorTraceBackupTest` 6/6, `OutdoorRestorePublicationTest` 2/2, `EncryptedBackupIntegrationTest` 6/6, `OutdoorJournalJourneyTest` 13/13, `OutdoorGuidanceExperienceBindingTest` 1/1 |
| 6. Communs | JVM | 24f471a6 (diag.) | `ConvergedSettingsTest` 1/1, `SportNamesTest` 2/2, `ProgressRhythmTest` 2/2, `ProgressUniverseTest` 4/4, `ActivityFormCorrectionTest` 3/3 |
| 6. Communs | Robolectric | 24f471a6 → 6932b26a | `ActivityFormIntegrityJourneyTest` 1/2 → **2/2** (D-112-03) ; `SportConvergenceJourneyTest` 3/3, `SportNamesConvergenceTest` 2/2, `ProgressRhythm2027JourneyTest` 2/2, `ActivityTimestampJourneyTest` 4/4, `SessionChange*` 29/30 (hérité), `Multisport49HostTest` 4/4, `OnDemandJournalStartTest` 1/1, `SportLab46LoadUiTest` 1/1 |

Totaux à 24f471a6 : JVM 403/406 (3 échecs Experience antérieurs à l’assemblage) ; Robolectric 247/256, en comptant les 4 cas de `FirstPullupProgramJourneyTest` sur 4 passages (3 échecs D-112-02 à 04 et 6 hérités) ; après 6932b26a, les trois défauts D-112-02 à 04 sont fermés (21/21 sur les classes concernées et adjacentes).

## Défauts

| Id | Méthode, SHA | Résultat | Cause racine | Propriétaire | Témoin |
|---|---|---|---|---|---|
| **D-112-01 bloquant** | compilation stricte, 74c4b8c7 et 64ea8d08 | `Unresolved reference 'from'` | `7a47fe1b` supprime `val from` dans `ProgressUniverse.home` (passage au jour civil) sans adapter `exerciseLines(input, from)` | Codex (`7a47fe1b`) | `codex-64ea8d08/P1-compilation/gradle.log` ; correctif `24f471a6` (#114) |
| D-112-02 | Robolectric, 24f471a6 | `OutdoorCivilDateJourneyTest:44` ne trouve pas le nœud | l'heure du calendrier est un `Text` fusionné dans la ligne cliquable ; il faut `useUnmergedTree` | Codex (`7a47fe1b`, test jamais exécuté) | `diag-24f471a6/P4…` → `diag-6932b26a/T1…` |
| D-112-03 | Robolectric, 24f471a6 | `ActivityFormIntegrityJourneyTest:27` « is not enabled » | l'assertion vise le `Text` enfant du bouton, sans état ; même échec à `43e45046` | Codex (`cd425a95`) | idem ; XML `q106-43e4` |
| D-112-04 | Robolectric, 24f471a6 | `HEALTH_PAGE_VALIDATION_ERROR` | la fixture ajoute une page incomplète sans jeton suivant, refusée à juste titre par `ArchiveLimits.batch` (l. 114) | Codex (`91521b3c`, test jamais exécuté) | idem |

Aucun défaut de production n'est démontré dans les raccords Planning, Tractions, Santé, Outdoor ou Noms de sport, en dehors de D-112-01.

## Échecs antérieurs à l'assemblage, classés un par un

**Les 14 échecs hérités** (reçu Outdoor #102), rejoués à 24f471a6 et comparés aux XML de `cc56fc68` :
- **8 ne se reproduisent plus** : `EnduranceProgressTest.knownDistance…`, `EngineTest.contentIntegrityAndCompleteness`, `CapacitiesJourneyTest` (1), `PedagogyInventoryPlatformTest` (2), `PedagogyResources2027Test` (1), `PerformanceReviewJourneyTest` (2).
- **6 échouent à l'identique** (même message qu'à `cc56fc68`) :
  - `HealthMappingTest.manifestDeclares…` : `FOREGROUND_SERVICE_LOCATION` en plus ;
  - `OfflineMapJourneyTest.downloadClose…` : « 2 objets » ;
  - `SessionChangeTest.onlyEngineSportsAreSelectable…` : 9 sports au lieu de 3, inchangé malgré la table `SportNames` ;
  - `UiJourneyTest.lexiconSearchIgnoresAccents…` ×3 : `exercise-sketch` présent.

  Ils ne sont pas attribués à #112.

**Trois échecs Experience hors des 14** : `OutdoorRouteTest.durationMetadata…` (l. 32), `Family12Test.everyExercise…` (« swim_freestyle : muscles ») et `PedagogyTest.everyPrescribed…` (201 attendus, 202 obtenus). Ils échouent à l'identique à `91521b3c` et à `8eab4968` (`temoins-base/`), donc avant les raccords #112 ; leur origine n'a pas été bissectée. Ils ne sont ni masqués ni corrigés ici.

## Instrumenté Android

Non obtenu pour ce SHA. Essai 1 sur `grok-ps34` (AOSP API 34, TCG `-accel off`, jamais KVM, `emulator-5580`, APK de test construites à 24f471a6) : l'émulateur a été arrêté par le chien de garde QEMU (« hanging thread ») à 02:52 sous forte charge de l'hôte, avant tout cas exécuté (`instr-24f471a6-essai1-crash/`). Essai 2 interrompu volontairement à 03:01 avant les tests, parce que la tête est passée à `57461b2c`.

## Dépassement par 57461b2c

À 02:50, Codex publie `57461b2c`. Il reçoit les trois corrections de tests de #115, blob pour blob, et corrige D-112-01 à sa façon (`664f8f11`, borne civile des exercices, avec un nouveau `ProgressPeriodBoundaryTest`). Il ajoute aussi le port Sport #113 et OnDemandWords. **Ce reçu 64ea8d08 est donc dépassé.** La qualification reprend au SHA exact `57461b2c` sur `grok/qualif-codex-pr112-57461b2c` : compilation, JVM, Robolectric, puis instrumenté.

## Limites de vérification

- **Galaxy physique : non testé.** One UI, Samsung Health réel et Health Connect réel : non testés.
- Variante Samsung non compilée faute d'AAR officiel sur la machine.
- Aucun test n'a pu s'exécuter sur le SHA Codex : tous les résultats d'exécution portent sur 24f471a6 ou 6932b26a.
- Campagnes ciblées sur les raccords, pas de suite générale : les classes non listées ne sont pas couvertes par ce reçu.
- Robolectric n'est ni ART ni SQLCipher natif. Sous TCG, les durées instrumentées ne sont pas des mesures d'appareil.
- Aucune Release, signature utilisateur, APK utilisateur, fusion, ni changement de dépendance ou de secret.
