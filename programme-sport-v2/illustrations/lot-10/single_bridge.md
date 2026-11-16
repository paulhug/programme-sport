# single_bridge

**Guide animé — Pont fessier sur une jambe.** Statut : *fait* (lot L-CL-55).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/single_bridge.json`
- **Cinématique** : `Lcl55GuideMotions.SingleBridge` / `rig3d.Lcl55Motions3D.SingleBridge3D`
- **Planches** : `single_bridge-clair.png`, `single_bridge-sombre.png`, `single_bridge-vignette.png`

## Source

- **American Council on Exercise — *Glute Bridge: Single-Leg Progression*** — https://www.acefitness.org/resources/everyone/exercise-library/145/glute-bridge-single-leg-progression/ — « lift the left leg and place both hands on the back of the thigh to gently pull your left knee towards your chest », « press your right foot into the ground and lift upwards off the floor into hip extension », « **Avoid pushing your hips too high** as this generally increases the amount of hyperextension (arching) in your low back ».
- **American Council on Exercise — *Glute Bridge*** — https://www.acefitness.org/resources/everyone/exercise-library/49/glute-bridge/ — « Gradually progress this exercise by starting with both feet together and extending one leg while in the raised position », « Avoid arching your lower back as you press your hips upward ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Posé** | Sur le dos, un pied à plat, l'autre jambe fléchie en l'air. | bassin à **50 mm** du sol ; épaule à 46 mm ; cheville porteuse à **118,7 mm** (40..220) ; genou porteur à 46,9° |
| **0,45 — Montée** | On pousse dans le pied, le bassin monte. | tronc à 167,0° ; bassin à 199 mm du sol ; angle bassin–genou à **58,5°** (45..85) ; angle bassin–épaule à **74,7°** (20..85) |
| **0,75 — Haut** | Cuisse porteuse et tronc alignés, l'autre genou reste fléchi. | tronc à 160,0° ; bassin à 280 mm du sol ; bas du dos à **95,6 mm** (0..120) — il ne cambre pas ; cheville toujours à 118,7 mm |
| **1,00 — Descente** | Le bassin redescend doucement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | sur le dos, un pied à plat et l'autre jambe fléchie en l'air, le bassin monte en poussant dans le pied, les épaules restent au sol |
| Le mouvement progresse | 4 images : le bassin passe de 50 mm à 280 mm du sol, le tronc de 180,0° à 160,0°, la cheville porteuse ne bouge pas |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « cuisse porteuse et tronc alignés » → 58,5° et 74,7° de la verticale ; « le tronc reste dans l'axe » → 74,7° (20..85) ; « le bas du dos ne cambre pas » → 95,6 mm ; « le genou de la jambe libre reste fléchi » → cheville à 118,7 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bas du dos cambre au sommet, la charge passe dans les lombaires — déplacement maximal de **324,5** unités.
- `PIKED_HIPS` : la jambe libre se tend et prend une part de la charge, le bassin bascule — déplacement maximal de **80,0** unités.
- `TORSO_COLLAPSE` : le bassin tourne, le dos travaille en torsion — déplacement maximal de **44,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> single_bridge`
