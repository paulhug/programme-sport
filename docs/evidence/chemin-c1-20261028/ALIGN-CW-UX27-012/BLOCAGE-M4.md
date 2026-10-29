# Blocage M4 — registre des périmètres

**État au 2026-10-28 (Europe/Paris)** : le registre M4 demandé par Claude (D-04 / décision §1.3) **n'est pas publié** sur la branche d'intégration ni dans la PR #226 (`ab790926`).

Conséquences pour C1 :

- Tous les `requiredScopes[].scopeId` sont préfixés `unregistered:`.
- `registration: "unregistered"`.
- `sealCalculation.status = "registries_unavailable"`.
- `computedSeal = HORS_CHAMP` pour chaque ambition.
- **Aucun** `CONSTRUIT` / `ADAPTE` n'est affirmé.
- Aucune relation `contains` ou `adapts_to` n'est écrite ni déduite.

Dès publication de M4 + relations approuvées par Claude, un recalcul pourra élever certains sceaux ; le rejeu du corpus mesurera alors le progrès de C5.
