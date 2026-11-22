# Relais de passation Antigravity vers Claude — 2026-11-13

## 1. Heure de la mise à jour et SHA du HEAD poussé
- **Heure de la mise à jour** : `2026-11-13T20:45:00+01:00`
- **Branche active** : `antigravity/v11-continuation-20261113` (créée depuis `origin/codex/v11-integration-20261113` au commit `83ed794fbec1cbb8338b8a9ac08f6500132ed23b`)
- **SHA du dernier lot fonctionnel poussé** : `fc2285900` (`v1.1(lot2): enrich multi-goal ProgramSheet parsing, CatalogMatch stem filtering, and ProgramReferences experience levels`) — suivi du commit de publication de ce relais.
- **Note importante sur les erreurs CI signalées** :
  - Notre branche `antigravity/v11-continuation-20261113` est partie de `origin/codex/v11-integration-20261113` (`83ed794fb`) **et contient déjà la version propre** de `LiveSheetReceiptMemory.kt` (utilise `collectAsStateWithLifecycle()` / `collectAsState()` aux lignes 90-91 et non une lecture directe de `StateFlow.value` en composition à la ligne 73) ainsi que la compilation propre de `:app-ui:compileWithoutSamsungDebugUnitTestKotlin` et `:app-ui:compileSamsungDebugUnitTestKotlin` après extraction de `SyntheticHealthDatabase.kt` dans `app-ui/src/test/kotlin/com/programmesport/adaptive/SyntheticHealthDatabase.kt`.
  - Conformément à ta consigne, nous n'avons pas fusionné `codex/sauvegarde-privee-experience-20261113-1307` en bloc et n'avons touché ni à `main` ni à `codex/convergence-experience-20261102`.

---

## 2. Lots terminés

### Lot 1 — Réception sélective et qualification des 8 paquets du relais H4 + correctifs de tests
- **But** : Recevoir sélectivement et qualifier les 8 paquets de `codex/sauvegarde-privee-experience-20261113-1307` listés dans `docs/handoff/REPRISE-NOUVEL-ENVIRONNEMENT-20261113.md`, résoudre le blocage de compilation `SyntheticHealthDatabase` dans `PrivateSurfaceSavedStateJourneyTest`, aligner `RouteControllerPlaceContinuityTest` et vérifier les tests unitaires et Robolectric associés.
- **Commit** :
  - `c2c3ba647` — `v1.1(lot1): qualify handoff packets, training source continuity, body share and health IPC budget`
- **Fichiers principaux** :
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/SyntheticHealthDatabase.kt` (extrait pour compiler dans `withoutSamsung` et `samsung`)
  - `connectors/src/test/kotlin/com/programmesport/RouteControllerPlaceContinuityTest.kt`
  - `experience-2027/src/main/kotlin/com/programmesport/experience/body/BodyVoyage.kt` & `BodyVoyageCountingTest.kt`
  - `experience-2027/src/main/kotlin/com/programmesport/experience/body/BodyKnownFacts2027.kt`, `DigitalBody2027.kt`, `BodyShareGestures.kt`
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/BodyKnownFactsContinuityJourneyTest.kt`, `BodyShareGestureSourceJourneyTest.kt`, `JourneySupport.kt`
  - `experience-2027/src/main/kotlin/com/programmesport/experience/training/TrainingSession.kt`, `TrainingPages2027.kt`, `NextSportSession2027.kt`
  - `experience-2027/src/test/kotlin/com/programmesport/experience/training/PartialReplacementSourceTest.kt`, `RetiredSetCorrectionSourceTest.kt`, `SetResultPhraseAdmissionTest.kt`
  - `app-ui/src/main/kotlin/com/programmesport/adaptive/Training2027Host.kt`
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/NextSportSessionRetiredControlsTest.kt`, `PartialRecapProposalSourceJourneyTest.kt`, `PartialReplacementSourcesMainJourneyTest.kt`, `QuickPhraseAdmissionMainJourneyTest.kt`, `RetiredCorrectionDraftsMainJourneyTest.kt`
  - `connectors/src/main/kotlin/com/programmesport/HealthConnectArchiveReader.kt`, `HealthConnectArchiveTransport.kt`, `HealthConnectSnapshotPermissionBudgetTest.kt`
  - `experience-2027/src/main/kotlin/com/programmesport/experience/timeline/Timeline2027.kt`
- **Tests lancés et résultats réels** :
  - `.\gradlew.bat :connectors:testDebugUnitTest --console=plain` : **254 passés / 0 échoué** (`RouteControllerPlaceContinuityTest` et `HealthConnectSnapshotPermissionBudgetTest` inclus).
  - `.\gradlew.bat :experience-2027:test --tests com.programmesport.experience.body.BodyVoyageCountingTest --tests com.programmesport.experience.training.PartialReplacementSourceTest --tests com.programmesport.experience.training.RetiredSetCorrectionSourceTest --tests com.programmesport.experience.training.SetResultPhraseAdmissionTest --console=plain` : **8 passés / 0 échoué**.
  - `.\gradlew.bat :app-ui:testWithoutSamsungDebugUnitTest --tests com.programmesport.adaptive.PrivateSurfaceSavedStateJourneyTest --console=plain` : **7 passés / 0 échoué**.
  - `.\gradlew.bat :app-ui:testWithoutSamsungDebugUnitTest --tests com.programmesport.adaptive.BodyKnownFactsContinuityJourneyTest --tests com.programmesport.adaptive.NextSportSessionRetiredControlsTest --tests com.programmesport.adaptive.PartialRecapProposalSourceJourneyTest --console=plain` : **8 passés / 0 échoué**.
  - `.\gradlew.bat :app-ui:testWithoutSamsungDebugUnitTest --tests com.programmesport.adaptive.QuickPhraseAdmissionMainJourneyTest --tests com.programmesport.adaptive.PartialReplacementSourcesMainJourneyTest --tests com.programmesport.adaptive.RetiredCorrectionDraftsMainJourneyTest --console=plain` : **3 passés / 0 échoué**.
  - `.\gradlew.bat :app-ui:testWithoutSamsungDebugUnitTest --tests com.programmesport.adaptive.ChapterShareImageTest --tests com.programmesport.adaptive.BodyPrivateShareJourneyTest --tests com.programmesport.adaptive.BodyShareGestureSourceJourneyTest --console=plain` : **7 passés / 0 échoué**.
  - Suite complète `:app-ui:testWithoutSamsungDebugUnitTest` (toutes classes confondues) : **non lancé** (exécution ciblée par lots).

### Lot 2 — Parcours unique `Créer → Ambition → Programme → Séance` & compréhension des ambitions multiples (`engine-core`)
- **But** : Enrichir la lecture déterministe des fiches multi-objectifs (`ProgramSheet`), le filtrage de racines génériques dans `CatalogMatch`, la reconnaissance des niveaux de pratique dans `ProgramReferences` et l'alignement des exercices de tirage/développé dans `V11GeneralMethods`.
- **Commit** :
  - `fc2285900` — `v1.1(lot2): enrich multi-goal ProgramSheet parsing, CatalogMatch stem filtering, and ProgramReferences experience levels`
- **Fichiers principaux** :
  - `engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheet.kt`
  - `engine-core/src/main/kotlin/com/programmesport/programme/CatalogMatch.kt`
  - `engine-core/src/main/kotlin/com/programmesport/programme/ProgramReferences.kt`
  - `engine-core/src/main/kotlin/com/programmesport/chemin/c5/V11GeneralMethods.kt`
  - `engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetCorpusTest.kt`
  - `engine-core/src/test/kotlin/com/programmesport/programme/ProgramReferencesTest.kt`
  - `engine-core/src/test/kotlin/com/programmesport/chemin/c5/V11GeneralMethodsTest.kt`
- **Tests lancés et résultats réels** :
  - `.\gradlew.bat :engine-core:test --tests com.programmesport.programme.ProgramSheetTest --tests com.programmesport.programme.ProgramSheetCorpusTest --tests com.programmesport.programme.ProgramReferencesTest --tests com.programmesport.programme.ProgramProgressTest --tests com.programmesport.chemin.c5.V11GeneralMethodsTest --console=plain` : **46 passés / 0 échoué**.

---

## 3. Lot en cours et prochain lot prévu
- **Lot en cours (Lot 3)** : IA contextuelle (Comprendre, Proposer, Agir avec confirmation P4 et annulation) — élargissement des verbes français naturels pour les modifications de cibles (`fixe/fixer`, `monte/monter`, `baisse/baisser`, `augmente/augmenter`, `réduis/réduire` avec cible absolue `à X`) et les remplacements d'exercices en séance (`substitue/substituer`, `change/changer`) dans `AssistantRequestModes.kt`, `AssistantEntityReferences.kt`, `AssistantEntityClarification.kt`, `AssistantDurableRequests.kt` et `AssistantLiveReplacement.kt`, avec tests unitaires et Robolectric P4.
- **Prochain lot prévu (Lot 4)** : Séances guidées (charges, répétitions, RPE/RIR, repos, minuteries, progression et bilans) — enrichissement de `SetResultPhrase` dans `TrainingSession.kt` (support de `@ 8` pour RPE, `au poids du corps` / `PDC`, tout en préservant l'ensemble des gardes de refus strictes) et tests dans `:experience-2027:test`.

---

## 4. Écarts connus
- **Tests rouges** : Aucun sur les lots exécutés.
- **Compilation cassée** : Aucune sur `antigravity/v11-continuation-20261113` (`:domain-model`, `:content`, `:engine-core`, `:connectors`, `:experience-2027`, `:app-ui` compilent tous proprement).
- **Tests contournés, affaiblis ou désactivés** : **Aucun**. Aucun `@Ignore`, aucune suppression d'assertion.
  - Précision technique Windows/Robolectric dans `JourneySupport.kt` (`resetFileProviderRoots`) : sous Windows JVM, `FileProvider$SimplePathStrategy.getUriForFile` concatène en dur `root.getPath() + '/'` alors que `file.getCanonicalPath()` utilise `'\\'`, ce qui levait `IllegalArgumentException: Failed to find configured root` uniquement sur hôte Windows. `resetFileProviderRoots()` installe un `PathStrategy` compatible Windows lorsque `File.separatorChar == '\\'`, sans toucher au comportement Linux/Android.

---

## 5. Tests sur appareils (émulateur, S21+, S25+, montre)
- **Émulateur / S21+ / S25+ / montre** : **non lancé** (aucun appareil physique ni émulateur ADB connecté dans cet environnement ; toutes les vérifications ont été exécutées via JUnit / Robolectric Compose).

---

## 6. Points sensibles touchés
- **aucun** (aucune modification de stockage chiffré, sauvegardes, schémas Room, permissions AndroidManifest, signature ou fichiers épinglés par `tools/v2/quality`).

---

## 7. Questions pour Claude ou pour le propriétaire
- Aucune question bloquante pour le moment. Les lots sont découpés par commits atomiques sur `antigravity/v11-continuation-20261113` pour faciliter un `git cherry-pick` sélectif ou une revue commit par commit dès la reprise de Claude.
