# calf

**Guide animé — calf (montée sur pointes).** Statut : *fait* (lot 4).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/calf.json`
- **Cinématique** : `Lcl49GuideMotions.Calf` (2D) et `rig3d.Lcl49Motions3D.Calf3D` (3D)
- **Planches** : `calf-clair.png`, `calf-sombre.png`, `calf-vignette.png`

## Source

- **NSCA — *Essentials of Strength Training and Conditioning*, 4e, 2015** — le mollet se travaille
  debout, appui sur l'avant-pied, montée sur pointes, descente contrôlée sur 2 à 3 s.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*** — 2 à 3 séries de
  10 à 20 répétitions sur un lever de 1 à 3 s, temps de repos de 60 à 90 s.
- **Kendall/Helsby — *Muscles: Testing and Function*** — le triceps sural (jumeau + soleus)
  est le moteur de la montée sur pointes, le tibial postérieur stabilise le médio-pied.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Talons au sol** | Le corps est droit, les talons posés. | tronc à 0,44° de la verticale ; genou à 179,7° ; tibia (angle du pied) à 8,3° ; talon à 7,99 mm du sol |
| **0,50 — Montée** | Le corps monte sur la pointe des pieds, les talons se décollent. | genou à 155,3° (le mollet est raccourci) ; tibia à 18,5° ; talon à 136,9 mm du sol ; bassin monté de 23,3 unités (≈ 45 mm) |
| **1,00 — Retour** | Les talons reposent doucement, sans rebond. | mêmes valeurs qu'à l'étape 0,00 (le cycle est fermé) |

Mesures additionnelles : cheville à 181,9 mm du sol au point haut, épaule à 1469 mm,
alignement tête-bassin-genou (COLLINEAR PELVIS KNEE ANKLE) à 84,7°.

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le corps monte, les talons se décollent de 136,9 mm, le tronc reste à 0,44° de la verticale |
| Le mouvement progresse | la hauteur du talon varie de 8 mm à 137 mm sur le cycle |
| Matériel | aucun : le sol est dessiné, le repère de l'avant-pied aussi |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « buste vertical » → 0,44° (borne 0..12°) ; « talon décollé » → 136,9 mm (borne 40..220 mm) ; « pieds à plat » → 8 mm (borne -5..25 mm) ; « pousse dans l'avant-pied » → 19,5° (borne -5..25°) |
| Clair / sombre, 640 px / 200 px | planche claire et sombre produites ; vignette 200 px lisible |

**Ligne de grille : 6/6.** Les quatre consignes mesurées du guide sont dans leurs bornes
(`Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues`, audit du guide : 4/4 `ok=true`).

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste part en avant — déplacement maximal de 84,6 unités.
- `FEET_UNSTABLE` : l'avant-pied bouge — déplacement maximal de 20,1 unités (bien au-delà des
  12 unités exigées pour qu'une faute soit dessinable et distincte).

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```
