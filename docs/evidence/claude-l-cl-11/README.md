# L-CL-11 — R21, captures et preuves (13 octobre 2026)

Robolectric SDK 34 (`GraphicsMode.NATIVE`), branche `claude/youthful-faraday-jfif52`. **Pas un téléphone, pas TalkBack,
pas un Galaxy.** Polices Robolectric (Roboto), pas celles de l'appareil.

| Fichier | Contenu |
| --- | --- |
| `today-fresh-411-100.png`, `dark-today-fresh-411-100.png` | vraie `MainActivity`, installation vierge, 411 dp × 100 % : l'indication « Pour commencer » entre la phrase du jour et la prise de repères |
| `hint-360-200.png`, `dark-hint-360-200.png` | `FirstUseHint2027` seul, 360 dp × police 200 % |
| `health-empty-360-200.png`, `dark-health-empty-360-200.png` | `Health2027` sur une archive SQLite vide, 360 dp × 200 % : une phrase vraie, une action |

Les captures Santé précèdent d'un commit l'espace insécable entre le jour et le mois (« 8 septembre ») : sur la capture,
« 8 » et « septembre » sont encore séparés par une espace ordinaire.

Tests et commandes : [HANDOFF-CLAUDE-R21 §6](../../cursor/HANDOFF-CLAUDE-R21.md#6-preuves). Préconditions Gradle et
Robolectric : [preuves L-CL-09](../claude-l-cl-09/README.md).
