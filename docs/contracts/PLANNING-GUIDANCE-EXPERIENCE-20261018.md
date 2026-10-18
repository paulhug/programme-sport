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
| Planning | `experience-2027/…/planning/` (`PlanningInput`, `PlanningAgenda`, `PlanningIntent`, `PlanningForm`, `PlanningWords`, `PlanningPrototype`) ; `app-ui/…/Planning2027.kt` (`Planning2027`, `PlanningWeek2027`, `PlanningTodayLine2027`, feuilles, `Planning2027Prototype`) | agenda, trois natures, raison, non placés, cours suspendus, feuilles, formulaires et validation, reçus avec « Annuler », intentions | `SportPlanner.Plan` + journal → `PlanningInput2027` (KDoc de `PlanningInput.kt`, champ à champ) ; `PlanningIntent` → écritures ; recalcul après chaque écriture ; « Cette semaine » dans Entraînement, ligne dans Aujourd'hui ; « Voir la séance » et « Commencer » vers l'aperçu existant |
| Guidage | `experience-2027/…/outdoor/OutdoorGuidanceSession.kt` (+ `OutdoorGuidanceDemo.kt`, sortie synthétique du prototype) ; `app-ui/…/OutdoorGuidance2027.kt` (`GuidanceTopBand2027`, `GuidanceBottomBand2027`, commandes, feuille « Annonces », cadre autour du slot carte, `OutdoorGuidancePrototype2027`) | états B.2 et leurs mots, phrase G53 telle quelle, pictogrammes, préférences et canaux à jouer (`CuePlayback2027`), pause et reprise, arrêt du guidage distinct de la sortie | `LiveGuidance.Update` + annonce `CourseCues.hear` → `GuidanceInput2027` (KDoc, `valueOf(name)`) ; voix et vibreur depuis `CuePlayback2027` ; préférences persistées ; carte native dans le slot ; notification D3 |

Preuves : JUnit `PlanningAgendaTest`, `PlanningFormTest`, `OutdoorGuidanceSessionTest` (module 241/241) ; Robolectric
`Planning2027JourneyTest` 7/7 et `OutdoorGuidance2027JourneyTest` 7/7, captures 411 dp et 360 dp × police 200 %. Pas
de Galaxy : la lecture au soleil, le pouce, TalkBack et la voix réelle restent à vérifier sur appareil.
