# HANDOFF Claude → Cursor — lots postérieurs à la révision d'audit

Révision d'audit (figée, examinée par Mistral Audit) : `936ed4d3defa03ab4842c8cc1e94452191944396` (kit v1.2). Les lots
ci-dessous sont **postérieurs** : ils ne modifient pas cette révision et chacun porte son SHA. Branche
`claude/youthful-faraday-jfif52`. Preuves : banc desktop et JVM ; **rien n'est exécuté sur Android** (Gradle,
Robolectric, ART, Galaxy, TalkBack réel restent à Cursor).

Pour chaque lot : fichiers, raccord, contrats, tests exécutés, vérifications Android demandées.

## R17 — séance à une main (décision D4)

**Fichiers** : `app-ui/…/adaptive/Training2027.kt` ; test `app-ui/src/test/…/Training2027JourneyTest.kt`.

**Ce qui change à l'écran** (aucun mode à activer) :
- la **rangée du pouce** au-dessus de l'action principale (`ThumbRow`) : − / + de la valeur la plus probable de la série
  (`ThumbStepper`, étiquettes `training-thumb`, `training-thumb-minus`, `training-thumb-plus`, `training-thumb-value`),
  ou le minuteur d'une série minutée (`ThumbTimer`, étiquettes `training-timer-start` / `training-timer-pause`
  conservées) ; pendant le repos « +30 s » (`training-extend`, conservée) ; « Pause » (`training-pause`, conservée) ;
- la pause **quitte l'en-tête** ; « Démarrer / Suspendre » quittent l'anneau ; « +30 s » quitte le centre du repos ;
- au grand texte (≥ 130 %) : valeur seule et pause en icône, une seule ligne.

**Raccord** : aucun. `TrainingLive2027` garde sa signature ; `BottomAction` (privé) reçoit le brouillon, l'inventaire et
le lecteur de minuteur déjà présents. **Report** sur la base Cursor : les hunks de `TrainingHeader`, `WorkTimer`,
`RestFocus`, `RoundButton` (paramètre `size`), `BottomAction` et les nouvelles fonctions en fin de fichier ; la
version Cursor de `TimerEndCue` (cycle de vie, annonce TalkBack) n'est pas touchée par ce lot.

**Tests exécutés** (banc desktop, Compose Multiplatform 1.7.3) : `Training2027JourneyTest` 10 / 10 dont
`theSetAndRestLoopIsPlayedWithTheThumbAtTheBottom` (minuteur, pas, pause, validation, +30 s, reprise dans le tiers
inférieur à 411 × 891 dp) et `onASmallScreenWithLargeTextTheThumbRowStaysOneLineAndReachable` (360 × 640 dp, police
200 %) ; ensemble des parcours 47 / 47 ; `types`, `types-host` OK ; rendus `TrainingRenderKt` clair, sombre,
360 dp × 200 % relus.

**À vérifier par Cursor sur Android** : Robolectric `Training2027JourneyTest` ; Galaxy à une main (pouce droit puis
gauche), police maximale et taille d'affichage maximale ; TalkBack : ordre haut → bas, « Diminuer / Augmenter » sur la
rangée, « Mettre la séance en pause ».

## D1 — séances enchaînées (HYROX, multisport) : partition et séance

**Fichiers** :
- `experience-2027/…/training/ChainedSession.kt` (nouveau) : `ChainedPhase`, `ChainedTransition`, `ChainedPlan`
  (validé à la construction : phases 1 à N, chaque étape dans une seule phase, transitions entre phases successives, durée
  seulement avec sa base), `ChainedPlans.transitionFr` ;
- `experience-2027/…/training/SessionScore.kt` : `BeatKind.TRANSITION`, `ScoreBeat.transition`, `ScorePhase`,
  `ScoreMoment.phaseFr`, `SessionScore.phases / chain / unknownTransitions / phaseAt`,
  `SessionScores.of(blocks, chain = null)` ;
- `app-ui/…/adaptive/SessionScore2027.kt` : `ScoreLayout` (encoche fixe hors échelle pour une transition inconnue),
  hachures, tons alternés, repère de phase, puces `…-phase-<id>`, instant `…-phase`, action TalkBack « Phase suivante » ;
- `app-ui/…/adaptive/TrainingPages2027.kt` : `TrainingPreview2027(…, chain = null)`, `PhaseHeader`
  (`training-preview-phase-<id>`, `training-preview-transition-<id>`) ;
- `app-ui/…/adaptive/Training2027.kt` : `TrainingLive2027(…, chain = null)` — rail par phase, `training-phase`,
  `training-chain-transition` ;
- banc : `tools/v2/compose-check/desk/ChainedRender.kt` (`RENDER_MAIN=demo2027.ChainedRenderKt`) ; tests
  `SessionScoreTest` (+2), `TrainingDemo.hyrox` / `hyroxChain`, `Training2027JourneyTest` (+2).

**Raccord** (quand les adaptateurs de Mistral Lab arrivent) : `TrainingPreviewHost` et `TrainingLiveHost` passent
`chain = adaptateur(plan)` ; sans adaptateur, `null` : écrans strictement inchangés. Aucun autre hôte touché, aucune
donnée écrite (une durée de transition **réalisée** demanderait une capacité de journal — demande, pas décision).

**Contrat pour Mistral Lab** : produire `Plan` + `ChainedPlan` depuis `HyroxPrograms.Report` et
`MultisportContract.MultisportSession` ; `plannedSeconds` seulement avec `basisFr` ; `metricFr` dans l'unité de la
discipline ; `chainedNoteFr` depuis `isChained`. Le bilan `ChainedSummary2027` lit les mêmes phases.

**Tests exécutés** : JVM `experience-2027` (dont `aChainedSessionKeepsItsPhasesAndNeverInventsATransition`,
`aChainedPlanRefusesInventedOrIncoherentTransitions`) ; banc desktop `Training2027JourneyTest`
(`aChainedSessionSaysItsPhasesAndNeverInventsATransition`, `thePreviewOfAChainedSessionShowsPhasesAndHonestTransitions`),
parcours complets, `types`, `types-host` ; rendus `ChainedRenderKt` (aperçu, phase choisie, en-têtes, séance,
transition fondée, transition inconnue). Chiffres exacts : message de commit.

**À vérifier par Cursor sur Android** : Robolectric des deux parcours ; Galaxy : partition à 360 dp et police 200 %
(puces à la ligne), TalkBack « Phase suivante ».

## Écarts connus, non traités dans ces lots

- **CL-11 (mineur)** : une étape de course ou de marche affiche « Poids du corps » comme charge (formateur commun
  `Prescriptions.loadFr`), dans l'aperçu et la séance. Vrai mais inutile ; à corriger dans le formateur, avec toutes
  les surfaces qui le lisent, sur un lot dédié.
