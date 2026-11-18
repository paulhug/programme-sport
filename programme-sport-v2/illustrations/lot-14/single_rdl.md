# single_rdl

**Guide animé — Soulevé de terre roumain sur une jambe.** Statut : *fait* (lot L-CL-59).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/single_rdl.json`
- **Cinématique** : `Lcl59GuideMotions.SingleRdl` / `rig3d.Lcl59Motions3D.SingleRdl3D`
- **Planches** : `single_rdl-clair.png`, `single_rdl-sombre.png`, `single_rdl-vignette.png`

## Source

- **American Council on Exercise — *Single-Leg Romanian Deadlift*** — https://www.acefitness.org/resources/everyone/exercise-library/58/single-leg-romanian-deadlift/ — « hold a dumbbell in the hand opposite your working leg », « hinge at the hips, keeping your back flat, until your torso is parallel to the floor », « keeping your hips level, extend your free leg behind you ».
- **ACE — *Single-Leg RDL*** — https://www.acefitness.org/resources/everyone/blog/5479/single-leg-rdl/ — « keep the weight close to your leg and your back flat throughout the movement ».

## Matériel

Un haltère, un sol dégagé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Debout, haltère dans la main opposée, dos plat. | tronc à **60,8°** de la verticale (40..110) — le dos est à l'horizontale du départ ; bassin à **866,1 mm** (600..1000) ; charge à 511,3 mm du sol (300..900) |
| **0,45 — Descente** | Les hanches s'engagent, la charge descend. | tronc à 22,0° ; épaule à 689 mm du sol ; genou à 140,8° |
| **0,75 — Bas** | La jambe libre s'allonge derrière, le bassin face au sol. | tronc à 34,0° ; épaule à 569 mm ; bassin à 846 mm ; cheville à 119 mm |
| **1,00 — Remontée** | On revient sur le pied porteur, le dos reste plat. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | une main en appui sur le banc, l'autre tient l'haltère du côté opposé au pied porteur, le dos s'engage depuis les hanches, la jambe libre part derrière |
| Le mouvement progresse | 4 images : le tronc passe de 0° à 34°, l'épaule de 927 mm à 569 mm du sol, la charge descend de 511 mm |
| Matériel | haltère, banc et sol dans le cadre, aucun objet inventé ; le banc reste dans le cadre (`extraBounds`) |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le dos reste plat » → 60,8° ; « le bassin face au sol » → 866,1 mm ; « la charge descend avec le buste » → 511,3 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le dos s'arrondit quand la jambe s'allonge derrière — déplacement maximal de **145,7** unités.
- `TORSO_COLLAPSE` : le bassin pivote vers le côté pendant la descente — déplacement maximal de **83,9** unités.
- `LOCKOUT_HYPEREXTENSION` : le genou porteur se verrouille — déplacement maximal de **26,0** unités.
- `BAR_AWAY_FROM_LEGS` : la charge s'éloigne de la jambe — déplacement maximal de **13,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> single_rdl`
