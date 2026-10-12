# Ce que l'Experience attend des moteurs SPORT et GEO (2027)

> Contrat d'anticipation (Claude, Experience). Il **ne choisit aucun algorithme** et ne crée aucun moteur
> concurrent : il dit ce que les moteurs de programmation, prescription et progression (apport Mistral) et
> d'ingénierie géographique Outdoor (apport Grok Bot) doivent **exposer** pour que l'Experience explique,
> adapte et reste honnête. Les types proposés sont des **candidats** : à adopter, adapter ou remplacer par
> le propriétaire du moteur ; l'Experience s'y branche par un adaptateur. Rien ici n'est une décision
> produit nouvelle.

## 1. Règles communes

- **Des causes structurées et des nombres**, jamais seulement une phrase : l'Experience écrit le français,
  dans le même ton sur tous les écrans (Aujourd'hui, Entraînement, Progrès, Assistant).
- **Inconnu ≠ zéro** : un champ inconnu est absent ; l'écran dit « non fourni », jamais une valeur par défaut.
- **Chaque décision est datée, versionnée** (moteur, version, date) et **rattachée aux faits** du journal
  qui l'appuient (identifiants), sans recopier de données personnelles hors du journal.
- **Périmé se dit** : une empreinte des données d'entrée permet de savoir qu'une décision a été prise avant
  les dernières données.
- **Aucun diagnostic, aucune promesse** : forme du jour, douleur, relief ou terrain restent des faits et des
  limites, pas des avis médicaux ni des garanties de sécurité.

## 2. SPORT — programmation, prescription, progression

### 2.1 Ce qui existe aujourd'hui (engine-core)

| Donnée | Forme actuelle | Limite pour l'Experience |
| --- | --- | --- |
| Raisons d'une séance | `Plan.reasons : List<String>` | texte libre, ton et précision variables, non traduisible en composant |
| Ajustement d'un exercice | `Step.adjustment : PrescriptionAdjustment` (`kind` « increase », « decrease », « return », « restore » ; `reason` texte ; `evidence` identifiants ; `baseline` ; `phase`, `gapDays`, `percent`) | la cause est bonne ; les nombres sont aussi noyés dans le texte ; nature des faits non dite |
| Exercice sans ajustement | rien | « pourquoi cette dose ? » sans réponse |
| Progression d'un objectif | `GoalAnalysis` (`trend`, `confidence` en texte) | confiance non structurée |
| Après la séance | rien | l'écran ne sait pas ce qu'il faut demander |
| Trajectoire (`Coach.build` → `CoachTrajectory`) | `sessions[]` : `priority` (`ProgrammingPriority`), `intensity` et `stability` **en texte** (« Modérée », « Prête à vérifier »), `goals`, `estimatedMinutes`, `reasons` ; `recovery[]` (`stage` en texte, `gapDays`, `volumePercent`, `confirmedExposures`, `blocksHardWork`) ; `periodization[]` (`CoachPhase`) ; `notices`, `excluded` | priorité typée, le reste en mots du moteur ; la priorité de programmation ne doit jamais se lire comme un effort |
| Objectif en attente (`RunningPrograms.build`, et `HyroxPrograms`/`GripPrograms` côté Mistral) | `plans` vide + `blockers : List<String>` | l'état normal « en attente d'un repère » n'est pas typé : l'écran ne sait pas quelle action proposer |

### 2.2 Contrat candidat — `experience-2027/…/experience/engines/SportDecisions.kt`

`SessionDecision` : `planId`, `engine`, `engineVersion`, `decidedAt`, `inputsDigest?`, `confidence?`
(`LOW` · `MEDIUM` · `HIGH`), `confidenceLimitedBy` (causes), et :

- `doses : List<DoseDecision>` — par exercice : `baseline?` + `baselineAt?` (la référence datée),
  `target` (`Dose` : séries, répétitions ou durée ou distance, charge totale, par côté, repos, réserve
  visée en fourchette), **`cause`** (`PROGRESSION`, `HOLD`, `REDUCTION`, `RETURN_AFTER_GAP`, `RESTORE`,
  `DELOAD`, `READINESS_LOW`, `PAIN_PROTECTION`, `EQUIPMENT`, `TIME_AVAILABLE`, `GOAL_PRIORITY`, `TEST_DUE`,
  `CALIBRATION`, `SUBSTITUTION`, `UNKNOWN`), les nombres de la cause (`percent`, `step`/`steps`,
  `gapDays`, `replaces`), `evidence` (`EvidenceRef` : nature + identifiant + date), `stopRules`
  (douleur, technique, réserve sous un seuil, perte de vitesse).
- `progression : List<ProgressionState>` — phase du bloc (étalonnage, accumulation, intensification,
  allégée, test, reprise, entretien), semaine N sur M, stagnation datée avec ses faits.
- `feedback : List<FeedbackRequest>` — **ce que l'écran de fin de séance doit demander, et seulement
  cela** : réserve par série, effort de séance, douleur et où, technique tenue, temps réellement disponible ;
  « nécessaire » ou non.
- `wouldChange : List<ChangeTrigger>` — **ce qui changerait la décision** : réserve sous un seuil, douleur
  signalée, séance manquée, technique perdue, résultat de test → effet (cause).

### 2.3 Ce que l'Experience en fait — `DecisionExplainer` (déjà codé, testé)

Sur les trois fixtures synthétiques (`experience-2027/src/test/resources/engines/`) :

| Fixture | Ce que l'écran dit |
| --- | --- |
| `progression.json` | « 4 × 8 à 62,5 kg · 2 à 3 en réserve » ; « +2,5 kg depuis le 4 octobre. » ; « Progression prévue : la référence a été réussie. » ; « D'après 3 séries notées. » ; « Arrêter s'il reste moins de 1 répétition en réserve. » ; traction : « Première fois : pas de référence. » ; « Squat arrière : accumulation, semaine 2 sur 4, stagne depuis le 20 septembre (3 séances). » ; « S'il reste moins de 1 répétition en réserve (développé couché) : la charge baissera. » ; après la séance : « Les répétitions en réserve à chaque série (développé couché) — nécessaire pour la suite. » |
| `return-after-gap.json` | « Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant. » ; « 8 → 6 répétitions, 4 → 3 séries depuis le 23 septembre. » ; « Confiance moyenne : limitée par une interruption récente. » |
| `pain-protection.json` | « Remplace « développé couché ». » ; « D'après 1 douleur déclarée. » ; squat : « Raison non fournie par le moteur. » ; « Le moteur ne dit pas sur quelles données il a décidé. » ; confiance faible dite avec sa limite |

Et une décision prise avant les dernières données : « Décidée avant vos dernières données : elle sera
recalculée. »

**Le moteur actuel remplit déjà une partie du contrat** (`LegacyDecisions`, adaptateur candidat) :
`increase`/`decrease`/`return`/`restore` → causes ; pourcentage, étape, jours d'interruption, référence ;
faits en `UNSPECIFIED` (le moteur ne dit pas leur nature). Un exercice sans ajustement reste `UNKNOWN`,
jamais une cause devinée ; confiance, progression, retour attendu et déclencheurs restent absents.

### 2.4 Où cela apparaîtra (Experience, à brancher quand un moteur l'expose)

- **Aujourd'hui** : une phrase « pourquoi cette séance » tirée des causes, la confiance si elle est basse.
- **Aperçu de séance / partition** : par exercice, dose, changement daté, pourquoi, faits, arrêts ; la
  stagnation et la phase du bloc.
- **Fin de séance** : les seules questions de `feedback` (moins de saisies, mieux ciblées).
- **Progrès** : stagnations datées avec leurs faits ; changements de phase.
- **Assistant** : ses explications citent ces décisions (avec leur date et leur moteur), jamais une
  justification inventée.

### 2.5 Aligné sur la sortie réelle du moteur — trajectoire et attentes (`SportTrajectory.kt`, `TrajectoryExplainer.kt`)

Lu dans le contrat d'intégration de Mistral (`programme-sport-lab`, `docs/evidence/mistral-sport/CONTRATS-INTEGRATION-WORK.md`,
§1–§2 et §7 : « les chaînes du moteur sont des faits, pas des textes de produit ») et dans le code du moteur
présent sur la branche Claude (`Coach.kt`, `CoachRecovery.kt`, `RunningPrograms.kt`) :

- `SessionDecision` gagne `priority` (`HIGH`/`MEDIUM`/`LOW`, **programmation**), `intensity` (`HARD`/`MODERATE`/`EASY`,
  **effort**), `stability` (`READY`/`PROBABLE`/`FORECAST`, **jamais une réservation**), `calibration`,
  `estimatedMinutes` et `goals` (`GoalLink` : objectif, priorité, jours avant l'échéance, `GoalPhase` = `CoachPhase`).
- `TrajectoryDecision` : `sessions`, `pending` (`GoalPending` : objectif + `Blocker`s typés `NO_GOAL`,
  `DEADLINE_PASSED`, `REST_CHOSEN`, `SESSION_LIVE`, `SPORT_PAUSED`, `PACE_MISSING`, `RED_FLAG`, `RESTRICTION`,
  `TEST_TOO_OLD`, `UNKNOWN`), `recovery` (`GoalRecoveryState` : étape typée, jours, plafond, expositions confirmées
  sur nécessaires, travail difficile suspendu), `engineNotes` (les `notices`, **montrées comme les mots du moteur**
  en attendant des causes) et `excludedCount` (**diagnostic seulement, jamais montré comme un échec**).
- `CoachDecisions` (adaptateur candidat) lit d'abord les structures typées ; les chaînes **connues** du moteur
  actuel deviennent des causes, toute autre chaîne reste `UNKNOWN` avec ses mots (« Le moteur indique : « … » »),
  jamais une cause devinée.

Ce que l'Experience en dit (`TrajectoryExplainerTest`, sur la **sortie réelle** de `Coach.build` et
`RunningPrograms.build`, données synthétiques) :

| Situation | Ce que l'écran dit |
| --- | --- |
| En-tête de séance | « Priorité haute » et « Effort modéré » : deux informations, deux phrases, aucun mot commun |
| Première séance de l'horizon | « Prochaine : à vérifier avant de commencer. » ; les lointaines : « Prévisionnelle : une piste, pas un rendez-vous. » |
| Objectif servi | « Pour « 5 km » · échéance dans 9 jours · phase spécifique » (la phase est celle du moteur, `CoachPhase`) |
| Séance de repères | « Séance de repères : elle mesure, elle ne prouve encore rien. » (jamais présentée comme une réussite) |
| Journal vide | « 5 km : pas encore de repère — on commence prudemment. » |
| Allure manquante (`plan == null` + blocage) | titre « 5 km : en attente », étape « Il manque votre allure facile actuelle pour proposer une course. », action « Renseigner mon allure » |
| Repos choisi | « Repos choisi aujourd'hui. Rien à rattraper. » — aucune action poussée |
| Signal d'alerte | aucune action d'effort, quelle que soit l'autre attente |
| Texte inconnu (Hyrox, préhension…) | « Le moteur indique : « … » » |
| Rien de proposable | « Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper. » |

**Demandes au moteur SPORT** (relais CW-ENGINES-001, à arbitrer par son propriétaire) : exposer `intensity`,
`stability`, `stage` de reprise et chaque blocage/signalement **en énumérations** (les mots restent possibles
à côté, pour le diagnostic) ; dire le nombre d'expositions nécessaires (aujourd'hui une constante « trois ») ;
publier les blocages de `HyroxPrograms` et `GripPrograms` dans la même typologie. Tant que ce n'est pas fait,
l'adaptateur garde les mots et ne devine rien.

### 2.6 Mesures et preuves attendues du moteur SPORT

Déterminisme (mêmes entrées, même décision, même empreinte) ; temps de décision d'une semaine sur le
Galaxy ; décisions reproductibles depuis les fixtures ; refus explicite (cause `UNKNOWN` plutôt qu'une
cause plausible) ; aucune donnée de santé utilisée sans le périmètre consenti (règles Santé existantes).

### 2.7 Candidats multisport lus (lab Mistral `fee05ba`, non intégrés)

`BikeReferences` (référence vélo = sortie mesurée déclarée, datée, < 28 jours ; vitesse = celle de la sortie ;
watts seulement si capteur ; périmée ou implausible **ignorée avec raison**), `BrickPrograms` (enchaînement :
vitesse chiffrée ou durée seule), `MultisportJournal` (réalisé reconstruit **par phase**, correction d'une
phase sans toucher aux autres). Ce que l'Experience devra en dire, donc ce que le moteur devra exposer :

| Fait du moteur | Ce que l'écran dit | Forme attendue |
| --- | --- | --- |
| Origine de la référence | « 24,3 km/h : votre sortie du 2 octobre (vitesse calculée) » ; « 182 W : capteur » | origine typée (`DECLARED_RIDE`, `POWER_SENSOR`) + date + identifiant de la sortie |
| Référence écartée | « Votre sortie du 1er septembre a plus de 28 jours : la phase vélo reste en durée. » | raison typée (`TOO_OLD`, `IMPLAUSIBLE_SPEED`, `MISSING_DISTANCE`) + nombres, pas une phrase |
| Phase corrigée | Progrès : « course corrigée le 12 octobre ; vélo inchangé » | identifiant de phase + date de correction |

Mêmes règles qu'en §2.5 : tant que ces raisons restent des chaînes, l'Experience les montre comme les mots du
moteur et ne devine rien.

## 3. GEO — itinéraires, terrain, relief (Outdoor)

### 3.1 Ce que l'Experience consomme déjà — `route-safety-v2` (OUTDOOR-2027, ROUTE-SAFETY-V2)

Segments en mètres le long du tracé, verdict (`LIKELY_SUITABLE` … `RESTRICTED`) **par mode**, raisons
codées avec leur **source** (IGN, OSM, terrain, carte hors ligne, relief, signalement), pentes, géométrie
séparée de la praticabilité, couverture et positionnement des données, avertissement « pas une garantie ».
L'Experience en fait le ruban de confiance, les passages et les inconnus, « Avant de partir ».

### 3.2 Ce qu'il manque pour une Experience aboutie (à exposer par le moteur GEO)

| Besoin | Pourquoi (écran) | Forme attendue |
| --- | --- | --- |
| **Fraîcheur par source et par segment** (date de la donnée, pas du calcul) | dire « carte de 2023 » vs « signalé hier » | `observedAt?` par raison/évidence |
| **Validité temporelle** (fermetures saisonnières, horaires, chasse, travaux) | ne pas dire « adapté » un jour où c'est fermé | intervalle de validité + source, sinon « inconnu » |
| **Confiance du revêtement et de la difficulté** (canonique, déduite, inconnue) | distinguer « sentier » déclaré et déduit | statut à trois états, jamais un défaut |
| **Hypothèses d'estimation de temps par mode** (vitesse de base, dénivelé, arrêts) | « ≈ 1 h 40 en marche » expliqué et réglable | hypothèses chiffrées, pas seulement un total |
| **Relief : source et précision verticale** | ne pas tracer une pente plus précise que la donnée | source + pas d'échantillonnage + incertitude |
| **Points utiles** (eau, abri, sortie de secours, couverture mobile connue ou inconnue) | préparation et repli | liste typée, inconnue dite |
| **Alternatives et différences** | « plus long de 1,2 km, évite 600 m incertains » | différence structurée entre deux itinéraires |
| **Topologie prouvée** (identité de tronçon, raccords) | ne jamais relier ce qui ne l'est pas | statut de raccord par jonction (existe déjà : `GeometryStatus`) |

Préparation Work déjà lue : `OsmTopologyEvidence` (candidat, non adopté) — l'Experience l'acceptera si elle
distingue géométrie, accès, difficulté canonique/inconnue, visibilité, surface et conditions inconnues,
**sans** transfert d'attributs par voisinage ni verdict nouveau.

### 3.3 Candidats lieux et hors ligne lus (lab Grok `ae7c2c3`, non intégrés)

`WorldPlaceSearch` (IGN en ligne pour la France + GeoNames hors ligne ; `Mode` `ONLINE_FR_AND_OFFLINE` /
`OFFLINE_ONLY` / `NO_SOURCE` ; jeton de requête ; doublons possibles ; attribution ; **placement manuel
toujours proposé**), `PlaceIndexStore` (paquets versionnés : `Health` `OK`/`MISSING`/`CORRUPT`/`UNREADABLE`,
`Freshness` `CURRENT`/`STALE`/`UPDATE_AVAILABLE`/`NOT_INSTALLED`, date des données), `OfflineCorridor`
(`Plan` en emprises, arêtes non couvrables rapportées ; `Update` : gardées / devenues inutiles / à ajouter,
points non couverts). Déjà structuré comme l'Experience le demande ; restent à exposer :

| Besoin | Pourquoi (écran) | Forme attendue |
| --- | --- | --- |
| `notesFr` en **causes** | dire « index hors ligne à réinstaller » dans le ton de l'app, avec l'action | `PlaceNote(kind, pack?)` ; les mots du moteur à côté |
| Source et date **par résultat** | « Mumbai (anciennement Bombay) · GeoNames, données de mars 2026 » | source + `dataDate` + nom historique sur chaque candidat |
| Taille des emprises à ajouter | « 2 zones à ajouter (≈ 38 Mo), 1 devenue inutile » avant de partir | octets estimés par emprise (le téléchargement reste à Work) |
| Arêtes non couvrables | « Cette portion franchit l'antiméridien : elle ne peut pas être préparée hors ligne. » | déjà exposé (`uncrossableEdges`) — l'Experience le dira tel quel |

Une réponse arrivée après une nouvelle saisie n'est jamais affichée (le jeton le garantit) ; sans réseau ni
paquet, l'écran propose de placer le point à la main plutôt qu'un échec.

### 3.4 Règles d'honnêteté Outdoor (inchangées, rappelées au moteur)

Aucun sentier « sûr », aucune route « impraticable » automatiquement ; une donnée absente rend un segment
« incertain », jamais « adapté » ; la position et l'itinéraire de la personne ne quittent pas l'appareil
sans action explicite.

## 4. Ce qui est prêt sur la branche Claude

- `SportDecisions.kt` (contrat candidat, sérialisable, aller-retour JSON sans perte) ;
- `DecisionExplainer` (français de l'Experience) et `LegacyDecisions` (adaptateur depuis le moteur actuel) ;
- trois fixtures synthétiques et `DecisionExplainerTest` (3) ;
- `SportTrajectory.kt` (trajectoire, attentes, reprises), `TrajectoryExplainer` et `CoachDecisions` (adaptateur
  depuis `Coach.build` et `RunningPrograms.build`), `TrajectoryExplainerTest` (3) sur la sortie réelle du moteur ;
- ce document. Aucun écran n'est encore branché : un moteur qui expose le contrat sera dit sans autre
  travail de formulation ; le branchement des écrans suivra son arrivée.


### Qualification du raccord Work M — 11 octobre 2026

Work reporte la présentation existante `LegacyDecisions` dans l'aperçu et le libellé de stabilité de `CoachDecisions` sur la trajectoire, avec la date réelle de l'activité d'ancrage lorsqu'elle est disponible. Cela ne branche pas le candidat SPORT Mistral ni une décision globale nouvelle dans AppModel. Les cinq modules purs compilent ; 16 tests JVM ciblés sont exécutés et verts contre les classes Work. La compilation Android et les parcours Robolectric du report M restent à qualifier. Aucun fait manquant, date 0, prescription ou écriture n'est ajouté par ce raccord.
