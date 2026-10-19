# Contrat de réception — portage canonique Sport (Android)

Branche : `grokbot3/sport-canonical-port`, créée depuis la convergence #106 `82461af4` (#106 **non modifiée**).
Source : `paulhug/programme-sport-lab` `grokbot3/sport-canonical-consolidation` (PR lab #35), contrat
`docs/contracts/SPORT-CANONICAL-RECEPTION.md` du laboratoire.

## Commits
1. `581b4fdf` — **golden Android historique** : matrice `CwEngines002Scenarios` (API héritées seulement) enregistrée sur
   l'arbre #106 inchangé (`golden-android-82461af4.txt.gz`, 2314 scénarios), avant tout portage.
2. `46484e4a` — portage 3-way des moteurs (SportReasons, StepPrescriptions, HyroxChain, SessionDurations, CooperEstimate,
   couches explain, correctifs #32, réception Grok).
3. `bc5a9676` — #24 : `RunningGoals.realizedObservations` + série `realized:run`.
4. docs (ce fichier, HANDOFF).

## Fichiers identiques au laboratoire (diff vide)
`SportReasons`, `StepPrescriptions`, `HyroxChain`, `SessionDurations`, `CooperEstimate`, `RunTrainingZones` (inchangé
depuis 82461af4), `HyroxPrograms`.

## Règles et chaînes Android conservées (non remplacées par le laboratoire)
- `RunTrainingZones` Android (`15a15423`) : Léger km/h→m/s, dernier palier entièrement réussi ; Cooper sans zone.
- Sortie longue : effort de course continu démontré (VERIFIED, sans conflit, ≤ 28 j, continuité ≠ pauses/trous) ou
  série MAIN de course confirmée — exposé dans `longRunGate` (la porte ne s'ouvre plus sur une continuité déclarée).
- Ruck : dernière sortie dont charge ET durée admissible (≥ seuil) sont démontrées.
- `CoachRecovery` : garde `ActivityFacts.isTrainingInput` + VERIFIED + sans conflit, reportée dans `relevance`
  (une activité observée non vérifiée = `PRACTICED_NOT_COUNTED`) ; `occurrences` = activités observées.
- `SessionOnDemand` : `LoadKind.EQUIPMENT_UNKNOWN` existant réutilisé (aucun doublon) ; rappel « masse non confirmée »
  typé `LOAD_REFERENCE_NOT_CONFIRMED` ; validation `HILLY_WALK` typée `SESSION_TYPE_NOT_APPLICABLE` avec la chaîne
  Android historique conservée (« Durée demandée invalide… », à revoir par Claude) ; prédicat `kind.sport == "strength"`.
- Libellés : corrections laboratoire (c) « la demande à la demande » et (d) « comfortable » **non portées** (Claude).
- `RunSessionsOnDemandTest` Android (399/455 s/km) conservé ; `SessionOnDemandRequest` : ordre Android, aucun
  changement de signature ; aucun Coach ni système de sérialisation ajouté ; aucun écran touché.

## Nouveaux appels disponibles côté Android (additifs, aucun écran ne les appelle encore)
`SessionOnDemand.proposeExplained` (`ExplainedProposal`), `RunSessionsOnDemand.explain` / `longRunGate` / `reference`,
`MultisportOnDemand.explain` / `volumeReference`, `HyroxPrograms.explain` / `eligibility`, `HyroxChain.of`,
`StepPrescriptions.of`, `SessionDurations.compare`, `CoachRecovery.occurrences` / `relevance`,
`CooperEstimate.estimate`, `RunningGoals.realizedObservations`.
Effet visible sans nouvel appel : `GoalProgress.series` ajoute la série `realized:run` pour un objectif de course
libre lorsqu'une course réalisée et admissible couvre exactement sa distance (les écrans qui prennent
`series(...).firstOrNull()` peuvent la recevoir en premier si elle est la plus récente).

## Golden Android (mesuré)
`scenarios=2314 unchanged=2153 a=123 b=26 f=12` (c, d, g, h = 0). Toute autre différence fait échouer
`CwEngines002GoldenTest`.

## Tests réellement exécutés sur ce portage (box, JDK 17 + JDK 21 tests, Gradle 9.6.0, `--dependency-verification=strict`, sans émulateur)
- Compilation : domain-model, engine-core, experience-2027, exercise-visual-2027 (tests), data-local (debug, unit,
  androidTest), app-ui (debug, unit, androidTest) : **succès**.
- `:engine-core:test` complet : 165 classes, **1474 tests, 0 échec**, 0 ignoré (dont FreeRunGoalProgressTest 13,
  CwEngines002* 45, RunSessionsOnDemandTest 14, SportReceptionLoopTest 10, SportPlannerTest 13).
- `:experience-2027:test` complet : 244 tests, 3 échecs **préexistants** (mêmes 3 échecs reproduits sur `82461af4`
  pur : `Family12Test`, `PedagogyTest`, `OutdoorRouteTest`).
- `:app-ui:testDebugUnitTest` ciblé (13 classes touchant ces moteurs) : **69 tests, 0 échec**. La suite app-ui
  complète n'a pas abouti : démon Gradle disparu (mémoire de la box partagée), non relancée.

## Restant pour Oki
- Suite `:app-ui:testDebugUnitTest` complète et tests instrumentés (`connectedAndroidTest`) sur appareil.
- Parcours manuel : objectifs de course libre (série `realized:run`), sortie longue refusée sur continuité
  déclarée, ruck, séance avec charge non confirmée.
