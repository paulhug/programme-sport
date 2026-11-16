# knee_pushup

**Guide animé — Pompes sur les genoux.** Statut : *fait* (lot L-CL-57).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/knee_pushup.json`
- **Cinématique** : `Lcl57GuideMotions.KneePushup` / `rig3d.Lcl57Motions3D.KneePushup3D`
- **Planches** : `knee_pushup-clair.png`, `knee_pushup-sombre.png`, `knee_pushup-vignette.png`

## Source

- **American Council on Exercise — *Knee Push-Up*** — https://www.acefitness.org/resources/everyone/exercise-library/226/knee-push-up/ — « Lie on your knees on the floor and place your hands on the floor in front of your shoulders », « Keep your head, shoulders, and hips in a straight line », « lower your chest toward the floor, keeping your elbows at a 45-degree angle to your torso », « push the floor away, straightening your arms and returning to the starting position ».
- **NHS — *Push-ups*** — https://www.nhs.uk/common-health-questions/exercise-and-fitness/how-do-i-do-push-ups/ — « Keep your body straight, head to heel, and squeeze your bottom to keep your lower back straight », « bend your elbows to bring your chest down towards the floor ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Haut** | Appui sur les mains et les genoux, le buste aligné, les bras tendus. | coude à **179,7°** — le bras est tendu ; épaule à 609 mm du sol ; bassin à **518 mm** ; genou à **121 mm** du sol — il est au tapis |
| **0,45 — Descente** | Le buste descend entre les mains, les coudes en arrière. | coude à 110,8° ; épaule à 503 mm — elle descend ; bassin à 376 mm ; bras à **7,3°** de la verticale (5..55) |
| **0,70 — Bas** | La poitrine frôle le sol, la ligne du corps tient. | épaule à 471 mm ; poitrine à **353,1 mm** du sol (40..400) ; tronc à -15,6° ; bassin à 332 mm |
| **1,00 — Poussée** | Le sol est repoussé, le corps remonte. | coude à 179,7° ; retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | sur les genoux, les mains en avant des épaules, le buste descend entre les mains, les coudes en arrière, les genoux au tapis |
| Le mouvement progresse | 4 images : l'épaule descend de 609 mm à 471 mm du sol, le coude de 179,7° à 99,8° |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les coudes légèrement en arrière » → 7,3° de la verticale ; « la ligne du corps ne casse pas » → bassin à 357,1 mm ; « le buste descend entre les mains » → poitrine à 353,1 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : le bassin s'affaisse sous la ligne des genoux — déplacement maximal de **143,1** unités.
- `PIKED_HIPS` : le bassin reste trop haut, le buste ne descend pas — déplacement maximal de **76,4** unités.
- `KIPPING` : le corps glisse en avant, les mains quittent les épaules — déplacement maximal de **90,0** unités.
- `HEAD_DROPPED` : la tête part vers le sol avant la poitrine — déplacement maximal de **18,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (173 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> knee_pushup`
