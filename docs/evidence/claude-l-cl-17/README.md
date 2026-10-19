# L-CL-17 — Planches redessinées avec le personnage 2027, captures (14 octobre 2026)

Robolectric SDK 34. Chaque ligne : à gauche la **planche d'origine** (ancien langage), à droite la **figure 2027**
calculée depuis la même planche (os canoniques, contacts tenus, muscles depuis l'anatomie). Illustrations
synthétiques, non relues par un professionnel. Pas un téléphone, pas un Galaxy.

**Les PNG ne sont pas versionnés** (`docs/evidence/**/*.png`). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-17 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027Test.sketches*'
```

| Fichier | Contenu |
| --- | --- |
| `sketch2027-0.png` à `sketch2027-3.png` | les 35 exercices convertis, huit par planche, ordre alphabétique, thème clair |
| `sketch2027-4.png` | les derniers, thème sombre |

Relecture : 8 conversions écartées parce qu'elles ne disaient plus le geste de leur planche (`REVIEWED_OUT` : planche
latérale vue de face, rotation thoracique, 90/90 assis, hollow rock, pont, relevé de bassin, burpees). Tests et
méthode : [HANDOFF-CLAUDE-ILLUSTRATIONS](../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md).
