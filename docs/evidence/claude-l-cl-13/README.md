# L-CL-13 — Fidélité du journal, captures (13 octobre 2026)

Robolectric SDK 34, `TrainingHome2027` sur une scène **SYNTHÉTIQUE** : une séance partiellement réalisée, une réalisée,
une abandonnée, 360 dp × police 200 %, clair et sombre. Pas un téléphone, pas TalkBack, pas un Galaxy.

**Les PNG ne sont pas versionnés** (`docs/evidence/**/*.png`). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-13 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027Test.recent*'
```

| Fichier | Contenu |
| --- | --- |
| `training-recent-360-200.png`, `dark-training-recent-360-200.png` | « 1 séance guidée réalisée cette semaine · 1 partielle » ; « Partiellement réalisée · 5 séries faites sur 14 », « Réalisée », « Abandonnée · aucune série faite sur 12 » ; pastilles pleine, à moitié, contour |

Tests et contrat : [HANDOFF-CLAUDE-JOURNAL-FIDELITE](../../cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md).
