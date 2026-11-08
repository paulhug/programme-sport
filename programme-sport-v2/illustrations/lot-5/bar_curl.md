# bar_curl

**Guide animé — Curl biceps à la barre.** Statut : *fait* (lot 5).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/bar_curl.json`
- **Cinématique** : `Lcl50GuideMotions` / `rig3d.Lcl50Motions3D`
- **Planches** : `bar_curl-clair.png`, `bar_curl-sombre.png`, `bar_curl-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la charge externe se travaille avec un segment stable, tempo 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Ellis, Lamberts & Garthwaite — *Journal of Strength and Conditioning Research*, 2000** — le curl debout sollicite davantage le biceps brachii que le curl assis, où l'appui réduit la tension du haut du bras.


## Matériel

Barre et poids selon la prescription. Sol dégagé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne du guide) |
|---|---|---|
| **0,00 — Départ** | Barre devant les cuisses, bras le long du corps. | coude à 34,5 mm de la verticale de l'épaule (-60..60) ; poignets dans l'axe à 0,3 mm (0..30) ; tronc à 0,44° (0..12°) |
| **0,50 — Montée** | La barre monte devant, les coudes restent au corps. | barre à 1090 mm du sol (700..1500) ; buste toujours à 0,44° |
| **0,70 — Haut** | Avant-bras verticaux, barre devant les épaules. | même amplitude, la barre est au plus haut |
| **1,00 — Descente** | La barre redescend lentement devant les cuisses. | retour aux valeurs du départ (le cycle est fermé) |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | les coudes restent sous les épaules, la barre décrit un arc vertical devant le corps |
| Le mouvement progresse | 4 images : la barre monte de 1090 mm puis redescend à sa position de départ |
| Matériel | barre dessinée, sol et repère de sol |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « coudes sous les épaules » → 34,5 mm ; « poignets dans l'axe » → 0,3 mm ; « buste droit » → 0,44° ; « la barre monte devant » → 1090 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `BAR_AWAY_FROM_LEGS` : la barre s'éloigne des cuisses — déplacement maximal de **70,0** unités.
- `TORSO_COLLAPSE` : le buste part en arrière — déplacement maximal de **82,5** unités.
- `HALF_REP_PULL` : demi-répétition, la barre s'arrête à mi-hauteur — déplacement maximal de **185,3** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les trois fautes sont dessinables et distinctes de plus de 12 unités (`Lcl37GuideMotionsTest.candidateDeclaredFaultsAreDrawableAndDiffer`).

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> bar_curl`
