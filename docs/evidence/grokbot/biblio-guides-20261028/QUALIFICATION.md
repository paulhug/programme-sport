# Qualification module visuel — réception finale 2026-10-28

SYNTHESIS_UNREVIEWED.

## Commande

```
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

## Cibles fidélité (ce lot)

- `BiblioFidelityFarmerStepUp20261028` — farmer petits pas + plant ; db_step_up trail sol + pelvis + marche basse
- `Lcl43GuidesTest.stepUpTransfersSupportOntoBox`
- `Lcl42GuidesTest` / `Lcl43GuidesTest`
- Scan différés : 14 ids × 21 phases → 0 breach (diag `BiblioDeferredScan20261028`)

## Skipped

| Test | Nature |
|------|--------|
| `Candidate3DPreviewTest.sheets` | Exporteur facultatif (`assumeTrue(CANDIDATE3D_DIR)`). Exclusion historique justifiée. Pas une lacune de validation. |

## Seuils

Aucun seuil Invariants3 / Limits3 / FaultStudy abaissé.
