# front_raise

**Guide animé — Élévation frontale.** Statut : *fait* (lot 5).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/front_raise.json`
- **Cinématique** : `Lcl50GuideMotions` / `rig3d.Lcl50Motions3D`
- **Planches** : `front_raise-clair.png`, `front_raise-sombre.png`, `front_raise-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la charge externe se travaille avec un segment stable, tempo 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **McCord PJ & McCord JR — *Journal of Strength and Conditioning Research*, 2014** — l'élévation frontale sollicite le deltoïde antérieur, avec une participation limitée du trapèze si les épaules restent basses.


## Matériel

Deux haltères ou une barre légère selon la prescription. Espace libre devant.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne du guide) |
|---|---|---|
| **0,00 — Départ** | Haltères devant les cuisses, bras le long du corps. | poignets dans l'axe de l'épaule à 39,9 mm (0..50) ; épaule à 1425 mm du sol (1300..1900) ; tronc à 0,44° (0..12°) |
| **0,50 — Montée** | Les bras montent devant le corps. | poignets à 1262 mm du sol (1100..1800) |
| **0,70 — Horizontale** | Bras à l'horizontale, épaules basses. | amplitude maximale, épaule inchangée (1425 mm : les épaules ne montent pas) |
| **1,00 — Descente** | Les bras redescendent le long du corps. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | les coudes restent tendus, la hauteur d'épaule ne change pas : le mouvement vient bien des bras |
| Le mouvement progresse | 4 images : les poignets montent de 1100 mm environ puis redescendent |
| Matériel | haltères dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « coudes tendus » → 39,9 mm d'écart à l'axe ; « épaules basses » → 1425 mm ; « buste droit » → 0,44° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : élan des jambes — déplacement maximal de **82,2** unités.
- `TORSO_COLLAPSE` : le buste se couche en arrière — déplacement maximal de **70,6** unités.
- `HEAD_LIFTED` : le menton monte à la place des bras — déplacement maximal de **19,4** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les trois fautes sont dessinables et distinctes de plus de 12 unités.

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> front_raise`
