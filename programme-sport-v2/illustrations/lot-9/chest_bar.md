# chest_bar

**Guide animé — Tractions poitrine à la barre strictes.** Statut : *fait* (lot L-CL-54).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/chest_bar.json`
- **Cinématique** : `Lcl54GuideMotions.ChestBar` / `rig3d.Lcl54Motions3D.ChestBar3D`
- **Planches** : `chest_bar-clair.png`, `chest_bar-sombre.png`, `chest_bar-vignette.png`

## Source

- **National Academy of Sports Medicine — *Pull-Up*, bibliothèque d'exercices** — https://www.nasm.org/resource-center/exercise-library/pull-up — « Hang from a pull-up bar with hands positioned slightly wider than shoulder-width apart and your arms fully extended », « Pull your body upward by retracting your shoulder blades and driving your elbows downward », « Continue pulling until your chin clears the bar **or your chest approaches the bar** ».
- **National Academy of Sports Medicine — *How to Execute the Perfect Pull-Up*** — https://www.nasm.org/workout-exercise-guidance/how-to-pull-up — « Pull the body upward driving the chest toward the bar/handles until the arms/elbows are packed into the side of the body », « Avoid shrugging the shoulders, arching the lower back, swinging, jutting the head forward ».
- **Chest-to-bar pull-up — repcountapp, guide de technique** — https://www.repcountapp.com/exercises/chest-to-bar-pull-up — « Take an overhand grip slightly outside shoulder width and hang with straight elbows », « Continue until your chest touches the bar below the collarbones. A small lean back lets your chest approach without craning your neck », « Reaching with the neck while the chest stays away ».

## Matériel

Barre fixe (pull-up bar) avec crochets. Aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Suspension** | Bras tendus, corps gainé sous la barre. | coude 179,7° — bras **tendus**, pas une traction ; écart du corps à 0,7 mm de la ligne épaule–coude–poignet (0..25) ; tronc à 0,4° de la verticale |
| **0,45 — Traction** | Les coudes descendent et partent en arrière. | coude 40,9° ; tronc à 5,3° — le corps monte, la tête ne part pas |
| **0,65 — Poitrine à la barre** | La poitrine arrive à hauteur de barre. | haut du sternum à 61,3 mm de la barre (−120..160) — la poitrine **frôle** la barre sans la dépasser |
| **0,75 — Maintien** | La position est tenue, le menton ne projette pas. | coude 36,0° au sommet du tirage |
| **1,00 — Retour en suspension** | On redescend lentement et on stabilise. | coude 179,7° — les bras se tendent à nouveau, la suspension est retrouvée |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | suspension à bras tendus (coude 179,7°), corps gainé (0,4° de la verticale), coudes qui descendent, poitrine à 61 mm de la barre |
| Le mouvement progresse | 4 images : suspension → tirage → poitrine à la barre → retour en suspension |
| Matériel | barre fixe et crochets dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bras tendus » → coude 179,7° et écart de 0,7 mm ; « corps gainé » → 0,4° ; « poitrine à la barre » → 61,3 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : les jambes balancent vers l'avant pour aider le tirage — déplacement maximal de **92,5** unités.
- `HEAD_FORWARD_CHIN` : la tête part vers la barre, la nuque prend le relais — déplacement maximal de **21,4** unités.
- `HALF_REP_PULL` : la poitrine n'arrive pas à la barre — déplacement maximal de **104,4** unités.
- `HIPS_SHOOT_UP` : le corps se balance à la traction, la poitrine s'éloigne de la barre — déplacement maximal de **90,0** unités.
- `LOCKOUT_HYPEREXTENSION` : les coudes partent sur les côtés, la poitrine ne s'ouvre plus — déplacement maximal de **40,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> chest_bar`
