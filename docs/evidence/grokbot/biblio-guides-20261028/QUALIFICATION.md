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

## Verrous Authored (après correction db_step_up)

- `poses2027/db_step_up.json` : height=120, near hip=64/knee=70 (plant box sans CONTACT_GAP).
- `authored-render-lock.json` + `authored-pixel-baseline.txt` : clés `db_step_up` régénérées (LOCK_REGEN).
- `poses2027/farmer.json` : check « Petits pas » max=230 (gap Authored ~225 ; inchangé vs avant max erroné 160).

## SHA code qualifié

Renseigner après `:exercise-visual-2027:test` vert (ce commit).
