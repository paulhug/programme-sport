# L-CL-15 — Synchronisation Santé d'un coup d'œil, captures (14 octobre 2026)

Robolectric SDK 34, faits **SYNTHÉTIQUES** reprenant le cas de la bêta 0.46 : dernière lecture réussie le 5 octobre,
tentative le 14 octobre à 08:00 sans lecture complète, horloge fixée au 14 octobre 10:00. Pas un téléphone, pas
Health Connect, pas TalkBack, pas un Galaxy.

**Les PNG ne sont pas versionnés** (`docs/evidence/**/*.png`). Ils se régénèrent :

```
CAPTURES_DIR=docs/evidence/claude-l-cl-15 ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027Test.sync*'
```

| Fichier | Contenu |
| --- | --- |
| `sync-glance-411-100.png` | carte « Pas de lecture réussie depuis 9 jours » et ses quatre faits ; dessous, la ligne « Synchronisation à jour · aujourd'hui à 08:12 › » |
| `dark-sync-glance-360-200.png` | les mêmes, sombre, 360 dp × 200 % : une colonne de faits, pastille et chevron à hauteur de la première ligne |
| `sync-page-stale-411-100.png` | page de synchronisation : titre, phrase courte, faits, étapes (lecture bloquée), « Relire maintenant » |

Tests et contrat : [HANDOFF-CLAUDE-SANTE-SYNC](../../cursor/HANDOFF-CLAUDE-SANTE-SYNC.md).
