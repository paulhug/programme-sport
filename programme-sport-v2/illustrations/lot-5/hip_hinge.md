# hip_hinge

**Guide animé — Charnière de hanche.** Statut : *fait* (lot 5).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hip_hinge.json`
- **Cinématique** : `Lcl50GuideMotions` / `rig3d.Lcl50Motions3D`
- **Planches** : `hip_hinge-clair.png`, `hip_hinge-sombre.png`, `hip_hinge-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — la charge externe se travaille avec un segment stable, tempo 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Escamilla RF et al. — *Journal of Strength and Conditioning Research*, 2012** — la charnière de hanche sollicite les ischio-jambiers par l'extension de hanche, charge faible sur la colonne si le dos reste neutre.


## Matériel

Poids du corps, ou haltères selon la prescription. Sol dégagé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne du guide) |
|---|---|---|
| **0,00 — Debout** | Buste vertical, charge en main. | genou à 178,2° ; tronc à 0,4° de la verticale |
| **0,50 — Descente** | Le buste penche, les hanches reculent. | tronc à 39,0° de la verticale (20..62°) ; hanches 165 mm derrière les chevilles (0..260) |
| **0,75 — Bas** | Le tronc est incliné, le dos plat, les genoux souples. | le genou reste ouvert : 151,1° |
| **1,00 — Remontée** | Les hanches repoussent le buste à la verticale. | retour aux valeurs du départ |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la charnière se fait à la hanche, le dos reste aligné, les genoux restent souples |
| Le mouvement progresse | 4 images : le tronc passe de 0,4° à 39,0° puis revient |
| Matériel | aucun : le sol est dessiné |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « hanches en arrière » → 165 mm ; « dos plat » → 39,0° de tronc ; « pieds à plat » → 0,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste descend tout droit, les hanches ne reculent pas — déplacement maximal de **96,0** unités.
- `ROUNDED_BACK` : le dos s'arrondit — déplacement maximal de **357,2** unités.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les deux fautes sont dessinables et distinctes de plus de 12 unités.

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> hip_hinge`
