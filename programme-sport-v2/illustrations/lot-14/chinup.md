# chinup

**Guide animé — Tractions supination.** Statut : *fait* (lot L-CL-59).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/chinup.json`
- **Cinématique** : `Lcl59GuideMotions.Chinup` / `rig3d.Lcl59Motions3D.Chinup3D`
- **Planches** : `chinup-clair.png`, `chinup-sombre.png`, `chinup-vignette.png`

## Source

- **American Council on Exercise — *Chin-Up*** — https://www.acefitness.org/resources/everyone/exercise-library/75/chin-up/ — « position yourself under a chin-up bar with your palms facing toward you », « pull your body up toward the bar, keeping your shoulders engaged and your body straight », « lower yourself slowly back to a full hang ».
- **ACE — *How to Do a Chin-Up*** — https://www.acefitness.org/resources/everyone/blog/5483/how-to-do-a-chin-up/ — « pull your elbows down toward your sides to engage your back muscles, rather than pulling your elbows up and back ».

## Matériel

Une barre de traction, un accès stable.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Suspension** | Bras tendus, épaules engagées, corps immobile. | coude à **179,7°** — le bras est tendu ; main à **184,1 mm** au-dessus de l'épaule (0..400) ; tronc à **3,4°** de la verticale (0..20) — le corps reste vertical |
| **0,50 — Tirage** | Les coudes descendent, la poitrine monte vers la barre. | coude à 104,8° ; épaule à 1116 mm du sol ; main 325,4 mm **sous** l'épaule (-600..-100) |
| **1,00 — Menton au-dessus** | Le menton passe au-dessus de la barre, sans élan. | coude à 55,4° ; épaule à 1344 mm du sol ; main 325,4 mm sous l'épaule |
| **0,00 — Retour** | On redescend lentement. | coude à 179,7° ; épaule à 946 mm |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | suspendu à la barre, paumes vers soi, le corps monte en descendant les coudes, sans balancement |
| Le mouvement progresse | 4 images : le coude passe de 179,7° à 55,4°, l'épaule monte de 946 mm à 1344 mm, le tronc reste à 3,4° |
| Matériel | barre de traction dessinée dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les coudes vers le bas » → main 184,1 mm au-dessus de l'épaule ; « le corps reste vertical » → 3,4° ; « les épaules restent basses » → épaule 325,4 mm sous la main |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : le corps se balance comme un pendule pour aider la montée — déplacement maximal de **301,0** unités.
- `HIPS_SHOOT_UP` : le corps se hisse vers la barre, les épaules remontent vers les oreilles — déplacement maximal de **26,3** unités.
- `LOCKOUT_HYPEREXTENSION` : on se laisse tomber en fin de répétition, le corps descend d'un coup — déplacement maximal de **70,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> chinup`
