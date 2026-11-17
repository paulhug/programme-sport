# couch_stretch

**Guide animé — Étirement des fléchisseurs de hanche, genou au mur.** Statut : *fait* (lot L-CL-58).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/couch_stretch.json`
- **Cinématique** : `Lcl58GuideMotions.CouchStretch` / `rig3d.Lcl58Motions3D.CouchStretch3D`
- **Planches** : `couch_stretch-clair.png`, `couch_stretch-sombre.png`, `couch_stretch-vignette.png`

## Source

- **American Council on Exercise — *Hip Flexor Stretch*** — https://www.acefitness.org/resources/everyone/exercise-library/58/hip-flexor-stretch/ — « kneel on one knee with the other foot flat on the floor in front of you », « keep your torso upright and your glutes squeezed », « gently push your hips forward, keeping your back straight ».
- **ACE — *Quad Hip Flexor Stretch*** — https://www.acefitness.org/resources/everyone/blog/5475/stretching-quads-and-hip-flexors/ — « Make sure your torso is upright and your abs are engaged to maintain a neutral spine ».

## Matériel

Un support confortable (coussin, banc bas) et un mur.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Un genou sur le support, l'autre pied devant, buste redressé. | genou à **126,4 mm** du sol (0..140) — il est sur le support ; buste à **3,4°** de la verticale (0..20) |
| **0,50 — Redressement** | Le buste se redresse, le bassin avance doucement. | cuisse d'appui : bassin **83,2 mm** devant le genou (0..260) — elle s'allonge ; genou toujours à 124 mm |
| **0,75 — Maintien** | La tension est tenue, on respire. | genou à 135 mm du sol ; buste à 4,0° de la verticale |
| **1,00 — Retour** | On revient doucement à la position de départ. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | à demi-genou, un genou sur le support, l'autre pied au sol devant, le buste redressé, le bassin neutre |
| Le mouvement progresse | 4 images : le bassin avance de 83,2 mm devant le genou, le genou reste sur le support (126 → 135 mm du sol) |
| Matériel | support et mur dessinés dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le genou reste sur le support » → 126,4 mm ; « le buste reste redressé » → 3,4° ; « la cuisse d'appui s'allonge » → 83,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bassin part en arrière et le bas du dos se creuse — déplacement maximal de **52,8** unités.
- `HEELS_UP` : le genou quitte le support — déplacement maximal de **54,0** unités.
- `FEET_UNSTABLE` : l'avant-pied décolle, l'équilibre se fait sur la jambe tendue — déplacement maximal de **40,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (178 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> couch_stretch`
