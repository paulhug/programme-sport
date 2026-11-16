# hollow_rock

**Guide animé — Balancement en creux.** Statut : *fait* (lot L-CL-55).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hollow_rock.json`
- **Cinématique** : `Lcl55GuideMotions.HollowRock` / `rig3d.Lcl55Motions3D.HollowRock3D`
- **Planches** : `hollow_rock-clair.png`, `hollow_rock-sombre.png`, `hollow_rock-vignette.png`

## Source

- **American Council on Exercise — *10-minute Core Workout*, « Hollow-body Rock »*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « Perform tiny rocks back and forth while maintaining the torso in the hollow position so that the back rolls smoothly », « Push the lower back into the ground to create a hollow body with no space between the back and the floor ».
- **American Council on Exercise — *Supine Hollowing with Lower Extremity Movements*** — https://www.acefitness.org/resources/everyone/exercise-library/121/supine-hollowing-with-lower-extremity-movements/ — « without moving your torso (hips, shoulders or increasing your low-back arch) ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Creux** | La forme de creux tient, le bas du dos au sol. | bas du dos à **19,1 mm** du sol (0..90) ; épaule à **84,3 mm** (40..260) ; genou à **285,2 mm** (60..400) |
| **0,45 — Balancement** | Tout le corps bascule d'un bloc : le bassin avance, les épaules suivent. | les trois repères ne changent pas de hauteur (19,1 / 84,3 / 285,2 mm) — c'est un bloc, pas un coup de jambes |
| **0,75 — Retour** | Le corps revient au centre du balancement. | mêmes hauteurs ; le bassin a parcouru 52 u (≈ 100 mm) sur l'aller-retour |
| **1,00 — Repos** | La forme tient encore, la respiration continue. | mêmes hauteurs |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | sur le dos, creux tenu, tronc plaqué au sol, le corps entier bascule sans que les jambes ne partent seules |
| Le mouvement progresse | 4 images : translation de 52 u du bassin, hauteurs de bassins, d'épaules et de genoux **inchangées** d'une image à l'autre |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le bas du dos reste au sol » → 19,1 mm ; « un bloc, sans coup de jambes » → la hauteur du genou ne bouge pas (285,2 mm) ; « les épaules restent basses » → 84,3 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `FEET_UNSTABLE` : coup de jambe, les jambes partent seules pendant que le buste ne suit pas — déplacement maximal de **120,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> hollow_rock`
