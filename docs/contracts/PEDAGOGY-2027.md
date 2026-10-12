# Pédagogie 2027 — une méthode, trois niveaux, une seule fiche

> Contrat Experience (Claude). Méthode : `experience-2027/…/experience/pedagogy/`
> (`PedagogyPlan`, `EssentialGuide`, `ExerciseSheets`) ; fiches : `experience-2027/src/main/resources/pedagogy/`
> (`index.txt` + un JSON par exercice) ; écran : `app-ui/…/ExerciseSheet2027.kt`, monté par
> `ExerciseDetailScreen`. Guides complets : `exercise-visual-2027` (inchangés).
> Données d'entrée : kit Work non normatif `f5895b8` (graphe d'usages, identités, matériel).

## 1. Trois niveaux, un format

| Niveau | Contenu | Aujourd'hui |
| --- | --- | ---: |
| **Guide complet 2027** | consignes ancrées sur une posture dessinée et contrôlée, explorateur interactif, tempo prescrit suivi | 5 |
| **Fiche essentielle 2027** | but, installation, geste, repères, respiration, rythme par défaut, erreurs **et** corrections, où ça travaille, quand s'arrêter, plus facile / plus difficile | 196 |
| **Fiche du catalogue** | technique du catalogue, présentée dans le même ordre ; aucune correction inventée | 0 |

Toute fiche dit son niveau en tête et sa provenance en pied. La dose (séries, répétitions,
charges, allures, repos) est toujours celle de la séance : une fiche n'en contient aucune
(contrôle automatique).

## 2. Ordre de rédaction

**Prescrit** → **complexe** (≥ 3 articulations ou bras au-dessus de la tête) → **chargé** (barre,
haltères, kettlebell, machines, poulies, traîneau, balles lestées) → **sujet aux erreurs** (impact,
au-dessus de la tête, dos sous charge) → le reste. `PedagogyPlan.coverage` calcule l'ordre et la
couverture ; `next(n)` donne le prochain lot.

« Prescrit » = modèles de séance et tests guidés du catalogue (calcul embarqué), **plus** les
sorties réelles du moteur recensées par le graphe d'usages de Work (P2 du kit) pour l'ordre de
rédaction. Lot 1 (18) : tous les exercices des modèles et des tests sans guide complet. Lot 2 (17) :
les exercices que le moteur propose réellement en salle (presse, tirages, développés guidés,
isolations, variantes de pompes, assis-debout, charnière de hanche…). **Aucun exercice prescrit
n'est resté au niveau catalogue** (test).

## 3. Règles de rédaction (contrôlées)

- Chaque erreur est suivie de sa correction ; une correction n'est jamais l'erreur répétée.
- Respiration propre au geste (jamais la phrase générique du catalogue).
- Aucune dose chiffrée, aucune promesse médicale (« soigne », « élimine », « brûle »…), aucune
  attribution à une personne ou une méthode nommée.
- « Quand s'arrêter » est une prudence générale, **pas une restriction** : les restrictions de
  douleur restent celles du moteur (Work) ; aucune zone ajoutée depuis l'anatomie (WC-PEDAGOGY-C03).
- **Non relu par un professionnel** : la provenance le dit sur chaque fiche. Une relecture
  professionnelle reste une décision du propriétaire.

## 3 bis. Apprentissage accompagné

Le catalogue demande un apprentissage accompagné pour 56 gestes techniques (mouvements olympiques,
balistiques, gymniques, au-dessus de la tête sous charge). Cette prudence est **dite en tête de fiche**,
dans un encadré « À apprendre accompagné » (`exercise-sheet-coached`), quel que soit le niveau :
fiche du catalogue (dérivée de sa progression) comme fiche essentielle (champ optionnel `coached`,
schéma 1 inchangé). Une fiche essentielle ne retire jamais cette prudence (test) ; elle peut l'ajouter
(balancé de kettlebell, dont le catalogue la place dans « plus facile »).

## 4. Tempo (arbitrage WC-PEDAGOGY-C02)

Une sémantique : **descente, pause en bas, montée (`X` = explosive), pause en haut**, en secondes.
Plusieurs écritures équivalentes : `3 / 1 / 1` (pause en haut = 0), `3 / 1 / 1 / 1`, `3-1-1-1`,
`3111`. Le stockage ne change pas ; aucun tempo n'est converti en silence. Lecteurs Claude alignés :
explorateur (`RepTimeline.parseTempo`) et médias (`TempoSpec.parse`). L'éditeur de séance (Work)
doit accepter les mêmes écritures (CW-PEDAGOGY-002).

## 5. Identités (arbitrage WC-PEDAGOGY-C01)

`CrossFit`, `Crosstraining` et alias partagés : ce sont des **familles**, pas des identités ; une
recherche par un alias partagé ouvre une liste, jamais un exercice. Aucun alias supprimé, aucun ID
fusionné. `assisted_pullup` n'est pas créé : l'assistance reste hors catalogue (`catalogId = null`)
tant que le catalogue ne la porte pas.

## 6. Preuves

- `PedagogyTest` (5) : apprentissage accompagné jamais retiré ni caché ; complétude et bornes de chaque fiche, identifiants réels, index = fichiers,
  aucune dose / promesse / attribution, couverture des prescrits, ordre de la méthode, fiche
  catalogue sans correction inventée. `ExerciseExplorerTest` et `InstructionAndFigureTest` étendus
  aux écritures de tempo.
- `ExerciseSheet2027JourneyTest` (3, banc desktop) : niveau, but, corrections, arrêt, provenance,
  titres TalkBack ; fiche catalogue sans correction ; encadré « À apprendre accompagné » (absent ailleurs). Rendus relus clair/sombre.

## 7. Suite

Lot 4 (30, fait) : force chargée et guidée de la strate suivante, hors mouvements olympiques — squats
avant, Zercher, hack et guidé, soulevés sumo, trap bar, kettlebell, sur une jambe, inclinaison du buste,
développés inclinés et militaire, landmine, tirages (inversé, T-bar, poulie bras tendus), tractions prise
neutre, isolations d'épaule et de bras, portage valise, traîneau poussé et tiré, rotation à la poulie.
Lot 3 (20, fait) : exercices chargés et complexes de la même strate, mouvements de base d'abord
(tirages, développés, fentes, squats aux haltères et vers un banc, soulevé roumain à la barre,
portage, épaulés aux haltères). Lot 5 (25, fait) : mouvements olympiques à la barre et aux haltères (épaulés, arrachés, jetés,
chute d'arraché, squat barre au-dessus de la tête), kettlebell balistique, relevé turc, lancers de
ballon, burpee à la barre — tous « à apprendre accompagné » sauf les deux lancers simples ; chaque
fiche à la barre dit d'apprendre à lâcher la barre en sécurité avant d'en avoir besoin. Lot 6 (20, fait) :
isolations des bras et des poignets, poulies et machines restantes. Lot 7 (24, fait) : gymnastique
(tractions, muscle-ups, gestes à balancement, équilibres, corde), sauts, corde à sauter, ergomètre de
ski — les gestes à balancement disent de freiner avant de lâcher. Lot 8 (42, fait) : poids du corps,
anneaux, gainage, bancs à lombaires, cardio et mobilité. **Tout le catalogue (201 exercices) a
désormais au moins une fiche essentielle** ; le niveau « fiche du catalogue » reste le plancher d'un
exercice ajouté plus tard, et `next()` dira lequel rédiger. La couverture ne recule pas (test).

Suite : relecture professionnelle (décision du propriétaire) ; nouveaux guides complets illustrés,
dans l'ordre de la méthode, une fois conçues les extensions neutres décrites par Work (ancrages de
matériel, timeline de tenue/course/portage). Guides complets illustrés : les extensions neutres décrites par Work
(ancrages de matériel, timeline de tenue/course/portage) sont à concevoir avant tout nouveau rig ;
`RepTimeline.of` ne doit pas inventer de phase pour une tenue ou un portage.
