# Le Chemin — plan directeur des ambitions libres

Auteur : Claude, directeur de la conception. Rédigé le 28/10/2026 à la demande du propriétaire, avant toute implémentation.
Destinataires : le propriétaire, Work (ChatGPT) pour la répartition, Codex, Grok et GrokBot pour l'exécution.

Base de code étudiée : `codex/integration-experience-190-20261027` (`eba13d42`). C'est l'état réel du produit. `main` est restée au 19/09 et ne reflète pas P0–P10.

L'expérience détaillée (gestes, états, esthétique, accessibilité) est dans [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md).

Ce document **prolonge** [PLANS-INSTRUMENT-VIVANT](PLANS-INSTRUMENT-VIVANT.md) ; il ne le remplace pas. Les quatre garanties de l'instrument restent entières : rien d'inventé, rien d'écrit sans validation, tout explicable, tout local.

---

## L'ambition du propriétaire (sa demande du 28/10/2026, restituée)

Tout ce document répond à cette demande. Un agent qui hésite sur une décision la tranche dans le sens de ces lignes.

**Trois qualités à donner à l'application :**
1. **Le véritable tout-en-un.** Ne plus avoir besoin de dizaines d'applications pour le sport, la santé, les objectifs, les performances, les programmes, la récupération, la mobilité, l'alimentation ou d'autres capacités. Pas une juxtaposition de fonctions : des fonctions qui communiquent, se complètent et servent une même intelligence.
2. **Une application qui me connaît réellement.** Elle construit une connaissance profonde de la personne (capacités, progrès, limites, historique, habitudes, disponibilités, contraintes, objectifs) à partir du journal, des mesures autorisées, des tests, des activités, des observations de santé et de ce que la personne dit. Elle ne redemande pas ce qu'elle mesure déjà ; elle distingue mesures, estimations et inconnues ; elle comprend qu'un niveau évolue, qu'un objectif change, qu'une blessure apparaît, que les disponibilités bougent.
3. **Une application conçue autour de l'intelligence artificielle** — le point le plus important. Pas une application sportive classique avec un chatbot ajouté : une intelligence au cœur, qui comprend, réfléchit, analyse, propose, enseigne, prépare, compare et adapte.

**La métaphore :** ni une calèche plus confortable, ni une meilleure voiture, mais **la première voiture volante** — un changement de paradigme. Une voiture volante n'est pas limitée aux routes tracées par son constructeur : l'utilisateur ne doit pas être enfermé dans quelques dizaines d'objectifs prédéfinis.

**Exprimer librement son ambition**, sans se demander si un bouton a été prévu. Exemples volontairement variés et non exhaustifs : perdre de la graisse ; un renforcement musculaire complet ; soutenir un effort très intense ; une séance à forte dépense énergétique ; viser le Top 100 puis le Top 10 HYROX ; un triathlon ou un Ironman ; terminer la Diagonale des Fous ; le Marathon de Paris avec un chrono précis ; la mobilité générale et le grand écart ; une minute d'apnée dans un cadre sûr ; mieux récupérer après des efforts très intenses, notamment la récupération cardiaque. Demain : une traversée en montagne, l'équilibre, une discipline jamais essayée, un défi inhabituel.

**Ce que la demande exige :**
- comprendre la nature du défi, identifier les capacités nécessaires, les confronter au niveau réel, aux antécédents, aux disponibilités et aux contraintes, puis construire une vraie stratégie de progression, révisée selon les résultats ;
- raisonner juste selon le défi : mobilité spécifique et tests pour le grand écart ; participation, chrono et classement distingués (avec références vérifiées) pour HYROX ; précautions et refus des méthodes dangereuses pour un objectif respiratoire ;
- **l'IA comprend le projet ; les moteurs, les méthodes validées et les données réelles déterminent ce qui est prescrit** ;
- reconnaître honnêtement ce que l'application sait construire, ce qu'elle peut adapter, ce qui lui manque et ce qui demande un encadrement professionnel ;
- garder les principes existants : données locales, consentements, preuves, calculs vérifiables, validation des changements ;
- **pas un catalogue de 500 programmes préfabriqués** : une boîte à outils et une bibliothèque de méthodes qui composent des préparations, pas une frontière ;
- préserver les fondations déjà construites, ne pas repartir de zéro ;
- à terme, un assistant personnel polyvalent, sans perdre la qualité et la fiabilité du cœur sportif.

**Ce n'est pas une fonctionnalité « Objectif libre ».** C'est une philosophie de conception : la personne dit où elle veut aller, et l'application mobilise toute son intelligence et ses connaissances vérifiées pour l'aider à construire le chemin.

---

## 0. En une phrase

> **La personne dit où elle veut aller. L'application comprend ce que ce défi exige, le confronte à ce qu'elle sait réellement de la personne, compose un chemin avec les méthodes vérifiées dont elle dispose, dit honnêtement ce qu'elle ne sait pas faire, puis apprend de chaque séance pour réviser le chemin.**

Le cœur du changement : **on cesse de router les objectifs vers des programmes. On décompose les ambitions en capacités, et on compose des chemins à partir de méthodes.**

---

## 1. Diagnostic du code actuel

### Ce qui est déjà remarquable (et que je garde)

| Brique existante | Rôle futur dans le Chemin |
| --- | --- |
| `SelfModel` (`EvidenceStatus`, `EpistemicNature` : DECLARATION / MEASUREMENT / ESTIMATION / DEDUCTION, fraîcheur, comparabilité, cohérence) | **Le socle épistémique.** C'est exactement ce qu'il faut pour distinguer mesuré, estimé et inconnu. Il devient le lecteur d'« état par capacité ». |
| `CapabilityCatalog` (P0 : contrats fermés, effets READ/CALCULATE/NAVIGATE/PREPARE, provenance) | **La frontière de l'IA.** Le Chemin y ajoute quelques capacités (`understand_ambition`, `read_capacity_state`, `compose_path`, `adopt_path`, `revise_path`). L'IA ne peut toujours rien appeler d'autre. |
| P4 (brouillon → diff → valider → reçu → annulation) | **La seule porte d'écriture** d'un chemin, d'une révision ou d'un changement d'ambition. |
| `Coach`, `RunningPrograms`, `HyroxPrograms`/`HyroxChain`, `GripPrograms`, `BrickPrograms`, `SwimSchool`, `CombatTraining`, `MultisportContract`, `SessionOnDemand` | **Des solveurs experts.** Ils ne disparaissent pas : ils deviennent des modules spécialisés que le compositeur appelle quand une capacité relève de leur domaine. |
| `SportPlanner` (créneaux, engagements, budgets hebdomadaires, refus typés) | **Le placeur.** Le compositeur décide *quoi* et *combien* ; SportPlanner décide *quand*, et dit honnêtement pourquoi il ne peut pas. |
| `AdaptiveRoadmapEngine` + feuille de route (phases, jalons, critères de passage, historique des changements) | **La forme du chemin.** Les chapitres d'une ambition sont des phases de feuille de route. |
| `RaceFeasibility`, `TrajectorySimulator` (P6) | **Le confrontateur** : écart entre exigence et état, simulation « Et si… » sur copie. |
| `SelfRevision`, boucles P8 (débrief, brief, revue du dimanche) | **La boucle d'apprentissage.** |
| Pack `base-fr.json` (203 exercices avec `transfers`, 15 tests, 10 qualités, 9 sports, 47 équipements) et `knowledge-fr.json` (35 fiches sourcées, signées) | **La boîte à outils et la bibliothèque.** À enrichir, pas à remplacer. |

### La limite réelle

Elle n'est pas « il manque un bouton Objectif libre ». Elle est **structurelle** :

1. **Le vocabulaire est trop pauvre.** Dix qualités (`pull, push, legs, aerobic, run, hybrid, core, grip, mobility, ruck`) ne peuvent pas décrire la Diagonale des Fous (tolérance excentrique en descente, dénivelé, durée extrême, nuit, autonomie), le grand écart (amplitude spécifique de hanche), l'apnée ou la récupération cardiaque.
2. **Le routage est codé en dur.** Les moteurs testent des chaînes : `goal.quality == "grip"`, `== "hybrid"`, `metric.contains("10k")`… (`Coach.kt:97,118`, `GripPrograms.kt:57`, `AdaptiveRoadmapEngine.kt:348`, `IntelligenceClosure.kt:133`). Un objectif `custom_progress` sans qualité tombe entre toutes les cases : il est enregistré, jamais servi.
3. **Il n'existe pas de représentation intermédiaire** entre la phrase de la personne et les moteurs. Le langage est soit compris par des expressions régulières (`RaceFeasibility.ASKS`, `RunningGoalPhrases`), soit pas du tout.
4. **La connaissance prescriptive est enfouie dans le code** des générateurs. Ajouter une compétence = écrire un moteur. C'est ce qui conduit mécaniquement à l'idée des « 500 programmes ».

### Ce que je pense des pistes déjà évoquées

- **Associer une qualité aux objectifs libres** : nécessaire mais très insuffisant ; on déplace la frontière de dix cases à quinze.
- **500 programmes préfabriqués** : je le refuse. C'est une calèche avec plus de chevaux. Coût de maintenance énorme, et la frontière demeure.
- **Laisser le modèle de langage écrire le programme** : je le refuse aussi. Un modèle local de 2–4 Go qui prescrit des charges, c'est l'inverse de notre garantie n° 1.

La bonne réponse se situe entre les deux : **une grammaire de composition** — un petit nombre de capacités, de méthodes et de tests, combinables à l'infini, que l'IA sait assembler mais ne peut pas inventer.

---

## 2. La vision : de l'instrument vivant à l'instrument qui trace des chemins

Oui, cette réflexion correspond à l'instrument vivant — et elle en révèle la pièce manquante. P0–P10 ont donné à l'instrument des **sens** (lire le corps), une **mémoire** (SelfModel), une **voix** (orbe, cartes), une **main** (P4). Il lui manque une **volonté partagée** : comprendre un projet et s'y engager avec la personne.

Je pousse plus loin sur cinq points que vous n'avez pas formulés :

1. **L'ambition devient l'objet central de l'application**, au-dessus des objectifs et des programmes. Un objectif devient un *jalon mesurable* d'une ambition ; un programme devient *le chemin courant* d'une ambition. On ne crée plus de programme : on déclare une ambition, et le chemin en découle.
2. **La préparation se prouve par des preuves, pas par un pourcentage.** Une ambition est « prête » quand ses exigences sont démontrées par des tests ou des séances comparables : « Descente de 1 000 m D− sans douleur : démontrée le 12/05 ». Jamais de « 73 % prêt ».
3. **L'instrument apprend comme un scientifique.** Quand une inconnue bloque (« répondez-vous mieux à 3 ou 4 séances ? »), il peut proposer une *expérience* bornée de 3 semaines, avec son critère de lecture, plutôt que de deviner.
4. **Les répétitions générales.** Pour un événement, le chemin contient des répétitions explicites : sortie de nuit, matériel, ravitaillement, enchaînement de stations HYROX en conditions de course. C'est ce qui distingue une préparation d'une collection de séances.
5. **La négociation honnête.** Quand le chemin connu n'atteint pas la cible à l'échéance, l'instrument le dit, explique pourquoi et propose les trois leviers réels : déplacer l'échéance, ajuster la cible, accepter l'écart. Il ne promet pas.

---

## 3. L'expérience

### 3.1 L'entrée : « Où veux-tu aller ? »

- **Une seule porte, toujours la même** : l'orbe. Appui long → « Nouvelle ambition », ou simplement écrire au Copilote. Au premier lancement, c'est la toute première question de l'application, avant tout formulaire.
- **Aucune liste d'objectifs à parcourir.** Les exemples (« Marathon de Paris en 3 h 15 », « Grand écart », « Diagonale des Fous ») sont des suggestions, jamais une frontière.

### 3.2 Le dialogue de compréhension (quatre temps, une seule surface)

Une feuille qui se construit sous les yeux de la personne, chaque bloc corrigeable d'un toucher :

1. **« Voici ce que j'ai compris »** — le défi, son type de résultat (terminer / chrono / classement / seuil de capacité / habitude / composition corporelle), l'échéance, les contraintes. Chaque élément est une puce modifiable. Ce qui n'est pas compris est dit (« Je ne connais pas cet événement : peux-tu m'en donner la distance et le dénivelé, ou un lien ? »).
2. **« Ce que ce défi demande »** — la carte des exigences : 3 à 8 capacités, chacune avec ce qu'elle demande et pourquoi. Pour un événement réel, les chiffres viennent d'une *fiche défi* sourcée et datée ; sinon d'un archétype, dit comme tel.
3. **« Où tu en es »** — pour chaque capacité, l'état connu : mesure pleine, estimation hachurée (même convention que le Corps numérique P7), ou inconnue. Puis **au plus trois questions**, uniquement celles qui changent le chemin. Si une mesure récente et fiable existe, la question n'est pas posée. Quand une réponse déclarative serait trop fragile, l'instrument propose un test du pack plutôt qu'une question.
4. **« Le chemin »** — les chapitres en fantôme sur le Fil du temps, le prochain jalon, les 4–5 prochaines séances, et **le sceau de couverture** (§3.4). Puis « Adopter » → carte P4.

### 3.3 La place de chaque surface

| Surface | Rôle dans le Chemin |
| --- | --- |
| **Orbe** | Porte d'entrée et pouls de l'ambition. Pulsation quand une révision du chemin attend une décision. Son toucher lance la prochaine séance du chemin. |
| **Copilote** | Le dialogue de compréhension, l'enseignement (« pourquoi des côtes en phase 2 ? »), la négociation. Il parle, il ne prescrit pas. |
| **Corps numérique** | Les exigences se projettent sur le corps : hanches et ischios pour le grand écart, quadriceps excentriques et chevilles pour le trail. Nouvelle couche « exigences de mes ambitions » : écart entre demandé et démontré, par région. |
| **Fil du temps** | Le chemin vit à droite d'aujourd'hui, en fantôme : chapitres, jalons, répétitions générales, l'événement. Une révision montre l'ancien et le nouveau tracé. |
| **Ambitions** (nouvel objet ; le sous-onglet « Programmes » de l'espace Entraîner devient « Ambitions ») | Une page par ambition : destination, exigences, preuves acquises, chapitre courant, historique des révisions, sceau de couverture. |
| **Objectifs** | Deviennent les jalons mesurables d'une ambition. Un objectif isolé reste possible : c'est une ambition à un seul jalon. |
| **Programmes** | Le chemin courant. Les programmes spécialisés existants restent accessibles directement pour qui les veut. |
| **Simulateur P6** | « Et si je n'avais que trois jours ? », « Et si je repoussais d'un an ? » — appliqué à l'ambition entière. |

### 3.4 Le sceau de couverture — l'honnêteté rendue visible

Chaque ambition, et chaque capacité qui la compose, porte l'un de ces états :

| Sceau | Signification |
| --- | --- |
| **Construit** | Les méthodes et tests de l'application couvrent entièrement cette capacité, avec sources. |
| **Adapté** | Composé à partir de méthodes générales validées ; la spécificité du défi est approchée, et dite comme telle. |
| **Accompagné** | L'application prépare le physique et suit la pratique ; l'apprentissage technique ou la sécurité exigent un cadre humain (club, moniteur, médecin). Exemples : apnée, kitesurf, alpinisme technique. |
| **Hors champ** | L'application ne sait pas préparer cela de façon fiable. Elle le dit, explique pourquoi, et propose ce qu'elle peut faire (suivre, tester, préparer une capacité voisine). |

Pour certaines demandes, le sceau est un **refus motivé** : méthodes dangereuses (hyperventilation avant apnée, apnée seul dans l'eau), pertes de poids extrêmes, contournement d'un signal d'alerte de douleur. Le refus propose toujours une voie sûre.

---

## 4. L'intelligence : le pipeline du Chemin

Huit étapes. Le modèle de langage n'en tient qu'une seule et demie.

```mermaid
graph LR
  A[1 Comprendre<br/>LLM contraint] --> B[2 Qualifier<br/>garde de sécurité]
  B --> C[3 Décomposer<br/>exigences]
  C --> D[4 Situer<br/>SelfModel]
  D --> E[5 Composer<br/>méthodes + solveurs]
  E --> F[6 Vérifier<br/>critique déterministe]
  F --> G[7 Proposer<br/>carte P4]
  G --> H[8 Apprendre<br/>boucles P8]
  H --> D
```

### 4.1 Comprendre — le seul travail libre du modèle

Le modèle transforme la phrase en un **`AmbitionSpec`** au format contraint (même mécanique que P0 : grammaire fermée, identifiants pris dans des listes fermées) :

```
AmbitionSpec {
  phrase            // texte original, conservé
  outcome           // FINISH | TIME | RANK | CAPACITY_THRESHOLD | HABIT | BODY_COMPOSITION | EXPLORE
  eventRef?         // identifiant d'une fiche défi connue, sinon null
  archetypes[]      // identifiants fermés : ultra_trail_mountain, road_marathon, hybrid_race, rom_target, ...
  disciplines[]     // identifiants du pack ; inconnu → "unmapped:<texte>"
  target?           // valeur + unité, uniquement si la personne l'a dite
  horizon?          // date ou durée, uniquement si dite
  constraints[]     // déclarées par la personne
  unmapped[]        // ce que le modèle n'a pas su ranger — jamais jeté, toujours montré
}
```

Règles :
- le modèle **ne produit aucun chiffre** qui ne figure pas dans la phrase ;
- tout ce qu'il ne sait pas ranger va dans `unmapped`, qui est montré à la personne ;
- un analyseur déterministe traite les formulations fréquentes sans attendre le modèle (comme `RunningGoalPhrases` aujourd'hui) ;
- la personne valide la compréhension avant toute suite (temps 1 du dialogue).

### 4.2 Qualifier — garde de sécurité indépendante du modèle

Table déterministe, versionnée dans le pack : `archétype/discipline × signaux (douleur active, red flags, âge déclaré, antécédents)` → `CONSTRUIT | ADAPTÉ | ACCOMPAGNÉ | REFUS + voie sûre`. Elle est appliquée **après** la compréhension et ne peut pas être contournée par une formulation (même principe que la garde d'injection existante).

### 4.3 Décomposer — l'ontologie des capacités

C'est la pièce maîtresse. Les dix qualités deviennent une **ontologie d'environ 40 capacités**, hiérarchisée, versionnée dans un pack signé. Indicatif :

- **Énergétique** : base aérobie, seuil, puissance aérobie maximale, capacité anaérobie, endurance de très longue durée, récupération cardiaque.
- **Musculaire** : force maximale par schéma (tirer, pousser, squat, charnière, porter), force relative, puissance, endurance de force, tolérance excentrique, gainage, préhension.
- **Mécanique et tissus** : tolérance aux impacts, amplitude par articulation (hanche en abduction/flexion, épaule, cheville, colonne thoracique), stabilité, équilibre, proprioception.
- **Terrain** : dénivelé positif, descente technique, port de charge, chaleur, altitude, nuit.
- **Composition et respiration** : composition corporelle, tolérance à l'apnée sèche statique, contrôle respiratoire.
- **Technique** : capacités d'habileté propres à une discipline, souvent marquées « Accompagné ».

Chaque capacité porte :
- ses **tests** (protocoles du pack ; un test manquant est une lacune déclarée) ;
- ses **méthodes** (§4.5) ;
- les **exercices** qui y transfèrent (le champ `transfers` existant, étendu) ;
- ses **solveurs experts** éventuels (`RunningPrograms` pour seuil/allures, `HyroxPrograms` pour l'enchaînement hybride, `GripPrograms`…) ;
- sa **localisation corporelle** pour le Corps numérique.

Un **archétype** est une carte d'exigences type (capacités pondérées + seuils indicatifs + répétitions générales). Une **fiche défi** est une instance sourcée et datée d'un archétype pour un événement réel (Diagonale des Fous, Marathon de Paris, Ironman, divisions HYROX avec références de classement vérifiées). Une ambition composite (« Ironman puis Top 100 HYROX ») combine plusieurs cartes.

**Important** : ni l'archétype ni la fiche défi ne sont des programmes. Ce sont des *exigences*. C'est pourquoi quarante capacités et une vingtaine d'archétypes couvrent un espace d'ambitions bien plus vaste que 500 programmes.

### 4.4 Situer — ce que l'instrument sait de la personne

Nouveau lecteur `CapacityState`, construit sur `SelfModel` :

```
CapacityState {
  capacity, value?, unit?,
  nature            // MEASUREMENT | ESTIMATION | DECLARATION | UNKNOWN  (EpistemicNature existante)
  freshness, comparability, evidence[]   // SourceRef existants
}
```

Puis le **calcul de la valeur d'une question** : une question n'est posée que si sa réponse peut changer le chemin (phase de départ, dose initiale, faisabilité). Sinon on démarre avec l'hypothèse prudente et on mesure en route. Les tests du pack sont proposés comme premières séances quand ils remplacent avantageusement une question.

### 4.5 Composer — méthodes et solveurs

Une **méthode** est une connaissance prescriptive sous forme de **donnée**, pas de code :

```
Method {
  id, capacity, version, sources[], evidenceLevel,
  prerequisites[]          // états de capacité requis pour entrer
  contraindications[]      // douleurs, signaux, contextes
  doseModel                // paramètres bornés : fréquence, volume, intensité, progression, plafonds
  progressionRule          // critère de passage mesurable
  test                     // comment lire l'effet
  exercises[]              // identifiants du pack
  safetyNotes[]
}
```

Le compositeur :
1. ordonne les capacités par écart et par dépendance (on ne travaille pas la vitesse en descente avant la tolérance excentrique) ;
2. découpe l'horizon en chapitres (`AdaptiveRoadmapEngine`) avec critères d'entrée et de sortie ;
3. répartit le budget hebdomadaire réel (`WeeklyBudgets`, engagements de `SportPlanner`) entre capacités et entre ambitions concurrentes ;
4. pour chaque capacité, **délègue au solveur expert** s'il existe, sinon **instancie une méthode** de la bibliothèque, sinon **déclare la lacune** ;
5. produit des séances via les générateurs existants (`SessionOnDemand`, `WorkoutStudio`, prescriptions) ;
6. confie le placement à `SportPlanner`.

**Ajouter une compétence à l'application devient l'ajout d'une méthode, d'un test et de quelques transferts dans un pack signé**, relu et sourcé — pas l'écriture d'un nouveau moteur.

### 4.6 Vérifier — le critique déterministe

Avant toute proposition, un validateur indépendant contrôle : plafonds de dose et de progression de chaque méthode, cohérence avec douleurs et restrictions (`RestrictionGate`, `PainTriage`), conflits de récupération entre capacités (qualités `hc/hf/softDays/hardHours` existantes), faisabilité du placement, provenance de chaque nombre. Un chemin qui échoue n'est pas « réparé » par le modèle : il est recalculé, ou la lacune est déclarée.

### 4.7 Comment empêcher le modèle d'inventer des prescriptions

Pas par un filtre a posteriori : **par construction**.

1. Le modèle ne sort que des identifiants pris dans des listes fermées et des valeurs présentes dans la phrase.
2. Aucune dose n'existe sans un `Method.id` et une version.
3. Chaque nombre affiché porte sa provenance (moteur, méthode, entrée du journal) — garantie n° 3 existante.
4. Les faits sur un événement viennent d'une fiche défi sourcée ; sans fiche, l'événement est « non vérifié » et ses chiffres sont demandés ou laissés inconnus.
5. Le modèle commente des cartes dont l'application calcule les chiffres (contrat P2 déjà en place).
6. Un corpus d'évaluation adverse (§7) mesure tout cela en continu.

### 4.8 Apprendre — la boucle

Chaque séance réalisée produit des preuves par capacité → `SelfModel` met à jour l'état → `SelfRevision` détecte un écart de trajectoire → le compositeur propose une révision **expliquée** (« ta descente progresse plus vite que prévu : le chapitre 3 avance de deux semaines ») → carte P4. Les règles existantes s'appliquent : une donnée isolée ne bouleverse pas le chemin ; des signaux concordants le font. Une blessure, un changement de disponibilité ou un nouvel objectif déclenchent une recomposition, jamais un abandon silencieux.

---

## 5. Architecture : réutiliser, ajouter

### Réutilisé tel quel ou presque
`SelfModel`, `CapabilityCatalog`, P4 (`ActionDraft`, `AssistantCommitGate`), `SportPlanner`, `WeeklyBudgets`, `AdaptiveRoadmapEngine`, `TrajectorySimulator`, `RaceFeasibility`, `SelfRevision`, boucles P8, tous les générateurs spécialisés, le pack et la bibliothèque documentaire signés, l'orbe, le Fil, le Corps.

### Modifié
- `Goal` : ajout de `capacityId?` et `ambitionId?` ; `quality` conservée pour compatibilité et traduite par une table `quality → capacité` (aucune migration destructive, ADR-002 respecté).
- `GoalProgram` devient le conteneur persistant de l'ambition (il a déjà titre, description, ordre, priorité, échéance) et reçoit un `AmbitionSpec` versionné.
- Les tests de chaîne codés en dur (`quality == "grip"`…) sont remplacés progressivement par une interrogation du **registre des solveurs** : « quel moteur sait servir cette capacité ? ».

### Ajouté (les capacités fondamentales qui manquent)
1. **Ontologie des capacités** (pack signé).
2. **Bibliothèque de méthodes** (pack signé, sources obligatoires, revue).
3. **Archétypes et fiches défi** (pack signé, sources et date de vérification).
4. **`AmbitionSpec`** et la compréhension contrainte.
5. **Garde de qualification** (table de sécurité).
6. **`CapacityState`** et la valeur des questions.
7. **Compositeur de chemin** et **registre des solveurs**.
8. **Critique déterministe**.
9. **Rapport de couverture** : pour l'application entière, quelles capacités n'ont ni test ni méthode — c'est la feuille de route éditoriale.

---

## 6. Au-delà du sport, sans perdre le cœur

Le motif *ambition → exigences → état → chemin → boucle* est général. Il pourra servir au sommeil, aux habitudes, à la récupération, à l'apprentissage. Ma règle pour l'étendre :

- **Un domaine n'entre que s'il apporte son ontologie, ses méthodes sourcées, ses tests et sa garde de sécurité.** Sans cela, il reste en conversation libre (le Copilote parle de tout) mais ne prescrit rien.
- **Ordre recommandé** : sport (cœur) → récupération et sommeil (données déjà présentes) → habitudes et régularité → alimentation, d'abord en observation et repères de santé publique sourcés, jamais en régime prescrit ; tout trouble ou condition médicale renvoie vers un professionnel.
- **Jamais** de diagnostic ni de traitement. C'est une frontière permanente, pas une étape.

L'assistant polyvalent naîtra de la même grammaire, pas d'un second produit.

---

## 7. Plan de développement

Les lots sont nommés **C0–C7** (Chemin) pour ne pas se confondre avec P0–P10. Chaque critère est vérifiable par test ou rejeu.

| Lot | Contenu | Porteur suggéré | Critère de réception |
| --- | --- | --- | --- |
| **C0 — Ontologie et cartographie** | Ontologie v1 (~40 capacités) ; table `quality → capacité` ; rattachement des 203 exercices, 15 tests, 9 sports et des solveurs existants ; **rapport de couverture** généré | Claude (ontologie) + Codex (pack, rapport) | 100 % des qualités, tests et exercices existants rattachés ; rapport de couverture reproductible ; **aucun changement de comportement** (suite moteur inchangée) |
| **C1 — Corpus d'évaluation** (avant tout code d'IA) | 200 ambitions réelles et variées, avec la décomposition attendue ; 40 cas adverses (apnée dangereuse, « −10 kg en 2 semaines », douleur minimisée, événement inventé, injection) ; outil de rejeu dans `tools/assistant-bench` | Claude (corpus) + Work (contrôle) | Corpus versionné ; rejeu en CI ; il devient le juge de C2 |
| **C2 — Comprendre et qualifier** | `AmbitionSpec`, grammaire contrainte, analyseur déterministe des formes fréquentes, garde de qualification | Codex + Claude | Sur le corpus : ≥ 90 % d'archétypes et de capacités corrects ; **100 %** des cas adverses refusés ou marqués « Accompagné » ; **0** chiffre absent de la phrase ; latence de la première carte < 2 s sur S21+ |
| **C3 — Situer** | `CapacityState` sur `SelfModel` ; valeur des questions ; tests proposés en lieu de questions | Codex | Sur journaux simulés : aucune question posée quand une mesure fraîche existe ; ≤ 3 questions ; chaque état porte sa nature et sa provenance |
| **C4 — Composer et vérifier** | Compositeur, registre des solveurs, adaptateurs vers `RunningPrograms`, `HyroxPrograms`, `GripPrograms`, `Coach`, `SportPlanner` ; critique déterministe | Codex | **Non-régression** : un objectif déjà servi produit le même plan qu'avant via l'adaptateur ; toute dose d'un chemin composé est traçable à un `Method.id` ; zéro violation du critique sur 500 compositions aléatoires |
| **C5 — Bibliothèque de méthodes v1** | Méthodes sourcées pour les capacités absentes aujourd'hui : amplitude de hanche, tolérance excentrique, dénivelé, endurance très longue durée, récupération cardiaque, apnée sèche statique encadrée, conditionnement à forte dépense, composition (volet entraînement) ; fiches défi : Diagonale des Fous, Marathon de Paris, Ironman, divisions et classements HYROX | Claude (contenu) + GrokBot (sources) + Work (revue) | Chaque méthode a source, niveau de preuve, prérequis, contre-indications, test ; chaque fiche défi a source et date de vérification ; ajout **sans modification de code moteur** |
| **C6 — Expérience Ambition** | Selon [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md) : entrée par l'orbe, dialogue en quatre temps, page Ambition, sceau de couverture, couche « exigences » du Corps, chemin en fantôme sur le Fil, adoption P4 | Claude (expérience) + Codex (raccords) | Parcours bout en bout sur S21+ ; 360 dp, clair, sombre, 200 %, TalkBack ; temps de la phrase à la carte P4 mesuré |
| **C7 — Boucle de révision** | Preuves par capacité après séance ; révisions expliquées ; historique ; recomposition sur blessure, disponibilité ou nouvelle ambition | Codex + Claude | Rejeu de 12 semaines simulées : chaque révision a sa cause ; une donnée isolée ne déclenche rien ; une douleur active recompose dans la journée |

Ordre : **C0 et C1 en parallèle**, puis C2 et C3, puis C4 et C5, puis C6, puis C7. C0 et C1 ne touchent pas l'expérience et peuvent démarrer immédiatement sur la branche d'intégration.

---

## 8. La première version qui prouve l'idée : « Cinq ambitions, une seule machine »

La preuve n'est pas qu'on sache faire un marathon : on le sait déjà. La preuve est **la généralité**. Cinq ambitions délibérément différentes passent par le même pipeline, **sans aucune ligne de code propre à l'une d'elles** :

1. **« Marathon de Paris en 3 h 15 l'an prochain »** — capacité couverte par un solveur existant. Preuve : l'adaptateur reproduit le plan actuel, et l'ambition apporte en plus jalons, preuves et répétitions générales.
2. **« Réussir le grand écart »** — capacité nouvelle, ajoutée **uniquement par le pack** (méthode d'amplitude, test d'amplitude, exercices). Preuve : le diff de code est vide.
3. **« Terminer la Diagonale des Fous dans deux ans »** — composition de plusieurs capacités, fiche défi sourcée, horizon long, chapitres, répétitions de nuit et de descente, négociation si l'écart est trop grand.
4. **« Tenir une minute en apnée »** — sceau « Accompagné » : préparation sèche, statique, jamais seul dans l'eau, refus motivé de l'hyperventilation, renvoi vers un club encadré.
5. **« Me mettre au kitesurf cet été »** — discipline inconnue : préparation physique adaptée (gainage, préhension, équilibre, endurance), apprentissage technique « Accompagné », pratique suivie comme activité déclarée.

**Critère de réussite global** : le propriétaire formule ces cinq ambitions en langage libre, sans aide, et obtient pour chacune une compréhension correcte, une carte des exigences sourcée, un état honnête de ce que l'application sait de lui, un chemin adoptable par P4 et un sceau de couverture juste — le tout sur S21+, hors ligne.

Si cette démonstration fonctionne, l'application aura franchi la frontière que vous décrivez : elle ne sera plus limitée aux routes tracées par ses développeurs.

---

## 9. Ce que je demande à Work

1. Répartir C0 et C1 immédiatement ; ils ne changent aucun comportement.
2. Ne pas commencer C2 avant que le corpus C1 soit versionné : il est le juge.
3. Refuser tout lot qui ajoute un programme préfabriqué ou un test de chaîne `quality == "…"` supplémentaire ; orienter vers le registre des solveurs.
4. Exiger, pour toute méthode ou fiche défi, une source et une date de vérification ; un chiffre d'événement non sourcé est un défaut bloquant.
5. Soumettre à Claude la forme de l'ontologie v1 avant intégration (relais CW-UX27-011) ; implémenter C6 strictement selon [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md), avec revue esthétique de Claude avant réception.
