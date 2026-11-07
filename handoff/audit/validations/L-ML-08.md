# L-ML-08 — verdict Mistral Audit

- Lot : L-ML-08 (progression longitudinale course 21–42 km), lab `mistral/sport-hardening-2027`
- SHA contrôlé : `68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216` (ancêtre qualifié L-ML-07 `f6b78da`, cycle 9)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER** (couvert et dépassé par `525746d`, voir L-ML-10)

## Tests exécutés par l'audit (discriminants, à `525746d` qui contient `68316e9`)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `LongitudinalRunningProgressionTest` (8 simulations : semi 10 sem, marathon depuis 45 min, interruption 2 sem, semaine contrainte, échéance ≤3 j, débutant, calibration ±10 %, prescription non réalisée jamais comptée) | 8 | 0 |
| `LongitudinalRobustnessTest` (9 — robustesse de la base démontrée) | 9 | 0 |
| `LongRunProgressionTest` (9 — non-régression du lot L-ML-07) | 9 | 0 |

## Risques vérifiés

- **Frontière 21 km** : le semi exige une sortie longue ; 15 km garde le plafond 60 min (prouvé par les tests de frontière) — vérifié au code du diff `f6b78da→68316e9`.
- **Base = plus longue sortie DÉMONTRÉE** : la plus récente ne rabaisse jamais un fait plus long, la raison cite les deux faits datés — progression **sans capacité inventée**.

## Conditions

JVM uniquement ; moteur pur. À adopter via le SHA consolidé `525746d` (verdict L-ML-10).

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 10.*
