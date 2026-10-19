# L-CL-29 — réception Codex : Changer ma séance réel, planning multi-objectifs, sortie en cours

19 octobre 2026. Branche Claude `claude/youthful-faraday-jfif52`, partie de `f8ffce65`. HEAD de la convergence vérifiés :
`codex/beta-convergence-20261019` @ `3ce4791d`, puis `6a7994da` et `da826ee6` (dernier, sans changement sur les fichiers
de ce lot). PR lues : #126 (`64de7b18`, notification de sortie) et #127 (`27febf1f`, attribution des objectifs). Seules les
différences **nouvelles** sont décrites ici.

## 1. « Changer ma séance » : trois constats sur l'hôte réel

Codex a reçu le parcours unique (`SessionSwitchHost.kt`, `6309bdf7`) aux trois entrées : Aujourd'hui, Entraînement,
Assistant. Causes typées, confirmations ponctuelles piscine/vélo, prescription complète et revalidation y sont. Le
correctif complet préparé sur `3ce4791d` ferait doublon : il est **retiré**.

Restent trois écarts, corrigés par
[`docs/convergence/l-cl-29/session-switch-host-findings-6a7994da.patch`](../convergence/l-cl-29/session-switch-host-findings-6a7994da.patch)
(5 fichiers, +126/−8 ; `git apply --check` propre sur `6a7994da` et `da826ee6`) :

| Constat (reproduit sur `6a7994da`) | Ce que voit la personne | Correctif |
| --- | --- | --- |
| Une durée déjà refusée est reproposée | Mobilité 15 min : « Voir la séance en 16 min », puis à 16 min de nouveau « Voir la séance en 16 min » ; 5 sauts sans issue | `SessionSwitch.withoutRepeatedDuration(scène, minutes demandées)` : seule une durée plus longue que la demande refusée est proposée, une fois |
| Le matériel dit à l'Assistant est perdu | « Une séance de muscu sans matériel » ouvre la feuille sur « Avec quel matériel ? » | `initialState` reprend le matériel pour musculation, poids du corps et HYROX : `fullEquipment == false` → Sans matériel ; `sessionEquipment` → Choisir sur place, déjà validé ; `fullEquipment == true` → Mon matériel. `gymSetup` seul ne dit pas lequel : la question reste posée |
| Un départ refusé masque la proposition | « Rien ne tient dans ces choix » remplace la séance ; seul « Modifier mes choix » reste | Refus de départ séparé (`SwitchProposal.Ready.startRefusedFr`, tag `switch-start-error`, annoncé par TalkBack) : dans la carte, juste au-dessus de « Commencer » inactif, et dans « Voir la séance complète » ; la proposition reste lisible jusqu'au prochain choix |

Aucune règle moteur, aucune écriture ni revalidation n'est changée : `SessionChangeController`, `SessionChange.accept` et
`sessionToStart` restent le seul chemin de départ.

**Tests.**
- JVM `SessionSwitchRepeatedDurationTest` (2), dans le correctif et sur la branche Claude (412/412).
- Robolectric `SessionSwitchHostFindingsTest` (3, 360 dp, vrai `ContentPack`, vrais moteurs) : **3/3 rouges sans le
  correctif, verts avec**. Avec `SessionSwitchTypedJourneyTest` et `SessionSwitchTypedHostTest` : 9/9.

**Moteur, à relayer (non modifié ici, CW-ENGINES-003).**
- `SessionOnDemand` : en mobilité, `BUDGET_TOO_SHORT` annonce `requiredMinutes = 16` pour 15 min, puis refuse encore à
  16 min, car `firstFeasibleBudget` calcule sur `reduceToFit` alors que le contrôle porte sur la séance non réduite.
- Avec la garde, la feuille ne boucle plus, mais la durée annoncée reste fausse.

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

**Raccord Codex.** `OutdoorRecording.kt` (L-CL-26) n'est toujours pas dans #112 (`da826ee6`) : le recevoir avec ce lot, puis passer
`notice` depuis `OutdoorRecordingRuntime.notice` (#126). La réduction des animations est respectée : pulsation de la barre
par `rememberForegroundMotion`.

## 4. Batteries d'évaluation : continuité vérifiée

Sur `6a7994da` et `da826ee6`, Programmes affiche `BatteriesSection2027` et la page `Battery2027` (composants Experience
livrés), avec « Retour à Programmes » réel et le résultat concurrent préservé (`4ee66877`). Aucun écart nouveau : rien à
reconstruire, CW-PROGRAMS-003 est résolu.

## 5. Captures (synthétiques, Robolectric, pas Galaxy)

[`docs/evidence/claude-l-cl-29/`](../evidence/claude-l-cl-29/README.md). `switch-06` et `switch-07` : hôte Codex `6a7994da` + correctif ciblé ; `switch-01` à `05` : correctif retiré, écrans identiques à l'hôte Codex.
