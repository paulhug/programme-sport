# db_press

**Guide animé — Développé haltères debout.** Statut : *fait* (lot 6).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/db_press.json`
- **Cinématique** : `Lcl51GuideMotions` / `rig3d.Lcl51Motions3D` (et `Lcl49GuideMotions` pour `bird_dog`)
- **Planches** : `db_press-clair.png`, `db_press-sombre.png`, `db_press-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — le segment supérieur est stabilisé, la charge descend lentement, le tempo d'apprentissage est 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **McGill et al. — *Journal of Strength and Conditioning Research*, 2018** — le développé debout sollicite le deltoïde antérieur et le triceps ; une charge trop élevée paralyse la position de rack et majore la lordose lombaire.


## Matériel

Deux haltères et poids selon la prescription. Espace libre au-dessus de la tête.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Haltères devant les épaules, avant-bras verticaux. | poignets dans l'axe du coude à 0,0 mm (0..60) ; tronc à 0,44° (0..12°) ; talons à 0,8 mm du sol (-5..25) |
| **0,50 — Montée** | Les haltères montent, la tête passe entre les bras. | les poignets atteignent 1851,4 mm du sol (1200..2000) |
| **0,70 — Au-dessus** | Les bras sont tendus au-dessus de la tête. | amplitude maximale |
| **1,00 — Descente** | Les haltères redescendent à hauteur d'épaule. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | l'avant-bras reste dans l'axe du coude, le buste ne se couche pas |
| Le mouvement progresse | 4 images : les poignets montent de 1851 mm au-dessus du sol puis redescendent |
| Matériel | deux haltères dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « avant-bras verticaux » → 0,0 mm ; « buste vertical » → 0,44° ; « les haltères montent au-dessus » → 1851,4 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : les coudes s'écartent sur le côté — déplacement maximal de **90,0** unités.
- `TORSO_COLLAPSE` : le buste part en arrière — déplacement maximal de **82,5** unités.
- `HALF_REP_PULL` : demi-répétition, les haltères s'arrêtent à mi-course.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> db_press`
