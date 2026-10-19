# L-CL-28 — captures SYNTHÉTIQUES (Robolectric, 360 × 640 dp)

Faits fabriqués aux formats réels de #112 (`HealthImportRun`, `BackfillCursor` v2, `BackfillLedger.plan`), aucune donnée
personnelle. Rendu Robolectric (`HealthChannel2027JourneyTest`) : **pas un essai sur Galaxy**, ni avec Samsung Health ou
Health Connect réels.

| Capture | Ce qu'elle montre |
|---|---|
| `01-samsung-conserve-200.png` | Samsung Health direct conservé par la synchronisation autorisée, police 200 % (libellés au-dessus des valeurs) |
| `02-samsung-periodes-200.png` | périodes dépliées : deux plages lues disjointes et la période à relire entre elles |
| `03-deux-canaux.png` | « Vos canaux Santé » : deux canaux, deux dates ; Health Connect sans lecture réussie depuis 9 jours, données toujours là |
| `04-historique-trois-ans.png` | trois ans par mois : mars 2024 pas encore relu (contour pointillé) ≠ juin 2025 relu sans mesure (trait plein) |
| `05-lecture-en-echec-200.png` | `HistoryRead.Failed` : lecture impossible, archive non modifiée, réessayer — distinct de « l'archive a changé » |
