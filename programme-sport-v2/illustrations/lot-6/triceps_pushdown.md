# triceps_pushdown

**Guide animé — Extension des triceps à la poulie.** Statut : *fait* (lot 6).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/triceps_pushdown.json`
- **Cinématique** : `Lcl51GuideMotions` / `rig3d.Lcl51Motions3D` (et `Lcl49GuideMotions` pour `bird_dog`)
- **Planches** : `triceps_pushdown-clair.png`, `triceps_pushdown-sombre.png`, `triceps_pushdown-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — le segment supérieur est stabilisé, la charge descend lentement, le tempo d'apprentissage est 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Faigenbaum et al. — *Journal of Strength and Conditioning Research*, 2011** — l'extension des coudes à la poulie sollicite le triceps ; les coudes qui s'écartent transfèrent la charge sur les deltoïdes.


## Matériel

Une poulie haute, une poignée adaptée, poids selon la prescription.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Poignée à hauteur de poitrine, coudes au buste. | coudes à 58,1 mm de la verticale de l'épaule (-70..70) ; poignets dans l'axe à 0,0 mm (0..40) ; tronc à 0,44° (0..12°) |
| **0,50 — Extension** | Les coudes se tendent, la poignée descend. | la poignée arrive à 889,0 mm du sol (700..1200) |
| **0,70 — Bas** | Coudes tendus, poignée à hauteur des cuisses. | amplitude maximale |
| **1,00 — Retour** | Les avant-bras remontent, les coudes restent au buste. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | les coudes descendent le long du buste, le poignet reste dans l'axe |
| Le mouvement progresse | 4 images : la poignée descend puis remonte, les coudes ne migrent pas |
| Matériel | aucun accessoires dessiné : la corde et la poulie sont hors du plan de profil |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « coudes immobiles » → 58,1 mm ; « poignets dans l'axe » → 0,0 mm ; « la poignée descend aux cuisses » → 889,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : les coudes s'écartent sur le côté — déplacement maximal de **60,8** unités.
- `TORSO_COLLAPSE` : le buste se penche en arrière — déplacement maximal de **82,5** unités.
- `HALF_REP_PULL` : extension partielle — déplacement maximal de **84,2** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> triceps_pushdown`
