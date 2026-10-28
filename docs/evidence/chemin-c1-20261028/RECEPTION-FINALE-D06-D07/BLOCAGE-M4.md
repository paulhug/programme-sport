# Blocage M4 — registre des périmètres

**État au 2026-10-28 (Europe/Paris)** : le registre M4 (fichier `scopes` versionné avec `contains` / `adapts_to`) **n'est pas publié** dans la PR #226 (présents : ontology, bindings, solver-registry — **pas** de `scopes.proposal.json`).

## Conséquences C1 (réception finale)

- `load_registries()` → `None`
- Tous les `requiredScopes[].scopeId` restent `unregistered:…` (candidats consolidés, voir `M4-SCOPE-CANDIDATES.md`)
- Le **rejeu** produit `status=registries_unavailable` et `computedSeal=HORS_CHAMP`
- **Aucun** de ces résultats n'est écrit dans `ambitions.jsonl`
- **Aucun** `CONSTRUIT` / `ADAPTE` n'est affirmé
- Aucune relation `contains` / `adapts_to` n'est inventée

Dès publication de M4 + relations approuvées par Claude, le même `seal_calc.py` pourra élever des sceaux sans retoucher le corpus (hors éventuel mapping `unregistered:` → id M4).
