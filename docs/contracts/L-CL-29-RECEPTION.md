# L-CL-29 — réception Codex : Changer ma séance réel, planning multi-objectifs, sortie en cours

19 octobre 2026. Branche Claude `claude/youthful-faraday-jfif52`, partie de `f8ffce65`. HEAD de la convergence vérifié :
`codex/beta-convergence-20261019` @ `3ce4791d`. PR lues : #126 (`64de7b18`, notification de sortie) et #127
(`27febf1f`, attribution des objectifs). Seules les différences **nouvelles** sont décrites ici.

## 1. « Changer ma séance » : un seul parcours, branché sur le vrai moteur

**Constat.** `SessionSwitch` (scène) et `SessionSwitch2027` (écran) n'ont jamais atteint #112. L'application réelle montre
encore `SessionChangeSheetContent` : un formulaire, la piscine cochée comme un « équipement », les refus en texte brut, les
avis `joinToString`.

**Livré, vérifié sur le HEAD Codex** — correctif exact
[`docs/convergence/l-cl-29/session-switch-reception-3ce4791d.patch`](../convergence/l-cl-29/session-switch-reception-3ce4791d.patch),
qui s'applique proprement : `git apply --check` sur `3ce4791d`.

- `SessionSwitchHost2027` remplace `SessionChangeSheetContent` aux trois entrées : Aujourd'hui, Entraînement, Assistant.
  La signature est la même, plus `plannedFr`, `initialState`, `onAction` et `onOpenOutdoor`. L'ancienne feuille reste
  compilée pour ses tests.
- **Causes typées.** `SessionOnDemand.proposeExplained`, codes `SportReasons`, convertis par `refusalOf` et `noticeOf`.
  Aucune phrase n'est lue pour choisir une cause. `OnDemandReport2027.noticeKinds` passe à `OnDemandWords.lines` la nature
  typée de chaque avis. Seuls les ajustements de plan, qui n'ont pas encore de code, gardent `OnDemandPhrases`.
- **Confirmations ponctuelles.** Natation : `pool` ; vélo d'intérieur : `bike`. Elles s'ajoutent au matériel confirmé de
  cette seule demande (`sessionEquipmentIds`), jamais au profil. La case de la natation n'est jamais cochée d'office.
- **Refus actionnables.**
  - Refus prévisibles calculés par appel pur dès que les types sont montrés (VMA sans test, HYROX sans objectif,
    escalade).
  - « Voir une course facile » et « Voir la séance en N min » sont traitées dans la feuille.
  - Les autres actions passent par `onAction`, sinon elles ne sont pas montrées (aucun bouton mort).
  - Une durée déjà refusée n'est jamais reproposée.
- **Prescription complète.** `PlanPreviews.of(plan, …, SessionWords, know)` puis `SessionSwitch.ready` : même titre, même
  durée (`PlanDurations`), même « À savoir » que « Voir la séance complète ». `LoadKind.EQUIPMENT_UNKNOWN` se dit
  « Charge à choisir sur place (nom du matériel) », jamais « Inconnue ».
- **Départ et revalidation.** `SessionChangeController` est conservé : jeton, demande exacte, empreinte de contexte
  (`sessionContextFingerprint`). Viennent ensuite `SessionChange.accept`, `sessionToStart` et l'`onStart` de l'hôte
  (`startOnDemand`). Un refus du départ garde la proposition lisible mais non lançable, avec « Rien n'est écrit ».
- **Réception de L-CL-26.** Le correctif contient aussi les fichiers training et today nécessaires, fusionnés à trois
  avec les modifications Codex : `EQUIPMENT_UNKNOWN`, `resolveEquipment`, `PlanDurationPresentation`. Il ne contient pas
  de remplacement en bloc.
  - Le test `TodayResponsiveRecipeTest` lit désormais `DayActions.WHY_HIDE_FR`, soit « Masquer les raisons » (décision
    CV-SEANCE-10, alignée sur Entraînement).

**Tests exécutés sur `3ce4791d` + correctif.**
- JVM `experience-2027` : 324 tests, dont 3 échecs, ceux déjà connus de #112 (Outdoor, Family12, Pedagogy).
- Robolectric `SessionSwitchHost2027JourneyTest` : 5/5, avec le vrai `ContentPack` et le vrai moteur, en 360 dp :
  - natation : case puis proposition puis départ ;
  - VMA refusée puis course facile ;
  - retour arrière jusqu'à la fermeture ;
  - refus de revalidation ;
  - police à 200 % et recréation.
- Non-régression `*Today*`, `*Training*`, `*SessionChange*`, `*SessionSwitch*`, `*Assistant*`, `*OnDemand*` : 163 tests,
  1 échec (le test de libellé ci-dessus), corrigé, puis 1/1.

**Moteur, à relayer (non modifié ici).**
- `SessionOnDemand` : en mobilité, `BUDGET_TOO_SHORT` annonce `requiredMinutes = 16` pour 15 min, puis refuse encore à
  16 min.
- `firstFeasibleBudget` calcule sur `reduceToFit`, alors que le contrôle porte sur la séance non réduite.
- La feuille ne boucle pas, mais la durée annoncée est fausse.

## 2. Planning à plusieurs objectifs (#127)

Livré sur la branche Claude (`PlanningRefusals.kt`, `PlanningInput2027.refusals`, `PlanningGoals`, `PlanningAgenda`,
`Planning2027`).

- **Bande « Pour vos objectifs ».**
  - « 1 séance pour cet objectif » (`placedForGoalId`).
  - « Pas de séance pour cet objectif · 1 séance d'un autre objectif lui sert aussi » (`goalsServed`).
  - Sinon, la cause typée.
- **« Séances non placées ».** Une ligne par objectif sans séance, puis les jours écartés (`terminal == false`), puis
  les constats globaux (changement d'heure, cours qui se chevauchent). Sous « Détail du Coach », les phrases de
  `discarded`, telles quelles.
- **Feuille d'un objectif.** `whyFr`, la cause même quand la séance d'un autre objectif lui sert ; `skippedFr`, les
  jours écartés.
- **Règles.** Un fait nul n'est jamais dit. La contradiction d'exceptions n'est pas répétée (sa ligne existe sur le
  jour). Sans `refusals`, l'agenda reste comme avant.

**Raccord Codex** (KDoc de `PlanningInput.kt` et de `PlanningRefusals.kt`) :
- `refusals = plan.refusals.map { … }` champ à champ ;
- `placedForGoalId = it.placedForGoalId` ;
- `goals` dans l'ordre de `plan.examinedGoalIds`.

Tests sur la branche Claude : JVM 410/410, dont `PlanningRefusalsTest` (6) ; Robolectric
`PlanningGoalsTyped2027JourneyTest` 4/4 (360 dp, 200 %, état replié/déplié) et `Planning2027JourneyTest` 9/9.

## 3. Sortie en cours : barre, carte, page, annonces et notification (#126)

- **Une seule source.** `OutingRecordingInput2027.notice = runtime.notice.value?.kind`, par
  `OutingNoticeKind2027.valueOf(it.name)`. La page, la barre, l'avis de la carte et leurs lectures TalkBack suivent la
  carte de la notification.
- **Seuil.**
  - Le signal n'est perdu que strictement au-delà de 60 s, comme le guidage et `OutingNotification.LOST_AFTER_MS`.
    Avant, la page disait « perdu » à 60 s pile.
  - Détail : « La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas. »
  - Barre : « Sortie en cours · 2,4 km · signal GPS perdu », au ton « à vérifier ».
- **Précision insuffisante** : mêmes mots que la notification, sur la page et dans la barre (« précision GPS
  insuffisante »).
- **Interruption.**
  - Autorisation retirée : « Enregistrement interrompu · Autorisation de localisation retirée · dernière mesure à… », avec
    « Réglages de localisation ».
  - Service arrêté : la phrase d'avant.
  - Barre : « Sortie interrompue · autorisation retirée · … · reprendre ou terminer ».
- **Commandes.** Elles restent dans la seule barre de la page : Pause et Terminer, ou Reprendre et Terminer. Aucune
  commande n'est ajoutée à la notification ni à la barre de reprise. Ouvrir la barre et ouvrir la notification mènent à
  la même page (`OPEN_ACTION`).

Tests : `OutingNoticeCoherenceTest` (4), `OutdoorRecordingTest` et `OutdoorStart2027JourneyTest` mis à jour (nouveau
détail), barre à 200 % dans `PlanningGoalsTyped2027JourneyTest`.

**Raccord Codex.** `OutdoorRecording.kt` (L-CL-26) n'est pas encore dans #112 : le recevoir avec ce lot, puis passer
`notice` depuis `OutdoorRecordingRuntime.notice` (#126). La réduction des animations est respectée : pulsation de la barre
par `rememberForegroundMotion`.

## 4. Batteries d'évaluation : continuité, sans reconstruction

L'écran Codex `AssessmentBatteryScreen` (`cd425a95`) n'utilise pas les composants Experience livrés
(`programs/Batteries.kt`, `Battery2027.kt`, contrat ASSESSMENT-BATTERIES-EXPERIENCE §2). Écarts constatés, à corriger en
recevant ces composants, sans changer le moteur Sport 54 :

| Écart | Écran Codex | Décision Experience |
| --- | --- | --- |
| Entrée | depuis Tests, « Retour aux tests » | section « Batteries de tests » de Programmes ; « Retour à Programmes » ; depuis le test guidé, « Retour à la batterie » |
| États | « Prévue », « Terminée », « Abandonnée · résultats conservés » | « À faire · 3 épreuves », « En cours · épreuve 2 sur 3 », « Faite le 8 octobre », « Arrêtée · 1 épreuve sur 3 faite » |
| Action d'épreuve | « Passer l'épreuve » | « Préparer l'épreuve » (aucun test maximal sans sa préparation) |
| Blocages | phrases du moteur, en couleur d'erreur | cause et action (§2.5), jamais la couleur d'erreur |
| Fin | « Terminer la batterie » manuel | statut issu des épreuves faites ; « Interrompre », « Arrêter cette batterie » |
| Résultat supprimé | « Il reste manquant » | « Résultat supprimé : à refaire » et avis de page |

« Associer le relevé du … » (association volontaire après la mort du processus) est une capacité Work utile. Elle n'a
pas encore de mots Experience ; à garder telle quelle jusqu'à leur arrivée.

## 5. Captures (synthétiques, Robolectric, pas Galaxy)

[`docs/evidence/claude-l-cl-29/`](../evidence/claude-l-cl-29/README.md).
