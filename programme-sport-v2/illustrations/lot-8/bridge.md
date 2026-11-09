# bridge

**Guide animé — Pont fessier.** Statut : *fait* (lot L-CL-53).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/bridge.json`
- **Cinématique** : `Lcl53GuideMotions` / `rig3d.Lcl53Motions3D`
- **Planches** : `bridge-clair.png`, `bridge-sombre.png`, `bridge-vignette.png`

## Source

- **American Council on Exercise — *Glute Bridge*, bibliothèque d'exercices (acefitness.org)** — « press your hips upwards off the floor into extension by contracting your glutes », « avoid pushing your hips too high as this generally increases the amount of hyperextension in your low back ».
- **National Academy of Sports Medicine — *NASM Essentials of Corrective Exercise* (glute bridge)** — « Drive up through the heels… until the body forms a straight line from the knees to the shoulders » ; la poussée se fait par les talons, pas par le bas du dos.

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Allongé, genoux fléchis, pieds au sol près des fesses. | talon à 237,4 mm du sol (180..300) — la main est posée à plat sur le mat |
| **0,75 — Haut** | Le bassin est levé, les épaules restent au sol. | bassin à 375,3 mm du sol (150..420) ; cuisse à 80,5° de la verticale (60..130) |
| **1,00 — Descente** | Le bassin redescend lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | les épaules et la tête restent au sol, la poussée part des fesses |
| Le mouvement progresse | 3 images : le bassin monte puis redescend |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bassin levé » → 375,3 mm ; « cuisses alignées » → 80,5° ; « tronc » → 55,6° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : le dos se soulève : le mouvement devient une extension de colonne — déplacement maximal de **147.7** unités.
- `HEELS_UP` : les talons se lèvent : la poussée part du bas de la jambe — déplacement maximal de **180.9** unités.
- `ROUNDED_BACK` : le tronc s'arrondit au sommet — déplacement maximal de **340.5** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> bridge`
