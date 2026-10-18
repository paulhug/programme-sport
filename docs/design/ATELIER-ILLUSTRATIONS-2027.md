# Atelier d'illustration 2027 (L-CL-24)

L'atelier produit les illustrations d'exercice **par lots**, sans relâcher l'exigence de L-CL-22 et L-CL-23 :
- une figure n'est montrée que si une **revue visuelle contradictoire** l'a admise ;
- un contrôle chiffré ne vaut jamais admission ;
- le registre `illustration-review-2027.json` garde la provenance de chaque image.

Ce document est le mode d'emploi. Le bilan chiffré de chaque lot se trouve dans son checkpoint (`docs/evidence/claude-l-cl-24/`).

## 1. Diagnostic de la méthode L-CL-22 / L-CL-23

| Méthode | Ce qu'elle produit | Ses limites |
| --- | --- | --- |
| **Guide 2027** (`ExerciseMotions`, `Motions3D`, un fichier `guides/<id>.json`) | Étapes, erreurs dessinées au bon moment, 3D, explorateur. | Un solveur Kotlin écrit à la main par exercice, de 100 à 250 lignes. L-CL-23 : trois guides, quatre tours de relecture. Impossible à étendre aux 120 exercices sans image. |
| **Posture rédigée** (`poses2027/<id>.json`, angles articulaires) | Rapide à écrire et à relire ; 36 admises en L-CL-22. | Aucun matériel : sol, tapis ou mur seulement. Or 100 des 120 exercices sans image utilisent du matériel. Chaque angle est réglé à la main jusqu'à ce que les appuis touchent. Pas de contrôle d'équilibre, de collision avec le matériel ni de consigne. |
| **Outils de revue** (planches, fiches de relecture) | Les relectures de L-CL-22 et L-CL-23. | Restés hors du dépôt, réécrits à chaque lot. |

Deux défauts **communs** à tous les guides ont été trouvés en préparant l'atelier et corrigés **à la source**, puis
relus sur les cinq guides :
- **Membre lointain dessiné plié.** Sa racine (hanche, épaule) restait celle du membre proche et seule son extrémité
  était décalée pour la profondeur. Le genou et le coude lointains pliaient ainsi de 15 à 27° sur un membre tendu (revue
  0.47 : « genoux souples », « bras cassés »). Il est désormais décalé **en bloc** (`Pose.farShift`) et suit le côté
  gauche réel du gréement 3D.
- **Jeu des membres « tendus ».** Il passe de 0,5 à 0,05 unité (`Bones.STRAIGHT_SLACK`), soit une flexion résiduelle
  de 5,6° → 1,8° au genou et de 6,7° → 2,1° au coude.

## 2. La chaîne de production

1. **Dossier** : pour chaque exercice, les textes des étapes de la fiche (l'image de chaque étape doit les montrer), les
   consignes, les erreurs et le matériel.
2. **Rédaction** d'une spec en angles articulaires. Elle peut hériter d'une famille (`extends`), déclarer son matériel
   (`held`), ses supports (`supports`), ses appuis (`partie@support`), les angles laissés au résolveur (`free`) et les
   consignes vérifiables (`checks`).
3. **Aperçu** :
   ```
   tools/v2/atelier/apercu.sh [--build] <dossier> <sortie> [id…]
   python3 tools/v2/atelier/planche.py <sortie> <planche.png>
   ```
   Il produit les étapes, la vignette, le rapport des contrôles et `solved.json`. Pour un angle libre, la spec livrée
   est `solved.json`, en angles explicites : l'application ne résout rien, et l'image admise correspond à des angles
   écrits.
4. **Contrôles automatiques** : ils sont relancés sur **toutes** les postures (anciennes comprises) à chaque
   construction (`AuthoredChecks2027`, test `everyAuthoredSpecBuildsWithoutBlockingIssues`).
5. **Relecture de l'auteur**, image par image, contre les textes des étapes.
6. **Revue contradictoire** par lots : deux relecteurs indépendants par exercice (entraîneur, dessinateur anatomiste),
   puis un contradicteur sur chaque verdict favorable.
7. **Admission** : deux verdicts CORRECT ou MINOR au même tour, sur exactement les images livrées, et aucun
   contradicteur qui réfute (`tools/v2/illustration_register.py`). Pour un exercice retouché, seules ses images changées
   repassent, avec la preuve au pixel que le reste est identique.

### 2.1 Trois niveaux d'exigence (décision du propriétaire, 18 octobre 2026)

La justesse du mouvement ne se négocie à aucun niveau : une posture impossible, un mauvais placement ou une technique
fausse est refusé partout. Ce qui change d'un niveau à l'autre, c'est le degré de finition et le coût de la relecture.

| Niveau | Exercices | Ce que l'image doit montrer | Relecture et admission |
| --- | --- | --- | --- |
| **1. Machine guidée simple** | leg extension, leg curl, presses guidées, machines à poulie ou à levier courantes | machine reconnaissable, placement et réglage essentiel justes (axe du genou sur le pivot, dos au dossier, coussin au bon endroit), posture possible, amplitude compréhensible ; deux images suffisent quand la troisième répète le départ | un relecteur (entraîneur) qui juge la justesse seule, puis un contradicteur ; finition anatomique, micro-angles et défauts esthétiques hors de la grille |
| **2. Machine particulière, geste plus complexe** | GHD, chaise romaine, machines à trajectoire ou à réglage inhabituels | précision ajoutée là où la compréhension ou la sécurité l'exige, pas ailleurs | deux relecteurs, puis un contradicteur par verdict favorable |
| **3. Poids libres, poids du corps, gestes techniques** | barres, haltères, kettlebell, gymnastique, haltérophilie | précision anatomique, trajectoire, coordination, contrôle des erreurs | deux relecteurs, puis un contradicteur par verdict favorable |

Le niveau est choisi par exercice, d'après sa difficulté réelle et sa valeur pédagogique (une machine à trajectoire
inhabituelle peut passer au niveau 2). Les dessins de machines déjà relus restent admis ; leurs contrôles ne sont pas
refaits.

## 3. Référence des specs

**Repère** : profil, personnage tourné vers la droite ; angles en degrés ; 1 unité ≈ 1,92 mm.

**Angles** (`near`, `far` ; `far` absent : il suit `near`) :

| Angle | Convention | Limites |
| --- | --- | --- |
| `hip` | + cuisse vers l'avant | −35 à 145 |
| `knee` | + talon vers la fesse | 0 à 160 |
| `ankle` | + pointe vers le tibia | −70 à 40 |
| `shoulder` | 0 bras le long du corps, 90 devant, 180 au-dessus de la tête | −70 à 185 |
| `elbow` | + main vers l'épaule | 0 à 155 |
| `wrist` | + paume vers l'avant-bras | −80 à 80 |

- `trunk` : 0 debout, + vers l'avant, −90 dos au sol.
- `neck` : + menton vers la poitrine.

Hors des limites, une spec est **refusée**, jamais corrigée en silence.

**Écart hors du plan** (`upperArmOut`, `forearmOut`, `thighOut`, `shankOut`, de 0 à 80°) : un segment qui sort du plan
du profil paraît plus court (cos de l'écart). C'est le cas d'un bras écarté pour une prise large sur le dos, des
coudes ouverts d'un développé ou d'une cuisse ouverte. L'os ne s'allonge jamais ; la revue vérifie que l'écart déclaré
est celui du geste. `supinated` (dans l'image) retourne le poing pour une prise en supination.

**Appuis** (`contacts`) : `near_foot` (pied à plat), `near_toes`, `near_heel`, `near_knee`, `near_hand`,
`near_forearm`, `seat`, `back`, `upper_back`, `lower_back`, `chest`, `head`, `wall_hands`, `hands` (la prise).
Chaque appui existe aussi côté `far_`.
- Sur un support : `partie@support`, par exemple `near_foot@box`, `upper_back@bench`, `hands@pullbar`.
- Un objet posé au sol : `barbell@floor`, ou `onFloor` dans `held`.

**Matériel tenu** (`held`) :

| `kind` | Placement (`at`) |
| --- | --- |
| `barbell` (disques de 45 cm), `ez_bar` | `hands`, `back` (≈ 6 cm sous C7), `front_rack`, `hips` (pli de hanche), `chest`, `elbows` (Zercher, au creux des coudes) |
| `dumbbell` | un haltère par main ; `grip` : `pronated` ou `supinated` (vu en bout), `neutral` (vu de côté) |
| `kettlebell` | la boule prolonge l'axe de la main ; `pendulum` : elle pend à la verticale dans les images immobiles |
| `medball` | contre la poitrine |

`atByFrame` (`{"1": "hands"}`) change la place d'un objet d'une image à l'autre (barre des épaules aux mains). Un
objet posé au sol (`onFloor`) ne compte pas dans le centre de masse. `pad` dessine le manchon de mousse d'une barre posée
sur les hanches (hip thrust) et entre dans son rayon de collision.

**Prise en loupe** (`grip` : `pronated` ou `supinated`) : de profil, le poing ne mesure que ≈ 14 px et ne dit pas la
prise. Quand la prise fait l'exercice (curl en pronation, tractions en supination), la spec la déclare : une loupe agrandit
la main proche autour de la barre, dans la même orientation que la figure, reliée à la main par un trait. En pronation,
on voit la main côté auriculaire (dos de la main, jointure) ; en supination, côté pouce (le pouce referme la prise).
`supinated` s'applique alors à toutes les images.

**Objet devant le bras** (`inFront`, liste d'images) : une kettlebell au rack ou au-dessus de la tête repose sur la face
externe de l'avant-bras ; elle est alors dessinée devant le bras proche, en légère transparence (sinon derrière le corps). La loupe se place dans le vide le plus proche de la main ; elle n'est
pas dessinée en vignette. Sans `grip`, rien ne change.

**Supports** (`supports`) :
- `bench` : 43 cm ; `across` = vu en travers.
- `incline_bench` : `angle` du dossier.
- `box` : `height`.
- `pullbar` : barre fixe murale, comme le guide des tractions.
- `rings` :
  - suspendu, sangles verticales ;
  - pieds au sol (tirage), l'anneau suit la main et la sangle pivote autour de son ancrage : sa longueur ne doit pas
    changer d'une image à l'autre (contrôle `STRAP`).
- `dip_bars`, `low_bar`.
- `height` : hauteur d'une barre au-dessus du sol (barres parallèles, barre fixe), ou de l'ancrage des anneaux.
- `fit` (banc, caisse) : assise de machine réglée à la personne, plateau court sous l'appui de la première image ; les
  images suivantes sont placées par l'assise, les pieds doivent toucher le sol.
- **Kit machines** ([MachineKit2027]) :
  - `pad` : coussin fixe contre un segment (`at` : near_thigh, near_shank, near_upper_arm, trunk… ; `t` de 0 à 1 ;
    `side` : above, below, front, back ; `angle` du montant), placé par la première image ; appui `partie@<id>` : le
    segment le touche sans s'y enfoncer ;
  - `roller` : rouleau au bout d'un levier qui tourne autour d'un pivot (`pivot` : near_knee) ; il suit le segment,
    l'articulation reste sur l'axe (contrôle `PIVOT`) ; `"follow": true` garde son côté par rapport au segment
    (perpendiculaire au tibia, du côté choisi à la première image) : il reste sur le bas du tibia quand la jambe tourne
    (leg extension, leg curl) ;
  - `pulley` : poulie (`height`, `offset` par rapport au point d'attache de la première image, `to` : hands,
    near_ankle), colonne et pile de charges, câble tendu ; poignées tenues `cable_bar`, `rope`, `ankle_strap`.
  - `rail` : glissière d'une machine guidée, dessinée simplement (niveau 1) : `to` = le point guidé (`near_sole` plante
    du pied proche, `shoulder`, `hands`), `angle` au-dessus de l'horizontale vers l'avant de la figure (90 : verticale),
    `offset` horizontal ; plateau des pieds (presse à cuisses), dossier et coussin d'épaules (hack squat), poignée
    (développés à la machine) ; avec une barre tenue, la barre est le chariot (Smith). Contrôle `RAIL` : le point guidé
    reste sur la droite de la glissière à chaque image ;
  - `id` nomme une pièce quand il y en a plusieurs du même genre.

Un support est placé par la première image qui l'utilise : `anchor` = `center` (centré sous l'appui) ou `beyond` (part
de l'appui, à l'opposé des hanches), plus un `offset` éventuel. Une barre de suspension est placée par l'image debout
mains à la barre ; à défaut, les pieds restent à ≈ 12 cm du sol au plus bas.

**Images** :
- `dx` : déplacement de la hanche.
- `anchor` : appui qui ne glisse pas depuis l'image précédente ; `none` pour un pas ou un saut. Par défaut, le premier
  appui commun aux deux images, sauf le dos, le siège et la poitrine, qui roulent sur leur appui (hip thrust).
- `dynamic` : image en mouvement, sans exigence d'équilibre statique.
- `sequence` : l'image montrée à chaque étape.
- `thumb` (dans la spec) : l'étape montrée en vignette, quand la deuxième (par défaut) ne distingue pas l'exercice.
- `ghost: "flat"` (dans la spec) : fantôme du départ en aplat d'une seule teinte opaque. Translucide (par défaut), ses
  calques superposés s'additionnent sur les jambes (≈ 0,8 d'opacité) ; à employer dès que le corps se déplace et que
  les jambes du fantôme croisent celles de l'image (dips, tractions).
- `ghosts` (dans la spec) : l'image en fantôme à chaque étape (alignée sur `sequence`, `null` : le départ). Une étape
  qui dit deux temps (« incliner le buste puis se relever ») montre l'arrivée avec le premier temps en fantôme ; un
  retour peut montrer d'où il revient. Absent, rien ne change.
- `stance` (dans la spec) : loupe d'appui, le sol vu de dessus (`StanceInset2027`) : `{feet, toesOut, hands}` en cm et
  degrés (écart des pieds, ouverture des pointes, écart des mains sur la barre). Avant de la figure du côté où elle
  regarde, côté proche en bas, côté lointain plus sombre ; barre du départ et mains dessus ; même place à chaque étape,
  vignette comprise. Mains plus serrées que les pieds : `armsInside` sur chaque image (la jambe proche passe devant le
  bras proche). Pour les appuis qui font l'exercice et que le profil cache (soulevé sumo) ; pieds immobiles seulement.

**Angles libres** (`free`, par exemple `"near.knee:-20..10"`) : l'outil les ajuste dans les limites humaines.
- Coût : 100 par écart bloquant, plus l'excès au carré, plus 0,02 × l'écart à la valeur rédigée au carré. Il corrige
  ce qu'il faut, au plus près de ce qui est écrit.
- Méthode : départs multiples, puis descente par pas de 8° à 0,5°, sur un angle ou deux à la fois.

**Consignes vérifiables** (`checks`) :
- Chaque contrôle cite la consigne qu'il vérifie (`cueFr`).
- Genres :
  - `angle` (angle rédigé) ;
  - `vertical` (écart d'un segment à la verticale) ;
  - `over` (aplomb horizontal de deux points) ;
  - `above` (hauteur d'un point sur un autre) ;
  - `gap` (distance entre deux points) ;
  - `contact` (écart entre la surface d'un objet tenu et le contour d'une partie du corps : `tronc`, `cou`, `tête`,
    `cuisse proche`… ou `corps`, la plus proche ; négatif s'il s'y enfonce). Une barre « sur les épaules » se vérifie
    ainsi, pas par sa distance à l'articulation de l'épaule.
- Points nommés : `hip`, `shoulder`, `neck_base`, `head`, `chin`, `head_top`, `chest`, `com`, `midfoot`, `near_toe`,
  `near_heel`, `near_knee`, `near_ankle`, `near_elbow`, `near_wrist`, `near_hand`, `floor`, un objet tenu, un support.
- `signed` (pour `over`) : écart signé, positif quand le sujet est devant la référence.
- Le rapport donne la valeur de chaque contrôle, réussi ou non.
- La revue vérifie que le contrôle dit bien la consigne qu'il cite.

**Familles** (`extends`) : la spec enfant reprend la parente (`family/<nom>` pour `poses2027/families/<nom>.json`, ou
l'id d'une autre posture) et n'écrit que ses différences. Les objets sont fusionnés, les listes remplacées, et
`frames` peut être un objet `{ "indice": correctif }`.

## 4. Contrôles automatiques

| Contrôle | Ce qu'il refuse |
| --- | --- |
| Limites articulaires | un angle hors des limites humaines |
| Appuis | un appui déclaré qui flotte (> 2 cm), une prise hors de sa barre (> 4 cm), un appui hors de son support |
| Pénétrations | le corps sous le sol ; le tronc ou la tête dans un banc (ou dessous), une caisse ou un dossier (et les jambes dans une caisse ou un banc en travers) ; la tête ou le tronc dans une barre fixe ou une barre basse (les barres parallèles et les anneaux sont de côté) |
| Glissement | un pied posé à plat qui glisse depuis l'image précédente, même s'il n'ancre pas l'image ; mains à une barre fixe, tout appui au sol (orteils, genoux et dos roulent sur leur appui ailleurs) |
| Objets tenus | les deux mains pas sur la même barre ; une barre portée par le corps sans les mains ; une barre ou un médecine-ball qui traverse le tronc, la tête, les cuisses ou les jambes ; disque, haltère ou kettlebell sous le sol ; objet « au sol » qui ne le touche pas |
| Équilibre (image immobile) | le centre de masse, charge comprise (masses de Winter, charges nominales), tombe à plus de ≈ 6 cm hors de l'appui ; suspendu, il est à plus de ≈ 6 cm de l'aplomb de la prise ; mains à une barre et pieds au sol, il n'est pas entre les deux appuis. Exception : allongé sur le tronc seul, on ne tombe pas, et le tronc rigide ne s'enroule pas. |
| Consignes déclarées | la valeur sort de ses bornes |
| Spec | un matériel, un support, un appui ou un contrôle inconnu ; un appui sur un support non déclaré |

## 5. Ce que l'atelier ne fait pas

- **Une seule vue, le profil.** Un geste qui se joue hors du plan du profil n'est pas dessiné de profil : élévation
  latérale, fente latérale, gainage latéral, rotations. Il reste sans image tant qu'une vue utile n'existe pas, et
  l'inventaire le dit.
- **Pas de validation biomécanique.** Les contrôles ne valident pas la biomécanique et une posture qui passe tous les
  contrôles peut être fausse : la revue décide.
- **Tronc rigide** : il ne s'enroule pas (un crunch se lit, un enroulement vertébral fin non).
