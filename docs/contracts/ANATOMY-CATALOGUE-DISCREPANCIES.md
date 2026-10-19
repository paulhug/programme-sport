# Écarts anatomie V2 ↔ zones du catalogue de Work

> Généré par `AnatomySnapshots` (module `:anatomy-v2`) sur le catalogue `base-fr` 1.6.0-sport49b.
> Le test `ExerciseAnatomyTest` échoue si cette liste change sans régénération.

## Pourquoi ce rapport

Les restrictions d'exercice de Work reposent sur `Exercise.zones` et `BodyLocation.affects`.
Le mapping anatomique V2 décrit les articulations que chaque mouvement mobilise. Quand une
articulation V2 tombe dans une zone legacy **absente** des zones du catalogue, une douleur déclarée
dans cette zone ne restreint pas l'exercice aujourd'hui. Exemple : `push_press` mobilise le coude
(verrouillage au-dessus de la tête) mais ses zones ne contiennent pas `coude`.

**Claude ne modifie ni le catalogue ni les restrictions** : la décision appartient à Work. Chaque
ligne est un candidat à examiner, pas une correction automatique. Certaines sont discutables
(une articulation peu chargée), d'autres méritent probablement d'être ajoutées.

- Écarts (articulation V2 hors zones du catalogue) : **75** sur 202 exercices
- Sens prudent (zone du catalogue sans articulation V2, sans risque) : 129 occurrences, non détaillées

## Zone `cheville` — 9 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `airbike` | Vélo à air avec bras mobiles | Articulation de la cheville | dos, epaule, genou, hanche, poignet |
| `box_jump` | Saut sur box | Articulation de la cheville | dos, epaule, genou, hanche, poignet |
| `broad_jump` | Saut en longueur sans élan | Articulation de la cheville | dos, epaule, genou, hanche, poignet |
| `burpee_bar` | Burpee face à la barre et saut | Articulation de la cheville | dos, epaule, genou, hanche, poignet |
| `burpee_box` | Burpee et franchissement de box | Articulation de la cheville | dos, epaule, genou, hanche, poignet |
| `double_under` | Corde à sauter, double tour | Articulation de la cheville, Articulations du pied et des orteils | dos, epaule, genou, hanche, poignet |
| `rower` | Rameur ergomètre | Articulation de la cheville | dos, epaule, genou, hanche |
| `single_under` | Corde à sauter, un tour | Articulation de la cheville, Articulations du pied et des orteils | dos, epaule, genou, hanche, poignet |
| `smith_squat` | Squat guidé à la Smith machine | Articulation de la cheville | dos, genou, hanche |

## Zone `coude` — 50 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `airbike` | Vélo à air avec bras mobiles | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `bar_muscleup` | Muscle-up strict à la barre | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `burpee` | Burpee avec passage au sol et saut | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `burpee_bar` | Burpee face à la barre et saut | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `burpee_box` | Burpee et franchissement de box | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `burpee_step` | Burpee marché sans saut ni pompe | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `butterfly_pullup` | Tractions en cycle butterfly | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `chest_bar` | Tractions poitrine à la barre strictes | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `clean_jerk` | Épaulé-jeté | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `db_clean` | Épaulé avec deux haltères | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `db_hang_clean` | Épaulé haltères depuis la suspension | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `db_push_jerk` | Jeté en puissance avec haltères | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `db_push_press` | Développé haltères avec impulsion | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `db_snatch` | Arraché à un haltère | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `db_thruster` | Thruster avec deux haltères | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `handstand` | Équilibre sur les mains face au mur | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `handstand_walk` | Marche sur les mains | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `hang_power_clean` | Épaulé en puissance depuis la suspension | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `hang_snatch` | Arraché en puissance depuis la suspension | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `hspu` | Pompes en équilibre au mur strictes | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `kb_clean` | Épaulé avec kettlebell à un bras | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `kb_snatch` | Arraché de kettlebell à un bras | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `kipping_pullup` | Tractions avec balancement gymnique | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `knees_elbows` | Genoux aux coudes stricts | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `l_sit` | Équerre sur parallettes | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `medball_clean` | Épaulé de médecine-ball | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `overhead_lunge` | Fentes haltère au-dessus de la tête | Articulation du coude | cheville, dos, genou, hanche |
| `overhead_squat` | Squat barre au-dessus de la tête | Articulation du coude | cheville, dos, epaule, genou, hanche |
| `power_clean` | Épaulé en puissance depuis le sol | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `power_snatch` | Arraché en puissance | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `push_jerk` | Jeté en puissance | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `push_press` | Développé avec impulsion des jambes | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `ring_muscleup` | Muscle-up strict aux anneaux | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `rope_climb` | Montée de corde avec verrouillage des pieds | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `rower` | Rameur ergomètre | Articulation du coude | dos, epaule, genou, hanche |
| `skierg` | Ergomètre de ski | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `slam_ball` | Lancer de ballon au sol | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `sled_push` | Poussée de traîneau | Articulation du coude | cheville, dos, epaule, genou, hanche |
| `snatch_balance` | Chute d’arraché | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `split_jerk` | Jeté en fente | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `squat_clean` | Épaulé en flexion | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `squat_snatch` | Arraché en flexion | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `sumo_high_pull` | Soulevé sumo et tirage haut | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `swim_freestyle` | Crawl en piscine | Articulation du coude | dos, epaule |
| `thruster` | Squat avant et développé enchaînés | Articulation du coude | cheville, dos, epaule, genou, hanche, poignet |
| `toes_bar` | Pieds à la barre stricts | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `turkish_getup` | Relevé turc avec haltère | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `wall_ball` | Squat et lancer de ballon au mur | Articulation du coude | cheville, epaule, genou, hanche, poignet |
| `wall_walk` | Marche au mur sur les mains | Articulation du coude | dos, epaule, genou, hanche, poignet |
| `zercher_squat` | Squat Zercher depuis le rack | Articulation du coude | cheville, dos, epaule, genou, hanche |

## Zone `epaule` — 3 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `front_rack_lunge` | Fentes en position front rack | Articulation de l'épaule | cheville, dos, genou, hanche |
| `good_morning` | Inclinaison du buste barre sur le dos | Articulation de l'épaule | dos, genou, hanche, poignet |
| `overhead_lunge` | Fentes haltère au-dessus de la tête | Glissement de l'omoplate, Articulation de l'épaule | cheville, dos, genou, hanche |

## Zone `genou` — 1 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `swim_freestyle` | Crawl en piscine | Articulation du genou | dos, epaule |

## Zone `hanche` — 2 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `bar_row` | Tirage barre buste incliné | Articulation de la hanche | coude, dos, epaule, poignet |
| `swim_freestyle` | Crawl en piscine | Articulation de la hanche | dos, epaule |

## Zone `poignet` — 10 exercice(s)

| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |
| --- | --- | --- | --- |
| `battle_rope` | Vagues alternées aux cordes | Articulation du poignet | coude, dos, epaule, hanche |
| `db_lunge` | Fentes arrière avec haltères | Articulation du poignet | cheville, dos, genou, hanche |
| `db_press` | Développé épaules avec haltères | Articulation du poignet | coude, dos, epaule |
| `front_rack_lunge` | Fentes en position front rack | Articulation du poignet | cheville, dos, genou, hanche |
| `front_squat` | Squat avant à la barre | Articulation du poignet | cheville, dos, epaule, genou, hanche |
| `low_row` | Tirage horizontal à la poulie | Articulation du poignet | coude, dos, epaule |
| `overhead_lunge` | Fentes haltère au-dessus de la tête | Articulation du poignet | cheville, dos, genou, hanche |
| `overhead_squat` | Squat barre au-dessus de la tête | Articulation du poignet | cheville, dos, epaule, genou, hanche |
| `scap_pull` | Traction scapulaire | Articulation du poignet | coude, epaule |
| `swim_freestyle` | Crawl en piscine | Articulation du poignet | dos, epaule |

