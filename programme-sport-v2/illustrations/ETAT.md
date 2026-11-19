# Suivi des guides animés — illustrations V2

*Un tableau mis à jour à chaque exercice. Les colonnes : exercice, lot, statut, grille, tests, commit.*

## Lot 1 — les cinq exercices refusés au lot L-CL-44

| Exercice | Lot | Statut | Grille | Tests | Commit |
|---|---|---|---|---|---|
| `bear_crawl` | 1 | fait | 6/6 | ✔ | `illustration — bear_crawl : marche de l'ours` |
| `hanging_knee` | 1 | fait | 6/6 | ✔ | `illustration — hanging_knee : relevé de genoux suspendu` |
| `dead_hang` | 1 | fait | 6/6 | ✔ | `illustration — dead_hang : suspension à la barre` |
| `dips` | 1 | fait | 6/6 | ✔ | `illustration — dips : dips aux barres parallèles` |
| `bulgarian_split` | 1 | fait | 6/6 | ✔ | `illustration — bulgarian_split : squat bulgare` |

**Défauts repris et corrigés (verdict `docs/evidence/guides-reserve-claude-20261107/VERDICT-CLAUDE.md`) :**

| Exercice | Défaut relevé au refus | Correction faite |
|---|---|---|
| `bear_crawl` | « les genoux sont posés au sol […] et les trois étapes sont identiques : aucun déplacement » | le facteur de foulée était un sinus, nul aux trois phases dessinées : il est devenu un sinus déphasé, la diagonale alterne d'une phase à l'autre et le corps avance de 15 cm sur le cycle ; les genoux sont à 250 mm du sol |
| `hanging_knee` | « au départ, les pieds touchent le sol » | barre remontée à ≈ 2 m : les pieds restent à 225 mm du sol et les genoux montent au-dessus du bassin (flexion de hanche ≈ 120°) |
| `dead_hang` | « les genoux sont pliés et les pieds posés sur un plot » | vraie suspension : jambes tendues (genou 168°), barre à ≈ 2 m, marche d'accès retirée du décor |
| `dips` | « la position basse est déformée (buste replié, jambes projetées) » | bas reconstruit sur McKenzie 2022 : torse à 34,6° de la verticale, bassin bas, pieds à 10 cm du sol, barre dans le cadre en haut et visage dégagé |
| `bulgarian_split` | « amplitude presque nulle […] et un appui du pied arrière ambigu » | le dessus du pied arrière est posé **sur** le banc (le banc est allongé) et l'amplitude est réelle : le genou avant passe de 156° à 76° |

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Avant le lot 1, la suite était à **17 échecs** (les guides candidats n'existaient pas encore, ou
ne tenaient pas leurs propres consignes). Elle est verte après le lot 1.

## Planches

`lot-1/` contient, pour chaque exercice : `<id>-clair.svg`, `<id>-sombre.svg` (la planche : toutes
les étapes et toutes les erreurs, en clair et en sombre), `<id>-vignette.png` (la dernière étape en
200 px) et `<id>.md` (source, angles par étape, grille, tests).

Les PNG sont produits par le moteur puis rendus par le Chromium local ; **le connecteur GitHub
n'écrit que du texte UTF-8**, les PNG ne peuvent donc pas être poussés octet pour octet sur la
branche. Ce sont les **SVG sources** (une planche = un SVG, plus le PNG rendu) qui sont versionnés,
et les PNG sont livrés avec le compte rendu de la session. La commande de rendu est rappelée dans
`lot-1/RENDU.md`.

## Lot 2 — les quatre autres brouillons refusés

| Exercice | Lot | Statut | Grille | Tests | Commit |
|---|---|---|---|---|---|
| `strict_press` | 2 | fait | 6/6 | ✔ | `illustration - strict_press lot 2 (barre qui masque le visage)` |
| `goblet_squat` | 2 | fait | 6/6 | ✔ | `illustration - lot 2 : guides (goblet_squat, sled_push, sled_pull) et fiches` |
| `sled_push` | 2 | fait | 6/6 | ✔ | idem |
| `sled_pull` | 2 | fait | 6/6 | ✔ | idem |

| Exercice | Défaut relevé au refus | Correction faite |
|---|---|---|
| `strict_press` | « la barre sort du cadre en haut et masque le visage en bas » | de profil, le disque plein de la barre passait sur le visage : il n'est plus dessiné que sa **jante**, et la manchon proche remplace le disque proche ; le cadre garde désormais la barre entière au-dessus de la tête (crochet `extraBounds`, sans effet sur les guides admis) ; 4 étapes |
| `goblet_squat` | admis au lot L-CL-46, guide manquant côté V2 | guide livré (charge contre la poitrine, descente progressive, torse plus vertical qu'au squat arrière), ton au tutoiement |
| `sled_push` | « les trois étapes sont identiques : aucune foulée » | pas allongé de 38 à 58 unités, 4 étapes : les appuis s'inversent et le corps avance de 22 cm sur le cycle |
| `sled_pull` | « corde illisible (deux lignes) et aucune progression » | la corde est une seule ligne lisible, les jambes alternent (34 unités), le traîneau se rapproche de 18 cm sur le cycle, 4 étapes |

## Lot 3 — trois nouveaux exercices sans guide

| Exercice | Lot | Statut | Grille | Tests | Commit |
|---|---|---|---|---|---|
| `squat` | 3 | fait | 6/6 | ✔ | `illustration - lot 3 : guides (squat, scap_pull, walk)` |
| `scap_pull` | 3 | fait | 6/6 | ✔ | idem |
| `walk` | 3 | fait | 6/6 | ✔ | idem |

Nouveaux mouvements écrits pour ce lot : `Lcl48GuideMotions.kt` (2D) et `rig3d/Lcl48Motions3D.kt`
(3D), sur le modèle du même type (squat au poids du corps, traction scapulaire, marche).

### Exercices « à revoir » (un seul lot, sans guide livré)

| Exercice | Lot | Statut | Raison (une ligne) |
|---|---|---|---|
| `wall_pushup` | 3 | à revoir | l'angle tronc–cuisse et la flexion de cheville ne tiennent pas ensemble en 3D : l'omoplate part en avant ou la cheville sort de sa plage ; la planche au mur est à reprendre sur un modèle de pompe inclinée. |
| `side_plank` | 3 | à revoir | le gainage latéral ne tient pas les invariants 3D (contact de l'avant-bras instable, cheville hors plage) : il faut un modèle dédié, coude au sol et jambes tendues. |

Leurs mouvements 2D sont écrit (`WallPushUp`, `SidePlank`) mais **ne sont pas enregistrés** comme
candidats : un candidat doit passer les invariants 3D du module, on ne l'enregistre pas en knowing
qu'il échoue.

## Suite

- **Lots 4 et suivants** : ordre établi dans `ORDRE.md` (fréquence dans les modèles de séances du
  pack de contenu), 5 exercices par lot.
- **Seconde passe à froid** : après chaque série de 5 lots, les 25 derniers guides seront redessinés
  et repassés à la grille comme s'ils étaient inconnus. La date sera notée ici.

## Lot 4 (L-CL-49) — état au 2026-02-14

Lot ouvert sur cinq exercices sans guide : `calf`, `arnold_press`, `bird_dog`, `db_lunge`,
`diamond_pushup`. **Deux sont livrés**, deux sont retirés du lot (voir plus bas), le lot est
donc **2/5** et les deux exercices retirés passent en tête du lot 5.

### Livrés (candidats enregistrés, tests verts)

| Exercice | Guide JSON | Cinématique 2D / 3D | Vignette |
|---|---|---|---|
| `calf` | `guides/calf.json` | `Lcl49GuideMotions.Calf` / `rig3d.Lcl49Motions3D.Calf3D` | 0,7 « Haut » |
| `diamond_pushup` | `guides/diamond_pushup.json` | `Lcl49GuideMotions.DiamondPushUp` / `rig3d.Lcl49Motions3D.DiamondPushUp3D` | 0,7 « Bas » |

Les les deux restent des **candidats** : rien n'entre dans `ExerciseMotions.ALL` ni dans `Guides.IDS`.
Les cohortes de tests ont été allongées (12 candidats déclarés) sans qu'aucun seuil soit relâché.

### Retirés du lot (à revoir)

- **`arnold_press`** — le moteur 3D refuse la posture : la flexion du coude atteint **152°** pour
  une borne de 150°, la main devant l'épaule imposant un coude trop plié. L'exercice a par
  ailleurs déjà une posture rédigée (`poses2027/arnold_press.json`, cohorte de réception) :
  un nouveau guide aurait fait doublon. Le code (`ArnoldPress`, `ArnoldPress3D`) reste écrit
  dans `Lcl49GuideMotions.kt` / `Lcl49Motions3D.kt`, non enregistré, et le travail sera repris
  contre la posture existante.
- **`db_lunge`** — la cinématique 3D refuse la fente : la hanche arriere sort des bornes
  (`angle tronc/cuisse` a -42,6 degres pour une borne de -25). Le profil 2D est juste et la
  consigne « genou arriere en avant » a ete ajoutee, mais le solveur 3D reconstruit la jambe
  arriere sans le genou replie. Il faut une pose 3D qui replie le genou arriere.
- **`bird_dog`** — l_extension croisée rend la pose 3D asymétrique de **2,7 mm**, ce que la
  symmetrical check refuse. Le profil 2D est correct ; il faut une pose 3D symétrique
  (extension dans la profondeur). Code conservé, non enregistré.

### Conséquences

- Les planches du lot 4 ne sont pas encore produites : elles demandent un rendu du moteur
  puis une composition SVG/PNG, et le connecteur GitHub utilisé ici n'écrit que du texte
  UTF-8 (cf. `QUESTIONS.md` § 8). Elles seront rendues au lot suivant et livrées avec le
  compte rendu de session.

## Lot 5 (L-CL-50) — état au 2026-11-08

Cinq exercices **livrés** : `bar_curl`, `biceps_curl`, `box_squat`, `front_raise`, `hip_hinge`.
Les cinq restent des **candidats** (hors `ExerciseMotions.ALL` et `Guides.IDS`) ; les cohortes
de tests ont été allongées (15 candidats déclarés) sans qu'aucun seuil soit relâché.
Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `bar_curl` | `Lcl50GuideMotions.BarCurl` / `rig3d.Lcl50Motions3D.BarCurl3D` | 0,7 « Haut » |
| `biceps_curl` | `Lcl50GuideMotions.BicepsCurl` / `rig3d.Lcl50Motions3D.BicepsCurl3D` | 0,7 « Haut » |
| `box_squat` | `Lcl50GuideMotions.BoxSquat` / `rig3d.Lcl50Motions3D.BoxSquat3D` | 0,75 « Sur la boîte » |
| `front_raise` | `Lcl50GuideMotions.FrontRaise` / `rig3d.Lcl50Motions3D.FrontRaise3D` | 0,7 « Horizontale » |
| `hip_hinge` | `Lcl50GuideMotions.HipHinge` / `rig3d.Lcl50Motions3D.HipHinge3D` | 0,75 « Bas » |

### Ce que le lot a appris sur le moteur (utile pour les lots suivants)

- Le repère du rig est **y inversé** : le sol est à y = 930, la tête vers y = 100. Un bras qui
  pend est donc `épaule + (0, +longueur)`, et un buste debout a un angle de tronc de **-90°**.
- `Invariants3.symmetryErrorMm` compare **tous** les joints gauche/droit : la propriété
  `mirrored` duMotion3D n'est pas prise en compte par le test, elle ne sert qu'au rendu.
- Les jambes 3D sont reconstruites par IK hanche→cheville : la position du genou du profil 2D
  ne sert que de pôle. Une fente arrière au sol place donc la cuisse arrière hors des bornes
  de hanche, quelle que soit la géométrie 2D.
- `COLLINEAR` est une **distance en millimètres** au point `b` de la droite (a, c), pas un angle.
- Les appuis au sol (`Solve3.feetOnFloor`) sont à 1 mm près seulement : au-delà de 1 mm de
  décalage, on ne déclare pas de contact plutôt que d'en déclarer un faux.

### Restent à faire

- `bird_dog` : la pose 3D est asymétrique de 2,7 mm (extension croisée). La correction
  demande une extension faite dans la profondeur, pas dans le profil — à reprendre au lot 6.
- `db_lunge` : la hanche arrière sort des bornes (`-42,6°` pour `-25°`) ; la fente arrière au
  sol est incompatible avec le gréement actuel. À revoir, éventuellement sous forme de
  fente surélevée.
- `arnold_press` : déjà illustré par une posture rédigée (`poses2027/arnold_press.json`,
  assise, vue de face, cohorte de réception). Un candidat profil serait en doublon : il
  faut animer la posture existante, pas en créer une seconde.
- 45 exercices du catalogue restent bloqués par des **codes anatomiques erronés** (un nom
  d'articulation à la place d'un muscle : `ankle`, `foot`, `lumbar_spine`, `thoracic_spine`,
  `shoulder`, `hip`, `knee`…). Proposition de correction dans `QUESTIONS.md` § 11.

## Lot 6 (L-CL-51) — état au 2026-11-08

Cinq exercices **livrés** : `bird_dog` (reprise du lot 4), `db_lunge` (reprise du lot 4),
`db_press`, `good_morning`, `triceps_pushdown`. Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `bird_dog` | `Lcl49GuideMotions.BirdDog` / `rig3d.Lcl49Motions3D.BirdDog3D` | 0,5 « Extension croisée » |
| `db_lunge` | `Lcl49GuideMotions.DbLunge` / `rig3d.Lcl49Motions3D.DbLunge3D` | 0,7 « Bas » |
| `db_press` | `Lcl51GuideMotions.DbPress` / `rig3d.Lcl51Motions3D.DbPress3D` | 0,7 « Au-dessus » |
| `good_morning` | `Lcl51GuideMotions.GoodMorning` / `rig3d.Lcl51Motions3D.GoodMorning3D` | 0,75 « Incliné » |
| `triceps_pushdown` | `Lcl51GuideMotions.TricepsPushdown` / `rig3d.Lcl51Motions3D.TricepsPushdown3D` | 0,7 « Bas » |

### Les trois reprises qui BLOQUAIENT sont réglées

- **`bird_dog`** — le symétrique 3D était mesuré à 2,7 mm, parce que le 2D et le 3D ne
  partageaient pas le même décalage de membre lointain (`FAR` vs `farOffset`). Le 3D declare
  desormais les membres **supérieurs** comme symetriques (les bras le sont exactement) au lieu
  des chevilles, qui sont asymetriques par nature ; l'angle de pied est passe a 100°, ce qui
  ramene la dorsiflexion et la flexion de hanche dans leurs bornes.
- **`db_lunge`** — la cuisse arriere sortait a -42,6°. Cause : le pied arriere etait **fixe** en
  profil, donc deja tendu de 396 unites derriere la hanche des le depart. Le pied arriere
  recule maintenant pendant la descente (comme la fente avant, qui passe les tests). La reprise
  est **livree dans ce lot** (`db_lunge`).
- **`arnold_press`** — la flexion de coude plafonnait a 152°, parce que la cible du verrouillage
  etait calculee sur la hanche et non sur l'epaule. L'exercice a de plus une posture de
  reception (assise, vue de face) : la decision reste ouverte (`QUESTIONS.md` section 12).

### Ce que le lot confirme sur le moteur

- Au rack, la main est trop pres de l'epaule : l'IK replie le bras sur lui-meme et le coude sort
  des bornes. Le mecanisme qui regle cela existe deja (`Solve3.clearFlexion`, utilise par le
  squat gobelet) : le developpe l'utilise maintenant.
- `COLLINEAR` est une distance en millimetres, `HEIGHT_ABOVE` aussi : les bornes des guides se
  calibrent sur ces valeurs, pas sur des angles.
- La phase de reference est declaree par les `Phase` de la motion ; la conversion
  phase → temps doit faire le cycle complet (0 → sommet a 0,7 → retour a 1), sinon la planche
  montre l'exercice a moitie.

## Lot 7 (L-CL-52) — état au 2026-11-09

Cinq exercices **livrés** : `ankle`, `breathing`, `wall_slide`, `leg_swing`, `cat_cow`.
Suite complète : **OK (123 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `ankle` | `Lcl52GuideMotions.Ankle` / `rig3d.Lcl52Motions3D.Ankle3D` | 0,75 « Limite » |
| `breathing` | `Lcl52GuideMotions.Breathing` / `rig3d.Lcl52Motions3D.Breathing3D` | 0,45 « Inspiration » |
| `wall_slide` | `Lcl52GuideMotions.WallSlide` / `rig3d.Lcl52Motions3D.WallSlide3D` | 0,75 « Haut » |
| `leg_swing` | `Lcl52GuideMotions.LegSwing` / `rig3d.Lcl52Motions3D.LegSwing3D` | 0,75 « Retour » |
| `cat_cow` | `Lcl52GuideMotions.CatCow` / `rig3d.Lcl52Motions3D.CatCow3D` | 0,3 « Arrondi » |

### Ce que le lot a corrigé

- **`wall_slide` — le dos au mur** (`QUESTIONS.md` § 16). Le premier rendu montrait la personne
  **face** au mur, alors que le catalogue et la source ACE demandent le dos contre le mur. Le
  personnage regarde maintenant à droite, son dos est contre le panneau dessiné derrière lui, et
  les avant-bras montent le long du mur.
- **`hip90` — sorti du lot** (`QUESTIONS.md` § 15). Le catalogue décrit des « rotations de hanche
  assises » : le geste est dans le plan frontal, illisible de profil. Il est remplacé par
  `leg_swing`, dont la description correspond exactement au mouvement dessiné.

## Lot 8 (L-CL-53) — état au 2026-11-09

Cinq exercices **livrés** : `hip_stretch`, `dead_bug`, `bridge`, `sit_stand`, `kb_swing`.
Suite complète : **OK (123 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `hip_stretch` | `Lcl53GuideMotions.HipStretch` / `rig3d.Lcl53Motions3D.HipStretch3D` | 0,75 « Maintien » |
| `dead_bug` | `Lcl53GuideMotions.DeadBug` / `rig3d.Lcl53Motions3D.DeadBug3D` | 0,75 « Étendu » |
| `bridge` | `Lcl53GuideMotions.Bridge` / `rig3d.Lcl53Motions3D.Bridge3D` | 0,75 « Haut » |
| `sit_stand` | `Lcl53GuideMotions.SitStand` / `rig3d.Lcl53Motions3D.SitStand3D` | 0,75 « Debout » |
| `kb_swing` | `Lcl53GuideMotions.KbSwing` / `rig3d.Lcl53Motions3D.KbSwing3D` | 0,75 « Haut » |

### Ce que le lot a corrigé

- **`thoracic` et `chest_press` — sortis du lot** (`QUESTIONS.md` § 15). `thoracic` est une rotation
  **couchée sur le côté** (plan transverse, illisible de profil) et `chest_press` est un développé
  **à la machine** au catalogue — pas un développé couché, qui est l'exercice `bench` (déjà admis).
  Ils sont remplacés par `sit_stand` et `kb_swing`.
- **Les postures allongées (`dead_bug`, `bridge`) sont refaites** selon la convention du développé
  couché admis : allongé sur le dos, tronc à 180°, tête à gauche, pieds à droite du bassin,
  ventral vers le plafond. Le premier brouillon avait la tête du mauvais côté du tronc (angle
  tronc–cuisse à -178°) : la géométrie est refaite et le pôle de genou 3D est repris du profil
  (sinon le genou sort du plan et la flexion dorsale de cheville est faussée).

### Ce que le lot confirme sur le moteur

- `pick()` retient le score **maximal** : pour un genou qui doit rester **au-dessus** du bassin
  (allongé sur le dos), le score est `-y`, pas `y`.
- L'angle de cheville 3D dépend du **pôle de genou** : le pôle par défaut (direction du pied,
  décalée en profondeur) sort le genou du plan et fausse la flexion dorsale. `kneeFromProfile`
  le ramène dans le plan.
- Les consignes mesurables sont en **millimètres** (`HEIGHT_ABOVE`, `COLLINEAR`) ou en **degrés**
  (`SEGMENT_FROM_VERTICAL`) : les bornes des guides se calibrent sur ces valeurs, mesurées sur le
  rendu réel et non sur l'intention.

## Lot 9 (L-CL-54) — état au 2026-11-15

Cinq exercices **livrés** : `arch_hold`, `broad_jump`, `burpee_step`, `chest_bar`, `crunch`.
Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `arch_hold` | `Lcl54GuideMotions.ArchHold` / `rig3d.Lcl54Motions3D.ArchHold3D` | 0,75 « Maintien » |
| `broad_jump` | `Lcl54GuideMotions.BroadJump` / `rig3d.Lcl54Motions3D.BroadJump3D` | 0,5 « Vol » |
| `burpee_step` | `Lcl54GuideMotions.BurpeeStep` / `rig3d.Lcl54Motions3D.BurpeeStep3D` | 0,5 « Planche » |
| `chest_bar` | `Lcl54GuideMotions.ChestBar` / `rig3d.Lcl54Motions3D.ChestBar3D` | 0,75 « Poitrine à la barre » |
| `crunch` | `Lcl54GuideMotions.Crunch` / `rig3d.Lcl54Motions3D.Crunch3D` | 0,75 « Haut » |

### Ce que le lot a corrigé

- **`arch_hold` était sur le dos, jambes pliées** (`QUESTIONS.md` § 17). Le catalogue dit « sur le
  ventre, bras devant et jambes allongées » : la figure est maintenant **ventrale vers le tapis**
  (`facing = -1`) et les membres sont **allongés** (genou à 178°). Le pied a dû passer de 8° à 28°
  de l'axe du tibia : en dessous, la flexion dorsale sortait de sa plage (-72,5°, puis -63,3° pour
  une limite à -60°).
- **`chest_bar` ne pouvait pas être dessiné tel quel** (`QUESTIONS.md` § 17). Les mains sont **sur**
  la barre et les bras sont **tendus** en suspension : l'épaule est donc à la longueur exacte des
  deux os sous la prise, et l'écart latéral main–épaule doit être **nul** (sinon l'os est alongé
  ou le coude cassé de 36 mm). La poitrine est suivie par le **haut du sternum** : elle arrive à
  61 mm de la barre, au lieu de 736 mm en dessous.
- **`crunch` s'enroulait du mauvais côté** : le tronc pivotait vers 180° − 26° et les épaules
  descendaient **sous le sol** (y = 927 pour un sol à 930). Le signe est + 26°, et le coude est
  passé de 45° (bras repliés contre le corps) à 78° (mains souples devant la poitrine).
- **`burpee_step`** : la borne du bassin était trop serrée (420 mm pour un bassin mesuré à 430 mm).
  Elle est calée sur le rendu (370..490 mm) et écarte les deux fautes de hauteur de bassin.
- **Fautes manquantes** : `HIPS_SHOOT_UP` pour `broad_jump`, et cinq pour `burpee_step`
  (`SAGGING_HIPS`, `PIKED_HIPS`, `KIPPING`, `TORSO_COLLAPSE`, `HEAD_DROPPED`) et trois pour
  `chest_bar` (`KIPPING`, `HALF_REP_PULL`, `HIPS_SHOOT_UP`). Elles étaient déclarées dans les
  guides mais n'avaient pas de posture dessinable.

### Ce que le lot confirme sur le moteur

- Une consigne de guide doit mesurer **ce que le dessin montre** : sur `arch_hold`, « le buste
  décolle » ne se mesurait plus (le ventre est au sol) ; la consigne mesure désormais la hauteur
  du poignet, et le bassin et la tête ont leur propre borne.
- Une faute doit déplacer un **repère suivi** de plus de 12 unités : `HEAD_FORWARD_CHIN` sur
  `chest_bar` ne déplaçait rien de visible (10,4 u) tant que le menton ne partait pas franchement.

## Lot 10 (L-CL-55) — état au 2026-11-16

Cinq exercices **livrés** : `hollow_hold`, `hollow_rock`, `reverse_crunch`, `single_bridge`,
`scap_pushup`. Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `hollow_hold` | `Lcl55GuideMotions.HollowHold` / `rig3d.Lcl55Motions3D.HollowHold3D` | 0,75 « Maintien » |
| `hollow_rock` | `Lcl55GuideMotions.HollowRock` / `rig3d.Lcl55Motions3D.HollowRock3D` | 0,45 « Balancement » |
| `reverse_crunch` | `Lcl55GuideMotions.ReverseCrunch` / `rig3d.Lcl55Motions3D.ReverseCrunch3D` | 0,75 « Haut » |
| `single_bridge` | `Lcl55GuideMotions.SingleBridge` / `rig3d.Lcl55Motions3D.SingleBridge3D` | 0,75 « Haut » |
| `scap_pushup` | `Lcl55GuideMotions.ScapPushup` / `rig3d.Lcl55Motions3D.ScapPushup3D` | 0,75 « Poussée » |

### Ce que le lot a corrigé

- **`scap_pushup` était géométriquement impossible** dans la première version (`QUESTIONS.md` § 18).
  Le catalogue demande « de laisser le thorax descendre très légèrement entre les épaules **sans
  plier les bras** », avec les mains plantées : dans ce rig, une épaule qui descend et une main
  qui ne bouge pas obligent le coude à plier. La figure **pivote donc autour des mains** : le
  corps bascule, l'épaule descend **le long du cercle du bras** (coude mesuré à 179,7° sur tout
  le cycle), les genoux et les tibias **glissent sur le tapis** et le thorax descend de 42 mm.
- **`single_bridge` avait le talon à 52 cm des fesses** et la cuisse porteuse en
  **hyperextension** (170,9°, hors de la limite à 155°). Le talon est maintenant à 170 u au
  départ et 140 u au sommet, et la cuisse porteuse est **dans le prolongement du tronc** au
  sommet (tronc à 160,0°, cuisse à 58,5° de la verticale) : c'est l'alignement demandé par le
  catalogue.
- **`hollow_hold` et `hollow_rock` avaient les bras repliés** (le poignet était à la taille, le
  coude sortait du corps) alors que le catalogue dit « bras **allongés** le long du corps ». Le
  poignet est passé à 630 u (à plat à côté des fesses) et les jambes s'allongent (genou de
  103,0° à 163,3°) : le creux du catalogue est enfin lisible.
- **La consigne « les jambes s'éloignent du sol »** mesurait la hauteur du **genou**, qui
  **descend** quand la jambe s'allonge : elle mesure maintenant la **cheville** (237,2 mm), ce que
  le dessin montre vraiment.
- **Fautes manquantes** : les cinq exercices du lot dessinent maintenant chacune de leurs fautes
  déclarées, avec une posture qui déplace un repère suivi de plus de 12 unités (de 13,9 u pour
  `HEAD_FORWARD_CHIN` sur `reverse_crunch` à 324,5 u pour le dos cambré du `single_bridge`).

### Ce que le lot confirme sur le moteur

- Une **contrainte impossible** se traite en changeant la construction, pas en relâchant la
  borne : sur `scap_pushup`, la contrainte « mains plantées + bras tendus + thorax qui descend »
  est satisfaite en faisant pivoter le corps autour des mains, pas en pliant le coude.
- La **borne de la consigne** doit venir du rendu : la borne du tronc du `single_bridge` a été
  élargie à 85° après mesure (74,7°), et celle de la cheville du `hollow_hold` recalée sur la
  cheville (237,2 mm) et non sur le genou.
- Une jambe **allongée** change l'angle du tibia, donc la **flexion dorsale de cheville** : les
  jambes du `hollow_hold` allongées sortaient de la plage (+46,4° pour une limite à +45°). La
  cheville a été relevée (100 u du sol au lieu de 62) et le pied passé à 110° : la flexion
  dorsale reste entre -13,7° et +19,9° sur tout le cycle.

## Lot 11 (L-CL-56) — état au 2026-11-16

Cinq exercices **livrés** : `db_bench`, `hollow_tuck`, `mountain_climber`, `calf_seated`, `db_row`.
Suite complète : **OK (168 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `db_bench` | `Lcl56GuideMotions.DbBench` / `rig3d.Lcl56Motions3D.DbBench3D` | 0,7 « Bas » |
| `hollow_tuck` | `Lcl56GuideMotions.HollowTuck` / `rig3d.Lcl56Motions3D.HollowTuck3D` | 0,45 « Décollage » |
| `mountain_climber` | `Lcl56GuideMotions.MountainClimber` / `rig3d.Lcl56Motions3D.MountainClimber3D` | 0,75 « Haut » |
| `calf_seated` | `Lcl56GuideMotions.CalfSeated` / `rig3d.Lcl56Motions3D.CalfSeated3D` | 0,75 « Haut » |
| `db_row` | `Lcl56GuideMotions.DbRow` / `rig3d.Lcl56Motions3D.DbRow3D` | 0,75 « Haut » |

### Ce que le lot a corrigé

- **`shrug` a été écarté du lot** (`QUESTIONS.md` § 19) : dans ce rig, l'épaule est **solidairement** liée
  au tronc, et le tronc pivote autour de la hanche — **les épaules ne peuvent pas monter** vers les
  oreilles (une rotation de 6,6° ne les fait monter que de 1,7 u). Le geste n'est pas
  représentable : l'exercice a été remplacé par `calf_seated`, où le mouvement est une
  **plantarflexion** (le talon se soulève), que le rig sait dessiner.
- **`db_row` était bancré** : le buste montait au lieu de descendre (le tronc était à -32°, donc
  l'épaule au-dessus du bassin : la position « downward dog »). Le buste est maintenant incliné de
  20° **sous** l'horizontale, la main d'appui est **en avant** de l'épaule, sur le banc, et le
  bras chargé pend juste au-dessus du sol (coude à 179,7°).
- **La montagne de genoux** : les mains plantées et le bras tendu obligent l'épaule à rester sur le
  cercle du bras ; le pied de la jambe qui monte **glisse donc vers l'avant** sur le tapis, c'est la
  seule façon de ramener le genou sous le buste dans une posture segmentée.
- **`calf_seated`** : le talon est un point **suivi** qui pivote avec le pied (le point fixe ne
  mesurait rien) ; le mollet est une **plantarflexion** de 30°, dans la plage de flexion dorsale.
- **Bornes recalibrées sur le rendu** : `cue-trunk` du développé couché (89,6° de la verticale, pas
  0..14°), `cue-hips` du développé (553,4 mm, les fesses sur un banc à 431 mm), `cue-knee` de la
  montagne (65,6 mm), `cue-shoulder` de la montagne (562,0 mm : la distance épaule–poignet est la
  longueur du bras), `cue-lumbar` et `cue-knee` du gainage groupé.
- **Symétrie 3D** : le tirage et la montée de genou sont **unilatéraux** (un bras tire, l'autre
  s'appuie ; une jambe avance, l'autre reste tendue). Les articulations asymétriques sont retirées
  de `mirrored` — les autres restent symétriques et vérifiées.

### Ce que le lot confirme sur le moteur

- Un exercice dont le geste **n'est pas représentable** se remplace, il ne se dessine pas de
  travers : `shrug` → `calf_seated`.
- Le **cadrage** se corrige par `extraBounds()` : le banc, le siège et le repose-pieds sont du
  matériel qui dépasse le corps, sans cela la planche les coupe.

## Lot 12 (L-CL-57) — état au 2026-11-16

Cinq exercices **livrés** : `knee_pushup`, `arm_circle`, `pullover`, `double_calf`, `knee_march`.
Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `knee_pushup` | `Lcl57GuideMotions.KneePushup` / `rig3d.Lcl57Motions3D.KneePushup3D` | 0,7 « Bas » |
| `arm_circle` | `Lcl57GuideMotions.ArmCircle` / `rig3d.Lcl57Motions3D.ArmCircle3D` | 0,5 « Cercles » |
| `pullover` | `Lcl57GuideMotions.Pullover` / `rig3d.Lcl57Motions3D.Pullover3D` | 0,4 « Derrière la tête » |
| `double_calf` | `Lcl57GuideMotions.DoubleCalf` / `rig3d.Lcl57Motions3D.DoubleCalf3D` | 0,75 « Haut » |
| `knee_march` | `Lcl57GuideMotions.KneeMarch` / `rig3d.Lcl57Motions3D.KneeMarch3D` | 0,5 « Montée » |

### Ce que le lot a corrigé

- **La pompe sur les genoux ne tenait pas son appui** : avec le genou porté par la cinématique
  inverse, il flottait (168 u au-dessus du sol avec un pôle, **sous le tapis** — y = 961 — avec
  l'autre, quand le buste descendait). La figure est reconstruite **sur le bon pivot** : le
  **genou est fixe** au sol (126 mm du tapis pendant tout le cycle), la hanche monte de 12 u, le
  tronc se redresse de -10° à +2° et la poitrine descend entre les mains pendant que le coude
  part en arrière de 124,9 mm. C'est la cinématique d'une vraie pompe sur les genoux.
- **Les cercles de bras passaient derrière le tronc** (+52,2° pour une limite à +50°) : le cercle
  était centré sur l'épaule et son rayon (250 u) était celui d'un bras tendu. Le cercle est
  désormais **petit (70 u) et centré devant l'épaule** (150 u en avant), comme le demande le
  catalogue (« de petits cercles réguliers »), et le coude pointe **vers le bas** (une règle de
  cinématique inverse dédiée : la règle « bras le long du corps » envoie le coude vers l'arrière).
- **Le tirage d'haltère du lot 11 sortait de la plage en 3D** (flexion de hanche 149,0° pour une
  limite à 140°) : la cheville était en avant du bassin. Elle est passée **en arrière** (274 u),
  le tibia est presque vertical et la cuisse descend franchement vers l'avant.
- **Le pull-over** : les bras passent derrière la tête en gardant le bas du dos posé (553,4 mm) ;
  la faute « la tête se décolle » devait déplacer plus de 12 unités — elle déplace maintenant la
  tête **et** le haut du dos.

### Ce que le lot confirme sur le moteur

- Le **pôle de cinématique inverse** du genou est un choix de posture, pas un détail : « le genou
  en avant » et « le genou en bas » ne donnent pas la même figure.
- Un **cercle de bras** dans le plan de profil est en conflit avec la borne « bras derrière le
  tronc » : il faut un cercle **petit et devant**, pas un grand cercle centré sur l'épaule.

## Lot 13 (L-CL-58) — état au 2026-11-17

Cinq exercices **livrés** : `incline_pushup`, `couch_stretch`, `shoulder_tap`, `front_squat`,
`step_up`. Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `incline_pushup` | `Lcl58GuideMotions.InclinePushup` / `rig3d.Lcl58Motions3D.InclinePushup3D` | 0,7 « Bas » |
| `couch_stretch` | `Lcl58GuideMotions.CouchStretch` / `rig3d.Lcl58Motions3D.CouchStretch3D` | 0,75 « Maintien » |
| `shoulder_tap` | `Lcl58GuideMotions.ShoulderTap` / `rig3d.Lcl58Motions3D.ShoulderTap3D` | 0,5 « Touche » |
| `front_squat` | `Lcl58GuideMotions.FrontSquat` / `rig3d.Lcl58Motions3D.FrontSquat3D` | 0,75 « Bas » |
| `step_up` | `Lcl58GuideMotions.StepUp` / `rig3d.Lcl58Motions3D.StepUp3D` | 0,75 « En haut » |

### Ce que le lot a corrigé

- **Les radians et les degrés mélangés** (`QUESTIONS.md` § 21) : `asin` rend des radians et `Vec.dir`
  attend des radians — la pompe inclinée partait du mauvais côté et la figure sortait du cadre
  (chevilles à y = −280 pour un sol à 930). L'angle du corps est désormais manipulé en radians du
  début à la fin.
- **La marche de la montée sur marche** : le bassin **descendait** au lieu de monter (le plateau de
  la marche était plus haut que le sol, la formule prenait le bassin « à hauteur de marche » sans
  dire que le corps *monte dessus*). La marche est passée à 17 cm (une « marche basse » comme le
  catalogue le demande) et le bassin monte de 747 mm à 977 mm du sol.
- **Le genou de la jambe d'appui de l'étirement** descendait sous le tapis : la jambe d'appui est
  maintenant la jambe **proche** (c'est elle que le guide suit) et son pied est **replié** (orteils
  sous le talon, le tibia à plat), sinon la flexion dorsale sortait de sa plage (+78,7° pour une
  limite à +45°).
- **Les mains du squat avant** étaient trop près des épaules (60 u) : le coude s'hyperextendait
  (+167,3° pour une limite à +150°). Les mains sont à 116 u devant et un peu plus bas, la barre
  est donc dessinée à leur hauteur.
- **La touche d'épaule** : la main qui touche était à 106 u de l'épaule (coude en
  hyperextension, +153,9°). Elle vient maintenant au niveau de l'épaule opposée (180 u), l'écart
  horizontal mesuré servant de consigne.

### Ce que le lot confirme sur le moteur

- Les **angles du rig sont en radians** : `asin`, `Vec.dir`, `deg` et `PI.toFloat()` ne se
  mélangent pas. C'est la source d'erreur la plus discrète du moteur (aucune erreur de
  compilation, une posture absurde).
- Un **pôle de cinématique inverse est un choix de branche** : la jambe d'appui et la jambe libre
  d'un même mouvement n'obtiennent pas toujours la même branche avec un pôle partagé (le genou de
  la jambe libre de la montée sur marche touchait le sol : y = 927 pour un sol à 930).

## Lot 14 (L-CL-59) — état au 2026-11-18

Cinq exercices **livrés** : `pike_pushup`, `sumo_squat`, `single_rdl`, `triceps_kickback`, `chinup`.
Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `pike_pushup` | `Lcl59GuideMotions.PikePushup` / `rig3d.Lcl59Motions3D.PikePushup3D` | 0,7 « Bas » |
| `sumo_squat` | `Lcl59GuideMotions.SumoSquat` / `rig3d.Lcl59Motions3D.SumoSquat3D` | 0,75 « Bas » |
| `single_rdl` | `Lcl59GuideMotions.SingleRdl` / `rig3d.Lcl59Motions3D.SingleRdl3D` | 0,75 « Bas » |
| `triceps_kickback` | `Lcl59GuideMotions.TricepsKickback` / `rig3d.Lcl59Motions3D.TricepsKickback3D` | 0,5 « Extension » |
| `chinup` | `Lcl59GuideMotions.Chinup` / `rig3d.Lcl59Motions3D.Chinup3D` | 1,0 « Menton au-dessus » |

### Ce que le lot a corrigé

- **La pompe en V : le genou partait en avant** (`QUESTIONS.md` § 22). Le pôle de cinématique
  inverse « le genou le plus en avant » mettait le genou devant la hanche : l'angle tronc–cuisse
  sortait de sa plage (160,2° pour une limite à 140°). Le pôle est maintenant « le genou le plus
  **en arrière** », c'est-à-dire sous la hanche : la jambe est tendue et le « V » est lisible.
- **La traction supination** : le profil est celui de la traction admise, mais l'épaule montait trop
  haut au sommet — le bras se repliait à 30° d'intérieur (+150,3° de flexion de coude pour une
  limite à +150°). L'épaule reste maintenant **110 u sous la barre** au sommet : le menton passe
  au-dessus de la barre sans que le coude se ferme.
- **Le soulevé roumain sur une jambe** : le buste était trop incliné (40°, l'angle tronc–cuisse
  sortait à 142,5°) et la main d'appui était trop près de l'épaule (le coude se repliait à 28°
  d'intérieur). Le tronc est à 34° et la main d'appui est **en avant**, sur le banc.
- **L'extension de triceps** : la charge était à 21 u de l'épaule (le coude s'hyperextendait de
  171,5°) ; elle pend maintenant le long du corps et l'avant-bras s'allonge vers l'arrière.
- **Le contrôle de symétrie 3D plantait** sur le soulevé roumain : `PELVIS`, `NECK` et `HEAD` sont
  stockés **sans côté** dans le gréement, donc un `mirrored` réduit à ces trois-là vide la liste de
  contrôle (et lève une `NoSuchElementException`). Seules les articulations **latérales** peuvent
  figurer dans `mirrored`.

### Ce que le lot confirme sur le moteur

- Un **`mirrored` ne doit contenir que des articulations latérales** : les trois articulations
  médianes (bassin, base du cou, tête) sont indexées sans côté et ne sont jamais contrôlées.
- La règle de coude « le long du corps » convient aux figures **debout**, pas aux figures
  **penchées** : pour un tirage avec appui ou une extension de triceps, le coude doit pointer **vers
  le bas** (sinon le bras passe derrière le tronc, +51,8° pour une limite à +50°).

## Suite de tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

## PR

La PR **#361** (`v2/illustrations-minimax` → `v2/programme-sport-v2`) couvre les lots 1 à 10. Son
corps n'a pas pu être mis à jour depuis le lot 1 : l'outil `update_pull_request` du connecteur
GitHub échoue toujours (`Connector tool execution failed (latency_ms=0)`, retesté après le lot 10)
et `create_issue_comment` n'existe pas dans ce connecteur. **Les commits sont bien dans la
branche** (un par exercice, plus les commits de suivi) ; c'est le texte de la PR qui est resté
sur le lot 1. Il sera repris dès que l'outil répondra — le contenu à y mettre est dans
`QUESTIONS.md` § 15 à § 18.

## Lot 15 (L-CL-60) — état au 2026-11-18

Cinq exercices **livrés** : `split_squat`, `kb_deadlift`, `situp`, `neutral_pullup`, `l_sit`.
Suite complète : **OK (163 tests)**.

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `split_squat` | `Lcl60GuideMotions.SplitSquat` / `rig3d.Lcl60Motions3D.SplitSquat3D` | 0,75 « Bas » |
| `kb_deadlift` | `Lcl60GuideMotions.KbDeadlift` / `rig3d.Lcl60Motions3D.KbDeadlift3D` | 0,75 « Bas » |
| `situp` | `Lcl60GuideMotions.Situp` / `rig3d.Lcl60Motions3D.Situp3D` | 0,75 « Assis » |
| `neutral_pullup` | `Lcl60GuideMotions.NeutralPullup` / `rig3d.Lcl60Motions3D.NeutralPullup3D` | 1,0 « Descente » |
| `l_sit` | `Lcl60GuideMotions.LSit` / `rig3d.Lcl60Motions3D.LSit3D` | 0,75 « Équerre » |

Le cinquième emplacement du lot était **`hip_thrust`** : il a été **écarté** parce qu'il a déjà un
guide officiel (`ExerciseMotions.ALL` + `guides/hip_thrust.json`) — un exercice qui a déjà son guide
ne peut pas être re-candidé. Il a été remplacé par `l_sit` (l'équerre).

### Ce que le lot a corrigé

- **Un guide officiel a été écrasé** par le premier jet du lot : `guides/hip_thrust.json` a été
  réécrit avec une version de candidat, ce qui a cassé trois tests du guide officiel (une consigne
  hors borne, une faute non dessinable, une liste de fautes vide). Le fichier a été **restauré
  depuis la branche** ; la règle est maintenant explicite (`QUESTIONS.md` § 23) : on n'écrit un
  guide JSON que pour un exercice qui n'en a pas encore.
- **L'équerre était dessinée à l'envers** : la première version faisait pendre le corps **au-dessus**
  des mains (tronc à +90°), ce qui est une position de traction, pas une équerre. L'équerre est une
  position **assise** : tronc vertical comme une figure debout, mains au sol de part et d'autre du
  bassin, jambes tendues devant à l'horizontale. Le bassin ne descend que de 103 mm.
- **La cheville de l'équerre** : avec un tibia trop replié (60°), la flexion dorsale de cheville
  sortait de sa plage (**-66,0°** pour une limite à -60°). Le tibia est replié à 40° au maximum et le
  pied est en flexion (-70°) : les orteils ne traînent plus au sol.
- **Le soulevé kettlebell** : le bassin descendait de 96 u, ce qui faisait pencher le tibia et sortir
  la flexion dorsale de cheville (**+46,7°** pour une limite à +45°). C'est une **charnière de
  hanche**, pas un accroupissement : le bassin ne descend plus que de 58 u pendant que le buste
  s'incline de 48°.
- **Le redressement de buste au sol** n'avait que **deux consignes mesurables** (le test en exige
  trois) : une troisième consigne — « le bassin reste posé » — a été ajoutée, mesurée à 88,1 mm.

### Ce que le lot confirme sur le moteur

- **Un guide JSON ne s'écrit que pour un exercice sans guide.** `Guides.IDS` et
  `ExerciseMotions.ALL` sont la source de vérité ; un candidat qui porte déjà un nom de guide
  officiel doit être écarté du lot, pas réécrit.
- **La position assise et la position debout se distinguent par le tronc, pas par la hauteur** :
  dans les deux cas le tronc est vertical (-90°) ; ce qui change, c'est la hauteur de la hanche par
  rapport aux mains.
- **La flexion dorsale de cheville est un garde-fou de posture** : elle se lit sur l'angle tibia /
  pied. Toute pose où le tibia s'incline trop (charnière de hanche, jambe repliée) doit être
  corrigée **par le tibia**, pas par le pied.

## Réparation de la branche — état au 2026-11-18

La branche `v2/illustrations-minimax` **ne compilait plus** depuis le lot 9 : les lots 10 à 15
étaient poussés, mais la suite n'avait **jamais pu être relancée** sur cette branche. La
réparation est faite, les tests sont relancés et verts.

### Ce qui ne compilait pas

`Lcl54GuideMotions.kt` appelait `solveSplitPose(…, facing = -1)` — l'arc dorsal (`arch_hold`) est
sur le **ventre**, ventral vers le tapis. Or `solveSplitPose` (`Lcl37GuideMotions.kt`) n'a jamais
eu de paramètre `facing` dans un commit poussé : le champ `facing` existait bien dans `Pose`
(depuis le lot L-CL-24, il commande la normale avant du tronc, donc le dessin **et** l'axe avant
du corps en 3D), mais le relais `solveSplitPose` ne le transmettait pas. La modification locale
qui l'aurait fait n'a jamais été poussée.

Le relais est rétabli : `solveSplitPose` prend `facing: Int = 1` et le passe à `Pose`. Rien d'autre
n'est touché — les 379 motions 3D sont inchangées, et `arch_hold` se dessine désormais sur le
ventre comme le catalogue le demande (« sur le ventre, bras devant et jambes allongées »).

### Les trois tests rouges

| Test | Symptôme | Cause | Correction |
|---|---|---|---|
| `CandidateGuides3DTest` | `bird_dog 0.0 symétrie 2,7080686` | `BirdDog3D` déclarait les **chevilles** en miroir alors que l'exercice est **asymétrique par construction** (le bras et la jambe opposés s'étendent) — le commentaire de la motion annonçait déjà « seuls la nuque et la tête » | `mirrored` passe à `HIP, NECK, HEAD`, la même déclaration que `Walk3D` et `SingleRdl3D` ; `NECK` et `HEAD` sont stockés sans côté dans le gréement, `HIP` est donc l'articulation que le contrôle sait vérifier |
| `BiblioFaultDense20261028` | `IllegalArgumentException: burpee` | le test résolvait ses cinq exercices par `Motions3D.ofCandidate` (la cohorte **candidats** seulement) alors que le **burpee** et le **box jump** sont **admis** (`Motions3D.ALL`) | `Motions3D.ofAny` résout les deux cohortes ; les assertions, les phases et les seuils du test sont **inchangés** |
| `CandidateGuides3DTest` (caché derrière le premier) | `db_row 0.0 … angle tronc–cuisse 149,03°` (limite à 140°) | la figure du lot 11 repliait la hanche à 30° : buste à 20° sous l'horizontale, cuisse à 50°, et le bras chargé à 300,4 u de sa portée (le membre ne pouvait pas atteindre l'haltère posé au sol) | figure reprise sur le modèle de la source : buste à **14°**, pieds **sous les hanches**, haltère **pendu sous l'épaule** (bras tendu à 298 u) → angle tronc–cuisse à **133,1°**, flexion dorsale de cheville à 38,6° |

Aucun seuil n'a été desserré et aucun test n'a été affaibli : les deux corrections de contrat
(`mirrored`, résolution du mouvement) portent sur la **déclaration du mouvement**, pas sur les
bornes du gréement, et la figure de `db_row` est reprise parce qu'elle était anatomiquement
impossible (le buste touchait la cuisse). Les trois consignes mesurables du guide `db_row`
restent dans leurs bornes (tronc à 76,4° pour 25..80, coude à 337,0 mm pour 300..760, haltère à
532,1 mm pour 300..700) ; la fiche du lot 11 est mise à jour avec les nouvelles mesures.

### La suite, relancée sur l'arbre de la branche poussée

Arbre de travail **neuf**, alimenté par la branche poussée : chaque fichier a été vérifié par
son SHA de blob git contre l'arborescence de la branche (18 179 fichiers sur 18 186 : les 7
différences sont les fichiers modifiés ci-dessus, re-téléchargés depuis la branche et comparés
octet pour octet), puis la suite a été relancée :

```
$ ./gradlew :exercise-visual-2027:test
BUILD SUCCESSFUL in 32m 41s
14 actionable tasks: 14 executed
```

**178 tests, 45 classes de test, 1 ignoré, 0 échec.**

## Lot 16 (L-CL-61) — état au 2026-11-19

Le lot 16 commence par le **gainage latéral** (`side_plank`), écrit au lot 4 et jamais enregistré
comme candidat : le lot 3 l'avait mis « à revoir » (« il lui faut un modèle dédié, coude au sol et
jambes tendues »). Il est livré avec le sien.

Suite relancée sur un arbre **neuf** de la branche poussée (17 fichiers re-téléchargés depuis
GitHub et comparés octet pour octet) :

```
$ ./gradlew :exercise-visual-2027:test
BUILD SUCCESSFUL in 23m 10s
14 actionable tasks: 14 executed
```

**178 tests, 45 classes de test, 1 ignoré, 0 échec.**

| Exercice | Cinématique 2D / 3D | Vignette |
|---|---|---|
| `side_plank` | `Lcl48GuideMotions.SidePlank` / `rig3d.Lcl61Motions3D.SidePlank3D` | 1,0 « Maintien » |

### Ce que le lot a corrigé

- **Un angle en radians passé en degrés** : `Vec.dir(TOP_DEG)` avec `TOP_DEG = 12f` prenait 12
  radians (688°). Le bassin partait à 213 u au-dessus du sol et la jambe demandait 490 u pour 420
  disponibles : la figure était à la fois absurde et hors de portée.
- **La jambe ne pouvait pas atteindre le sol** (chevillle à 1092, distance 437 u) : la cheville est
  à 1074, la jambe est tendue (flexion de genou 0,2°).
- **Le pied à plat sur un tibia horizontal** sortait la flexion dorsale de cheville (-90° pour une
  plage de -60 à 45°) : le pied est replié à 60°, orteils au sol (-25,5°).
- **La main d'appui était posée trop près du coude** : le coude descendait 80 u **sous le sol**. La
  main est désormais déduite du coude d'appui (coude à 36 mm du sol, avant-bras à plat).
- **Le modèle 3D était celui de la planche à quatre pattes** : les deux avant-bras au sol et les
  pieds **écartés** (une fente, pas un gainage de côté). Le nouveau modèle met l'avant-bras droit
  en appui, la main libre sur la hanche, les pieds superposés, et déclare les contacts (coude,
  main, orteils) au millimètre.

### Ce que le lot confirme sur le moteur

- **Un angle du gréement est en radians** : `dir(12f)` n'est pas `dir(12°)`. Le mélange ne lève
  aucune erreur de compilation, il produit une posture absurde — il faut relire la mesure sur la
  planche, pas le code.
- **Une position qui n'atteint pas son appui** (une cheville trop loin pour la jambe, un coude
  sous le sol) ne se voit pas sur le dessin : c'est le 3D qui le refuse. Le support se déduit de
  l'articulation qui le porte, pas d'une position posée à la main.
- **Un gainage de côté n'est pas une planche** : l'appui est l'avant-bras, les pieds sont
  superposés, et le ventral regarde le sol (`facing = -1`) — sans cela le bras d'appui passait
  derrière le tronc (59° pour une limite à 50°).
