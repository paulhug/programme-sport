# Rendu des planches du lot

Les planches sont produites par le moteur Kotlin du module `exercise-visual-2027` (le même code que
les planches des guides admis), puis rendues par le Chromium local.

## Ce qu'il y a dans ce dossier

| Fichier | Contenu |
|---|---|
| `<id>-clair.svg` | la planche de l'exercice en thème clair : toutes les étapes dans l'ordre du geste, puis toutes les erreurs dessinées en rouge sur la posture juste |
| `<id>-sombre.svg` | la même planche en thème sombre |
| `<id>-vignette.png` | la dernière étape en 200 px |
| `<id>.md` | la source, les angles clés par étape, la grille (6/6) et le résultat des tests |

Les **PNG** (`<id>-clair.png`, `<id>-sombre.png`, `<id>-vignette.png`) sont livrés avec le compte
rendu de la session, pas dans la branche : le connecteur GitHub utilisé ici n'écrit que du texte
UTF-8, un PNG ne peut donc pas y être poussé octet pour octet — et une planche SVG complète
(poids des muscles et fibres inclus) dépasse la taille de requête que ce connecteur accepte.
`planche.py` régénère la planche SVG à l'identique à partir des rendus d'étapes et d'erreurs.

## Particularité du lot : le « mur » dessiné à la main

Le kit de matériel du moteur (`EquipmentKit2027`) ne connaît pas de « mur » : le panneau de
`wall_slide` et d'`ankle` est donc dessiné par le mouvement lui-même (`l52Wall` dans
`Lcl52GuideMotions.kt`), à l'endroit exact où les mains et les avant-bras le touchent. C'est le
seul matériel qui n'a pas d'entrée dans le kit.

## Régénérer les planches

```bash
# 1. les SVG d'étapes et d'erreurs (thèmes clair et sombre)
tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> <id…>

# 2. la planche SVG + son PNG (640 px de cellule)
python3 programme-sport-v2/illustrations/planche.py <sortie> programme-sport-v2/illustrations/lot-7 <id…>

# 3. la vignette 200 px
node tools/v2/render_svg.js <sortie>/<id>/vignette-light.svg <id>-vignette.png 200 200
```

Pour un exercice déjà admis dans `Guides.IDS`, la même marche existe côté moteur
(`com.programmesport.visual.GuideSheets` puis `tools/v2/visual2027/render_guides.sh`).
