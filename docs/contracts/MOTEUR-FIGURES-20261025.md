# Contrat moteur de figures — vues 3D, matériel de face, assise multi-appuis (25 octobre 2026)

Branche : `claude/moteur-figures-20261025`, issue de `claude/ux-refonte-20261025` @ `125d807c`.

Pour : **Grokbot**, qui écrit les postures ; **Codex**, qui intègre la branche dans Android. Code fournit le moteur
uniquement : aucune posture n'est livrée dans `poses2027/`.

Ce contrat prolonge celui du lot B (`CODE-RELAY-20261025.md`) ; ce qu'il disait reste valable. Les postures L-CL-36
ne sont pas modifiées.

## 1. Garanties de compatibilité

- **Tous les nouveaux champs sont optionnels.** Une posture qui ne les écrit pas donne exactement le même rendu
  qu'avant.
- **Postures historiques :** le verrou `AuthoredPixelLock2027Test` les vérifie octet pour octet. Il couvre 1 486
  images : 174 postures, chaque étape et chaque vignette, en thème clair et en thème sombre.
- **Les 9 postures L-CL-36 de Grokbot**, prises sur `grokbot/croquis-20261025` @ `6057f723` : leurs 72 images (clair
  et sombre) ont été recalculées avec ce moteur. Elles sont identiques octet pour octet à celles du moteur
  `125d807c`. Le contrôle est `AuthoredCompatProbe2027Test`, lancé avec `AUTHORED_COMPAT_DIR`.
- **Vue de face, dos ou flanc sans les champs nouveaux :** placement, côtés, profondeurs et muscles sont calculés comme
  avant.

## 2. Nouveaux champs

### Corps (`FrameSpec`, vues `front`, `back`, `flank`, `top`)

| Champ | Sens | Bornes |
| --- | --- | --- |
| `yaw` | Rotation du corps entier autour de la verticale. Positif : le sujet tourne vers sa gauche. 30 à 45 donne un trois quarts, 90 présente le flanc gauche, 180 le dos. Le tronc s'affine selon l'angle, et les muscles de dos apparaissent au-delà de 90°. | libre |
| `trunkTwist` | Rotation du thorax sur le bassin, autour de l'axe du tronc. Positif vers la gauche du sujet. Bras et épaules suivent le thorax, les jambes suivent le bassin (bûcheron, livre ouvert). | −50..50 |
| `view` | Vue de **cette image** si elle diffère de celle de la planche : `front`, `back`, `flank` ou `top`. Le corps 3D est le même, seule la caméra change. Le fantôme est reprojeté dans la vue de l'étape montrée : aucun membre ne s'allonge et aucune interpolation n'a lieu entre deux vues. Le profil ne se mélange pas aux autres vues (refusé). | — |

Vue de planche `"top"` (dessus) :
- La caméra est au plafond. La tête d'un sujet couché sur le dos est en haut de l'image, sa gauche à droite.
- Les appuis se calculent sur la verticale du monde, comme de face.
- Le tapis est le fond de l'image.

### Membres (`LimbSpec`)

| Champ | Sens | Bornes |
| --- | --- | --- |
| `forearmTwist` | Rotation de l'avant-bras sur son axe, depuis la prise neutre. Positif pour la pronation. Oriente le manche d'un haltère. Ne déplace aucun os. | −90..90 |
| `shoulderHorizontal`, `hipHorizontal` | Rotation du bras ou de la cuisse **autour de l'axe du tronc**, appliquée avant abduction et flexion (abduction horizontale). Positif vers l'extérieur et l'arrière, négatif vers l'avant et l'intérieur. Usages : pec deck (bras en chandelier qui se referment), écartés, machines à abducteurs et adducteurs (cuisse fléchie qui s'ouvre), livre ouvert (bras du dessus qui passe de l'autre côté). Le coude et le genou gardent leur pli, l'avant-bras et le tibia leur direction. | −135..135 et −60..60 |

`shoulderAbduction`, `hipAbduction`, `shoulderRotation` et `hipRotation` sont inchangés.

### Angles libres en vue de face

`"free"` fonctionne désormais en vue de face, avec les mêmes règles qu'en profil : valeur rédigée ± 20° par défaut,
ou bornes relatives `nom:-a..b`. Il accepte en plus :
- `trunkSide`, `yaw`, `trunkTwist` ;
- `near.` ou `far.` suivi de `shoulderAbduction`, `hipAbduction`, `shoulderRotation`, `hipRotation` ou
  `forearmTwist`.

L'outil ajuste ces angles pour que **tous** les appuis déclarés touchent, sans que rien ne s'enfonce. Il reste dans les
limites humaines, et la revue juge.

À savoir : `hipAbduction` fait tourner la cuisse dans le plan frontal du bassin. Sur une cuisse **déjà fléchie à 90°**,
elle ne déplace donc presque plus le genou. Pour ouvrir ou fermer des genoux assis, utiliser `hipHorizontal`.

### Placement 3D

En vue `top`, ou dès qu'une image déclare sa propre `view`, les appuis se posent **en 3D** : épaisseur du tronc, des
membres, de la tête et des pieds comprise. Un corps couché dans l'axe de la caméra de face (dos au sol vu par les pieds)
est donc correctement posé.

Sinon, en `front`, `back` ou `flank`, les appuis se posent comme avant sur le contour dessiné. C'est exact pour un corps
dans le plan de l'image (debout, assis face caméra, gainage latéral). Un corps allongé vers ou loin de la caméra doit
être écrit en `top`, ou avec des vues par image.

La face du tronc montrée suit le corps : ventre, dos, ou flanc (obliques, grand dorsal) quand la caméra le voit de côté.

### Appuis sur un support

`partie@support` est accepté en vue de face, par exemple `seat@bench`, `seat@seat` ou `back@bench`.
- La partie doit toucher le **dessus** du support : `height`, ou par défaut 225 pour un banc et 240 pour une assise.
- La figure se pose pour qu'aucun appui ne descende sous sa cible. Un appui qui flotte ou qui s'enfonce dans son
  support est bloquant.

### Matériel de face (`held`, `supports`)

| Déclaration | Effet | Contrôle bloquant |
| --- | --- | --- |
| `held: dumbbell` (`at` : `hands`, `near_hand` ou `far_hand` ; `grip` : `pronated`, `supinated` ou `neutral`) | Haltère hexagonal dans la prise. Son manche est en travers en pronation et en supination, vers l'avant en prise neutre, puis tourné par `forearmTwist`. La projection est exacte : vu en bout, vu de côté ou entre les deux. | Main à plat (`flatHands`) |
| `held: kettlebell`, `medball` | Kettlebell pendante sous la prise ; ballon entre les mains. | Main à plat |
| `held: handle`, `rope`, `cable_bar` | Poignée au bout du câble d'une poulie. | Poignée sans poulie |
| `supports: pulley` (`height` au-dessus du sol, `offset` vers la gauche du sujet, `depth` vers l'avant, `to` : `hands`, `near_hand`, `far_hand`, `near_ankle` ou `far_ankle`, `id`) | Colonne, pile de charges, roue fixe ; câble droit de la roue à la prise de chaque image. | Câble qui traverse le tronc |
| `supports: bench` (`height`, `across`) | Banc plat. Couché, il est sous le dos et suit l'axe du corps ; assis, le corps est sur son avant. Il porte `seat@`, `back@`, `near_foot@`… | Appui qui flotte ou s'enfonce |
| `supports: seat` (`height`) | Assise de machine : coussin, fût, platine. | Idem |
| `supports: backrest` (`angle` depuis l'horizontale, 85 par défaut ; `side: "chest"` pour un coussin de poitrine, comme au pec deck inversé) | Dossier derrière le dos de la première image, ou coussin contre la poitrine. | Dos (ou poitrine) qui traverse le coussin |
| `supports: lever` (`at` : segment `near_` ou `far_` suivi de `thigh`, `shank`, `upper_arm` ou `forearm` ; `t` ; `side` : `outside`, `inside`, `front` ou `back` ; `pivot` : articulation `near_` ou `far_` suivie de `hip`, `knee`, `shoulder` ou `elbow`, prise à la 1re image ; `radius` ; `id`) | Bras de machine sur un **axe vertical fixe** placé à cette articulation ; le coussin est posé sur le membre, du côté dit. Pec deck : coussins sur les avant-bras, axes au-dessus des épaules. Abducteurs et adducteurs : coussins à l'extérieur ou à l'intérieur des genoux, axes aux hanches. | Rayon qui change de plus de 15 % (le membre ne suit pas l'arc de la machine) ; coussin sur l'axe |

`offset` et `depth` sont mesurés depuis le bassin de la première image. Les supports se dessinent derrière ou devant le
corps selon leur profondeur, et le cadre les contient.

Restent refusés en vue de face (DECLARATION, jamais devinés) : la barre olympique, la barre EZ, les accessoires
dessinés (`props`), le mur, les loupes de prise et d'appui, et les contrôles `checks` du profil.

### Détection du mouvement

`AuthoredPose2027.change()` compte aussi les champs suivants. Un geste vu de face n'a donc plus besoin d'un écart de
coude artificiel.
- Par membre : `shoulderAbduction`, `hipAbduction`, `shoulderRotation`, `hipRotation`, `forearmTwist`.
- Pour le tronc : `trunkSide`, `trunkTwist`, `yaw`, en plus de `lumbar` et `thoracic`.

## 3. Exemples par exercice

Ce sont les scénarios de validation du moteur, rendus en clair et en sombre par `FrontEquipment2027Test`. Ce ne sont
pas des postures admises : à Grokbot de les écrire, de les relire et de les admettre.

Les JSON complets sont dans `exercise-visual-2027/src/test/kotlin/com/programmesport/visual/FrontEquipment2027Test.kt`.
Les rendus sont dans `docs/evidence/code/moteur-figures-20261025/`.

| Exercice | Vue | Clés du scénario |
| --- | --- | --- |
| `hip90` | `front`, `yaw` 25 (trois quarts) | Assis au sol : `seat`, deux pieds et deux mains à plat, tronc incliné en arrière (`trunk` −28), hanches et genoux à 100–110°. Les genoux basculent par `hipHorizontal` ±25–30 et `hipRotation` ±35, angles libres sur tronc, hanches et genoux. |
| `arnold_press` | `front` | Haltères `grip: neutral`, `forearmTwist` −90 → 90 → 90, banc `height` 200, dossier 88°, `seat@bench` et deux pieds, angles libres hanche et genou. Départ coudes devant ; milieu en chandelier (`shoulderAbduction` 90, `shoulderRotation` 90, coude 90) ; fin bras tendus au-dessus de la tête. |
| `cable_fly` | `front` | Deux poulies hautes (`height` 1060, `offset` ±430, `depth` −60), `to` `near_hand` et `far_hand`, poignées. Bras de `shoulderHorizontal` −15 à −80. |
| `cable_lateral` | `front` | Poulie basse du côté opposé (`height` 80, `offset` −260, `depth` 60), câble devant le corps vers la main proche, `shoulderAbduction` −10 → 88. |
| `pec_deck` | `front` | Assise, dossier, deux `lever` sur les avant-bras (`side: inside`, axes `near_shoulder` et `far_shoulder`) ; chandelier, `shoulderHorizontal` 10 → −70. |
| `reverse_pec_deck` | `back` | Coussin de poitrine (`backrest`, `side: chest`), leviers au bout des avant-bras ; bras tendus, `shoulderHorizontal` −80 → 10. |
| `hip_abduction` / `hip_adduction` | `front` | Assise, dossier, `lever` sur les cuisses (`t` 0,88, `side` `outside` ou `inside`, axes `near_hip` et `far_hip`) ; `hipHorizontal` 0 → 35 (abducteurs), 38 → 2 (adducteurs). |
| `db_fly` | `top` | Dos au sol sur le banc (`trunk` −90, `back@bench`), pieds au sol, haltères ; `shoulderAbduction` 90, `shoulderHorizontal` −88 → −5. |
| `pallof` | `front`, `yaw` −30 | Poulie latérale à hauteur de poitrine (`height` 620, `offset` 520), `to: hands` ; poussée de `shoulder` 35 avec coude 110, jusqu'à `shoulder` 88 avec coude 5. |
| `woodchop` | `front` | Poulie haute latérale ; `trunkTwist` +35 → −38, `trunkSide`, flexion des genoux, diagonale du haut gauche vers le bas droit. |
| `thoracic` | `top` | Sur le flanc gauche (`trunk` −90, `trunkSide` 90), hanches et genoux à 90°, cuisse du dessous `hipHorizontal` libre pour que le genou touche ; `trunkTwist` −40 et bras du dessus `shoulderHorizontal` 110 (il passe de l'autre côté). |
| `turkish_getup` | vues par étape | Image 0 en `top` (couché, haltère tendu au plafond), puis `front` avec `yaw` 20 : assis sur l'avant-bras, à genou, debout. Les fantômes sont reprojetés. |

Contre-exemples refusés par le moteur, couverts par des tests :
- assise mal fléchie (CONTACT_GAP ou PENETRATION) ;
- haltère dans une main à plat (GRIP) ;
- dos qui traverse le dossier (PENETRATION) ;
- banc trop haut pour des pieds au sol (CONTACT_GAP) ;
- câble qui traverse le tronc (CABLE) ;
- coussin qui sort de l'arc de la machine (MACHINE) ;
- vue par image dans une planche de profil (DECLARATION).

## 4. Ce qui est désormais réalisable, et ce qui reste limité

**Les 13 exercices bloqués** ont chacun un scénario moteur qui se construit sans écart bloquant et se dessine en clair et
en sombre (section 3) :
- `hip90`, `arnold_press`, `cable_fly`, `cable_lateral` ;
- `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction` ;
- `db_fly`, `pallof`, `woodchop`, `thoracic`, `turkish_getup`.

Grokbot peut donc les rédiger. Il reste à les écrire, à les relire visuellement et à les admettre (chaîne
d'admission, verrou de rendu).

**Limitations résiduelles**, connues et dites :
1. **Kettlebell :** toujours pendante sous la prise. Tenue au-dessus de la tête, sur le dos de l'avant-bras (lever turc
   classique), elle n'est pas modélisée. Le scénario `turkish_getup` utilise un haltère.
2. **Vues de face, de dos et de flanc :** les appuis s'y posent sur le contour dessiné. Un corps allongé dans l'axe de la
   caméra doit passer en `top` ou en vues par image (placement 3D).
3. **Formes :** un segment dirigé vers la caméra garde sa largeur et se raccourcit, sans embout. Les muscles du tronc vus
   de flanc sont un jeu simplifié (obliques, grand dorsal, dentelé, moyen fessier).
4. **Lecture de dessus :** un corps sur le flanc vu de dessus, hanches et genoux à 90°, a la silhouette d'une personne
   assise vue de face. La pose est juste en 3D, mais la relecture doit juger si la lecture l'est.
5. **Contrôles absents en vue de face :** l'équilibre statique n'est pas vérifié. Appuis, enfoncement, prise, câble,
   levier et dossier le sont.
6. **Matériel de face :** les leviers de machine tournent sur un **axe vertical** seulement (pec deck, abducteurs,
   adducteurs). Les machines à axe horizontal restent au profil. Barre olympique, barre EZ, accessoires dessinés, mur et
   loupes sont refusés.
7. **Contrôle du câble :** il est approché par la distance à l'axe du tronc (52 unités). Il ne contrôle ni les bras ni
   les jambes.
8. **Tête et cou :** pas d'inclinaison latérale du cou. La tête d'un corps sur le flanc ne repose pas au sol ; ne pas
   déclarer `head` dans ce cas.
9. **Postures L-CL-36 :** elles ne sont ni modifiées ni admises ici. Leur branchement (`CHAINED_ADMISSIONS` lcl36,
   verrou lcl36) reste à Codex.

## 5. Commandes

```bash
./gradlew :exercise-visual-2027:test
AUTHORED_COMPAT_DIR=<specs> ./gradlew :exercise-visual-2027:test --rerun --tests '*AuthoredCompatProbe2027Test*'
```
