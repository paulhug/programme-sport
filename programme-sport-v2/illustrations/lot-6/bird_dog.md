# bird_dog

**Guide animé — Oiseau-chien.** Statut : *fait* (lot 6).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/bird_dog.json`
- **Cinématique** : `Lcl51GuideMotions` / `rig3d.Lcl51Motions3D` (et `Lcl49GuideMotions` pour `bird_dog`)
- **Planches** : `bird_dog-clair.png`, `bird_dog-sombre.png`, `bird_dog-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — le segment supérieur est stabilisé, la charge descend lentement, le tempo d'apprentissage est 2 s en descente, 1 s en remontée.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de 8 à 12 répétitions, repos 60 à 90 s.
- **Hewitt — *Muscles: Testing and Function*, 5e, 2013** — l'extension croisée sollicite les érecteurs du rachis et le multifidus, dans un gainage anti-rotation des flancs.


## Matériel

Tapis et sol non glissant. Poids du corps.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Quatre appuis** | Mains sous les épaules, genoux sous les hanches, dos plat. | dos à 88,4° de la verticale (70..100°) ; main d'appui à 49,8 mm du sol (-5..90) ; bassin à 574,5 mm du sol (180..650) |
| **0,50 — Extension croisée** | Le bras proche et la jambe lointaine s'étendent ensemble. | le dos reste plat, le bassin ne descend pas |
| **1,00 — Retour** | Les membres reviennent au sol. | mêmes valeurs qu'au départ (le cycle est fermé) |


## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la colonne reste alignée, l'appui de la main ne se soulève pas |
| Le mouvement progresse | 3 images : l'extension croisée se fait puis revient |
| Matériel | tapis et sol dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « dos plat » → 88,4° ; « main d'appui au sol » → 49,8 mm ; « bassin stable » → 574,5 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |


**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : le bassin s'affaisse — déplacement maximal de **42,0** unités.
- Les autres fautes déclarées (membres du même côté, extension trop rapide, douleur) sont des consignes de sécurité, pas des postures dessinables.


## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> bird_dog`
