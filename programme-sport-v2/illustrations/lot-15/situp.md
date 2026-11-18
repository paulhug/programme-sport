# situp

**Guide animé — Redressement du buste au sol.** Statut : *fait* (lot L-CL-60, candidat).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/situp.json`
- **Cinématique** : `Lcl60GuideMotions.Situp` / `rig3d.Lcl60Motions3D.Situp3D`
- **Planches** : `situp-clair.png`, `situp-sombre.png`, `situp-vignette.png`

## Source

- **American Council on Exercise — *Crunch*** — https://www.acefitness.org/resources/everyone/exercise-library/52/crunch/ — « Place your hands behind your head, squeezing your scapulae together … without arching your low back », « slowly curling your torso towards your thighs », « Your feet, tailbone and lower back should remain in contact with the mat at all times ».
- **American Council on Exercise — *Stability Ball Sit-ups & Crunches*** — https://www.acefitness.org/resources/everyone/exercise-library/68/stability-ball-sit-ups-crunches/ — la même logique de curl, sans le ballon dans notre variante.
- **Fidélité au catalogue** — `content/src/main/resources/base-fr.json` (`situp.technique`) — « Enroulez puis relevez le buste sans tirer sur la tête. Atteignez la position assise en gardant le contrôle. »

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Installation** | Sur le dos, genoux fléchis, pieds au sol, bras tendus vers l'avant. | épaule à **84 mm** du sol ; bassin à **88 mm** ; cheville à **119 mm** ; buste à **180°** (allongé) ; bras à 114,1° |
| **0,45 — Remontée** | Le buste s'enroule, les bras viennent vers les genoux. | épaule à **487 mm** ; buste à **233,1°** ; bras à 114,1° ; bassin toujours à **88 mm** |
| **0,75 — Assis** | Position assise atteinte, dos droit, tête hors du chemin. | épaule à **584 mm** ; buste à **262,0°** ; le bas du dos à **138,2 mm** du sol |
| **1,00 — Descente** | Redescente contrôlée, on ne se laisse pas tomber. | épaule à **84 mm** ; buste à **180°** ; bassin à **88 mm** |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le bassin reste posé (88,1 mm), c'est le buste qui s'enroule : l'épaule passe de 84 mm à 584 mm du sol |
| Le mouvement progresse | 4 images : le buste passe de 180° à 262,0° puis revient à 180° ; l'épaule monte de 500 mm |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le buste se décolle du sol » → 736,7 mm ; « le bas du dos ne se creuse pas » → 138,2 mm ; « le bassin reste posé » → 88,1 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HEAD_FORWARD_CHIN` : le menton part devant, la tête tire le buste — déplacement maximal de **34,0** unités.
- `KIPPING` : on se balance pour monter — déplacement maximal de **215,0** unités.
- `ROUNDED_BACK` : le bas du dos se creuse en fin de remontée — déplacement maximal de **44,2** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> situp`