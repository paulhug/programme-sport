# QC corpus C1 — CW-UX27-012 (D-06 / D-07)

**evaluatesC2**: false · **sceau** : calculé (D-06) · **M4** : absent → `unregistered:*` → HORS_CHAMP

## Sceaux

| | |
| --- | ---: |
| `sealCeiling = null` | 170 |
| `sealCeiling = ACCOMPAGNE` | 30 |
| `sealCeiling = REFUS` | 0 |
| `expectedSeal` restant | **0** |
| `requiredScopes` unregistered | 583 |
| `computedSeal` (sans M4) | HORS_CHAMP |

## Cibles / magnitudes

| | |
| --- | ---: |
| `target=null` | 140 |
| objectif chiffré | 60 |
| `value:""` | 0 |
| declaredMagnitudes | 141 |
| inferredFormatMagnitudes (format sportif) | (marathons etc.) |

## Bugs corrigés

- `c1-amb-120` : 8×400 m → 400 m × 8 + total 3200 m (plus de 0 m)
- `c1-amb-057` : une seule représentation du chrono
- `unknown_acknowledged` : échoue si inconnues absentes de la sortie
- declared vs inferred format magnitudes

## Outcomes

```
TIME 13 · CAPACITY_THRESHOLD 79 · FINISH 47 · EXPLORE 16 · HABIT 37 · RANK 3 · BODY_COMPOSITION 5
```

## Convergence C1 ↔ C0 (2026-10-29)

| Contrôle | Commande | Attendu |
|---|---|---|
| Couverture du rapport | `python3 c0-alignment/validate_alignment.py` | ok, 583/583 lignes |
| Rejeu registres réels #226 | `python3 c0-alignment/replay_c0_snapshot.py` | 200 HORS_CHAMP × 3 passes |
| Sondes formats réels + validateur | `python3 c0-alignment/test_c0_alignment.py` | 12 tests OK |
| Self-test sémantique | `python3 evaluate_semantic.py --self-test` | ok (35 cas synthétiques + c0Alignment) |
