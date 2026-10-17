# CHECKPOINT 48 — SÉANCES DE COURSE À LA DEMANDE, TYPES RÉELS ET DURÉES ADAPTATIVES

Le moteur possédait déjà de vrais types de séances de course ([RunSessions] :
tempo, seuil, fractionnés, VMA, côtes, sortie longue) mais la demande libre
(`SessionOnDemand.propose` avec `SessionKind.RUN`) ne produisait qu'une course
facile. Cette mission rend les types réellement **choisissables** dans la même
interface à la demande — sans second moteur, sans objectif imposé, sans inventer
une référence.

## SHA et périmètre

- Base : `1085cd208bab39832d1c3eb372c9b1d52d2a91e0` (checkpoint 47B, HEAD réel
  vérifié au départ, workspace propre).
- **Branche de développement dédiée `vibe/run-sessions-48-ef47ff`** créée depuis
  ce SHA stable : Work continue d'intégrer 47B sur `mistral/sport-2027` sans
  subir de changements concurrents ; la mission 48 est indépendante et ne
  retardera pas le portage Galaxy de 47B.
- SHA du lot : HEAD de la branche après push (annoncé dans la PR dédiée).

## Capacités

### 1. Types réels dans la demande : `RunSessionsOnDemand`

Module pur qui réutilise `RunTrainingZones` (Luc Léger mesuré vs Cooper
estimatif — distinction conservée, jamais de VMA inventée) et le schéma de plan
de `RunSessions` (échauffement marche + cheville + **trot chiffré**, travail,
**retour au calme chiffré**) :

- `RunSessionsOnDemand.Kind` : EASY (défaut = course facile cp46 **exacte**),
  TEMPO, THRESHOLD, SHORT_INTERVALS, LONG_INTERVALS, VMA, LONG_RUN ;
- branchement par `SessionOnDemandRequest.runKind` (paramètre **optionnel**,
  null = comportement antérieur inchangé) et `SessionOnDemand.propose(..., tests)`
  (paramètre **optionnel** aussi : la référence VMA vient des résultats de tests
  standardisés) ;
- le type change RÉELLEMENT la prescription : tempo = 1 × 20 min en zone TEMPO
  (0,72-0,82 VMA) ; fractionné court = 8 × 45 s en zone VMA (0,92-1,05) ; seuil
  = 2 × 10 min ; fractionné long = 4 × 4 min ; VMA = 6 × 60 s — structures et
  **fenêtres d'allure distinctes**, sourcées du test, rien de commun avec une
  course facile hormis l'échauffement et le retour au calme ;
- refus des types VMA-dépendants sans référence admissible : **explicite**, avec
  la voie de calibration réelle (Luc Léger prioritaire ou Cooper estimatif) et
  l'offre explicite de la course facile — aucune boucle de confirmations, aucune
  dégradation silencieuse ;
- aucune création d'objectif ni de performance : la séance libre reste une
  proposition pure (testé).

### 2. Correctif de la rigidité « sortie longue »

`RunSessions.Kind.LONG_RUN` imposait 70 minutes fixes et exigeait la référence
VMA. `RunSessionsOnDemand` corrige :

- **aucune VMA n'est déduite** d'une sortie longue : l'allure est la plage facile
  réellement déclarée (élagée vers le bas, conversation obligatoire) ;
- durée **bornée par le niveau démontré** : min(dernière sortie continue
  démontrée × 1,25 ; budget − 18 min d'échauffement/retour) — une demande de
  35 min reçoit 17 min réelles, jamais 70 (testé) ;
- sans sortie continue d'au moins 40 minutes démontrée : **refus explicatif**
  avec la voie de progression réelle (« allongez d'abord la course facile ») —
  jamais une longue distance inventée ;
- le bornage est DIT avec les nombres réels (dernière sortie, facteur, plafond).

### 3. Conversation

- « Je veux faire une séance de fractionné court de 40 minutes » → séance réelle
  au premier tour (8 × 45 s VMA sourcée) ;
- « Finalement, fais-moi une course facile de 35 minutes » → la proposition est
  **refaite** : le dernier type ET la dernière durée explicites remplacent
  l'acquis (correctif : une durée re-dite mettait à jour la demande figée) ;
- « Je préfère une séance tempo plutôt qu'un footing » → tempo réel (20 min,
  allure tempo vérifiée plus rapide que l'allure facile déclarée) ;
- un type de course porte sa discipline (la course devient le souhait, aucune
  question discipline relancée).

### 4. Côtes

Le refus faute de relief réel est **conservé** (`RunSessions` : aucune donnée de
pente, aucune pente fictive). Contrat futur documenté ci-dessous — le moteur GEO
n'est jamais requis pour les séances sur plat.

## Tests réellement exécutés — 1443 tests, 0 échec

`RunSessionsOnDemandTest` (13 nouveaux) + régression adaptée
(`:engine-core:test :domain-model:test :content:test` = 1443, 0 échec) :

- course facile sans historique : prudente (17 min pour 35 demandées), allures
  chiffrées sur échauffement couru, travail et retour au calme ;
- tempo vs fractionné avec Luc Léger validé : structures distinctes (1×20 min vs
  8×45 s), allure tempo PLUS LENTE que la fenêtre VMA — le type change la
  prescription, pas le titre ;
- fractionné sans référence : refus avec « Voie réellement disponible » et
  « course facile reste disponible » ;
- sortie longue bornée : 50 min démontrées + budget 60 → 42 min ; demande 35
  → 17 min ; 75 min démontrées + budget 100 → 82 min ;
- sortie longue sans base (aucune sortie / 20 min) : refus avec la voie de
  progression ;
- conversation : dernier choix conservé, proposition périmée remplacée, tempo
  préféré au footing réellement changé ;
- douleur no_run : refus nommé ;
- aucun objectif ni performance créés, journal intact ;
- seuil vs VMA : fenêtres sourcées distinctes (VMA plus rapide) ;
- rétrocompatibilité : null et EASY donnent la course facile cp46 identique
  (mêmes ids et durées d'étapes).

## Exemples de prescriptions réellement produites (Luc Léger palier 6 = 11 m/s)

- **Tempo 45 min** : marche 3 min → chevilles → trot 5 min (7:15-7:35/km) →
  **20 min en zone Tempo 4:18-4:43/km** → retour au calme 5 min (8:00-8:30/km)
  → respiration. Notice : « Zones issues du test Luc Léger ».
- **Fractionné court 45 min** : échauffement identique → **8 × 45 s en zone
  VMA 3:10-3:35/km, récupération 75 s** → retour au calme chiffré.
- **Sortie longue budget 60, dernière sortie 50 min** : échauffement → **42 min
  en endurance fondamentale 6:40-7:20/km** (50 × 1,25 = 62,5 plafonné par le
  budget), notices de bornage avec les nombres réels, aucune VMA déduite.
- **Fractionné sans test** : refus — « Aucun test de course valide dans les 28
  derniers jours… Voie réellement disponible : passez un test Luc Léger
  (mesure de palier, prioritaire) ou un Cooper… La course facile reste
  disponible ».

## Limites

- Les récupérations des fractionnés sont prescrites en marchant (instruction) ;
  le catalogue n'a pas d'étape « trot de récupération » dédiée — aucune portion
  courue sans allure chiffrée pour autant.
- Les types restent à doses de référence prudemment bornées par le budget
  (tempo 12-20 min, fractionné 6-8 × 45 s) : la durée demandée n'est jamais
  remplie artificiellement — l'écart est dit.
- `RunSessions` (par objectif) garde son comportement pour le programme de fond ;
  `RunSessionsOnDemand` sert la demande libre. Aucun des deux n'est modifié
  dans ses lois.

## Contrat d'intégration Android minimal (Work / Cursor)

**Tout est optionnel — zéro changement requis pour les appelants existants.**

```kotlin
// Course typée : le type EST un choix distinct de la discipline.
val proposal = SessionOnDemand.propose(pack, input, now, SessionOnDemandRequest(
    kind = SessionKind.RUN, minutes = 45, bodyweightOnly, gymSetup, focus,
    runKind = RunSessionsOnDemand.Kind.SHORT_INTERVALS,  // null = course facile cp46
    sessionEquipment, excludedSports, at,
), tests = listOf<TestResult>())  // tests standardisés du journal ; vide = refus honnête des types VMA

// Conversation : tests transmis pour que les types course y soient disponibles.
SessionOnDemandConversation.turn(pack, input, now, state, text, tests = tests)
```

- `RunSessionsOnDemand.Kind` expose `label` pour l'UI (sélecteur de type course) ;
- `propose` refuse les types VMA-dépendants quand `tests` est vide : afficher
  `blockers` tels quels (la voie de calibration y est écrite) ;
- `SessionOnDemandBridge` et tous les contrats 46/47/47B sont inchangés.

## Contrat futur Outdoor (côtes) — pas de simulation

Le moteur peut accepter, quand Outdoor/Grok fournira un **parcours réel validé**
(pente mesurée, distance, sécurité), une extension typée « côtes » fondée sur
ce terrain réel. Tant que ce contrat n'existe pas : refus honnête, aucune pente
inventée, le moteur GEO n'est jamais requis pour le plat.

---

Après ce checkpoint : la mission 48 est livrée sur SA branche dédiée
(`vibe/run-sessions-48-ef47ff`), indépendante du portage de 47B ; le moteur
reste stable, aucune mission 49 n'est démarrée.
