# L-CL-14 — Coque Outdoor 2027, captures (14 octobre 2026)

Robolectric SDK 34, `OutdoorShellDemoScreen` : carte **SYNTHÉTIQUE** dessinée par le banc (aucune tuile, aucune
position réelle), parcours de **démonstration** du banc Outdoor. Pas un téléphone, pas MapLibre, pas TalkBack, pas un
Galaxy.

**Les PNG ne sont pas versionnés** (`docs/evidence/**/*.png`). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-14 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027Test.outdoor*'
```

| Fichier | Contenu |
| --- | --- |
| `outdoor-arrival-411-100.png`, `dark-…` | arrivée : carte plein écran, retour, couches (pastille 2), tracer, rechercher, ma position ; panneau réduit : « Où allez-vous ? », Boucle · A → B · Étapes |
| `outdoor-route-411-100.png`, `dark-…` | parcours choisi, panneau à moitié : titre, 4 chiffres, profil, Télécharger · Commencer à parts égales |
| `outdoor-route-360-200.png` | 360 dp × 200 % : titre sur deux lignes, chiffres entiers, actions empilées pleine largeur |
| `dark-outdoor-layers-411-100.png` | couches, panneau déplié : onglets, fond exclusif, « Fond hors ligne » indisponible et dit |

Tests et contrat : [HANDOFF-CLAUDE-OUTDOOR-SHELL](../../cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md).
