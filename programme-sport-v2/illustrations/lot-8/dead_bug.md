# dead_bug

**Guide animé — Insecte mort alterné.** Statut : *fait* (lot L-CL-53).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/dead_bug.json`
- **Cinématique** : `Lcl53GuideMotions` / `rig3d.Lcl53Motions3D`
- **Planches** : `dead_bug-clair.png`, `dead_bug-sombre.png`, `dead_bug-vignette.png`

## Source

- **American Council on Exercise — *Dead Bug*, bibliothèque d'exercices (acefitness.org)** — allongé sur le dos, bras vers le plafond, un bras et la jambe opposés s'éloignent, le bas du dos reste plaqué au sol.
- **National Academy of Sports Medicine — *NASM Essentials of Corrective Exercise*** — le bassin reste stable pendant l'extension des membres ; le gainage abdominal est maintenu.

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Sur le dos, hanches et genoux fléchis, bras vers le plafond. | bassin à 88,1 mm du sol (0..90) |
| **0,50 — Extension** | Le bras et la jambe opposés s'allongent. | poignet à 658,7 mm du sol (560..760) |
| **0,75 — Étendu** | Les membres sont tendus, le bas du dos reste au sol. | genou à 427,4 mm du sol (250..560) |
| **1,00 — Retour** | Les membres reviennent lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le bas du dos reste plaqué au sol pendant tout le mouvement |
| Le mouvement progresse | 4 images : le bras monte, la jambe descend, puis retour |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bas du dos au sol » → 88,1 mm ; « bras vers le plafond » → 658,7 mm ; « genou qui descend » → 427,4 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : le bas du dos se décolle : le mouvement devient une extension de hanche — déplacement maximal de **50.0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> dead_bug`
