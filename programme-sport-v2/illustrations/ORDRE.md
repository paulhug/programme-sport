# Ordre des exercices — de la fréquence dans les modèles de séances

*Écrit avant le lot 3, comme demandé : j'ai compté moi-même les occurrences de chaque identifiant
dans les modèles de séances du pack de contenu (`content/src/main/resources/base-fr.json`,
section `templates`). Source du décompte : les 6 modèles du pack, on additionne les `steps[].exercise`.*

## Ce que donne le décompte

Les 6 modèles du pack ne contiennent que **17 exercices distincts** : le classement des
fréquences est donc court et plat (de 12 à 1 occurrence). Les 172 autres exercices du catalogue
apparaissent **zéro fois** dans les modèles fournis : ils sont présents dans le catalogue
mais pas dans les modèles de séance de ce pack. Le classement ci-dessous est donc
**la fréquence dans les modèles, puis l'ordre alphabétique** pour les ex æquo : c'est la seule
règle objective disponible, et elle est écrite ici pour qu'on puisse la discuter.

## Classement (exercices sans guide, hors hors-champ)

| # | Exercice | Occurrences dans les modèles | Type | Statut |
|---|---|---|---|---|
| 1 | `walk` | 12 | walk | fait |
| 2 | `ankle` | 6 | mobility | fait |
| 3 | `breathing` | 5 | recovery | fait |
| 4 | `dead_bug` | 4 | core | fait |
| 5 | `wall_slide` | 4 | mobility | fait |
| 6 | `bridge` | 2 | strength | fait |
| 7 | `squat` | 2 | strength | fait |
| 8 | `thoracic` | 2 | mobility | remplacé (lot 8) |
| 9 | `calf` | 1 | strength | fait |
| 10 | `hip90` | 1 | mobility | remplacé par leg_swing (lot 7) |
| 11 | `hip_stretch` | 1 | mobility | fait |
| 12 | `scap_pull` | 1 | strength | fait |
| 13 | `side_plank` | 1 | core | à faire |
| 14 | `wall_pushup` | 1 | strength | à faire |
| 15 | `adductor_straddle_stretch` | 0 | mobility | à faire |
| 16 | `arch_hold` | 0 | core | fait |
| 17 | `arm_circle` | 0 | mobility | à faire |
| 18 | `arnold_press` | 0 | strength | à faire |
| 19 | `back_extension` | 0 | strength | à faire |
| 20 | `bar_curl` | 0 | strength | fait |
| 21 | `bar_muscleup` | 0 | strength | à faire |
| 22 | `battle_rope` | 0 | strength | à faire |
| 23 | `biceps_curl` | 0 | strength | fait |
| 24 | `bird_dog` | 0 | core | fait |
| 25 | `box_squat` | 0 | strength | fait |
| 26 | `broad_jump` | 0 | strength | fait |
| 27 | `burpee_bar` | 0 | strength | à faire |
| 28 | `burpee_box` | 0 | strength | à faire |
| 29 | `burpee_step` | 0 | strength | fait |
| 30 | `butterfly_pullup` | 0 | strength | à faire |
| 31 | `cable_crunch` | 0 | core | à faire |
| 32 | `cable_curl` | 0 | strength | à faire |
| 33 | `cable_fly` | 0 | strength | à faire |
| 34 | `cable_kickback` | 0 | strength | à faire |
| 35 | `cable_lateral` | 0 | strength | à faire |
| 36 | `calf_seated` | 0 | strength | à faire |
| 37 | `cat_cow` | 0 | mobility | fait |
| 38 | `chest_bar` | 0 | strength | fait |
| 39 | `chest_press` | 0 | strength | remplacé (lot 8) |
| 40 | `chest_row` | 0 | strength | à faire |

… suite alphabétique pour les 132 restants (mêmes caractéristiques : occurrence 0).

## Lots 9 et 10 (suite de la liste, hors tableau)

| Exercice | Occurrences | Type | Statut |
|---|---|---|---|
| `arch_hold` | 0 | core | fait (lot 9) |
| `broad_jump` | 0 | strength | fait (lot 9) |
| `burpee_step` | 0 | strength | fait (lot 9) |
| `chest_bar` | 0 | strength | fait (lot 9) |
| `crunch` | 0 | core | fait (lot 9) |
| `hollow_hold` | 0 | core | fait (lot 10) |
| `hollow_rock` | 0 | core | fait (lot 10) |
| `reverse_crunch` | 0 | core | fait (lot 10) |
| `single_bridge` | 0 | strength | fait (lot 10) |
| `scap_pushup` | 0 | strength | fait (lot 10) |
| `db_bench` | 0 | strength | fait (lot 11) |
| `hollow_tuck` | 0 | core | fait (lot 11) |
| `mountain_climber` | 0 | core | fait (lot 11) |
| `calf_seated` | 0 | strength | fait (lot 11) |
| `db_row` | 0 | strength | fait (lot 11) |
| `knee_pushup` | 0 | strength | fait (lot 12) |
| `arm_circle` | 0 | mobility | fait (lot 12) |
| `pullover` | 0 | strength | fait (lot 12) |
| `double_calf` | 0 | strength | fait (lot 12) |
| `knee_march` | 0 | core | fait (lot 12) |
| `incline_pushup` | 0 | strength | fait (lot 13) |
| `couch_stretch` | 0 | mobility | fait (lot 13) |
| `shoulder_tap` | 0 | core | fait (lot 13) |
| `front_squat` | 0 | strength | fait (lot 13) |
| `step_up` | 0 | strength | fait (lot 13) |
| `pike_pushup` | 0 | strength | fait (lot 14) |
| `sumo_squat` | 0 | strength | fait (lot 14) |
| `single_rdl` | 0 | strength | fait (lot 14) |
| `triceps_kickback` | 0 | strength | fait (lot 14) |
| `chinup` | 0 | strength | fait (lot 14) |

### Choix du lot 10 (2026-11-16)

Cinq exercices **au sol**, tous lisibles de profil et décrits par le catalogue dans une posture
que le rig sait dessiner : `hollow_hold`, `hollow_rock`, `reverse_crunch`, `single_bridge` et
`scap_pushup`. Ils complètent les gains du lot 9 (maintien et crunch au sol) par deux gains de
fessiers et par la pompe scapulaire.

`wrist_rocks` était pressenti pour ce lot : il n'a **aucune entrée d'anatomie** dans le catalogue
(`ExerciseAnatomy.kt`), il est donc écarté — un guide sans muscles ni articulations ne peut pas
être complet. Il reste dans la liste des « à faire » pour un lot où l'anatomie existe.

### Choix du lot 11 (2026-11-16)

Cinq exercices de profil : `db_bench` (développé couché aux haltères), `hollow_tuck` (gainage creux
groupé), `mountain_climber` (montées de genoux en planche), `calf_seated` (mollets assis) et
`db_row` (tirage d'un haltère avec appui).

`shrug` était pressenti : il est **écarté**, son geste n'est pas représentable dans un profil
segmenté (les épaules ne peuvent pas monter, l'épaule est fixée au tronc) — voir
`QUESTIONS.md` § 19. Il reste « à faire » pour un jour où le rig pourra le dessiner.

### Choix du lot 12 (2026-11-16)

Cinq exercices de profil : `knee_pushup` (pompes sur les genoux), `arm_circle` (cercles de
bras), `pullover` (pull-over avec haltère), `double_calf` (mollets debout) et `knee_march`
(marche à genou levée).

`chest_row` (tirage sur banc incliné) était pressenti : le banc du rig est **horizontal**, le
catalogue demande un banc **incliné** — il est écarté pour l'instant. `shrug` reste écarté
(lot 11, `QUESTIONS.md` § 19).


### Choix du lot 15 (2026-11-18)

Cinq exercices de profil : `split_squat` (fente statique), `kb_deadlift` (soulevé de terre avec
kettlebell), `situp` (redressement du buste au sol), `neutral_pullup` (tractions prise neutre) et
`l_sit` (équerre sur parallettes).

`hip_thrust` était pressenti en cinquième position : **écarté**, il a déjà un guide officiel
(`QUESTIONS.md` § 23). Il est remplacé par `l_sit`.

### Choix du lot 14 (2026-11-18)

Cinq exercices de profil : `pike_pushup` (pompes en V), `sumo_squat` (squat au kettlebell),
`single_rdl` (soulevé roumain sur une jambe), `triceps_kickback` (extension de triceps buste
incliné) et `chinup` (tractions supination).

### Choix du lot 13 (2026-11-17)

Cinq exercices de profil : `incline_pushup` (pompes sur banc), `couch_stretch` (étirement au mur),
`shoulder_tap` (touches d'épaules en appui), `front_squat` (squat avant à la barre) et `step_up`
(montée sur marche basse).

## Hors champ — ne se dessine pas de profil avec le personnage

Ces exercices ne se racontent pas en profil : le corps n'est pas dans le plan de la planche
(natation, vélo, rameur, ski, course, combat). Ils sont exclus du périmètre des guides animés.


- `run` — run — Poids du corps, Cardio
- `knee_march` — cardio — Échauffement / mobilité, Cardio
- `bike_easy` — cardio — Cardio, Échauffement / mobilité
- `rower` — cardio — Cardio, CrossFit / crosstraining
- `single_under` — cardio — CrossFit / crosstraining, Cardio
- `double_under` — cardio — CrossFit / crosstraining, Cardio
- `skierg` — cardio — CrossFit / crosstraining, Cardio
- `airbike` — cardio — CrossFit / crosstraining, Cardio
- `swim_freestyle` — cardio — Natation, Endurance
- `combat_shadow` — cardio — Boxe, Technique sans contact

## Choix des lots 3 et suivants

Lots de 5 exercices, pris dans l'ordre du tableau (fréquence, puis alphabétique), en commençant par
ceux qui apparaissent le plus souvent dans les modèles de séance. Les exercices dont le geste
n'est pas lisible de profil (gainages au sol vus de dessus, machines à poulies, machines
câblées) sont traités en dernier ou écartés : ils demanderaient un autre cadrage que celui du
personnage de profil.

