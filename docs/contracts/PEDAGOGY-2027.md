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

## 8. Fiche complète (famille 12)

Ouverte depuis une séance (aperçu ou séance en cours), la fiche commence par **la dose de cette séance**
(`SessionDose` : séries, charge prescrite avec sa convention, allure en min/km, repos, tempo, marge) ; une charge
ou une allure non prescrite est **dite** (« Charge non prescrite… »), jamais remplacée par une valeur. Hors séance,
aucune dose (§1 : une fiche n'en contient jamais).

Puis **ce que l'exercice demande** (`ExerciseFacts`) :

| Élément | Source | Règle |
| --- | --- | --- |
| Résistance | matériel du catalogue (`Equipment.kind`) | barre, haltères, objet, disques → **avec charge** ; machine → **machine à charge réglable** ; cardio, course, marche et engins de conditionnement (cordes ondulatoires, corde à sauter, ergomètres) → **effort d'endurance** ; sinon **poids du corps** (un support — barre de traction, anneaux, banc, box, mur — n'est pas une charge) |
| Matériel | `Pack.equipment` | nom sans la note technique (« Kettlebell », pas « · masse d'un objet ») |
| Aussi appelé | `Exercise.aliases` | seulement les noms propres à cet exercice ; un nom partagé (famille, §5) n'en est pas un |
| Muscles | `ExerciseAnatomyCatalogV2` (201 exercices) | principaux, secondaires, stabilisateurs, schéma de mouvement ; description anatomique, **pas une restriction** (§3) |

Ensuite l'**étape d'apprentissage** (§10), la fiche des §1 à §3 inchangée, et les **mots du lexique** (§11).
Écran : `app-ui/…/Pedagogy2027.kt` (`ExercisePedagogy2027`), monté par `ExerciseDetailScreen`.

## 9. Comprendre une séance

`SessionGuides.of(plan, exercises, qualities, glossary)` : six parties écrites par l'Experience **à partir de la séance
prescrite** (blocs, doses, repos, marges, tempos, allures) et du catalogue (qualités des exercices) ; aucune décision
du moteur n'est changée ni ajoutée.

| Partie | Contenu |
| --- | --- |
| Ce que la séance développe | qualités du catalogue pondérées par les séries du travail principal et du gainage ; dit « pas une mesure de vos progrès » |
| S'échauffer | les étapes d'échauffement dans l'ordre, avec leur dose ; principe général → spécifique ; échauffement spécifique (`Step.prepares`) nommé ; absence dite |
| Enchaîner | blocs dans l'ordre ; les séries d'un exercice se suivent (comme en séance en cours) |
| Récupérer | repos prescrits (plage), leur sens (longs / modérés / courts) ; plus de repos permis, une série propre passe avant le chrono |
| Régler l'effort | prise de repères, chaque RIR prescrit expliqué, marge notée à la série (facultative), tempo, **allure en min/km** pour chaque course ou son manque dit |
| Revenir au calme | retour au calme et mobilité dans l'ordre ; tension douce, jamais une douleur ; absence dite |

Écran : bouton « Comprendre cette séance » de l'aperçu (fermé par défaut, ouvert sur place). Contrat SPORT : la partie
lit `Plan`/`Step` ; `SessionDecision` (CW-ENGINES-001) l'enrichira de ses `StopRule` quand un moteur les fournira.

## 10. Parcours d'apprentissage

Découverte → Apprentissage technique → Consolidation → Perfectionnement (`LearningPaths`). **Choix de présentation** :
l'étape dit sur quoi porter l'attention et reprend les mots de la fiche (installation, version plus facile, quand
s'arrêter ; geste et erreurs ; rythme, respiration, repère ; détails et variante plus difficile). Elle ne change ni
dose, ni charge, ni exercice.

Repère : séances terminées du journal contenant au moins une série du geste — 0 → Découverte, 1 à 3 → Technique,
4 à 11 → Consolidation, 12 et plus → Perfectionnement ; le double pour un geste « Technique avancée ». Une série
notée « technique non correcte » dans les trois dernières séances ramène à la technique ; plus de 90 jours sans le
geste font revoir l'étape précédente. La personne lit une autre étape d'un toucher (lecture, pas verrou, non
enregistrée) ; l'étape du journal reste dite. Seuils : réglage Experience, à revoir après usage réel.

## 11. Lexique sur place

`GlossaryLinks` repère les termes du lexique cités dans une fiche ou une séance (mot entier, pluriel simple, sans
accent ; un sigle en capitales tel quel, pour que « du » ne soit pas DU) ; les termes rattachés à l'exercice passent
devant. Un toucher ouvre la définition et l'exemple **sous les mots**, sans quitter l'écran ni interrompre la séance.
Source du lexique : `tools/glossary.py` (alias multiples séparés par « ; »), pack régénéré par
`tools/build_pack.py` avec son empreinte ; 118 termes, dont VO2max, zones cardiaques, FC max et de repos, volume,
intensité, charge d'entraînement, repos entre les séries, progression et régression. Le lexique complet reste
consultable (bibliothèque, recherche globale).

Preuves : `Family12Test` (10, JVM), `Pedagogy2027JourneyTest` (7, banc desktop, dont 360 dp / police 200 %),
rendus `tools/v2/compose-check/desk/PedagogyRender.kt` clair, sombre et 200 % relus. Pas de Galaxy.


## 12. Frontière moteur / présentation (MA-06, proposition Claude)

Constat d'audit MA-2026-10-12-06 (P2) : `TeachingEngine` (lab Mistral Sport) et ce contrat couvrent tous deux la
famille 12. Proposition, à arbitrer par Cursor avec Mistral Audit — **Claude ne modifie pas le lab** :

| Sujet | Propriétaire | Règle |
| --- | --- | --- |
| Données d'enseignement (concepts × niveaux, `Briefing` d'une séance) | Moteur Mistral `TeachingEngine` | données seulement, aucune phrase d'écran figée |
| Écrans et formulation (`SessionGuides`, `ExerciseFactsBuilder`, `LearningPaths`, `GlossaryLinks`, `Pedagogy2027.kt`) | Experience (Claude) | présentation seulement, aucune règle sportive nouvelle |
| Formatage des prescriptions (allure min/km, charge, séries, repos, tempo, RIR) | `Prescriptions` (`experience/training/TrainingPrescription.kt`) | **un seul formateur**, lu par les deux côtés |
| « Poids du corps » | une seule règle, fondée sur `Equipment.kind` (`ExerciseFactsBuilder.resistance`) | `equipment.isEmpty()` classe à tort 33 exercices à support |
| Lexique | source unique `tools/glossary.py` → pack (empreinte vérifiée) | ajout seulement ; les tests vérifient des identifiants, pas un compte (`109`, `202`) |

Ordre d'intégration proposé : les écrans de la PR #8 s'intègrent d'abord, **sans dépendance** à `TeachingEngine`
(ils lisent `Plan`, `Exercise`, le pack et le journal). Quand le moteur arrive dans l'app, un adaptateur de quelques
lignes alimente `SessionGuideScene` depuis `Briefing` au lieu de `Plan` ; l'écran ne change pas. Aucun des deux ne
décide la séance.
