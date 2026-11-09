# cat_cow

**Guide animé — Mobilité du dos à quatre pattes.** Statut : *fait* (lot L-CL-52).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/cat_cow.json`
- **Cinématique** : `Lcl52GuideMotions` / `rig3d.Lcl52Motions3D`
- **Planches** : `cat_cow-clair.png`, `cat_cow-sombre.png`, `cat_cow-vignette.png`

## Source

- **American Council on Exercise — *Five Ways to Improve Posture and Mobility at the Office* (acefitness.org)** — « keep your ribs down », la mobilité de la colonne se travaille lentement, segment par segment, sans chercher la butée.
- **National Academy of Sports Medicine — *NASM Essentials of Corrective Exercise*** — mobilisation de la colonne en flexion-extension à quatre pattes, bassin immobile, nuque dans l'axe.

## Matériel

Tapis. Mains sous les épaules, genoux sous les hanches.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Neutre** | Dos dans l'axe, regard entre les mains. | tronc à 76,4° de la verticale (60..110) |
| **0,30 — Arrondi** | On expire, le dos s'arrondit doucement. | amplitude maximale du bombé |
| **0,70 — Creusement** | On inspire, le dos se creuse et le thorax s'ouvre. | tronc à 79,6° de la verticale (0..95) |
| **1,00 — Neutre** | Retour au dos neutre, on recommence lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | quatre appuis stables, seule la courbure du dos change |
| Le mouvement progresse | 4 images : le dos bombe puis se creuse |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « dos arrondi » → 76,4° ; « dos creusé » → 79,6° ; « mains au sol » → 50,4 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HEAD_LIFTED` : la tête se lève : la nuque compense et le dos ne travaille plus en segment — déplacement maximal de **20.7** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> cat_cow`
