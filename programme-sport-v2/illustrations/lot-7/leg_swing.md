# leg_swing

**Guide animé — Balancements de jambe contrôlés.** Statut : *fait* (lot L-CL-52).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/leg_swing.json`
- **Cinématique** : `Lcl52GuideMotions` / `rig3d.Lcl52Motions3D`
- **Planches** : `leg_swing-clair.png`, `leg_swing-sombre.png`, `leg_swing-vignette.png`

## Source

- **American Council on Exercise — *Five Ways to Improve Posture and Mobility at the Office* (acefitness.org)** — la mobilité de hanche se travaille debout, un appui à portée de main pour l'équilibre, amplitude progressive et sans à-coup.
- **National Academy of Sports Medicine — *NASM Essentials of Corrective Exercise*** — balancement d'une jambe en appui, bassin stable, la jambe libre reste déverrouillée.

## Matériel

Un appui fixe (chaise, mur). Sol dégagé. Poids du corps — aucun lest inventé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Main à l'appui, jambe libre au sol devant, bassin d'aplomb. | talon à 0,0 mm du sol (-5..25) ; bassin à 911,4 mm du sol (700..1100) |
| **0,50 — Avance** | La jambe libre monte devant, genou presque tendu. | genou à 493,6 mm du sol (0..560) |
| **0,75 — Retour** | La jambe passe sous le corps et va légèrement derrière. | amplitude maximale |
| **1,00 — Repassé** | La jambe revient devant, le bassin n'a pas bougé. | tronc à 0,6° de la verticale (0..15) ; retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le mouvement se fait à la hanche, le bassin reste en place |
| Le mouvement progresse | 4 images : la jambe avance, passe sous le corps, revient |
| Matériel | l'appui et le sol sont dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bassin immobile » → 911,4 mm ; « jambe qui avance » → 493,6 mm ; « buste droit » → 0,6° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le bassin balance : la jambe part avec le tronc — déplacement maximal de **183.6** unités.
- `LOCKOUT_HYPEREXTENSION` : le buste cambre : la hanche travaille avec le bas du dos — déplacement maximal de **83.9** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> leg_swing`
