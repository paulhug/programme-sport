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

Les **PNG** correspondants (`<id>-clair.png`, `<id>-sombre.png`) sont le rendu bitmap des SVG
ci-dessus : ils sont livrés avec le compte rendu de la session, pas dans la branche — le
connecteur GitHub utilisé ici n'écrit que du texte UTF-8, un PNG ne peut donc pas y être poussé
octet pour octet. Les SVG, eux, sont versionnés et suffisent à régénérer les PNG à l'identique.

## Régénérer les planches

```bash
# 1. les SVG d'étapes et d'erreurs (thèmes clair et sombre)
tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> <id…>

# 2. la planche SVG + son PNG (640 px de cellule)
python3 tools/v2/illust/planche.py <sortie> programme-sport-v2/illustrations/lot-1 <id…>

# 3. la vignette 200 px
node tools/v2/render_svg.js <sortie>/<id>/vignette-light.svg <id>-vignette.png 200 200
```

Pour un exercice déjà admis dans `Guides.IDS`, la même marche existe côté moteur
(`com.programmesport.visual.GuideSheets` puis `tools/v2/visual2027/render_guides.sh`).
