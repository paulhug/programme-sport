# L-CL-12 — Santé longitudinale, rendus (13 octobre 2026)

Robolectric SDK 34 (`GraphicsMode.NATIVE`), `HealthHistory2027` sur des cases **SYNTHÉTIQUES** au format de la synthèse
de la plateforme : FC au repos 2019–2026, Samsung Health et Health Connect, 2021 sans mesure, historique commencé le
4 mars 2019, aujourd'hui = 12 octobre 2026. Pas un téléphone, pas TalkBack, pas un Galaxy ; polices Robolectric.


**Les PNG ne sont pas versionnés** (`.gitignore` : `docs/evidence/**/*.png`, règle du dépôt). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-12 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027*'
```

(préconditions Gradle et Robolectric : [preuves L-CL-09](../claude-l-cl-09/README.md)). Sans `CAPTURES_DIR`, ces tests
sont ignorés. Les 15 captures (L-CL-11 et L-CL-12) ont été régénérées ainsi et relues le 13 octobre 2026 au SHA de
ce lot.

| Fichier | État |
| --- | --- |
| `years-411-100.png`, `years-360-200.png` | années : 2019 et 2026 pâles (incomplètes), 2021 vide dit, écart avec 2025 dans la lecture |
| `months-411-100.png`, `dark-months-360-200.png` | mois sur 2024–2026 (puce « Mois » choisie) ; mois de 2026 en sombre à 200 % |
| `days-411-100.png`, `dark-days-360-200.png` | jours d'octobre 2026 ; graduations sans chevauchement à 200 % |
| `reading-360-200.png` | lecture en cours (enregistrements parcourus) |
| `dense-360-200.png` | trop dense : « Rien n'est montré à moitié » + « Voir par année » |
| `refused-360-200.png` | archive modifiée pendant la lecture : « Réessayer » seul |

Tests et contrat : [HANDOFF-CLAUDE-SANTE-LONGITUDINALE](../../cursor/HANDOFF-CLAUDE-SANTE-LONGITUDINALE.md).
