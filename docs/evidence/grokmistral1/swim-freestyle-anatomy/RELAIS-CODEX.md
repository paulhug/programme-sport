# Relais Codex — anatomie de `swim_freestyle`

À intégrer dans la convergence Android (`codex/beta-convergence-20261019`, PR #112) depuis cette branche, sans modifier #112, #125, ni les branches de Claude et d’Oki1.

## SHA

- Base réelle : `3ce4791d5bb8a999155673e69408ddf7717029eb` (identique au HEAD annoncé).
- Commit du contenu (entrée, tests, écarts, provenance) : `bcd75ee155dee8ddc0c3a7f8e3f0274e26df887a`.
- Le HEAD de la branche est le commit qui inscrit ce SHA. C’est celui de la PR brouillon.

## Recevoir

- `anatomy-v2/.../ExerciseAnatomy.kt` : une ligne, `swim_freestyle`, schéma `CYCLICAL_CARDIO`.
- `ExerciseAnatomyTest` : 201 → 202, égalité stricte des identifiants, rôles, articulations, écarts, empreinte des 201 entrées.
- `anatomy-entries-except-swim-freestyle.txt` : empreinte des 201 entrées.
- `catalogue-discrepancies-v2.txt` et `docs/contracts/ANATOMY-CATALOGUE-DISCREPANCIES.md` : régénérés par `AnatomySnapshots`. Quatre lignes nouvelles (`coude`, `poignet`, `hanche`, `genou`). Catalogue non corrigé.
- `docs/evidence/grokmistral1/swim-freestyle-anatomy/` : provenance et points ouverts.

## Laisser en place

Formulations pédagogiques, illustrations, `Exercise.zones`, restrictions, règles de sécurité, APK, signature, Release. Oki1 qualifie cette entrée de son côté.
