# reverse_crunch

**Guide animé — Enroulement du bassin au sol.** Statut : *fait* (lot L-CL-55).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/reverse_crunch.json`
- **Cinématique** : `Lcl55GuideMotions.ReverseCrunch` / `rig3d.Lcl55Motions3D.ReverseCrunch3D`
- **Planches** : `reverse_crunch-clair.png`, `reverse_crunch-sombre.png`, `reverse_crunch-vignette.png`

## Source

- **American Council on Exercise — *Reverse Ab Crunch*** — https://www.acefitness.org/resources/everyone/exercise-library/76/reverse-crunch/ — « slowly raise your hips off the mat, rolling your spine up as if trying to bring your knees towards your head », « **Avoid any change in the angle of your knees during the roll-up** », « the emphasis of the movement should be on pulling your pelvis upwards towards your rib cage », « control your leg movement ensuring that your knees don't move past your hips ».
- **Workit — *Reverse Crunch: Proper Form, Reps, and Beginner Progression*** — https://workit.fitness/reverse-crunch/ — « Think about tipping your waistband toward your ribs. Let your tailbone and pelvis lift slightly », « Keep the movement small », « Stop before you roll heavily onto your upper back or neck ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Posé** | Sur le dos, genoux fléchis au-dessus des hanches, bras au sol. | bassin à **88 mm** du sol ; épaule à 84 mm ; cheville à 172 mm ; genou à 91,6° |
| **0,45 — Roulement** | On souffle, le bassin roule vers le thorax, le sacrum décolle à peine. | bassin à **150,5 mm** du sol (30..220) — il décolle, sans lancer ; bas du dos à **81,6 mm** (0..90) ; angle bassin–genou à **44,7°** (40..150) |
| **0,75 — Haut** | Le roulement est tenu, les jambes ne sont pas lancées. | bassin à 172 mm ; épaule à 169 mm ; cheville à 210 mm ; genou à 82,1° |
| **1,00 — Déroulement** | Le bassin se repose lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le dos, genoux fléchis au-dessus des hanches, bras au sol, seul le bassin roule, le bas du dos reste posé |
| Le mouvement progresse | 4 images : le sacrum passe de 88 mm à 172 mm du sol, le bas du dos de 19 mm à 82 mm — il se pose au roulement |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le sacrum décolle à peine » → 150,5 mm ; « le bas du dos reste posé » → 81,6 mm ; « les genoux ne sont pas lancés » → 44,7° entre le bassin et le genou |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : le bassin part d'un coup, les jambes sont lancées — déplacement maximal de **110,0** unités.
- `ROUNDED_BACK` : le bas du dos se creuse et la charge passe dans les lombaires — déplacement maximal de **50,2** unités.
- `HEAD_FORWARD_CHIN` : on tire sur la tête pour compenser le mouvement — déplacement maximal de **13,9** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> reverse_crunch`
