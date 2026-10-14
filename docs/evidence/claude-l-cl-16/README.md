# L-CL-16 — « Changer ma séance », captures (14 octobre 2026)

Robolectric SDK 34, `SessionSwitchDemoHost` : catalogue et proposition de **DÉMONSTRATION** (le moteur réel n'est pas
raccordé). Pas un téléphone, pas TalkBack, pas un Galaxy.

**Les PNG ne sont pas versionnés** (`docs/evidence/**/*.png`). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-16 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027Test.switch*'
```

| Fichier | Contenu |
| --- | --- |
| `switch-sport-411-100.png` | « Quel sport ? » : quatre tuiles, Natation indisponible et dite ; « Garder Haut du corps — force » |
| `dark-switch-type-360-200.png` | « Quel type de séance ? », fil « Musculation », Bas du corps indisponible (douleur ouverte) |
| `switch-duration-411-100.png` | « Combien de temps avez-vous ? » : 20 / 30 / 45 min, 1 h |
| `switch-proposal-411-100.png`, `dark-switch-proposal-360-200.png` | « Proposition prête » : nom, ≈ durée estimée · intensité, blocs, trois exercices, Commencer / Voir le détail |

Tests et contrat : [HANDOFF-CLAUDE-CHANGER-SEANCE](../../cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md).
