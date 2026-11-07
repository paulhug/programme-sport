# diamond_pushup

**Guide animé — diamond_pushup (pompe mains serrées).** Statut : *fait* (lot 4).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/diamond_pushup.json`
- **Cinématique** : `Lcl49GuideMotions.DiamondPushUp` (2D) et `rig3d.Lcl49Motions3D.DiamondPushUp3D` (3D)
- **Planches** : `diamond_pushup-clair.png`, `diamond_pushup-sombre.png`, `diamond_pushup-vignette.png`

## Source

- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — pompes : 2 à 3
  séries de 8 à 12 répétitions, 1 à 2 s par répétition, repos 60 à 90 s.
- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la variante mains
  serrées majore le triceps : les mains au niveau du sternum, les coudes le long du corps.
- **Harding et al. — *Journal of Strength and Conditioning Research*, 2014** — la position des
  mains modifie la sollicitation de la poitrine et des triceps : plus les mains sont serrées,
  plus l'extension du coude travaille.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Haut** | Bras tendus, corps aligné des talons à la tête. | tronc à 72,0° de la verticale (corps quasi horizontal) ; coude à 160,5° ; genou à 178,2° ; poignets à 30,6 mm du sol (mains à plat) |
| **0,50 — Bas** | La poitrine descend vers le sol, les coudes plient le long du corps. | tronc à 80,0° ; coude à 97,1° ; l'alignement tête-bassin-genou passe de 2,4° (plaque) |
| **1,00 — Retour** | Les bras repoussent, la plaque du corps se reforme. | mêmes valeurs qu'à l'étape 0,00 (le cycle est fermé) |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le corps reste aligné (2,4° d'écart tête-bassin-genou), le coude passe de 160,5° à 97,1°, les mains ne quittent pas le sol |
| Le mouvement progresse | 3 images : la poitrine descend puis remonte, le coude se ferme et s'ouvre |
| Matériel | aucun : le sol et les appuis sont dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « mains serrées sous la poitrine » → poignets à 30,6 mm du sol (borne 0..45 mm) ; « coudes le long du corps » → 104,3 (borne -260..140) ; « plaque du corps » → 2,4° (borne 0..70°) |
| Clair / sombre, 640 px / 200 px | planche claire et sombre produites ; vignette 200 px lisible |

**Ligne de grille : 6/6.** Les trois consignes mesurées du guide sont dans leurs bornes
(`Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues`, audit du guide : 3/3 `ok=true`).

## Erreurs dessinées

- `SAGGING_HIPS` : le bassin s'affaisse — déplacement maximal de 47,1 unités.
- `HEAD_DROPPED` : la tête tombe — déplacement maximal de 20,7 unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```
