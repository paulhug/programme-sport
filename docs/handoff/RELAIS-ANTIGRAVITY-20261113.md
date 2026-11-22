# Relais de continuation V1.1 — Antigravity (`antigravity/v11-continuation-20261113`)

**Date de mise à jour** : 2026-11-13
**Branche de référence initiale** : `origin/codex/v11-integration-20261113` (`83ed794fbec1cbb8338b8a9ac08f6500132ed23b`)
**Branche active de continuation** : `antigravity/v11-continuation-20261113`
**Règle respectée** : Aucune fusion vers `main` ni vers `codex/v11-integration-20261113`. Réception sélective et vérifiée uniquement.

---

## Lot 1 — Réception sélective et qualification complète des 8 paquets du relais H4 + correctifs de tests

### Fonctionnalités et correctifs livrés
1. **Extraction de `SyntheticHealthDatabase` dans `app-ui/src/test`** (`app-ui/src/test/kotlin/com/programmesport/adaptive/SyntheticHealthDatabase.kt`) :
   - Permet la compilation et l'exécution de `PrivateSurfaceSavedStateJourneyTest` dans la variante `withoutSamsung` comme dans la variante `samsung` (corrige le point 1 du relais H4).
2. **Continuité du libellé désambiguïsé dans `RouteControllerPlaceContinuityTest`** (`connectors/src/test/kotlin/com/programmesport/RouteControllerPlaceContinuityTest.kt`) :
   - Alignement avec `RouteGeography.disambiguate` dans `RouteService.search` (`"Lieu nouveau — Ville synthétique, France"`).
3. **`v11-body-voyage-counting-qualified-20261113`** (`BodyVoyage.kt`, `BodyVoyageCountingTest.kt`) :
   - Déduplication des séances guidées déjà représentées par une activité mesurée dans une période de `BodyVoyage`.
4. **`v11-body-known-continuity-ready-20261113`** (`BodyKnownFacts2027.kt`, `DigitalBody2027.kt`, `BodyKnownFactsContinuityJourneyTest.kt`) :
   - Continuité factuelle du panneau « Ce qui est connu » du Corps numérique pendant les recalculs et changements de filtre.
5. **`v11-body-share-cancel-ready-20261113`** (`BodyShareGestures.kt`, `DigitalBody2027.kt`, `BodyShareGestureSourceJourneyTest.kt`) :
   - Liaison stricte du geste d'annulation/fermeture de `BodyShareSheet` au propriétaire RAM (`PrivateImageShareOwner`) et à sa révision de cycle de vie.
   - Adaptation de `resetFileProviderRoots()` dans `JourneySupport.kt` pour la résolution canonique multi-plateforme (Linux/Windows) sous Robolectric.
6. **`v11-partial-replacement-source-ready-20261113` & `v11-retired-correction-source-ready-20261113`** (`TrainingSession.kt`, `TrainingPages2027.kt`, `PartialReplacementSourceTest.kt`, `RetiredSetCorrectionSourceTest.kt`, `PartialReplacementSourcesMainJourneyTest.kt`, `RetiredCorrectionDraftsMainJourneyTest.kt`) :
   - Préservation des séries déjà validées sur un mouvement remplacé en cours de séance (`retired`), édition/correction de la source retirée sans écraser le brouillon du nouveau mouvement, persistance à la rotation d'écran.
7. **`v11-phrase-admission-wip-20261113`** (`TrainingSession.kt`, `TrainingPages2027.kt`, `SetResultPhraseAdmissionTest.kt`, `QuickPhraseAdmissionMainJourneyTest.kt`) :
   - Admission stricte de la saisie rapide d'une série en français (`SetResultPhrase`), refus explicite des suffixes numériques invalides, négations ou plages ambiguës sans réutiliser d'aperçu obsolète.
8. **`v11-partial-recap-proposal-ready-20261113`** (`NextSportSession2027.kt`, `Training2027Host.kt`, `NextSportSessionRetiredControlsTest.kt`, `PartialRecapProposalSourceJourneyTest.kt`) :
   - Révocation immédiate des propositions `NextSportSession2027` obsolètes lorsque la cible d'un objectif change, qu'une série est corrigée ou retirée, ou que le composant est démonté.
9. **`v11-health-permission-ipc-ready-20261113`** (`HealthConnectArchiveReader.kt`, `HealthConnectArchiveTransport.kt`, `HealthConnectSnapshotPermissionBudgetTest.kt`) :
   - Budget d'appel unique `getGrantedPermissions()` par instantané d'archive Health Connect.
10. **Continuité narrative `PeriodStory`** (`Timeline2027.kt`) :
    - `rememberScopedNarration` évitant d'afficher un récit périmé lors d'un changement de période.

### Validations exécutées (100 % VERT)
- `:connectors:testDebugUnitTest` (254 tests) : **PASS**
- `:experience-2027:test` (`BodyVoyageCountingTest`, `PartialReplacementSourceTest`, `RetiredSetCorrectionSourceTest`, `SetResultPhraseAdmissionTest`) : **PASS**
- `:app-ui:testDebugUnitTest` :
  - `PrivateSurfaceSavedStateJourneyTest` (7 tests) : **PASS**
  - `BodyKnownFactsContinuityJourneyTest` (5 tests) : **PASS**
  - `BodyShareGestureSourceJourneyTest` (3 tests) : **PASS**
  - `BodyPrivateShareJourneyTest` (2 tests) : **PASS**
  - `ChapterShareImageTest` (2 tests) : **PASS**
  - `NextSportSessionRetiredControlsTest` (2 tests) : **PASS**
  - `PartialRecapProposalSourceJourneyTest` (1 test) : **PASS**
  - `PartialReplacementSourcesMainJourneyTest` (1 test) : **PASS**
  - `QuickPhraseAdmissionMainJourneyTest` (1 test) : **PASS**
  - `RetiredCorrectionDraftsMainJourneyTest` (1 test) : **PASS**

---

## Lot 2 — Parcours unique `Créer → Ambition → Programme → Séance` & compréhension des ambitions multiples (`engine-core`)

### Fonctionnalités et correctifs livrés
1. **`ProgramSheet` (`engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheet.kt`)** :
   - Prise en charge directe de `strict press` / `overhead press` (`strict_press`) et `rowing (à la) barre` / `tirage (à la) barre` (`bar_row`) dans `parseWithCalendar` et `splitComposed`.
   - Lecture des fourchettes de progression avec charge (`passer de 60 kg à 100 kg au développé couché`, `de 80 à 120 kg au squat`).
   - Reconnaissance des niveaux de départ déclarés avec `départ (à) X`, `de base X`, `je soulève X` pour les exercices avec charge et au poids du corps (`objectif 20 tractions, départ 5`).
2. **`CatalogMatch` (`engine-core/src/main/kotlin/com/programmesport/programme/CatalogMatch.kt`)** :
   - Ajout de la racine 6 lettres `"soulev"` dans `VAGUE` pour éviter que le verbe conjugué « je soulève 45 kg » ne soit confondu avec la variante catalogue « Soulevé de terre sumo ».
3. **`ProgramReferences` (`engine-core/src/main/kotlin/com/programmesport/programme/ProgramReferences.kt`)** :
   - Reconnaissance élargie du niveau de pratique en français naturel : `je débute`, `novice`, `arrêté depuis X an(s)`, `arrêté depuis quelques semaines/mois`, `X fois par semaine`.
4. **`V11GeneralMethods` (`engine-core/src/main/kotlin/com/programmesport/chemin/c5/V11GeneralMethods.kt`)** :
   - Alignement des motifs `rowing (à la) barre` / `tirage (à la) barre` avec `ProgramSheet`.

### Validations exécutées (100 % VERT)
- `:engine-core:test` (`ProgramSheetTest`, `ProgramSheetCorpusTest`, `ProgramReferencesTest`, `ProgramProgressTest`, `V11GeneralMethodsTest`) : **PASS**

---

## Prochains lots en cours sur `antigravity/v11-continuation-20261113`
- **Lot 3** : IA contextuelle (Comprendre, Proposer, Agir avec confirmation P4 et annulation) — élargissement des formulations françaises naturelles d'intention (`AssistantEntityClarification`, `AssistantDurableRequests`, `AssistantProgramRequests`, `AssistantLiveReplacement`).
- **Lot 4** : Séances guidées (charges, répétitions, RPE, repos, minuteries, progression et bilans).
- **Lot 5** : Outdoor (demandes naturelles d'itinéraires, dénivelé/boucle/allure, résilience hors ligne) & robustesse.
