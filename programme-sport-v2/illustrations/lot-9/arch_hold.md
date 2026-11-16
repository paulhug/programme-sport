# arch_hold

**Guide animé — Maintien dorsal en arc.** Statut : *fait* (lot L-CL-54).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/arch_hold.json`
- **Cinématique** : `Lcl54GuideMotions.ArchHold` / `rig3d.Lcl54Motions3D.ArchHold3D`
- **Planches** : `arch_hold-clair.png`, `arch_hold-sombre.png`, `arch_hold-vignette.png`

## Source

- **American Council on Exercise — *Prone Scapular (Shoulder) Stabilization Series*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/249/prone-scapular-shoulder-stabilization-series-i-y-t-w-o-formation/ — « Lie prone (on your stomach) on a mat, with your arms and legs fully extended », « slowly lift your arms off the floor », « Keep your head aligned with your thoracic (upper) spine », « Focus on generating most of your lift through your shoulders and not the low back ».
- **American Council on Exercise — *Contralateral Limb Raises*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/53/contralateral-limb-raises/ — « lie prone … with your legs extended, ankles slightly plantarflexed, arms extended overhead », « slowly raise one arm a few inches off the floor », « avoiding any arching in your back or raising of your head », « slowly extend one hip (raise one leg) a few inches off the floor ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Posé** | Sur le ventre, bras allongés devant la tête, jambes allongées derrière, tout au sol. | poignet à 99,6 mm du sol ; genou à 94,2 mm ; tête à 114,9 mm — tronc à 89,6° de l'horizontale, genou quasi tendu (178,2°) |
| **0,45 — Soulèvement** | Les bras et les cuisses décollent de quelques centimètres. | le buste ne décolle pas : le ventre reste au sol |
| **0,75 — Maintien** | La position est tenue, la respiration continue. | poignet à 138,9 mm du sol (110..220) ; genou à 125,8 mm (105..420) ; tête à 107,2 mm, toujours posée (0..130) |
| **1,00 — Descente** | Les membres se reposent lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | ventral vers le tapis (`facing = -1`), membres allongés (genou à 178°), tête alignée sur le thorax |
| Le mouvement progresse | 4 images : le poignet monte de 39 mm et le genou de 32 mm pendant le maintien |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les bras décollent à peine » → 138,9 mm ; « les cuisses montent » → 125,8 mm ; « la tête reste posée » → 107,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bas du dos cambre, le buste et la tête montent avec les membres — déplacement maximal de **58,6** unités (très au-dessus du seuil de 12).

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> arch_hold`
