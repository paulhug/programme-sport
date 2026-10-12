# HANDOFF Claude → Cursor — lots postérieurs à la révision d'audit

Révision d'audit (figée, examinée par Mistral Audit) : `936ed4d3defa03ab4842c8cc1e94452191944396` (kit v1.2). Les lots
ci-dessous sont **postérieurs** (R17 `65e3489`, D1 `eeac62d`, kit v1.3 `d254d00`, D6 / D3 / R22 `f7f9720`, CL-11 `1118c20`) : ils ne modifient pas cette révision et chacun porte son SHA. Branche
`claude/youthful-faraday-jfif52`. Preuves : banc desktop et JVM ; **rien n'est exécuté sur Android** (Gradle,
Robolectric, ART, Galaxy, TalkBack réel restent à Cursor).

Pour chaque lot : fichiers, raccord, contrats, tests exécutés, vérifications Android demandées.

## Report sur la base Cursor `1d77615` (simulation, rien n'est poussé chez Cursor)

Fusion à trois voies simulée (`git merge-file`, base = révision d'audit `936ed4d`, côté Cursor = `1d77615`, côté
Claude = HEAD de cette branche) sur les fichiers communs aux lots post-audit :

| Fichier | Résultat |
| --- | --- |
| `Training2027.kt`, `TrainingPages2027.kt`, `Pedagogy2027.kt`, `States2027.kt`, `ExerciseDetails.kt`, `TrainingPrescription.kt` | sans conflit |
| `OutdoorRoute2027JourneyTest.kt` | sans conflit (tests R10–R12 de Grok en fin de classe, tests D3 de Claude avant `passagesClimbsAndPreparationLeadToTheSamePoint`) |
| `OutdoorRoute2027.kt` | un conflit **trivial** en fin de fichier : ligne vide ajoutée côté Cursor, nouvelles fonctions D3 côté Claude — garder les deux |

Les fichiers nouveaux (`ChainedSession.kt`, `OutdoorGuidance.kt`, `ExerciseAnatomyFigure2027.kt`, tests, banc) n'existent
pas sur la base Cursor. Pour `docs/design/`, la référence est **cette branche** (kit v1.4) : la copie de la base
Cursor (reprise de branches Grok) n'est pas à fusionner ligne à ligne, mais à remplacer par la référence.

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

**État côté Mistral Lab (lu, lab `mistral/sport-hardening-2027` `1dcf7cd`)** : `engine-core/…/ChainedPlanAdapters.kt` fournit des
structures **équivalentes champ à champ** (`ChainedPlanAdapters.ChainedPhase / ChainedTransition / ChainedPlan`) sans
copier celles de Claude ; `fromMultisport` et l'adaptateur HYROX. **Raccord Cursor** : convertir champ à champ dans
l'hôte, sous `runCatching { ChainedPlan(…) }.getOrNull()` — le `ChainedPlan` de Claude refuse à la construction une
durée sans base, une transition entre phases non successives, une étape dans deux phases ou des ordres hors 1..N ; s'il
refuse, l'écran reste sans partition par phases (jamais une partition fausse) et l'écart remonte à Mistral Lab.

**Tests exécutés** : JVM `experience-2027` (dont `aChainedSessionKeepsItsPhasesAndNeverInventsATransition`,
`aChainedPlanRefusesInventedOrIncoherentTransitions`) ; banc desktop `Training2027JourneyTest`
(`aChainedSessionSaysItsPhasesAndNeverInventsATransition`, `thePreviewOfAChainedSessionShowsPhasesAndHonestTransitions`),
parcours complets, `types`, `types-host` ; rendus `ChainedRenderKt` (aperçu, phase choisie, en-têtes, séance,
transition fondée, transition inconnue). Chiffres exacts : message de commit.

**À vérifier par Cursor sur Android** : Robolectric des deux parcours ; Galaxy : partition à 360 dp et police 200 %
(puces à la ligne), TalkBack « Phase suivante ».

## D6 — reçu « Annuler » partagé (`Receipt2027`)

**Fichiers** : `app-ui/…/adaptive/States2027.kt` (`Receipt2027`, `RECEIPT_UNDO_MS`) ; test
`app-ui/src/test/…/States2027JourneyTest.kt` (nouveau, ajouté au banc).

**Ce que fait le composant** : reçu après effet réel — ce qui a été fait (`textFr`) et où le retrouver (`whereFr`) ;
« Annuler » pendant 10 s (prolongé si le système demande plus de temps : `LocalAccessibilityManager`
`calculateRecommendedTimeoutMillis`), une seule fois ; `undo = null` pour une écriture irréversible (elle s'est confirmée
avant) ; un nouveau `key` rouvre la fenêtre ; `closed` prévient l'hôte quand elle se ferme sans annulation ; texte en
région polie ; cible ≥ 48 dp ; au grand texte, « Annuler » passe sous le texte, entier (`LabelAndTrailing`).

**Raccord** : aucun pour les écrans existants (nouveau composant). **Utilisateurs** : Mistral Lab (calendrier
« Déplacer à… », objectifs, sauvegarde) et Grok (lieux, itinéraires, zones hors ligne) l'emploient pour chaque écriture
réversible ; l'hôte retire le reçu à l'action suivante et, sur « Annuler », écrit une **correction** (capacité Cursor,
D6 §2). Les annulations contextuelles déjà en code (dernière série, modification de séance) restent telles quelles.

**À vérifier par Cursor sur Android** : Robolectric `States2027JourneyTest` ; TalkBack lit le reçu puis « Annuler » ;
réglage Android « Délai pour agir » (accessibilité) : la fenêtre s'allonge.

## D3 — guidage dans la sortie Outdoor (contrat et emplacement)

**Fichiers** :
- `experience-2027/…/outdoor/OutdoorGuidance.kt` (nouveau) : `GuidanceLine`, `OffRouteLine` (contrat D3, validé à la
  construction : arrivée estimée **ou** sa raison d'absence, jamais les deux ni aucune ; distance seulement avec sa
  manœuvre ; aucun texte vide) ; politique d'alerte D3 §4 en données (`GuidanceEvent`, `GuidanceVibration`,
  `GuidanceAlertRule`, `OutdoorGuidance.rule`, `alertsDue` : hors tracé à 0, 2 et 5 min puis plus rien ;
  `MANEUVER_LEAD_M = 50`, `SIGNAL_LOST_AFTER_S = 60`) ;
- `app-ui/…/adaptive/OutdoorRoute2027.kt` : `OutdoorOuting2027(…, guidance: GuidanceLine? = null,
  returnToStart: (() -> Unit)? = null, map)` ; `NextManeuver` (`outing-next`, `outing-next-distance`), arrivée
  (`outing-eta`), `OffRouteBanner` (`outing-off-route`, `-title`, `-offset`, `-direction`, `outing-return-text`,
  `outing-return`), `BackOnRoute` (`outing-back-on-route`, 5 s) ;
- tests : JVM `OutdoorGuidanceTest` (5) ; banc `OutdoorRoute2027JourneyTest` (+3) ; rendu
  `tools/v2/compose-check/desk/PostAuditRender.kt`.

**Ce qui change à l'écran** (seulement si `guidance` est fourni) : en tête du panneau, la prochaine manœuvre franche et
sa distance (annoncée poliment quand elle change ; la distance qui décroît ne s'annonce pas), le titre « Reste … »
inchangé, puis l'arrivée estimée avec sa source ou la raison de son absence. Hors tracé : le bandeau
`tertiaryContainer` **remplace** le titre (pas deux phrases « hors tracé ») ; « Hors tracé » est annoncé une fois
(région assertive sur un titre fixe) ; direction à vol d'oiseau et « aucun chemin n'est proposé » ; « Revenir au
départ » si le moteur le recommande **et** que l'hôte fournit `returnToStart`. Retour sur le tracé : « De retour sur le
tracé. » pendant 5 s. `remainingFr` n'est pas affiché à l'écran (le titre le dit) : il sert à la notification.

**Raccord** :
1. Grok : adaptateur pur `LiveGuidance.Update` → `GuidanceLine` (+ tests JVM), textes de manœuvre géométriques ; la
   progression `OutdoorInputs.progress` et la ligne de guidage viennent de **la même position** (sinon le titre et la
   ligne pourraient se contredire).
2. Cursor : l'hôte de la sortie passe `guidance = adaptateur(update)` et `returnToStart` ; service de premier plan,
   notification d'écran verrouillé (prochaine manœuvre et distance, `remainingFr`, état ; « Pause / Reprendre »,
   « Ouvrir »), vibration / son / voix selon `OutdoorGuidance.rule` et `alertsDue`, mode silencieux et « Ne pas
   déranger » respectés, aucune alerte pendant un appel. Sans adaptateur : `guidance = null`, écran strictement
   inchangé.

**À vérifier par Cursor sur Android** : Robolectric des trois parcours ; TalkBack : « Hors tracé » annoncé une seule
fois à l'entrée, l'écart qui change n'est pas relu ; Galaxy : manœuvre annoncée avant le virage sur un parcours réel,
écran éteint (critère de Grok), notification lisible ; aucune de ces vérifications n'est faite ici.

## R22 — carte des muscles dans la fiche d'exercice (reprise par Claude)

R22 était délégable (kit §14) ; aucune branche Mistral Lab ou Grok ne l'a prise (lab `325a322`, `31be421` ; branches
Grok `c25aff0`, `49b50bb`). La fiche (`Pedagogy2027.kt`) est un composant Claude : Claude le termine, sans modification
concurrente.

**Fichiers** :
- `app-ui/…/adaptive/Pedagogy2027.kt` : `ExerciseAnatomyFigure(legend, draw)` ; `ExercisePedagogy2027(…, anatomy = null)`
  et `ExerciseFacts2027(f, anatomy = null)` ; `MuscleMap2027` (étiquettes `exercise-anatomy`,
  `exercise-anatomy-figure`) : carte face / dos sous « Mouvement », avant les noms écrits ; légende en mots (rôles du
  rendu) ; description TalkBack « Carte des muscles, de face et de dos. Couleurs : … Les noms sont dans la liste qui
  suit. » ;
- `app-ui/…/adaptive/ExerciseAnatomyFigure2027.kt` (nouveau, **Android seulement**) :
  `rememberExerciseAnatomyFigure(exerciseId)` — même atlas (`TodayAnatomy.shared`), même mise en page face / dos et
  même rejeu natif (`NativeDrawOps`) que le focus d'Aujourd'hui, préparé hors fil principal ; null tant qu'elle se
  prépare, sans anatomie connue ou atlas illisible (la fiche garde sa liste) ;
- `app-ui/…/adaptive/ExerciseDetails.kt` : un argument, `anatomy = rememberExerciseAnatomyFigure(e.id)`.

**Raccord** : les deux hunks de `ExerciseDetails.kt` (appel et commentaire) et le nouveau fichier. `Today2027.kt` n'est
pas modifié.

**Limites dites** : le fichier Android n'est **pas compilé** par le banc (il dépend de `android.graphics`) ; ses types
sont vérifiés contre deux stubs de signatures recopiées (`NativeDrawOps`, `TodayAnatomy`) — ce n'est pas une
compilation Android. Le rôle « Stabilisateur » clair (`#F2C66B`) est peu contrasté sur la figure : la liste écrite
porte l'information, la pastille de légende est bordée (`outline`).

**À vérifier par Cursor sur Android** : compilation Gradle ; Robolectric `Pedagogy2027JourneyTest` ; Galaxy : fiche du
développé couché et d'un exercice sans anatomie (pas de carte, liste seule), clair et sombre, police 200 %.

## Tests exécutés pour D6, D3 et R22 (banc desktop et JVM, pas Android)

| Niveau | Commande | Résultat |
| --- | --- | --- |
| JVM | `tools/v2/harness.sh test` | **348 / 348** (dix modules V2 ; +5 `OutdoorGuidanceTest`) |
| Types Compose desktop 1.7.3 | `compose-check.sh types`, `types-host` | OK |
| Types du fichier Android R22 | `compose-check.sh types app-ui/…/ExerciseAnatomyFigure2027.kt tools/v2/compose-check/glue-stubs` | OK contre des stubs de signatures (`NativeDrawOps`, `TodayAnatomy`) — **pas** une compilation Android |
| Parcours (banc desktop) | `compose-check.sh journeys` | **58 / 58** : `States2027JourneyTest` 4 (fenêtre de 10 s mesurée à l'horloge de test, une seule annulation, irréversible sans « Annuler », 360 × 640 dp à 200 %), `OutdoorRoute2027JourneyTest` +3 (manœuvre et arrivée, hors tracé en `tertiaryContainer` mesuré au pixel, région assertive, retour dit puis effacé, panneau inchangé sans guidage), `Pedagogy2027JourneyTest` +1 (carte avant les noms, légende en mots) |
| Rendus | `RENDER_MAIN=demo2027.PostAuditRenderKt compose-check.sh render` | sortie guidée, hors tracé, reçus, fiche avec carte des muscles (atlas réel) : clair, sombre, 360 dp × 200 % |
| Non exécuté | Gradle Android, Robolectric, ART, Galaxy, TalkBack réel | — |

**Mise à jour du 13 octobre 2026 (L-CL-09, `9ac41cd5`)** : compilation Gradle Android et Robolectric désormais
exécutés par Claude. `:app-ui:compileDebugKotlin` réussi après deux corrections de code Claude (`MainActivity` :
`open =` nommé pour `LiveSessionBar` ; `AssistantSession` : `commit` nullable, la lambda `suspend` par défaut faisait
planter le backend IR). `ExerciseAnatomyFigure2027Test` (nouveau, vraie carte, clair, sombre à 200 %, exercice sans
anatomie) 3 / 3 ; `Pedagogy2027JourneyTest` 8 / 8 ; `States2027JourneyTest` 4 / 4 ; `OutdoorRoute2027JourneyTest`
10 / 10. Commandes, préconditions (toolchain JDK 17, images Robolectric) et échecs hors périmètre :
[preuves L-CL-09](../evidence/claude-l-cl-09/README.md). Raccord : la correction `AssistantSession` ne concerne pas la
base Cursor (déjà remplacée par sa frontière de commit) ; `MainActivity` non plus (Cursor passe `open` en position).
Restent à Cursor : ART, Galaxy, TalkBack réel.

## CL-11 — « Poids du corps » retiré là où il n'apprend rien

Écart auto-déclaré (mineur) : une course, une marche, un cardio, une mobilité ou une récupération au poids du corps
affichait « Poids du corps » comme charge — vrai, mais inutile à côté de la durée, de la distance ou de l'allure.

**Fichiers** :
- `experience-2027/…/training/TrainingPrescription.kt` : `Prescription(…, loadShown = true)` et `loadLineFr` (null
  quand la charge n'apprend rien) ; `Prescriptions.loadShown(type, load)` et `loadLineFr(load, type)` — seuls les types
  `run`, `walk`, `cardio`, `mobility`, `recovery` au **poids du corps** sont concernés ; un lest (`BODYWEIGHT_PLUS`) et
  toute charge se disent toujours ; un exercice inconnu garde sa ligne ; `loadFr` reste la valeur exacte ;
- lecteurs mis à jour : `lineFr`, `NextUp.textFr`, `LiveSessions.setText(r, exerciseType = null)`, bilan
  (`TrainingReport`), partition (`ScoreStep.loadFr: String?`), fiche (`SessionDose.loadFr: String?`),
  `SetDraft.summaryFr(loadShown)` (`summaryFr` sans argument inchangé) ;
- écrans : `Training2027.kt` (`PrescriptionLines`, `SetCard(…, loadShown = true)`, `NextCard`, libellé du bouton
  « Valider · 4 min »), `TrainingPages2027.kt`
  (ligne de l'aperçu), `Pedagogy2027.kt` (« Charge » de la dose, seulement si elle existe) ;
- tests : JVM `TrainingEngineTest.aBodyweightRunOrBreathSaysNoUselessLoadButAVestIsAlwaysSaid`,
  `Family12Test` adapté au type nullable ; banc `Training2027JourneyTest` (séance enchaînée, aperçu, bouton
  « Valider · 1 min » d'une mobilité au poids du corps).

**Tests exécutés** : JVM **349 / 349** ; `types`, `types-host` OK ; parcours **58 / 58** ; rendu `ChainedRenderKt` (clair)
relu pour l'aperçu et la séance de course — le libellé du bouton, corrigé ensuite, est prouvé par le parcours.

**Raccord** : aucun hôte touché. Deux types deviennent nullables (`ScoreStep.loadFr`, `SessionDose.loadFr`) : aucune
branche Mistral Lab, Grok ou Cursor ne les lit (vérifié sur `1dcf7cd`, `c25aff0`, `cd806d6`). Report sur la base
Cursor : hunks des fichiers ci-dessus.

**À vérifier par Cursor sur Android** : Robolectric `Training2027JourneyTest` ; Galaxy : séance de course et séance
de musculation au poids du corps (pompes, tractions : « Poids du corps » reste dit).

## CL-12 — `ListRow` ne cache plus un fait derrière « … »

Trouvé à la revue esthétique des écrans R10–R12 assemblés (`b51a5998`, écart RV-14) : le composant du kit `ListRow`
(`DesignSystem.kt`) limitait titre et sous-titre à deux lignes avec « … ». À 360 dp × 200 %, R10 perdait « Même nom
ailleurs » et « Canada » (ce qui distingue deux homonymes) ; R12 perdait « l'ancien fond, s'il existe, est conservé »
(ce qui reste vrai après un échec). Le défaut est dans le composant de Claude, pas dans les écrans de Grok.

**Fichiers** : `app-ui/…/adaptive/DesignSystem.kt` (`ListRow` : plus de `maxLines` ni d'ellipse ; import
`TextOverflow` retiré) ; test `app-ui/src/test/…/DesignSystemJourneyTest.kt` (nouveau, ajouté au banc) ; rendu
`PostAuditRenderKt` capture `p05-list-rows`.

**Effet** : les 43 appels de `ListRow` gardent leur signature ; une ligne dont le texte dépasse grandit au lieu de
tronquer. Aucun écran de Grok ou de Mistral Lab n'est à modifier pour cet écart.

**Raccord Cursor** : reporter le hunk de `ListRow` dans `DesignSystem.kt` ; puis refaire les captures R10 et R12
(360 dp × 200 %, clair et sombre).

**Tests** : `DesignSystemJourneyTest.aListRowNeverHidesItsFactsAtLargeText` exécuté **contre l'ancien composant :
échec** (« commune · Haute-Savoie, France · Même nom ailleurs » se termine par « … »), puis contre le nouveau : parcours
**59 / 59** ; `types`, `types-host` OK ; rendu `p05-list-rows` (360 dp × 200 %) relu, les trois lignes entières. Non
exécuté : Robolectric Android, Galaxy.

## Écarts connus, non traités dans ces lots

Aucun écart auto-déclaré ouvert sur les composants Claude à ce jour (CL-11 et CL-12 corrigés après la révision d'audit).
