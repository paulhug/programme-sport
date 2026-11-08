# biceps_curl

**Guide animé — Flexion des coudes avec haltères.** Statut : *fait* (lot 5).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/biceps_curl.json`
- **Cinématique** : `Lcl50GuideMotions` / `rig3d.Lcl50Motions3D`
- **Planches** : `biceps_curl-clair.png`, `biceps_curl-sombre.png`, `biceps_curl-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la charge externe se travaille avec un segment stable, tempo 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Harding et al. — *Journal of Strength and Conditioning Research*, 2014** — la position des mains et le profil de force du biceps conditionnent la sollicitation : le curl à deux haltères permet un contrôle fin de la charge.


## Matériel

Deux haltères et poids selon la prescription. Sol dégagé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne du guide) |
|---|---|---|
| **0,00 — Départ** | Haltères le long du corps, bras tendus. | coudes à 34,5 mm de la verticale des épaules (-60..60) ; poignets dans l'axe à 0,0 mm (0..30) ; tronc à 0,44° (0..12°) |
| **0,50 — Montée** | Les haltères montent devant le corps. | même amplitude, les coudes ne migrent pas |
| **0,70 — Haut** | Avant-bras verticaux, haltères devant les épaules. | amplitude maximale |
| **1,00 — Descente** | Les haltères redescendent le long du corps. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le haut du bras reste vertical, seul l'avant-bras pivote |
| Le mouvement progresse | 4 images : les haltères montent puis redescendent |
| Matériel | deux haltères dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « coudes immobiles » → 34,5 mm ; « poignets dans l'axe » → 0,0 mm ; « buste droit » → 0,44° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `BAR_AWAY_FROM_LEGS` : les coudes partent en avant — déplacement maximal de **70,0** unités.
- `TORSO_COLLAPSE` : le buste part en arrière — déplacement maximal de **82,5** unités.
- `HALF_REP_PULL` : demi-répétition — déplacement maximal de **185,3** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les trois fautes sont dessinables et distinctes de plus de 12 unités.

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> biceps_curl`
