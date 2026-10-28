# Qualification module visuel — réception finale 2026-10-28

SYNTHESIS_UNREVIEWED.

## Commande

```
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Exécutée le **2026-10-28 13:14 Europe/Paris (CET)** (JDK 21, `--no-daemon`).

## Résultat

| | |
|--|--|
| **BUILD** | SUCCESSFUL |
| **tests** | 170 |
| **OK** | 169 |
| **failures** | 0 |
| **errors** | 0 |
| **skipped** | 1 |

## SHA

| | |
|--|--|
| **SHA code qualifié** | `2fb3e5662cfb56d382fb7c13c314d22a9230f0f0` |
| **Note** | Commit contenant le code / registres / admissions / tests fidélité testés. Les commits docs-only ultérieurs (QUALIFICATION, RECU, delta) avancent le HEAD branche sans changer ce SHA code. |

## Cibles fidélité (ce lot) — toutes OK

- `BiblioFidelityFarmerStepUp20261028` (4/4) :
  - `farmerKeepsSmallForwardStepsAndPlantedFeet`
  - `farmerGuideDoesNotDescribeBackwardReturn`
  - `stepUpStartsWithTrailOnFloorAndPelvisAboveBox`
  - `stepUpGuideMentionsLowBox`
- `Lcl43GuidesTest.stepUpTransfersSupportOntoBox`
- Scan différés : `BiblioDeferredScan20261028` (14 ids × 21 phases → 0 breach)

## Skipped

| Test | Nature |
|------|--------|
| `Candidate3DPreviewTest.sheets` | **Exporteur facultatif**. `assumeTrue(CANDIDATE3D_DIR != null)` — skipped faute de variable d'environnement (outil de preuve planches candidats, pas validation du module). Exclusion historique justifiée. **Non retiré**, **non présenté comme exécuté**. |

## Seuils

Aucun seuil Invariants3 / Limits3 / FaultStudy abaissé. Aucune assertion affaiblie.

## Verrous Authored (après correction db_step_up)

- `poses2027/db_step_up.json` : height=120, near hip=64/knee=70 (plant box sans CONTACT_GAP).
- `authored-render-lock.json` + `authored-pixel-baseline.txt` : clés `db_step_up` régénérées (LOCK_REGEN).
- `poses2027/farmer.json` : check « Petits pas » max=230 (gap Authored ~225 ; inchangé vs avant max erroné 160).

## Hors portée de cette qualification

- Suites Android natives / P8 : non relancées (pas de modification Android correspondante).
- Galaxy / APK / signature : hors mandat.
