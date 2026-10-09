# Laboratoire MapLibre V2 (chantier C)

Outils hors application pour juger un style MapLibre sans téléphone. Ils n'ajoutent **aucune**
dépendance à l'APK : `package.json` ne sert qu'ici (versions épinglées, `package-lock.json`).

| Fichier | Rôle |
| --- | --- |
| `run_lab.sh` | tout le laboratoire : styles V2 + mesures, extraction du style réel de Work, validation, rendu |
| `extract_work_style.py` | lit en **lecture seule** (`git show`) `routeMapStyle` de Work à une référence Git et en fait un programme qui imprime le JSON |
| `validate_style.mjs` | validateur **officiel** `@maplibre/maplibre-gl-style-spec` |
| `render.mjs`, `render.html` | rendu MapLibre GL JS dans le Chromium préinstallé ; réseau coupé, tuiles distantes retirées et signalées |

```sh
tools/local-jvm-harness/fetch.sh            # une fois (jars Kotlin)
tools/v2/maplibre-lab/run_lab.sh            # sorties dans tools/v2/.out/maplibre-lab
```

Ce que le laboratoire ne prouve pas : fluidité, mémoire et démarrage sur Android/Galaxy (rendu
logiciel de bureau), ni l'apparence des fonds raster IGN/OSM (injoignables ici). Voir
`docs/contracts/MAPLIBRE-EVALUATION.md`.
