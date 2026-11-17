# shoulder_tap

**Guide animé — Touches d'épaules en appui.** Statut : *fait* (lot L-CL-58).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/shoulder_tap.json`
- **Cinématique** : `Lcl58GuideMotions.ShoulderTap` / `rig3d.Lcl58Motions3D.ShoulderTap3D`
- **Planches** : `shoulder_tap-clair.png`, `shoulder_tap-sombre.png`, `shoulder_tap-vignette.png`

## Source

- **American Council on Exercise — *Shoulder Tap*** — https://www.acefitness.org/resources/everyone/exercise-library/203/shoulder-tap/ — « assume a plank position with your hands directly under your shoulders and your feet slightly wider than your hips », « shift your weight to one arm and reach across with your other hand to touch the opposite shoulder », « avoid rotating your hips ».
- **ACE — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « maintaining a flat back and keeping your shoulders directly over your hands ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Planche** | En appui sur les mains, le corps tendu. | coude à **179,7°** — le bras d'appui est tendu ; épaule à 596 mm du sol ; bassin à **540 mm** (380..760) ; cheville à 125 mm |
| **0,50 — Touche** | Le poids passe sur une main, l'autre touche l'épaule opposée. | main **344,1 mm en arrière** de l'épaule (-420..-180) ; coude à 69,2° ; bassin à 515 mm — il ne tourne pas |
| **0,75 — Retour** | La main repose, on change de côté. | coude à 53,1° ; bassin à 527 mm |
| **1,00 — Planche** | Retour à la position de départ. | coude à 179,7° |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | en planche sur les mains, le poids transféré sur un bras, l'autre main vient au niveau de l'épaule opposée, le bassin ne tourne pas |
| Le mouvement progresse | 4 images : le coude de l'appui passe de 179,7° à 69,2°, le bassin descend de 25 mm mais ne pivote pas |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « la main touche l'épaule opposée » → 344,1 mm derrière l'épaule ; « le bassin ne tourne pas » → 514,1 mm ; « les épaules restent hautes » → 596 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : le bassin pivote vers la main qui touche — déplacement maximal de **45,4** unités.
- `TORSO_COLLAPSE` : le bassin s'affaisse quand le poids passe sur une main — déplacement maximal de **129,9** unités.
- `KIPPING` : la main d'appui quitte le sol pendant la touche — déplacement maximal de **26,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (178 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> shoulder_tap`
