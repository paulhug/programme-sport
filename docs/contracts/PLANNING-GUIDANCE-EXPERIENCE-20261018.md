# Planning sportif vivant (Sport 53) et guidage Outdoor actif (G53) : décisions Experience

18 octobre 2026. Sources lues : Sport 53 `57d183a5` (`programme-sport-lab`, PR #17 ; `SportEngagement`,
`EngagementException`, `SportPlanner.plan`, contrat `SPORT53-PLANNING-MISTRAL.md`) ; G53 `f2ab1733` (PR #18 ;
`LiveGuidance.Update`, `CourseCues.hear`, raccord `G53-WORK.md`) ; Experience existante (`OutdoorGuidance`, D3, D6,
CW-OUTDOOR-005). Aucun moteur n'est réécrit : l'Experience lit leurs sorties et émet des intentions ; Codex persiste,
raccorde les services et la voix.

Ce document décide de ce que l'on voit et dans quel ordre. Les composants de la branche Claude
(`experience-2027/…/planning`, `…/outdoor/OutdoorGuidance*`, `app-ui/…/Planning2027*`, `OutdoorGuidance2027*`)
l'implémentent ; ce qui n'est pas encore raccordé à Android y est dit à l'écran du prototype.

## A. Planning sportif vivant

### A.1 Où
- **Entraînement** : première section « Cette semaine » (aujourd'hui et les deux jours suivants), puis « Voir le
  planning » vers l'agenda complet. **Aujourd'hui** : une seule ligne quand un cours a lieu le jour même (« Ce soir :
  Judo · 18:30 – 20:00 »), rien sinon.
- L'agenda couvre 14 jours (`SportPlanner.plan(horizonDays = 14)`), groupés par jour : « Aujourd'hui », « Demain »,
  puis « mer. 22 oct. ». Un jour sans rien dit « Rien de prévu », en gris, sans remplissage.

### A.2 Trois natures, jamais confondues
| Nature | Source | Apparence | Mot affiché |
| --- | --- | --- | --- |
| **Prévu** (cours, activité en club) | occurrence d'un `SportEngagement` | contour, sans fond ; heure en tête | « Prévu » (régulier) ou « Une fois » |
| **Proposé** (séance complémentaire du Coach) | `ProposedSession` | contour pointillé | « Proposée par le Coach » |
| **Fait** | activité du journal ce jour-là | fond plein, coche, durée mesurée | « Fait · 52 min » |

Un cours prévu n'est jamais présenté comme fait (invariant Sport 53 §2) : il devient « Fait » seulement si une
activité du journal le confirme. Un cours annulé reste visible, barré : « Annulé ce jour-là », avec « Rétablir ». Un
cours déplacé apparaît au nouveau moment avec « Déplacé · prévu mar. 18:30 ».

### A.3 Pourquoi ce créneau
Chaque séance proposée a une ligne « Pourquoi ce créneau ? » qui déplie `reason` tel quel. Les séances non placées
(`discarded`) tiennent en une ligne repliée en bas de l'agenda : « 2 séances non placées · Pourquoi ? » ; elle déplie
chaque raison. Jamais d'écart silencieux, jamais de « dette » (« à rattraper »).

### A.4 Gestes
- **Ajouter un cours ou une activité** (en tête de l'agenda) → feuille : Nom (obligatoire), Sport (puces, « Autre »),
  « Chaque semaine » (puces L M M J V S D, plusieurs jours = un engagement par jour) ou « Une seule fois » (date),
  Heure de début, Durée (30 · 45 · 60 · 90 · 120 min, ou autre), « Jusqu'au » facultatif. Le fuseau est celui de
  l'appareil ; il n'est montré que s'il diffère. Reçu « Ajouté au planning · Annuler » (D6).
- **Toucher un cours** → feuille en deux groupes :
  - « Ce jour-là seulement » : « Annuler ce jour-là » (exception `CANCELLED`), « Déplacer ce jour-là » (date et heure →
    `MOVED`) ; sur un cours annulé ou déplacé : « Rétablir ce jour-là ».
  - « Tous les cours » : « Modifier », « Suspendre » ↔ « Reprendre », « Arrêter ce cours » (confirmation : « Les
    séances passées restent dans votre journal. »).
- **Toucher une séance proposée** → « Voir la séance » (aperçu existant) ; « Commencer » seulement le jour même. Une
  séance proposée ne se déplace pas : elle suit les cours ; la feuille le dit (« Le Coach la replace si vos cours
  changent. »).
- Après chaque écriture, le planning est recalculé (`SportPlanner.plan`) et le reçu dit ce qui a changé (« Judo annulé
  mar. 21 oct. · Une séance a été replacée jeudi »).

### A.5 Mots
Heures sur 24 h (« 18:30 – 20:00 »), durées « 1 h 30 », dates locales courtes. Jamais d'identifiant, de nom
d'énumération, d'instant ISO. Vide : « Ajoutez vos cours réguliers : le Coach placera ses séances autour. »

### A.6 Ce que Codex raccorde (CW-PLANNING-001)
Persister `SportEngagement` et ses exceptions ; traduire chaque intention de l'Experience (`PlanningIntent` :
ajouter, modifier, annuler ce jour, déplacer ce jour, rétablir, suspendre, reprendre, arrêter) en écriture du journal
applicatif ; appeler `SportPlanner.plan` à l'ouverture et après chaque écriture ; fournir les activités du journal de
l'horizon ; `Settings.timeZoneId` = fuseau de l'appareil. Adaptateur : `SportPlanner.Plan` → `PlanningInput2027`
(mêmes champs, voir le code).

### A.7 Objectifs, programme et planning
19 octobre 2026. Lu en lecture seule sur `codex/beta-convergence-20261019` (`57461b2c`) : `SportPlanner.plan` parcourt
`Coach.focusedGoals(input)` (objectifs `ACTIVE`/`MAINTAIN`, filtrés par `Settings.coachGoalIds`, **triés par
identifiant**), propose au plus une séance par objectif et une par jour, et écrit « Objectif X : … » dans `discarded`
quand il ne peut pas ; chaque `ProposedSession.proposal.plan.goalsServed` liste les objectifs suivis que la séance sert
(`Coach.serves`) ; `Goal.programId` → `GoalProgram` (titre, statut, `goalOrder`). `ProposedSession` n'expose **pas**
l'objectif pour lequel le créneau a été cherché (il n'est que dans la phrase `reason`), et `Goal.priority` n'est pas
appliquée par le planificateur (son commentaire dit « par priorité », son code trie par identifiant).

- **Pour quel objectif est une séance proposée** : sur la ligne même, sous « Proposée par le Coach · … », « Utile à :
  10 km en 50 min » (ou plusieurs objectifs séparés par « · », dans l'ordre du moteur), tiré de `goalsServed`. La feuille
  de la séance répète la ligne et ajoute « Programme Prépa printemps » quand un objectif servi appartient à un
  programme. Quand le moteur exposera l'objectif visé (CW-PLANNING-002) : « Pour : 10 km en 50 min · utile aussi à :
  Tractions ». Une séance qui ne sert aucun objectif suivi ne dit rien ; aucun objectif n'est tiré de `reason`.
- **« Pour vos objectifs »**, entre les jours et les séances non placées : « Tous vos objectifs actifs » ou « Les
  objectifs choisis pour le Coach » (`coachGoalIds`), puis les objectifs **par programme** (« Programme Prépa
  printemps », « · en pause », « · terminé », « · archivé »), dans le `goalOrder` du programme, puis « Sans
  programme » ; sans aucun programme en jeu, une seule liste sans titre. Chaque objectif dit « 1 séance proposée
  utile », « N séances proposées utiles » ou « Aucune séance proposée utile sur 14 jours ». Ce compte n'est dit que si
  chaque proposition porte ses `goalsServed` : sinon il serait faux par omission, et rien n'est dit. Aucun objectif
  suivi : « Aucun objectif actif : le Coach ne propose pas de séance complémentaire. » (ou « Aucun objectif choisi pour
  le Coach : … »).
- **Deux objectifs pour une même semaine** : le moteur place un objectif après l'autre, une séance par jour ; celui
  qui reste sans créneau apparaît dans « Pour vos objectifs » avec « Aucune séance proposée utile sur 14 jours », et sa
  feuille mène à « Voir les séances non placées », qui déplie la raison du moteur telle quelle (§A.3). **Aucune
  priorité, aucun « en premier », aucun arbitrage n'est dit** : le planificateur n'en applique pas d'exposé. Une même
  séance qui sert deux objectifs les nomme tous les deux.
- **Un programme suivi** n'a pas d'agenda à part : il apparaît comme titre de groupe dans « Pour vos objectifs » et en
  ligne de la feuille d'une séance ; son statut est dit tel quel. L'agenda ne montre ni phase, ni échéance, ni allure
  du programme (non exposées au planning).
- **Toucher pour comprendre ou changer** : toucher un objectif ouvre sa feuille (surtitre « Objectif », nom tel que
  donné par la personne, programme, ses séances proposées utiles avec leur jour, touchées : la feuille de la séance ;
  ou la phrase « Aucune séance… » et « Voir les séances non placées »), puis « Voir l'objectif » (fiche existante de
  l'objectif) et « Choisir les objectifs du Coach » (choix existant, `coachGoalIds`), aussi au pied de la bande. Note :
  « Le Coach place ses séances autour de vos cours, une par jour au plus. Une séance sans créneau n'est pas placée : sa
  raison est dite sous l'agenda. » Ces gestes n'écrivent rien dans le planning : changer d'objectifs passe par les
  écrans existants, puis `SportPlanner.plan` est rappelé (§A.4).
- **Raccord Codex** (en plus de §A.6, KDoc de `PlanningInput.kt`) : `goalsServed = it.proposal.plan!!.goalsServed.map
  { g -> g.id }`, `FreeSlot2027.startAt = it.slot.startAt` (instant réel, juste les jours de changement d'heure),
  `goals = Coach.focusedGoals(input).map { PlanningGoal2027(it.id, it.name, it.programId) }`, `programs` = les
  `GoalProgram` désignés, `goalSelection` d'après `coachGoalIds` ; `onOpenGoal` / `onChooseGoals` vers les écrans
  existants. `goals = null` : l'agenda ne dit rien des objectifs.
- **Manques moteur (CW-PLANNING-002)** : exposer sur `ProposedSession` l'identifiant de l'objectif pour lequel le
  créneau a été cherché (`goalId`) ; donner aux écarts « Objectif X : … » de `discarded` un objectif et une cause typés
  (aucune discipline, aucun créneau, créneau trop court, bloqueur) pour que la feuille d'un objectif dise sa propre
  raison sans lire de phrase ; dire l'ordre réellement appliqué entre objectifs (identifiant aujourd'hui, `priority`
  si le moteur l'adopte) — tant qu'il n'est pas exposé, l'Experience n'en dit rien.

## B. Guidage Outdoor actif

### B.1 La carte reste au centre
Le guidage ajoute deux bandes fines à la page de sortie existante, rien d'autre : pas de seconde navigation, pas de
seconde carte.
- **Bandeau haut** (2 lignes au plus, au-dessus de la carte) : pictogramme de la manœuvre et la phrase G53 de la
  dernière annonce (« Dans 120 m, tournez à gauche. »), sinon la prochaine manœuvre (`GuidanceLine.nextFr` +
  `toNextFr`). Seconde ligne, seulement si elle est connue à moins de 300 m : « Ensuite : étape Fontaine ». Bouton
  voix (coupée / active) au coin, un seul toucher.
- **Bande basse** (au-dessus des commandes de la sortie) : barre de progression le long du tracé (`alongM` / longueur),
  « Reste 4,3 km », puis l'arrivée avec sa source (« ≈ 38 min d'après votre allure ») ou sa raison d'absence (« Arrivée
  non estimée : aucune allure mesurée encore »), en petit.

### B.2 États
| État | Bandeau haut | Bande basse |
| --- | --- | --- |
| En attente du tracé (avant le premier fix sur le parcours) | « Rejoignez le tracé pour lancer le guidage. » | progression vide |
| Sur le tracé | manœuvre, distance, ensuite | progression, reste, arrivée |
| Ligne droite, rien à annoncer | « Suivez le tracé. » | idem |
| Position imprécise (règle G53) | « Position imprécise : la manœuvre sera annoncée quand elle sera fiable. » pas de flèche | idem |
| Hors tracé (confirmé par le moteur) | couleur d'alerte : « Vous vous éloignez du parcours · à 90 m du tracé » ; « Tracé : au nord-est, à vol d'oiseau » ; aucune route proposée | « Revenir au départ : 2,1 km par le tracé » s'il est donné |
| Retour sur le tracé | « Vous avez retrouvé votre itinéraire. » 4 s, puis la manœuvre | idem |
| Tronçon non relié | « Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé. » | idem |
| En pause | « Guidage en pause » et « Reprendre » (gros bouton) | figée |
| Signal perdu (> 60 s) | « Signal GPS perdu · dernière position il y a 1 min » | figée |
| Arrivée | « Vous êtes arrivé. » | complète |

### B.3 Commandes et préférences
- Dans les commandes de la sortie : « Pause » ↔ « Reprendre », « Arrêter le guidage » (la sortie et son enregistrement
  continuent ; confirmation seulement si l'enregistrement tourne : « Le guidage s'arrête, l'enregistrement continue. »).
  « Terminer la sortie » reste la commande de l'enregistrement, distincte.
- Feuille « Annonces » (avant le départ ou en pause ; la voix se coupe d'un toucher à tout moment) : Voix (par défaut
  activée), Vibrations (activées), Son de l'alerte hors tracé (désactivé), Annoncer les virages (oui), Annoncer les
  étapes (oui). Les canaux G53 (`TICK`, `CONFIRM`, `WARN`, `ARRIVE`) se jouent selon ces choix et la politique D3.

### B.4 Ce que Codex raccorde (CW-GUIDANCE-001)
`OutdoorUse.guidanceCues` + `start()` au lancement volontaire, `CourseCues.hear(update, accuracyM)` à chaque fix
accepté, `stop()` ; synthèse vocale et vibreur selon les préférences ; persistance des préférences et de
l'instantané (`ResumeSnapshotStore`) ; notification d'écran verrouillé (D3). Adaptateur : `LiveGuidance.Update` + annonce
→ `GuidanceInput2027` (voir le code). L'Experience ne recompose jamais une phrase à partir de `maneuver` : elle montre
`textFr`.

## C. Ce qui est livré sur la branche Claude (à raccorder par Codex)

Prototypes fonctionnels : chaque geste agit à l'écran ; ce qui n'est pas encore raccordé à Android est dit par un
bandeau « Prototype : … » que l'hôte réel n'affiche pas.

| Composant | Fichiers | Ce qui est réel | Ce qu'attend le raccord |
| --- | --- | --- | --- |
| Planning | `experience-2027/…/planning/` (`PlanningInput`, `PlanningAgenda`, `PlanningIntent`, `PlanningForm`, `PlanningWords`, `PlanningPrototype`, `PlanningGoals` §A.7) ; `app-ui/…/Planning2027.kt` (`Planning2027`, `PlanningWeek2027`, `PlanningTodayLine2027`, feuilles, `GoalsBand2027`, `GoalSheet2027`, `Planning2027Prototype`) | agenda, trois natures, raison, non placés, cours suspendus, feuilles, formulaires et validation, reçus avec « Annuler », intentions | `SportPlanner.Plan` + journal → `PlanningInput2027` (KDoc de `PlanningInput.kt`, champ à champ) ; `PlanningIntent` → écritures ; recalcul après chaque écriture ; « Cette semaine » dans Entraînement, ligne dans Aujourd'hui ; « Voir la séance » et « Commencer » vers l'aperçu existant |
| Guidage | `experience-2027/…/outdoor/OutdoorGuidanceSession.kt` (+ `OutdoorGuidanceDemo.kt`, sortie synthétique du prototype) ; `app-ui/…/OutdoorGuidance2027.kt` (`GuidanceTopBand2027`, `GuidanceBottomBand2027`, commandes, feuille « Annonces », cadre autour du slot carte, `OutdoorGuidancePrototype2027`) | états B.2 et leurs mots, phrase G53 telle quelle, pictogrammes, préférences et canaux à jouer (`CuePlayback2027`), pause et reprise, arrêt du guidage distinct de la sortie | `LiveGuidance.Update` + annonce `CourseCues.hear` → `GuidanceInput2027` (KDoc, `valueOf(name)`) ; voix et vibreur depuis `CuePlayback2027` ; préférences persistées ; carte native dans le slot ; notification D3 |

Preuves : JUnit `PlanningAgendaTest`, `PlanningFormTest`, `OutdoorGuidanceSessionTest` (module 241/241) ; Robolectric
`Planning2027JourneyTest` 7/7 et `OutdoorGuidance2027JourneyTest` 7/7, captures 411 dp et 360 dp × police 200 %. Pas
de Galaxy : la lecture au soleil, le pouce, TalkBack et la voix réelle restent à vérifier sur appareil.

§A.7 (19 octobre 2026) : JUnit `PlanningGoalsTest` 9/9 (module `experience-2027` 379/379) ; Robolectric
`Planning2027JourneyTest` 9/9 (séance « Utile à », bande « Pour vos objectifs », feuille d'un objectif servi et d'un
objectif sans séance, « Voir les séances non placées », feuille de la séance avec son programme ; captures 411 dp et
360 dp × police 200 %, rien de coupé).
