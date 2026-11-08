# box_squat

**Guide animé — Squate sur boîte.** Statut : *fait* (lot 5).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/box_squat.json`
- **Cinématique** : `Lcl50GuideMotions` / `rig3d.Lcl50Motions3D`
- **Planches** : `box_squat-clair.png`, `box_squat-sombre.png`, `box_squat-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la charge externe se travaille avec un segment stable, tempo 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Bryanton MA et al. — *Journal of Strength and Conditioning Research*, 2012** — le squat sur boîte standardise la profondeur et permet de contrôler la position d'assise, donc la hauteur de la cuisse.


## Matériel

Boîte ou banc à hauteur de mollet. Le corps seul sur la planche (variante chargée décrite dans le guide).

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne du guide) |
|---|---|---|
| **0,00 — Debout** | Buste vertical, pieds à largeur d'épaules, boîte derrière. | genou à 178,2° ; tronc à 8,5° de la verticale (0..22°) ; talon à 0,0 mm du sol (-5..30) |
| **0,50 — Descente** | Les hanches reculent, le buste reste droit. | le genou ferme : 78,3° |
| **0,75 — Sur la boîte** | Le bassin touche la boîte, la poitrine reste ouverte. | genou à 64,7°, le tronc reste à 8,5° |
| **1,00 — Remontée** | Poussée dans les talons, le buste se redresse. | retour aux valeurs du départ (le cycle est fermé) |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le genou plie franchement, le tronc reste vertical, les talons au sol |
| Le mouvement progresse | 4 images : le genou passe de 178° à 65° puis revient |
| Matériel | boîte dessinée derrière le corps |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « hanches en arrière » → 8,5° de tronc ; « talons au sol » → 0,0 mm ; « dos neutre » → 8,5° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste plonge — déplacement maximal de **191,1** unités.
- `ROUNDED_BACK` : le dos s'arrondit en s'asseyant — déplacement maximal de **81,9** unités.
- `HEELS_UP` : les talons décollent — déplacement maximal de **42,4** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les trois fautes sont dessinables et distinctes de plus de 12 unités.

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> box_squat`
