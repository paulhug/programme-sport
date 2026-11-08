# good_morning

**Guide animé — Inclinaison du buste à la barre.** Statut : *fait* (lot 6).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/good_morning.json`
- **Cinématique** : `Lcl51GuideMotions` / `rig3d.Lcl51Motions3D` (et `Lcl49GuideMotions` pour `bird_dog`)
- **Planches** : `good_morning-clair.png`, `good_morning-sombre.png`, `good_morning-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — le segment supérieur est stabilisé, la charge descend lentement, le tempo d'apprentissage est 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Escamilla RF et al. — *Journal of Strength and Conditioning Research*, 2012** — l'inclinaison du buste charge les ischio-jambiers par l'extension de hanche, à charge sur le dos ; le dos doit rester neutre sous la charge.


## Matériel

Barre sur les trapèzes et poids selon la prescription. Sol stable.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Debout** | Buste vertical, barre sur les épaules. | tronc à 0,4° de la verticale ; talons à 0,0 mm du sol (-5..25) |
| **0,60 — Incliné** | Le bassin recule, le buste descend devant. | tronc à 35,4° de la verticale (20..62°) ; hanches 178,4 mm derrière les chevilles (0..260) |
| **0,75 — Bas** | Le tronc est incliné, le dos plat. | amplitude maximale |
| **1,00 — Remontée** | Les hanches repoussent le buste à la verticale. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la charnière se fait à la hanche, le dos reste aligné |
| Le mouvement progresse | 4 images : le tronc passe de 0,4° à 35,4° puis revient |
| Matériel | barre dessinée sur les épaules |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bassins en arrière » → 178,4 mm ; « dos plat » → 35,4° ; « pieds à plat » → 0,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le dos s'arrondit — déplacement maximal de **346,9** unités.
- `TORSO_COLLAPSE` : le buste descend tout droit, les hanches ne reculent pas — déplacement maximal de **104,0** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> good_morning`
