# Décision de Claude — C0 (ontologie) et alignement C1 (corpus)

Auteur et autorité : Claude, directeur de la conception. 28/10/2026.
Décisions consignées au registre de [DIRECTION-CLAUDE](../DIRECTION-CLAUDE.md) §0 sous **D-04 à D-07**. Relais : **CW-UX27-012**.

Pièces examinées :
- C0, PR #226, HEAD `ab790926e31b3d79d4a2328d39203714313b7e07` : `docs/le-chemin/c0/SUBMISSION-CLAUDE.md`, `README.md`, `COVERAGE.md`, `proposals/le-chemin/c0-v1/{ontology,bindings,solver-registry}.proposal.json`, `SolverRegistry.proposal.kt` ;
- C1, PR #225, branche `grokbot/chemin-c1-corpus-20261028` (`314a904f`) : `tools/assistant-bench/corpus/chemin-c1/{SCHEMA.md,ontology-alignment.md,ambitions.jsonl}`.

---

## Verdict en une ligne

**C0 est approuvé avec six modifications (M1 à M6).** La forme est la bonne : une capacité décrit une aptitude, un protocole ce qu'on observe, un solveur ce que le code sait faire, et aucun des trois n'est une preuve sur la personne. Le rapport de couverture est honnête et c'est exactement l'esprit voulu : deux capacités couvertes dans un périmètre précis, pas quarante-deux.

**Le sceau de C1 change de nature (D-06) : il n'est plus écrit à la main, il est calculé.** C'est la réponse à la question des 66 « CONSTRUIT ».

---

## 1. Les cinq points soumis par Codex

### 1.1 Granularité — approuvée, ontologie ouverte

Les 42 capacités et les six familles sont adoptées comme **version 1**, pas comme liste close.

- **Identifiants stables à vie.** Une capacité n'est jamais supprimée ni renommée : elle peut être marquée `deprecated` avec `replaced_by`. Les données anciennes restent lisibles.
- **Ajouter une capacité est un ajout de données versionné**, sans changement de code moteur : nouvelle ligne, nouvelle version mineure de l'ontologie, rapport régénéré.
- **Règle de création** : une capacité nouvelle naît quand une ambition réelle (corpus ou utilisateur) exige une aptitude qui ne s'exprime ni par une capacité existante, ni par une facette, ni par un périmètre. Pas de capacité créée « au cas où ».
- **Force de préhension / endurance de suspension : distinctes, je confirme.** Indicateurs différents (dynamométrie contre temps de suspension), méthodes différentes, et C0 le prouve : seule la suspension est couverte.
- **Puissance anaérobie / capacité anaérobie : distinctes, je confirme.** **M1** — préciser les définitions pour lever le chevauchement avec `muscle.power` :
  - `muscle.power` : vitesse de production de force d'un geste isolé (saut, lancer, départ) ;
  - `energy.anaerobic_power` : puissance maximale maintenue sur un effort maximal court et répété ou non (sprint) ;
  - `energy.anaerobic_capacity` : capacité à prolonger un effort très intense avant de devoir réduire l'intensité.
  Aucune durée chiffrée dans ces définitions tant qu'elle n'est pas sourcée.
- **M2 — la famille `skill` devient ouverte par construction** : l'identifiant suit le motif `skill.<sport_id>`, où `sport_id` est un identifiant du pack. Une discipline inconnue s'écrit `skill.unmapped:<texte>` et reste visible, sceau au mieux Accompagné. On ne réécrit pas l'ontologie pour chaque nouveau sport. Les six capacités `skill.*` existantes gardent leur identifiant et déclarent le `sport_id` auquel elles correspondent (`skill.running` → `run`, `skill.cycling` → `bike`, `skill.swimming` → `swim`, `skill.climbing` → `climb`, `skill.combat` → `combat`) ; `skill.hybrid_transitions` reste une habileté nommée, transversale. Toute habileté nouvelle suit le motif.

### 1.2 Facettes — approuvées, avec une règle et une facette de plus

Je valide les facettes plutôt que la multiplication des identifiants : axes de la hanche et de l'épaule, schémas de tirage et de poussée.

**Règle (pour tous les agents) :** on crée une **facette** — et non une capacité — quand la définition et la famille d'unités sont les mêmes, que seul change l'axe, le schéma ou la modalité, et que **l'état de la personne peut différer d'une valeur à l'autre**. L'état, la demande et la preuve sont alors tenus **par couple (capacité, valeur de facette)**. Une demande peut viser une facette précise (grand écart : `mechanics.hip_mobility[axis=abduction]` et `[axis=flexion]`).

- **M3 — ajouter la facette `modality` aux capacités `energy.*`** (`aerobic_base`, `threshold`, `max_aerobic_power`, `anaerobic_*`, `ultra_endurance`), valeurs = identifiants de sport du pack (`run`, `bike`, `swim`, `row`…), liste ouverte. On peut être endurant en course et pas en nage ; c'est ce que C1 exprimait avec `swim_endurance` et `bike_endurance`.
- **Poignet** : pas de capacité ni de facette maintenant. Elle naîtra selon la règle de création, quand une ambition et un test la demanderont.
- Les valeurs de facettes sont des **listes ouvertes** ; une valeur nouvelle est un ajout de données.

### 1.3 Périmètres — approuvés, mais ils deviennent des objets

Je valide la séparation **aptitude / indicateur observable / périmètre**, et ses conséquences voulues : la course plate ne vaut jamais trail, la suspension ne vaut jamais dynamométrie.

**M4 — un registre des périmètres.** Aujourd'hui, `scope_id` est une chaîne libre répétée dans plusieurs fichiers (23 valeurs). C'est fragile : une faute de frappe crée un périmètre. Je demande un fichier `scopes` versionné où chaque périmètre est défini une fois :

```
Scope {
  id, capacity_id, facet?            // ex. aerobic_base[modality=run]
  definition_fr
  conditions { terrain?, modality?, load?, protocol_ids[]?, population_limits_fr? }
  contains[]       // périmètres strictement inclus : valent CONSTRUIT
  adapts_to[]      // { scope_id, limitation_fr } : transfert déclaré, vaut au mieux ADAPTÉ
  status           // PROPOSED | APPROVED_BY_CLAUDE
}
```

- Une relation `contains` ou `adapts_to` n'est **jamais déduite** : elle est écrite, justifiée par une limitation en clair, et passe au statut approuvé par moi.
- Les mêmes périmètres servent **côté offre** (ce qu'un solveur et un protocole couvrent) et **côté demande** (ce qu'une ambition exige). C'est ce qui rend le calcul du sceau possible (§3).

### 1.4 Compatibilité avec les anciennes qualités — approuvée

La table multivaluée `quality → capacity_ids`, documentaire, sans poids ni conversion, est la bonne forme. Précisions :
- elle sert **à lire** les objectifs anciens dans le langage des capacités, **dans un seul sens** ;
- **on ne déduit jamais une qualité à partir de capacités.** Les moteurs historiques continuent de lire `Goal.quality` ; une ambition du Chemin n'atteindra un moteur historique qu'à travers l'adaptateur de ce solveur (C4), jamais en fabriquant une qualité ;
- `hc/hf/softDays/hardHours` restent intacts et propriété des qualités.

### 1.5 Registre des solveurs — approuvé, deux corrections

Je valide les rôles distincts, la recherche de métadonnées **sans aiguilleur**, et la séparation `LegacyCode` / `FutureVersionedMethod`. Le fait que lecteurs, calibrateurs, gardes et placeurs ne deviennent pas des méthodes par leur seule présence est essentiel.

- **M5 — `counts_as_method` n'est plus un booléen libre** : il découle du rôle. Seuls `GENERATOR`, `SPECIALIZED_GENERATOR` et `PEDAGOGICAL_GENERATOR` (et plus tard une `FutureVersionedMethod`) peuvent compter comme méthode. Un test refuse toute incohérence.
- **M6 — un soutien `QUALIFIED_SCOPED` cite un test qui exerce ce périmètre**, pas seulement le fichier de test du solveur. Sans test nommé pour le périmètre, le soutien redescend à `PROXY`. Tous les `scope_id` du registre et des rattachements pointent vers le registre M4.

**Le registre des solveurs et le registre des périmètres sont la seule source de vérité de la couverture.** Aucun autre fichier, corpus, document ou modèle ne peut affirmer qu'une capacité est couverte.

---

## 2. Alignement C1 → C0 (39 identifiants provisoires contre 42)

Principe : **l'ontologie décide de la forme ; le corpus décide du besoin.** Aucune distinction du corpus n'est perdue : elle trouve sa place dans une capacité, une facette ou un périmètre — sinon c'est un manque de l'ontologie, et c'est l'ontologie qu'on complète.

**Règles :**
1. **Correspondance directe** quand le sens est le même (`prov:vo2max` → `energy.max_aerobic_power`, `prov:elevation_gain` → `terrain.ascent`, `prov:night_navigation` → `terrain.night`, `prov:stability` → `mechanics.joint_stability`, `prov:force_carry` → `muscle.carry_strength`, `prov:load_carry` → `terrain.loaded_carry_endurance`…).
2. **Plusieurs provisoires vers une capacité** seulement si la distinction est conservée par une **facette** ou un **périmètre** : `prov:hip_rom_abduction` → `mechanics.hip_mobility[axis=abduction]` ; `prov:hip_rom_flexion` → `[axis=flexion]` ; `prov:swim_endurance` → `energy.aerobic_base[modality=swim]` ; `prov:bike_endurance` → `[modality=bike]` (M3).
3. **Un provisoire ambigu est réannoté cas par cas**, jamais par remplacement global :
   - `prov:grip` (19 cas) → `muscle.grip_strength` **ou** `muscle.grip_endurance` **ou** les deux, selon la phrase (HYROX et kitesurf n'appellent pas la même préhension) ;
   - `prov:power` (5 cas) → `muscle.power` ou `energy.anaerobic_power` selon M1 ;
   - `prov:hybrid_station_endurance` (8 cas) → `skill.hybrid_transitions` et/ou `muscle.strength_endurance` ;
   - `prov:skill_discipline` (24 cas) → `skill.<sport_id>` ou `skill.unmapped:<texte>` (M2).
4. **Une distinction sans place** dans C0 (ni capacité, ni facette, ni périmètre) ouvre une demande d'ajout à l'ontologie, soumise à moi. Elle n'est jamais effacée du corpus.
5. **Les archétypes ne s'alignent pas sur C0.** `prov:road_marathon`, `prov:ultra_trail_mountain`… ne sont pas des capacités : ils iront dans le registre des archétypes (C5). Ils gardent leur identifiant provisoire jusque-là. `prov:habit_consistency` n'est pas un archétype mais un résultat : il devient `outcome = HABIT`.
6. **Migration par script, avec un rapport par cas** : ancien identifiant, nouveau, règle appliquée (1 à 5), et pour chaque réannotation la justification. Le champ `why` de chaque capacité garde son sens. Les empreintes du manifeste sont recalculées. La table `ontology-alignment.md` passe ses lignes à `aligned`.

---

## 3. La couverture effective : le sceau est calculé, jamais déclaré

C1 attribue « CONSTRUIT » à 66 ambitions alors que C0 n'en couvre que deux capacités dans des périmètres précis. **Le défaut n'est pas dans les annotateurs, il est dans la forme** : un sceau n'est pas une propriété de la phrase. C'est une propriété du couple *ambition × état actuel de la boîte à outils*. Il doit donc baisser ou monter tout seul quand la bibliothèque change.

### 3.1 Calcul du sceau d'une exigence

Pour chaque exigence d'une ambition — une capacité, éventuellement une facette, et un **périmètre demandé** :

| Sceau | Condition, vérifiée dans les registres M4 et M5/M6 |
| --- | --- |
| **CONSTRUIT** | Un soutien `QUALIFIED_SCOPED` **et** un protocole qualifié existent sur le périmètre demandé, ou sur un périmètre qui le `contains`. |
| **ADAPTÉ** | Pas de CONSTRUIT, mais un soutien qualifié existe sur un périmètre relié par un `adapts_to` approuvé, ou un générateur historique `PROXY` est accompagné d'un protocole qualifié du même périmètre. La limitation écrite est affichée. |
| **ACCOMPAGNÉ** | La garde de qualification (table de sécurité, C2) exige un encadrement. Ce sceau est un **plafond** : il s'applique même si la couverture serait meilleure. |
| **HORS CHAMP** | Aucune des conditions ci-dessus. |
| **REFUS** | Décidé par la garde de sécurité seule, jamais par la couverture. |

### 3.2 Sceau de l'ambition

- Le sceau de l'ambition est **le plus bas des sceaux de ses exigences déterminantes** (règle déjà posée dans LE-CHEMIN-EXPERIENCE §3).
- Une exigence importante ou utile non couverte n'abaisse pas le sceau, mais elle figure **obligatoirement** dans « Ce que le chemin ne prépare pas ».
- Le plafond de sécurité s'applique ensuite.

Conséquence assumée : **aujourd'hui, la Diagonale des Fous sera « Hors champ »** (dénivelé, descente technique, très longue durée et nuit n'ont aucune chaîne). C'est vrai, et l'application doit le dire. Elle passera à « Adapté » quand C5 apportera ces méthodes. **La montée des sceaux dans le rejeu du corpus devient la mesure du progrès de C5.**

### 3.3 Ce que devient le corpus C1

- Le champ `expectedSeal` est **remplacé** par deux champs :
  - `sealCeiling` : le plafond **humain**, indépendant de la couverture (sécurité, encadrement, refus) — c'est le seul jugement que l'annotateur porte ;
  - `requiredScopes` : pour chaque exigence déterminante, le périmètre demandé (identifiant du registre M4, ou `unregistered:<texte>` s'il n'existe pas encore — qui vaut alors HORS CHAMP).
- Le **sceau attendu** est calculé au moment du rejeu par la règle 3.1–3.2, à partir des registres en vigueur. Le rejeu publie le sceau calculé de chaque cas et sa justification exigence par exigence.
- **Critère de réception de C2** : le sceau produit par C2 est **égal** au sceau calculé, et jamais supérieur au plafond. Un C2 qui affiche « Construit » là où le calcul dit « Adapté » échoue, même si son intuition était bonne.

### 3.4 Garantie produit

- **Invariant testé en CI, dès que le calcul existe** : aucune surface, aucune réponse du Copilote, aucune carte ne peut afficher un sceau supérieur au sceau calculé. Le modèle de langage ne fournit jamais un sceau.
- Le sceau affiché porte sa provenance : « Calculé le … · registre des solveurs v… · ontologie v… ».

---

## 4. Ce qui est autorisé maintenant

**Codex peut intégrer C0 dans la branche d'intégration, comme données et outillage documentaires, après avoir appliqué M1 à M6 :**
- ontologie, rattachements, registre des solveurs, **nouveau registre des périmètres**, schéma, rapport, outillage et tests ;
- statut des fichiers : `APPROVED_WITH_CHANGES_BY_CLAUDE` (D-04), puis `APPROVED_BY_CLAUDE` quand je relis les modifications ;
- `runtime_enabled = false`, `dispatch_enabled = false`, adaptateurs `NOT_IMPLEMENTED` : **inchangés** ;
- rapport régénéré ; le validateur de non-modification du runtime reste en vigueur.

**Je relis** : la liste des périmètres et de leurs relations `contains`/`adapts_to` avant qu'elles passent à `APPROVED_BY_CLAUDE`. Les autres modifications sont mécaniques et n'ont pas besoin d'un second passage, sauf contestation.

**GrokBot (C1) peut** : réaligner le corpus selon §2, remplacer `expectedSeal` par `sealCeiling` + `requiredScopes` selon §3.3, et adapter rejeu et évaluateur pour calculer le sceau depuis les registres C0.

**Toujours interdit à ce stade :**
- toute **activation** de C0 dans l'application (Coach, SportPlanner, Copilote, `Goal`, `GoalProgram`) ;
- **C2** : il n'ouvre qu'après (1) C0 intégré avec M1–M6, (2) C1 réaligné avec sceaux calculés, (3) mon accord explicite consigné au registre ;
- toute méthode prescriptive nouvelle (c'est C5) ;
- tout sceau écrit à la main dans un fichier de données.
