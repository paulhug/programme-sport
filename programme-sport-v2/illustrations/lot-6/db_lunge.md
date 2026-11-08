# db_lunge

**Guide animé — Fente arrière aux haltères.** Statut : *fait* (lot 6, reprise).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/db_lunge.json`
- **Cinématique** : `Lcl49GuideMotions.DbLunge` / `rig3d.Lcl49Motions3D.DbLunge3D`
- **Planches** : `db_lunge-clair.png`, `db_lunge-sombre.png`, `db_lunge-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la fente arrière
  sollicite le quadriceps de la jambe avant et les ischio-jambiers de la jambe arrière ; le pas
  arrière se fait sous contrôle, le buste reste presque vertical.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries
  de 8 à 12 répétitions par jambe, repos 60 à 90 s.
- **Escamilla RF et al. — *Journal of Strength and Conditioning Research*, 2012** — l'amplitude
  de la fente arrière se choisit sur la longueur du membre : une fente trop longue met la
  cuisse arrière en extension excessive.

## Matériel

Deux haltères et poids selon la prescription. Espace libre derrière et devant.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Debout, haltères le long du corps. | talon avant à 28,5 mm du sol (-5..45) ; buste à 5,6° de la verticale (0..16°) |
| **0,50 — Descente** | Un pas arrière, le corps descend à la verticale. | la cuisse avant descend à 438,2 mm du sol (180..460) |
| **0,70 — Bas** | Genou avant fléchi, talon arrière levé. | amplitude maximale |
| **1,00 — Remontée** | Poussée dans le pied avant, le buste se redresse. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le genou avant reste dans l'axe du pied, le buste reste presque vertical |
| Le mouvement progresse | 4 images : la cuisse avant descend puis remonte, le pied arrière recule pendant la descente |
| Matériel | deux haltères dessinés, sol dégagé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « pied avant à plat » → 28,5 mm ; « buste presque droit » → 5,6° ; « cuisse avant à l'horizontale » → 438,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste plonge vers l'avant — déplacement maximal de **166,5** unités.
- Les autres fautes déclarées (genou qui rentre, descente trop loin, douleur) sont des consignes
  de sécurité, pas des postures dessinables.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> db_lunge`
