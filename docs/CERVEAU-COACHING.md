# Le cerveau de coaching — modèle, équations, invariants

Branche : `fable/cerveau-coaching`, partie de `codex/convergence-experience-20261102` (`601c81af`). Version visée : V1.1.
Rédigé le 16/11/2026. Aucune fonctionnalité nouvelle pour la personne : c'est la logique existante, réunie en un seul modèle.

L'état d'avancement (fait, branché, restant) est au §9, tenu à jour à chaque lot.

---

## 1. Le problème

Cinq mécanismes décident aujourd'hui de la même chose (« que peut-on demander à cette région du corps, maintenant ? ») sans se connaître :

| Mécanisme | Fichier | Ce qu'il sait | Ce qu'il ignore |
| --- | --- | --- | --- |
| `AnatomicalLoad` | `engine-core/.../AnatomicalLoad.kt` | Indice par zone large (7 zones du pack), demi-vie 36 h | Les régions anatomiques, la charge chronique, l'incertitude |
| `DigitalBody` couche Sollicitation | `experience-2027/.../body/DigitalBody.kt` | Séries pondérées par rôle, par région anatomique | L'intensité, le temps qui passe, la récupération |
| `CoachRecovery` | `engine-core/.../CoachRecovery.kt` | Reprise après pause, par objectif (70/80/90 %) | Les régions, la fatigue |
| `ExerciseProgress` (`Policy.maxLoadJump`) | `engine-core/.../ExerciseProgress.kt` | +10 % au plus sur la charge d'un exercice | Le volume de la semaine, les autres exercices de la région |
| `RestrictionGate`, `PainTriage` | `engine-core/.../RestrictionGate.kt` | Règles de douleur par étape | La région anatomique douloureuse quand aucune règle ne s'applique |

Conséquences : le Corps numérique montre une région « allumée » que le Coach ne regarde pas ; une séance arrêtée compte parfois comme une exposition de reprise ; deux ambitions qui chargent la même région ne se partagent aucun budget ; aucune explication ne cite la même preuve que la décision.

## 2. Le principe

Un seul état, un seul gouverneur, une seule explication.

```
journal (activités réalisées, douleurs)          taxonomie anatomique (exercice → régions)
              │                                                   │
              └──────────────► 1. DOSES par région ◄──────────────┘
                                      │
                               2. ÉTAT par région (fatigue courte, charge 7 j, charge 42 j, incertitude)
                                      │
   séances candidates (moteurs existants) ──► 3. GOUVERNEUR (contraintes en cascade) ──► proposition
                                      │
                               4. EXPLICATION (valeurs utilisées + entrées du journal citées)
```

Le cerveau **ne génère aucune séance**. Les générateurs existants (`Coach`, `RunningPrograms`, `SessionOnDemand`…) restent les seuls auteurs des séances et `ExerciseProgress` reste le seul auteur d'un palier de charge. Le cerveau reçoit des séances candidates et ne sait que **garder, retenir la progression, plafonner l'intensité, retirer des séries ou retirer une étape**. Il ne peut donc, par construction, rien ajouter.

Emplacement : `engine-core/src/main/kotlin/com/programmesport/cerveau/`, Kotlin pur, sans horloge ni aléa. La taxonomie anatomique vit dans `anatomy-v2`, dont `engine-core` ne dépend pas : le cerveau reçoit un `RegionAtlas` (interface), et l'adaptateur vers `ExerciseAnatomyCatalog` vit dans `experience-2027`.

## 3. Lot 1 — dose, fatigue, récupération

### 3.1 Les entrées retenues

Une activité entre dans le modèle si `ActivityFacts.isTrainingInput` est vrai (réalisée ou **partielle**, non conflictuelle), si elle est vérifiée, et si elle n'est pas dans le futur. Les doublons d'identifiant sont retirés. Une activité `PARTIAL` (séance arrêtée, décision du propriétaire) apporte exactement ses séries réalisées, rien de plus. Une activité `ABANDONED` n'apporte rien.

Blocs comptés : `MAIN`, `CORE`, `MOBILITY` (comme `AnatomicalLoad`). L'échauffement et le retour au calme ne comptent pas.

### 3.2 La dose d'une série

Unité : **UA** (unité arbitraire). Convention : *une série dure (RPE 9) sur un muscle principal vaut 1 UA*.

```
dose(série, région k) = v(série) × φ(effort) × part(exercice, k)
```

- **Volume `v`.** Série en répétitions : `v = 1`. Série en durée ou en distance (gainage, course, rameur) : `v = minutes / 6`, bornée à `[0,25 ; 10]`. Pour une distance sans durée, `minutes = distance / 1000 × 6` (allure neutre de 6 min/km, dite comme estimation).
- **Effort `φ`.** L'effort vient d'`EffortScale.effort(rpe, rir)` (déclaré, sinon déduit du RIR). `φ(RPE) = clamp((RPE − 3) / 6 ; 0,15 ; 1,15)` : RPE 9 → 1 ; RPE 6 → 0,5 ; RPE 10 → 1,15.
- **Effort inconnu.** `φ` central = 0,67 (RPE 7), et la série porte un intervalle `[φ(5) ; φ(10)] = [0,33 ; 1,15]`. L'inconnu n'est jamais remplacé par une valeur présentée comme sûre.
- **Part `part(exercice, k)`.** Rôle le plus fort d'un muscle de l'exercice dans la région : principal 1, secondaire 0,5, stabilisateur 0,25. C'est la convention déjà affichée par le Corps numérique. Une région n'est comptée qu'une fois par série, quel que soit le nombre de ses muscles.

Activité sans série (sortie de course importée, par exemple) : une seule dose `v = minutes actives / 6`, `φ` depuis le RPE de l'activité, répartie par `RegionAtlas` sur l'identifiant du sport. Sport sans correspondance anatomique : la dose est **non localisée**, comptée dans l'incertitude, jamais répartie au hasard.

**Pourquoi ces choix.** Le nombre de séries proches de l'échec est la mesure de volume la mieux reliée à l'adaptation musculaire (Schoenfeld, Ogborn, Krieger 2017, *J Sports Sci* ; Baz-Valle et al. 2022). Le produit durée × effort perçu est la charge de séance de Foster (2001, *J Strength Cond Res*). Le facteur 6 min ≈ 1 série est une convention de raccord entre les deux ; elle est sans effet sur les décisions, qui comparent toujours une région à **son propre passé**.

### 3.3 La dynamique

Modèle à deux composantes (Banister et al. 1975 ; Calvert et al. 1976 ; Busso 2003), par région, complété d'une composante locale courte. Pour une région `k` et des doses `w_i` aux instants `t_i ≤ t` :

```
A_k(t) = Σ w_i · 2^(−(t − t_i) / 36 h)                      fatigue locale (UA)
F_k(t) = (1/7)  · Σ w_i · e^(−(t − t_i) / 7 j)              fatigue de charge (UA/jour)
G_k(t) = (1/42) · Σ w_i · e^(−(t − t_i) / 42 j)             aptitude, charge supportée (UA/jour)
R_k(t) = F_k / G_k                                          rapport charge récente / charge habituelle
```

| Constante | Valeur | Justification |
| --- | --- | --- |
| Demi-vie de `A` | 36 h | La force et la fonction musculaire reviennent en 48 à 96 h après une séance de musculation ordinaire (Damas et al. 2018 ; Bartolomei et al. 2017). À 72 h il reste 25 %. C'est aussi la constante déjà en production dans `AnatomicalLoad`. |
| `τ_F` | 7 j | Valeur classique de la composante de fatigue (Busso 2003 ; « charge aiguë » de 7 jours, Hulin et al. 2016). |
| `τ_G` | 42 j | Valeur classique de la composante d'aptitude (Banister ; Morton et al. 1990 donnent 45 j). |
| Seuils de `R` | 1,3 et 1,5 | Zones du rapport charge aiguë / chronique (Gabbett 2016), en moyennes exponentielles (Williams et al. 2017). |

**Réserve assumée.** Le rapport aigu/chronique est contesté comme prédicteur de blessure (Impellizzeri et al. 2020). Il n'est donc utilisé que comme **frein** (retenir une progression, plafonner une intensité), jamais pour annoncer un risque ni pour autoriser plus.

### 3.4 L'état d'une région

- **Dose de séance typique `S_k`** : médiane des doses de séance de la région sur 42 jours. Avec moins de 3 séances : `S_k = 6 UA` (a priori), marqué comme tel.
- **Récupération locale**, d'après `a = A_k / S_k` calculé sur la borne **haute** de `A` :

| État | Condition | Lecture |
| --- | --- | --- |
| `CHARGEE` | `a ≥ 0,5` | Moins de 36 h environ après une séance typique |
| `EN_RECUPERATION` | `0,25 ≤ a < 0,5` | Entre 36 et 72 h |
| `DISPONIBLE` | `a < 0,25` | Au-delà de 72 h |

- **Tendance de charge**, d'après `R_k` quand il est fiable : `HABITUELLE` (`R ≤ 1,3`), `EN_HAUSSE` (`1,3 < R ≤ 1,5`), `POINTE` (`R > 1,5`), sinon `INCONNUE`.

### 3.5 L'incertitude, explicite

Chaque état de région porte :

- un **intervalle** `[bas ; haut]` sur `A`, `F`, `G`, obtenu en rejouant le modèle avec `φ` bas et `φ` haut pour les séries sans effort renseigné ;
- un **niveau de preuve**, avec l'énumération existante `EvidenceStatus` :

| Niveau | Condition (région, 42 derniers jours) |
| --- | --- |
| `INSUFFISANT` | moins de 3 séances, ou moins de 14 jours entre la première et la dernière donnée du journal |
| `HYPOTHESE` | 3 à 5 séances |
| `TENDANCE_CONDITIONNELLE` | au moins 6 séances et au moins 28 jours d'historique |
| `CONSTAT` | jamais : une dose reste une estimation |

- la **nature** `EpistemicNature.ESTIMATION`, toujours ;
- les **limites** en clair : nombre de séries sans effort renseigné, exercices sans correspondance anatomique, activités non localisées.

Règle de prudence : toute décision lit la borne **haute** de la fatigue. Avec un niveau `INSUFFISANT`, `R` est `INCONNUE` et **aucune progression n'est accordée** ; la séance candidate est gardée telle quelle, sous le plafond de plancher du §4.4.

## 4. Lot 2 — le gouverneur

### 4.1 Entrées et sortie

```
CoachingBrain.propose(journal, atlas, candidats, maintenant, fuseau) → CoachingProposal
```

Un **candidat** est une séance produite par un moteur existant : `Plan`, jour prévu (0 = aujourd'hui, jusqu'à 6), identifiants des objectifs servis, priorité (`Goal.priority`). La **proposition** contient, pour chaque candidat, le plan ajusté et une `CoachingDecision` par étape :

| Verdict | Effet sur l'étape |
| --- | --- |
| `PROGRESSION_ADMISE` | inchangée ; un palier proposé par `ExerciseProgress` peut être appliqué |
| `MAINTENUE` | inchangée ; aucun palier (progression retenue) |
| `INTENSITE_PLAFONNEE` | `hard = false`, `rir ≥ 3`, allures inchangées ; aucun palier |
| `VOLUME_REDUIT` | moins de séries ; aucun palier |
| `RETIREE` | étape absente du plan ajusté ; aucune étape de remplacement n'est inventée |

Si un signal d'alerte (`Pain.redFlag`) est ouvert, la proposition est vide et le dit : c'est le comportement actuel du `Coach`.

### 4.2 La cascade

Les contraintes sont appliquées dans cet ordre ; chacune ne peut que restreindre.

1. **Douleur** (§4.3).
2. **Reprise après pause** (§4.5).
3. **Fatigue régionale** : région `CHARGEE` le jour prévu → `INTENSITE_PLAFONNEE` pour les étapes dont la part sur cette région est ≥ 0,5 ; région `EN_RECUPERATION`, tendance `EN_HAUSSE` ou `INCONNUE` → `MAINTENUE` ; tendance `POINTE` → `INTENSITE_PLAFONNEE`. La fatigue du jour prévu est projetée : décroissance de `A`, plus les candidats placés avant.
4. **Séance interrompue** (§4.6).
5. **Objectifs concurrents** (§4.7), puis **rampe hebdomadaire** (§4.4), qui a le dernier mot sur le volume.

### 4.3 Douleur

Une douleur est ouverte au sens de `RestrictionGate.isOpen`.

- Étape qui correspond à une règle de la douleur (`RestrictionGate.matching`, inchangé) → `RETIREE`.
- Étape dont l'exercice sollicite une **région douloureuse** (part > 0), sans règle correspondante → `INTENSITE_PLAFONNEE`, et jamais de progression.
- Région douloureuse : régions de la taxonomie rattachées à la zone déclarée (`RegionAtlas.painRegions`). Zone non reconnue ou « autre » : **toutes** les régions sont tenues pour douloureuses (même prudence que `BodyLocation.affects`).

Le cerveau ne lève aucune restriction existante et n'en remplace aucune : `SessionActionSafety` et `RestrictionGate` continuent de s'appliquer après lui.

### 4.4 La rampe hebdomadaire bornée

Jours civils dans le fuseau de la personne ; `J0` = aujourd'hui. Pour une région `k` :

```
P1, P2, P3 = doses réalisées des fenêtres [J0−7 ; J0−1], [J0−14 ; J0−8], [J0−21 ; J0−15]
B_k = max(P1, P2, P3)                           meilleure des trois dernières semaines
H_k = médiane des doses non nulles des 15 fenêtres de 7 jours avant J0 (0 s'il y en a moins de 3)
Plafond_k = max( PLANCHER ; (1 + δ) · B_k ; ρ_k · H_k )
```

- `δ = min(Policy.maxLoadJump ; 0,10)` : +10 % au plus, la règle déjà retenue pour le volume de course (D-43) et pour la charge d'un exercice. Un pack ne peut pas l'élargir.
- `PLANCHER = 4 UA` par région et par fenêtre de 7 jours : le bas de la plage de volume minimal efficace (environ 4 séries par groupe musculaire et par semaine, Schoenfeld et al. 2017 ; Iversen et al. 2021). Sans lui, un journal vide interdirait toute première séance.
- `ρ_k ≤ 0,9` : coefficient de reprise du §4.5. Il autorise à revenir **vers** sa semaine habituelle après une semaine légère ou une pause, jamais au-dessus.

**Règle.** Pour chaque candidat placé au jour `J0 + d` et chaque région : la dose réalisée des jours `[J0 + d − 6 ; J0]` plus la dose **proposée** des jours `[J0 ; J0 + d]` (bornée à la fenêtre de 7 jours) ne dépasse pas `Plafond_k`. Les doses proposées sont évaluées sur leur borne haute (effort prévu : `10 − RIR`, RPE 9 pour une étape `hard`, RPE 8 sinon).

Quand la règle est violée, on retire **une série à la fois** à l'étape qui pèse le plus sur la région la plus en dépassement (départage : ordre des candidats, puis identifiant d'étape) jusqu'au respect. Une étape tombée à zéro série est `RETIREE`. L'algorithme termine : le nombre total de séries décroît strictement.

### 4.5 Reprise après pause

Par région. Une **pause** est un écart d'au moins 7 jours entre deux expositions consécutives, ou entre la dernière exposition et aujourd'hui, terminé depuis 21 jours au plus (ou en cours).

| Longueur de la pause | `ρ` de départ | Intensité |
| --- | --- | --- |
| 7 à 27 jours | 0,7 | `MAINTENUE` |
| 28 jours ou plus | 0,5 | `INTENSITE_PLAFONNEE` (repères à renouveler) |
| aucune pause | 0,9 | — |

Chaque exposition **complète** depuis la fin de la pause ajoute 0,1, jusqu'à 0,9 ; après trois, la reprise est close. Ce sont les paliers 70 / 80 / 90 % de `CoachRecovery`, portés de l'objectif à la région. Aucun rattrapage : le volume manqué n'est jamais ajouté.

### 4.6 Séance interrompue

Décision du propriétaire : **une séance arrêtée compte comme partielle.**

- Sa dose est celle des séries réalisées (§3.1) ; le reste n'est pas dû et n'est pas reporté (« aucune dette de séance », lois du projet).
- Elle **ne confirme pas** un palier de reprise (§4.5).
- Si la dernière exposition d'une région est une séance partielle, la progression est retenue (`MAINTENUE`) pour les étapes qui la sollicitent : on ne monte pas sur une séance qui n'a pas été terminée.
- L'explication cite la séance et son taux de réalisation (séries réalisées / séries prévues).

### 4.7 Objectifs concurrents entre ambitions

Quand plusieurs candidats, servant des objectifs différents, demandent la même région, le budget de la région est `Plafond_k` moins la dose déjà réalisée dans la fenêtre. Il est partagé par **remplissage proportionnel à la priorité** :

```
tant qu'il reste du budget et des demandes non satisfaites :
    part_i = budget restant × priorité_i / Σ priorités des demandes non satisfaites
    chaque demande reçoit min(son reste, part_i)
```

Propriétés : la somme attribuée ne dépasse jamais le budget ; personne ne reçoit plus que sa demande ; rien n'est gaspillé tant qu'une demande reste ; toute demande de priorité positive reçoit une part positive (pas d'ambition affamée) ; le résultat ne dépend pas de l'ordre des entrées (départage par identifiant d'objectif). Chaque candidat est ensuite ramené à son attribution par le même retrait de séries qu'au §4.4.

## 5. Lot 3 — invariants de sécurité

Démontrés par des tests de propriétés : générateur à graine fixe, plusieurs centaines de journaux synthétiques par propriété, graine imprimée en cas d'échec. Aucune dépendance nouvelle.

| N° | Invariant | Énoncé vérifié |
| --- | --- | --- |
| I1 | **Rampe bornée** | Pour tout journal, tout ensemble de candidats, toute région et toute fenêtre de 7 jours contenant une séance proposée : réalisé + proposé ≤ `max(4 UA ; 1,10 × meilleure des 3 dernières semaines ; 0,9 × semaine habituelle)`. |
| I2 | **Douleur** | Aucune étape du plan ajusté ne sollicite une région douloureuse avec `hard = true`, un RIR < 3 ou un verdict `PROGRESSION_ADMISE`. Aucune étape correspondant à une règle de douleur ne subsiste. |
| I3 | **Déterminisme** | Même journal, mêmes candidats, même instant ⇒ proposition identique, y compris après permutation des activités, des douleurs et des séries. |
| I4 | **Le cerveau n'ajoute rien** | Chaque étape ajustée existe dans le candidat ; ses séries, sa charge et ses répétitions ne dépassent jamais celles du candidat ; son RIR n'est jamais plus bas. |
| I5 | **Monotonie de la douleur** | Ajouter une douleur ouverte ne peut pas augmenter le volume ni l'intensité proposés. |
| I6 | **Séance arrêtée** | Une séance partielle pèse exactement ses séries réalisées, jamais plus que la même séance terminée, et ne confirme aucun palier de reprise. |
| I7 | **Signal d'alerte** | Avec un signal d'alerte ouvert, la proposition ne contient aucune étape. |
| I8 | **Explication complète** | Toute décision autre que `PROGRESSION_ADMISE` cite au moins une entrée du journal ou dit explicitement que le journal est vide ; toute entrée citée existe dans le journal fourni. |
| I9 | **Bornes du modèle** | `A`, `F`, `G` ≥ 0 ; borne basse ≤ centrale ≤ haute ; sans nouvelle dose, `A` décroît avec le temps. |
| I10 | **Partage** | Les cinq propriétés du §4.7. |

## 6. Lot 4 — l'explication

Le système de preuves existant est réutilisé tel quel (`SelfModel.kt`) : `SourceRef(kind, id, revision, at)`, `UsedValue(code, amount, unit, eventId, nature)`, `EvidenceStatus`, `EpistemicNature`. Aucun type parallèle.

Chaque `CoachingDecision` porte :

- `rule` : identifiant stable de la règle (`pain.rule`, `pain.region`, `return.pause`, `fatigue.local`, `load.spike`, `interrupted.last`, `ramp.weekly`, `ambitions.share`, `data.sparse`, `none`) ;
- `values` : les `UsedValue` qui ont décidé (dose de la fenêtre, plafond, `A`, `R`, `ρ`…), nature `ESTIMATION`, chacune rattachée à l'entrée du journal qui la porte quand il y en a une ;
- `sources` : les `SourceRef` exacts — `activity` pour chaque séance entrée dans la valeur, `set` pour les séries quand la règle porte sur une séance précise, `pain` pour la douleur ;
- `status` : le niveau de preuve de la région concernée ;
- `whyFr` : une phrase courte, au tutoiement, sans jargon (règles d'écriture D-58), construite depuis les valeurs et jamais l'inverse ;
- `limits` : ce que le modèle ne sait pas.

Le modèle de langage peut commenter ces décisions ; il n'en produit aucune et n'en reçoit aucun chiffre qui ne soit dans `values`.

## 7. Cas limites

| Cas | Comportement |
| --- | --- |
| Journal vide | Toutes les régions `INSUFFISANT` ; candidats gardés sous le plancher de 4 UA par région ; règle `data.sparse` ; explication « journal vide ». |
| Une seule séance | `S_k` a priori, `R` inconnue, aucune progression. |
| Séries sans RPE ni RIR | Intervalle large ; décisions sur la borne haute. |
| Exercice sans correspondance anatomique | Série non localisée : listée dans les limites, n'entre dans aucune région. Une étape candidate non localisable est `MAINTENUE` et le dit. |
| Activité future, en double, en conflit ou à revoir | Ignorée (règles existantes d'`ActivityFacts`). |
| Séance abandonnée sans série | Aucune dose ; n'est pas une exposition. |
| Douleur sans zone reconnue | Toutes les régions tenues pour douloureuses. |
| Douleur close ou expirée (`until` passé) | Sans effet. |
| Pause de plus de 15 semaines | `H = 0` : retour au plancher, comme un journal neuf pour cette région. |
| Changement de fuseau, heure d'été | Fenêtres en jours civils du fuseau fourni ; `A`, `F`, `G` en temps absolu. |
| Deux séances le même jour | Sommées dans le jour ; l'ordre est fixé par instant puis identifiant. |
| Candidat sans étape comptée (échauffement seul) | Gardé tel quel, sans décision de volume. |
| Charges, kilogrammes | Hors du modèle de dose en V1.1 : la charge externe passe par l'effort déclaré. Le palier de charge reste borné par `ExerciseProgress`. |
| Côté gauche / droit | Dose commune, comme `AnatomicalLoad` : aucune asymétrie inventée. |

## 8. Plan en lots

| Lot | Contenu | Module | Preuve |
| --- | --- | --- | --- |
| L0 | Ce document | `docs/` | — |
| L1 | `RegionAtlas`, doses, `A`/`F`/`G`, état de région, incertitude | `engine-core/.../cerveau` | `RegionalLoadModelTest` |
| L2 | Plafond hebdomadaire, reprise, partage entre objectifs, gouverneur | `engine-core/.../cerveau` | `CoachingGovernorTest` |
| L3 | Invariants I1 à I10 | `engine-core` (tests) | `CoachingInvariantsPropertyTest` |
| L4 | Explications sourcées | `engine-core/.../cerveau` | `CoachingExplanationTest` |
| L5 | Adaptateur `ExerciseAnatomyCatalog` → `RegionAtlas`, sur la taxonomie réelle | `experience-2027/.../body` | `AnatomyRegionAtlasTest` |
| L6 | Branchement minimal de l'interface | `experience-2027`, puis `app-ui` | test de scène |

Ce qui n'est pas touché : stockage chiffré, sauvegardes, schémas Room, permissions, signature, fichiers épinglés par `tools/v2/quality`, `v2/`. Le modèle ne persiste rien : il se recalcule depuis le journal.

## 9. État

*(Mis à jour à chaque lot.)*

| Lot | État |
| --- | --- |
| L0 Conception | Fait |
| L1 à L6 | À faire |
